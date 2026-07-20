package com.example.galleryswiper.viewmodel

import android.app.Application
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.galleryswiper.data.BinItem
import com.example.galleryswiper.data.DatabaseHelper
import com.example.galleryswiper.data.MediaItem
import com.example.galleryswiper.data.SettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context get() = getApplication()
    private val dbHelper = DatabaseHelper(context)
    val settingsManager = SettingsManager(context)

    // Gallery Card Stack State
    private val _photoStack = MutableStateFlow<List<MediaItem>>(emptyList())
    val photoStack: StateFlow<List<MediaItem>> = _photoStack.asStateFlow()

    // Recycle Bin State
    private val _binItems = MutableStateFlow<List<BinItem>>(emptyList())
    val binItems: StateFlow<List<BinItem>> = _binItems.asStateFlow()

    // Loading & Permission States
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Language State
    private val _language = MutableStateFlow(settingsManager.appLanguage)
    val language: StateFlow<String> = _language.asStateFlow()

    // Sort Order State
    private val _sortOrder = MutableStateFlow(settingsManager.sortOrder)
    val sortOrder: StateFlow<String> = _sortOrder.asStateFlow()

    // Debug Mode State
    private val _isDebugMode = MutableStateFlow(settingsManager.isDebugMode)
    val isDebugMode: StateFlow<Boolean> = _isDebugMode.asStateFlow()

    // Crop Mode State
    private val _isCropMode = MutableStateFlow(settingsManager.isCropMode)
    val isCropMode: StateFlow<Boolean> = _isCropMode.asStateFlow()

    // Duplicate Sets State
    private val _duplicateSets = MutableStateFlow<List<List<MediaItem>>>(emptyList())
    val duplicateSets: StateFlow<List<List<MediaItem>>> = _duplicateSets.asStateFlow()

    private val _currentDuplicateSetIndex = MutableStateFlow(0)
    val currentDuplicateSetIndex: StateFlow<Int> = _currentDuplicateSetIndex.asStateFlow()

    // Channel to request system deletion via MainActivity
    private val _deletePendingIntent = MutableSharedFlow<PendingIntent>()
    val deletePendingIntent: SharedFlow<PendingIntent> = _deletePendingIntent.asSharedFlow()

    // Shake Gesture Event flow
    private val _shakeEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val shakeEvent: SharedFlow<Unit> = _shakeEvent.asSharedFlow()

    // Store IDs that are currently requested for permanent deletion
    private var pendingDeleteIds: List<Long> = emptyList()

    init {
        refreshBinItems()
    }

    fun updateLanguage(lang: String) {
        settingsManager.appLanguage = lang
        _language.value = lang
    }

    fun updateCropMode(crop: Boolean) {
        settingsManager.isCropMode = crop
        _isCropMode.value = crop
    }

    fun onPhoneShaken() {
        viewModelScope.launch {
            _shakeEvent.emit(Unit)
        }
    }

    fun shufflePhotos() {
        _photoStack.value = _photoStack.value.shuffled()
    }

    fun updateSortOrder(order: String) {
        settingsManager.sortOrder = order
        _sortOrder.value = order
        val current = _photoStack.value
        val sorted = when (order) {
            "random" -> current.shuffled()
            "date_desc" -> current.sortedByDescending { it.dateAdded }
            "date_asc" -> current.sortedBy { it.dateAdded }
            "size_desc" -> current.sortedByDescending { it.size }
            "size_asc" -> current.sortedBy { it.size }
            else -> current.shuffled()
        }
        _photoStack.value = sorted
    }

    fun updateDebugMode(enabled: Boolean) {
        settingsManager.isDebugMode = enabled
        _isDebugMode.value = enabled
        loadGalleryPhotos(forceReload = true)
    }

    fun loadGalleryPhotos(forceReload: Boolean = false) {
        viewModelScope.launch {
            _isLoading.value = true
            val photos = if (settingsManager.isDebugMode) {
                fetchMockPhotos()
            } else {
                fetchPhotosFromDevice()
            }
            
            val currentStack = _photoStack.value
            val sortedPhotos = if (forceReload || currentStack.isEmpty()) {
                when (settingsManager.sortOrder) {
                    "random" -> photos.shuffled()
                    "date_desc" -> photos.sortedByDescending { it.dateAdded }
                    "date_asc" -> photos.sortedBy { it.dateAdded }
                    "size_desc" -> photos.sortedByDescending { it.size }
                    "size_asc" -> photos.sortedBy { it.size }
                    else -> photos.shuffled()
                }
            } else {
                val currentIds = currentStack.map { it.id }.toSet()
                val newPhotos = photos.filter { it.id !in currentIds }
                val sortedNewPhotos = when (settingsManager.sortOrder) {
                    "random" -> newPhotos.shuffled()
                    "date_desc" -> newPhotos.sortedByDescending { it.dateAdded }
                    "date_asc" -> newPhotos.sortedBy { it.dateAdded }
                    "size_desc" -> newPhotos.sortedByDescending { it.size }
                    "size_asc" -> newPhotos.sortedBy { it.size }
                    else -> newPhotos.shuffled()
                }
                sortedNewPhotos + currentStack
            }
            
            _photoStack.value = sortedPhotos
            _isLoading.value = false
            
            // Scan for duplicates whenever gallery is loaded/updated
            scanForDuplicates()
            
            // Check and trigger auto-deletion for expired items
            checkAndAutoDeleteExpired()
        }
    }

    fun scanForDuplicates() {
        val photos = _photoStack.value
        // Group photos taken within 30 seconds of each other
        val sortedByDate = photos.sortedBy { it.dateAdded }
        val sets = mutableListOf<MutableList<MediaItem>>()
        var currentSet = mutableListOf<MediaItem>()
        
        for (photo in sortedByDate) {
            if (currentSet.isEmpty()) {
                currentSet.add(photo)
            } else {
                val lastPhoto = currentSet.last()
                val diffSeconds = Math.abs(photo.dateAdded - lastPhoto.dateAdded)
                if (diffSeconds <= 30) {
                    currentSet.add(photo)
                } else {
                    if (currentSet.size > 1) {
                        sets.add(currentSet)
                    }
                    currentSet = mutableListOf(photo)
                }
            }
        }
        if (currentSet.size > 1) {
            sets.add(currentSet)
        }
        _duplicateSets.value = sets
        _currentDuplicateSetIndex.value = 0
    }

    fun processDuplicateSet(selectedIds: Set<Long>) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentIndex = _currentDuplicateSetIndex.value
            val sets = _duplicateSets.value
            if (currentIndex in sets.indices) {
                val currentSet = sets[currentIndex]
                val selectedItems = currentSet.filter { it.id in selectedIds }
                
                // Move selected items to Recycle Bin database
                for (item in selectedItems) {
                    val binItem = BinItem(
                        id = item.id,
                        uriString = item.uri.toString(),
                        name = item.name,
                        size = item.size,
                        addedAt = System.currentTimeMillis()
                    )
                    dbHelper.insertBinItem(binItem)
                }
                
                // Remove the binned items from the main photoStack
                val binnedIds = selectedItems.map { it.id }.toSet()
                _photoStack.value = _photoStack.value.filter { it.id !in binnedIds }
                
                refreshBinItems()
            }
            
            // Advance to next set
            _currentDuplicateSetIndex.value = currentIndex + 1
        }
    }

    private fun fetchMockPhotos(): List<MediaItem> {
        val mockList = mutableListOf<MediaItem>()
        // Create duplicate sets and normal photos to test both modes in debug
        val names = listOf(
            // Duplicate Set 1: Forest burst (taken 5s apart)
            "IMG_Nature_Forest_1.jpg", "IMG_Nature_Forest_2.jpg", "IMG_Nature_Forest_3.jpg",
            // Duplicate Set 2: City Sunset burst (taken 8s apart)
            "IMG_City_Sunset_1.jpg", "IMG_City_Sunset_2.jpg",
            // Standalone photos (taken hours apart)
            "IMG_Cute_Cat.jpg", "IMG_Ocean_Breeze.jpg", "IMG_Mountain_Peak.jpg",
            "IMG_Delicious_Pizza.jpg", "IMG_Vintage_Car.jpg", "IMG_Neon_Lights.jpg"
        )
        val sizes = listOf(
            2048576L, 2049100L, 2048120L,
            3145728L, 3146100L,
            1048576L, 4194304L, 5242880L,
            838860L, 1572864L, 2621440L
        )
        val urls = listOf(
            "https://picsum.photos/id/10/800/1200", "https://picsum.photos/id/10/800/1200", "https://picsum.photos/id/10/800/1200",
            "https://picsum.photos/id/15/800/1200", "https://picsum.photos/id/15/800/1200",
            "https://picsum.photos/id/1062/800/1200", "https://picsum.photos/id/1015/800/1200", "https://picsum.photos/id/1016/800/1200",
            "https://picsum.photos/id/1025/800/1200", "https://picsum.photos/id/1074/800/1200", "https://picsum.photos/id/1084/800/1200"
        )
        val dateBase = System.currentTimeMillis() / 1000 - 30 * 24 * 3600
        val dates = listOf(
            dateBase, dateBase + 5, dateBase + 10,
            dateBase + 3600L, dateBase + 3608,
            dateBase + 3600 * 4L, dateBase + 3600 * 8L, dateBase + 3600 * 12L,
            dateBase + 3600 * 16L, dateBase + 3600 * 20L, dateBase + 3600 * 24L
        )

        for (i in names.indices) {
            val id = -(i + 1L)
            if (dbHelper.isItemBinned(id)) continue

            mockList.add(
                MediaItem(
                    id = id,
                    uri = Uri.parse(urls[i]),
                    name = names[i],
                    size = sizes[i],
                    dateAdded = dates[i]
                )
            )
        }
        return mockList
    }

    private suspend fun fetchPhotosFromDevice(): List<MediaItem> = withContext(Dispatchers.IO) {
        val photosList = mutableListOf<MediaItem>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED
        )
        
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                
                // Skip if already in the recycle bin SQLite DB
                if (dbHelper.isItemBinned(id)) continue

                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val name = cursor.getString(nameColumn) ?: "Unknown"
                val size = cursor.getLong(sizeColumn)
                val dateAdded = cursor.getLong(dateAddedColumn)

                photosList.add(MediaItem(id, contentUri, name, size, dateAdded))
            }
        }
        photosList
    }

    fun refreshBinItems() {
        viewModelScope.launch(Dispatchers.IO) {
            _binItems.value = dbHelper.getAllBinItems()
        }
    }

    // Swipe Right (Keep)
    fun keepPhoto(item: MediaItem) {
        _photoStack.value = _photoStack.value.filter { it.id != item.id }
    }

    // Swipe Left (Move to Recycle Bin)
    fun binPhoto(item: MediaItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val binItem = BinItem(
                id = item.id,
                uriString = item.uri.toString(),
                name = item.name,
                size = item.size,
                addedAt = System.currentTimeMillis()
            )
            dbHelper.insertBinItem(binItem)
            
            // Remove from card stack
            _photoStack.value = _photoStack.value.filter { it.id != item.id }
            
            refreshBinItems()
        }
    }

    // Restore Photo from Bin
    fun restorePhoto(item: BinItem) {
        viewModelScope.launch(Dispatchers.IO) {
            dbHelper.deleteBinItem(item.id)
            refreshBinItems()
            // Reload gallery to bring the restored photo back into stack
            loadGalleryPhotos()
        }
    }

    // Permanently Delete Specific Bin Items
    fun deletePhotosPermanently(items: List<BinItem>) {
        viewModelScope.launch {
            val uris = items.map { Uri.parse(it.uriString) }
            val ids = items.map { it.id }
            
            val hasMock = ids.any { it < 0 }
            if (hasMock || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                withContext(Dispatchers.IO) {
                    for (item in items) {
                        try {
                            if (item.id >= 0) {
                                val uri = Uri.parse(item.uriString)
                                context.contentResolver.delete(uri, null, null)
                            }
                            dbHelper.deleteBinItem(item.id)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    refreshBinItems()
                }
            } else {
                // Android 11+ Scoped Storage requires system confirmation
                val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, uris)
                pendingDeleteIds = ids
                _deletePendingIntent.emit(pendingIntent)
            }
        }
    }

    // Called when the MainActivity reports successful deletion approval from the user
    fun onDeletionConfirmed() {
        viewModelScope.launch(Dispatchers.IO) {
            for (id in pendingDeleteIds) {
                dbHelper.deleteBinItem(id)
            }
            pendingDeleteIds = emptyList()
            refreshBinItems()
        }
    }

    fun onDeletionCancelled() {
        pendingDeleteIds = emptyList()
    }

    // Set retention config
    fun updateRetentionDays(days: Int) {
        settingsManager.retentionDays = days
        refreshBinItems()
    }

    // Empty Trash Now
    fun emptyTrashNow() {
        deletePhotosPermanently(_binItems.value)
    }

    // Auto delete schedule check on app launch
    private suspend fun checkAndAutoDeleteExpired() {
        val expired = withContext(Dispatchers.IO) {
            dbHelper.getExpiredBinItems(settingsManager.retentionPeriodMs)
        }
        if (expired.isNotEmpty()) {
            deletePhotosPermanently(expired)
        }
    }
}
