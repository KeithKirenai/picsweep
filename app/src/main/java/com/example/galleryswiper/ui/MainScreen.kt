package com.example.galleryswiper.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.galleryswiper.data.LocalStrings
import com.example.galleryswiper.data.MediaItem
import com.example.galleryswiper.viewmodel.GalleryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainScreen(
    viewModel: GalleryViewModel,
    onNavigateToBin: () -> Unit,
    onNavigateToSettings: () -> Unit,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val photoStack by viewModel.photoStack.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val language by viewModel.language.collectAsState()
    val currentSortOrder by viewModel.sortOrder.collectAsState()
    val isDebugMode by viewModel.isDebugMode.collectAsState()
    val isCropMode by viewModel.isCropMode.collectAsState()

    // Duplicates Mode States
    val duplicateSets by viewModel.duplicateSets.collectAsState()
    val currentSetIndex by viewModel.currentDuplicateSetIndex.collectAsState()
    var selectedDuplicateIds by remember { mutableStateOf(emptySet<Long>()) }
    var accumulativeDragY by remember { mutableStateOf(0f) }

    // Navigation and inspection mode states
    var activeMode by remember { mutableStateOf("swipe") } // "swipe" or "duplicates"
    var inspectedItem by remember { mutableStateOf<MediaItem?>(null) }

    val context = LocalContext.current
    var showSortMenu by remember { mutableStateOf(false) }
    var swipeTrigger by remember { mutableStateOf<String?>(null) }

    // Reset duplicates selection when set advances
    LaunchedEffect(currentSetIndex) {
        selectedDuplicateIds = emptySet()
    }

    fun getString(key: String): String {
        return LocalStrings.get(key, language)
    }

    fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                it.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                it.vibrate(40)
            }
        }
    }

    fun vibrateTick() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        
        vibrator?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                it.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                @Suppress("DEPRECATION")
                it.vibrate(10)
            }
        }
    }

    var shufflePhase by remember { mutableStateOf("idle") }
    var isImageFaded by remember { mutableStateOf(false) }

    fun playShuffleSound() {
        val sampleRate = 22050
        val durationMs = 500
        val totalSamples = sampleRate * durationMs / 1000
        val buffer = ShortArray(totalSamples)
        
        val clickPositions = listOf(
            (sampleRate * 0.05).toInt(),
            (sampleRate * 0.11).toInt(),
            (sampleRate * 0.17).toInt(),
            (sampleRate * 0.22).toInt(),
            (sampleRate * 0.27).toInt(),
            (sampleRate * 0.32).toInt(),
            (sampleRate * 0.38).toInt(),
            (sampleRate * 0.44).toInt()
        )
        
        val clickDuration = (sampleRate * 0.008).toInt()
        for (pos in clickPositions) {
            for (j in 0 until clickDuration) {
                if (pos + j < totalSamples) {
                    val envelope = java.lang.Math.exp(-8.0 * j / clickDuration).toFloat()
                    val noiseVal = (java.lang.Math.random() * 2.0 - 1.0).toFloat()
                    val sample = noiseVal * envelope * 0.18f
                    buffer[pos + j] = (sample * 32767).toInt().toShort()
                }
            }
        }

        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                val minBuf = android.media.AudioTrack.getMinBufferSize(
                    sampleRate,
                    android.media.AudioFormat.CHANNEL_OUT_MONO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT
                )
                val track = android.media.AudioTrack.Builder()
                    .setAudioAttributes(
                        android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        android.media.AudioFormat.Builder()
                            .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(Math.max(minBuf, buffer.size * 2))
                    .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                    .build()
                
                track.write(buffer, 0, buffer.size)
                track.play()
                kotlinx.coroutines.delay(600)
                track.stop()
                track.release()
            } catch (e: Exception) {}
        }
    }

    LaunchedEffect(Unit) {
        viewModel.shakeEvent.collect {
            if (activeMode == "swipe" && photoStack.isNotEmpty() && shufflePhase == "idle") {
                // 1. The Lift (Anticipation) - Sped up 15%
                shufflePhase = "lift"
                kotlinx.coroutines.delay(100)
                
                playShuffleSound() // Play sound 100ms after shake start
                
                // 2. The Fan (Separation) - Sped up 15%
                shufflePhase = "fan"
                kotlinx.coroutines.delay(250)
                
                // 3. The Swap (Smooth cross-fade/disappear to grey background)
                shufflePhase = "swap"
                isImageFaded = true
                kotlinx.coroutines.delay(120) // Let fade-to-grey finish fully
                
                // Perform list shuffle while cards are completely grey
                viewModel.shufflePhotos()
                kotlinx.coroutines.delay(80) // Hold grey state briefly to hide image swap
                
                // Fade image back in
                isImageFaded = false
                kotlinx.coroutines.delay(120)
                
                // 4. The Cascade (Snap Back collapse one by one) - Sped up 15%
                shufflePhase = "snap"
                kotlinx.coroutines.delay(300)
                
                // Reset to idle
                shufflePhase = "idle"
            }
        }
    }

    val sortOptions = listOf(
        "random" to getString("sort_random"),
        "date_desc" to getString("sort_date_desc"),
        "date_asc" to getString("sort_date_asc"),
        "size_desc" to getString("sort_size_desc"),
        "size_asc" to getString("sort_size_asc")
    )

    // Smooth gradient background for premium aesthetic
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1E1E24),
                        Color(0xFF0F0F12)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = getString("app_name"),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (hasPermission && photoStack.isNotEmpty()) {
                        Text(
                            text = String.format(getString("photos_loaded"), photoStack.size),
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    }
                }
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasPermission && photoStack.isNotEmpty() && activeMode == "swipe") {
                        // Sort Dropdown button
                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.08f), CircleShape)
                                    .size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Sort Options",
                                    tint = Color.White
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                modifier = Modifier.background(Color(0xFF2E2E38))
                            ) {
                                sortOptions.forEach { (key, label) ->
                                    val isSelected = key == currentSortOrder
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                color = if (isSelected) Color.Green else Color.White,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateSortOrder(key)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    // Go to Recycle Bin button
                    // Settings icon button
                    IconButton(
                        onClick = onNavigateToSettings,
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Swipe/Duplicates Mode Tab Switcher
            if (hasPermission || isDebugMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(4.dp)
                ) {
                    listOf("swipe", "duplicates").forEach { mode ->
                        val isSelected = activeMode == mode
                        val label = if (mode == "swipe") getString("swipe_mode") else getString("duplicates_mode")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Color.White else Color.Transparent)
                                .clickable { activeMode = mode }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.Black else Color.Gray,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main Content Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (!hasPermission && !isDebugMode) {
                    // Ask Permission view
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = getString("permission_required"),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = getString("permission_desc"),
                            color = Color.Gray,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { onRequestPermission() }
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = getString("grant_permission"),
                                color = Color.Black,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else if (isLoading) {
                    CircularProgressIndicator(color = Color.White)
                } else if (activeMode == "swipe") {
                    // Swipe Mode Content
                    if (photoStack.isEmpty()) {
                        // Empty Stack View
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = getString("all_caught_up"),
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = getString("all_caught_up_desc"),
                                color = Color.Gray,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        // Render the card stack
                        val displayLimit = 3
                        val itemsToRender = photoStack.take(displayLimit).reversed()
                        
                        itemsToRender.forEachIndexed { index, item ->
                            val isTopCard = index == displayLimit - 1 || index == photoStack.size - 1
                            androidx.compose.runtime.key(item.id) {
                                // Predetermined fanning offsets based on card index (0 is bottom, displayLimit-1 is top)
                                val targetOffsetX = when (shufflePhase) {
                                    "fan", "swap" -> {
                                        when (index) {
                                            2 -> -220f // Top left fanned
                                            1 -> 0f    // Center fanned
                                            else -> 220f // Bottom right fanned
                                        }
                                    }
                                    else -> 0f
                                }
                                 
                                val targetOffsetY = when (shufflePhase) {
                                    "fan", "swap" -> {
                                        when (index) {
                                            2 -> -80f
                                            1 -> -140f
                                            else -> -80f
                                        }
                                    }
                                    else -> 0f
                                }
                                 
                                val targetRotation = when (shufflePhase) {
                                    "fan", "swap" -> {
                                        when (index) {
                                            2 -> -18f
                                            1 -> 0f
                                            else -> 18f
                                        }
                                    }
                                    else -> 0f
                                }
                                 
                                val targetScale = when (shufflePhase) {
                                    "idle" -> 1f
                                    "snap" -> 1f
                                    else -> 0.9f
                                }
                                 
                                val targetElevation = when (shufflePhase) {
                                    "idle" -> 8.dp
                                    "snap" -> 8.dp
                                    else -> 24.dp
                                }

                                // Dynamic spring stiffness by index creates the Cascade (snap back one by one)
                                val animationStiffness = when (shufflePhase) {
                                    "snap" -> {
                                        when (index) {
                                            2 -> androidx.compose.animation.core.Spring.StiffnessVeryLow  // Top snaps last
                                            1 -> androidx.compose.animation.core.Spring.StiffnessLow      // Middle snaps second
                                            else -> androidx.compose.animation.core.Spring.StiffnessMedium // Bottom snaps first
                                        }
                                    }
                                    else -> androidx.compose.animation.core.Spring.StiffnessMedium
                                }

                                val scrambleOffsetX by animateFloatAsState(
                                    targetValue = targetOffsetX,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                        stiffness = animationStiffness
                                    )
                                )
                                 
                                val scrambleOffsetY by animateFloatAsState(
                                    targetValue = targetOffsetY,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                        stiffness = animationStiffness
                                    )
                                )
                                 
                                val scrambleRotation by animateFloatAsState(
                                    targetValue = targetRotation,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
                                        stiffness = animationStiffness
                                    )
                                )

                                val cardScale by animateFloatAsState(
                                    targetValue = targetScale,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                    )
                                )

                                val cardElevation by androidx.compose.animation.core.animateDpAsState(
                                    targetValue = targetElevation,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                                    )
                                )

                                val fadeAlpha by animateFloatAsState(
                                    targetValue = if (isImageFaded) 0f else 1f,
                                    animationSpec = androidx.compose.animation.core.tween(durationMillis = 120)
                                )

                                SwipeableCard(
                                    item = item,
                                    onSwipedLeft = {
                                        SoundSynthesizer.playDeny()
                                        viewModel.binPhoto(item)
                                    },
                                    onSwipedRight = {
                                        SoundSynthesizer.playConfirm()
                                        viewModel.keepPhoto(item)
                                    },
                                    swipeTrigger = if (isTopCard) swipeTrigger else null,
                                    onSwipeTriggerHandled = { swipeTrigger = null },
                                    vibrate = { vibrate() },
                                    isCropMode = isCropMode,
                                    onLongPress = { inspectedItem = it },
                                    isShaking = shufflePhase != "idle",
                                    fadeAlpha = fadeAlpha,
                                    cardElevation = cardElevation,
                                    modifier = Modifier
                                        .graphicsLayer {
                                            translationX = scrambleOffsetX
                                            translationY = scrambleOffsetY
                                            rotationZ = scrambleRotation
                                            scaleX = cardScale
                                            scaleY = cardScale
                                        }
                                        .fillMaxSize()
                                )
                            }
                        }
                    }
                } else {
                    // Duplicates Mode Content
                    if (duplicateSets.isEmpty() || currentSetIndex >= duplicateSets.size) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = getString("duplicates_empty"),
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .pointerInput(Unit) {
                                    // Detect TikTok-style swipe up gesture
                                    detectDragGestures(
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            accumulativeDragY += dragAmount.y
                                        },
                                        onDragEnd = {
                                            if (accumulativeDragY < -150f) { // Swiped UP threshold
                                                vibrate()
                                                viewModel.processDuplicateSet(selectedDuplicateIds)
                                            }
                                            accumulativeDragY = 0f
                                        }
                                    )
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = String.format(getString("duplicates_count"), currentSetIndex + 1, duplicateSets.size),
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = getString("swipe_up_hint"),
                                color = Color.Gray,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Spacer(modifier = Modifier.height(28.dp))

                            // Animated slide transitions when advancing duplicate sets
                            AnimatedContent(
                                targetState = currentSetIndex,
                                transitionSpec = {
                                    slideInHorizontally { width -> width } togetherWith slideOutHorizontally { width -> -width }
                                },
                                modifier = Modifier.fillMaxWidth().height(260.dp)
                            ) { targetIndex ->
                                val currentSet = if (targetIndex in duplicateSets.indices) duplicateSets[targetIndex] else emptyList()
                                
                                // Scrollable row of duplicate cards (Compact size for visibility)
                                LazyRow(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp)
                                ) {
                                    items(currentSet, key = { it.id }) { item ->
                                        val isSelected = item.id in selectedDuplicateIds
                                        
                                        // Interaction and bounce scale states
                                        var isHeldPressed by remember { mutableStateOf(false) }
                                        val animatedCardScale by animateFloatAsState(
                                            targetValue = when {
                                                isHeldPressed -> 1.08f
                                                isSelected -> 0.94f
                                                else -> 1f
                                            }
                                        )

                                        Card(
                                            modifier = Modifier
                                                .width(150.dp)
                                                .fillMaxHeight()
                                                .graphicsLayer {
                                                    scaleX = animatedCardScale
                                                    scaleY = animatedCardScale
                                                }
                                                .clip(RoundedCornerShape(16.dp))
                                                .border(
                                                    border = BorderStroke(
                                                        width = if (isSelected) 3.dp else 0.dp,
                                                        color = if (isSelected) Color.Red else Color.Transparent
                                                    ),
                                                    shape = RoundedCornerShape(16.dp)
                                                )
                                                .pointerInput(item.id) {
                                                    detectTapGestures(
                                                        onPress = {
                                                            isHeldPressed = true
                                                            tryAwaitRelease()
                                                            isHeldPressed = false
                                                        },
                                                        onTap = {
                                                            selectedDuplicateIds = selectedDuplicateIds.toMutableSet().apply {
                                                                if (contains(item.id)) {
                                                                    remove(item.id)
                                                                } else {
                                                                    add(item.id)
                                                                }
                                                            }
                                                        },
                                                        onLongPress = {
                                                            inspectedItem = item
                                                        }
                                                    )
                                                },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = CardDefaults.cardColors(containerColor = Color.Black)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                AsyncImage(
                                                    model = item.uri,
                                                    contentDescription = item.name,
                                                    contentScale = if (isCropMode) ContentScale.Crop else ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                
                                                // Selected overlay
                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(Color.Red.copy(alpha = 0.25f))
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = "Selected",
                                                        tint = Color.Red,
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .align(Alignment.Center)
                                                    )
                                                }

                                                // Text metadata details
                                                Column(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                                            )
                                                        )
                                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                                ) {
                                                    Text(
                                                        text = item.name,
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = formatDate(item.dateAdded),
                                                            color = Color.LightGray,
                                                            fontSize = 8.sp
                                                        )
                                                        Text(
                                                            text = formatBytes(item.size),
                                                            color = Color.LightGray,
                                                            fontSize = 8.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons (Only show in Swipe Mode when stack is not empty)
            if (activeMode == "swipe" && hasPermission && photoStack.isNotEmpty() && !isLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Trash/Bin Button
                    IconButton(
                        onClick = { swipeTrigger = "left" },
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color.Red.copy(alpha = 0.15f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Swipe Left",
                            tint = Color.Red,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Keep Button
                    IconButton(
                        onClick = { swipeTrigger = "right" },
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color.Green.copy(alpha = 0.15f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Swipe Right",
                            tint = Color.Green,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        // Fullscreen Inspection Overlay with Pinch-to-Zoom
        inspectedItem?.let { item ->
            var zoomScale by remember { mutableStateOf(1f) }
            var zoomOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

            // Reset zoom when item changes
            LaunchedEffect(item) {
                zoomScale = 1f
                zoomOffset = androidx.compose.ui.geometry.Offset.Zero
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(enabled = false) {}, // consumes clicks
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = item.uri,
                    contentDescription = "Full inspection of " + item.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                zoomScale = (zoomScale * zoom).coerceIn(1f, 5f)
                                zoomOffset = if (zoomScale == 1f) androidx.compose.ui.geometry.Offset.Zero else zoomOffset + pan
                            }
                        }
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = zoomOffset.x
                            translationY = zoomOffset.y
                        }
                )

                // Close button floating at top-start
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .clickable { inspectedItem = null }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = getString("inspect_back"),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format(Locale.getDefault(), "%.1f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

private fun formatDate(timestampSeconds: Long): String {
    val date = Date(timestampSeconds * 1000L)
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    return sdf.format(date)
}
