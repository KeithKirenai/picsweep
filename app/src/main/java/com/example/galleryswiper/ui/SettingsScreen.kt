package com.example.galleryswiper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.galleryswiper.viewmodel.GalleryViewModel
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove

@Composable
fun SettingsScreen(
    viewModel: GalleryViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Collect current settings values
    val isDebugMode by viewModel.isDebugMode.collectAsState()
    val isCropMode by viewModel.isCropMode.collectAsState()
    val sortOrder by viewModel.sortOrder.collectAsState()
    val language by viewModel.language.collectAsState()
    val retentionDays = viewModel.settingsManager.retentionDays

    // UI state for dropdown menus
    var showSortMenu by remember { mutableStateOf(false) }
    var showLangMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        // Top bar with back button
        TopAppBar(
            title = { Text("Settings", color = Color.White) },
            navigationIcon = {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            },
            colors = androidx.compose.material3.TopAppBarDefaults.mediumTopAppBarColors(
                containerColor = Color(0xFF1E1E24)
            )
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Debug mode switch
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Debug Mode", fontSize = 16.sp, modifier = Modifier.weight(1f))
            Switch(
                checked = isDebugMode,
                onCheckedChange = { viewModel.updateDebugMode(it) }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        // Crop mode switch
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Crop Mode", fontSize = 16.sp, modifier = Modifier.weight(1f))
            Switch(
                checked = isCropMode,
                onCheckedChange = { viewModel.updateCropMode(it) }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        // Sort order dropdown
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sort Order", fontSize = 16.sp, modifier = Modifier.weight(1f))
            Button(onClick = { showSortMenu = true }) {
                Text(sortOrder)
            }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                val options = listOf("random", "date_desc", "date_asc", "size_desc", "size_asc")
                options.forEach { opt ->
                    DropdownMenuItem(text = { Text(opt) }, onClick = {
                        viewModel.updateSortOrder(opt)
                        showSortMenu = false
                    })
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // Language dropdown
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Language", fontSize = 16.sp, modifier = Modifier.weight(1f))
            Button(onClick = { showLangMenu = true }) {
                Text(language)
            }
            DropdownMenu(expanded = showLangMenu, onDismissRequest = { showLangMenu = false }) {
                val langs = listOf("en", "es", "fr", "de")
                langs.forEach { lng ->
                    DropdownMenuItem(text = { Text(lng) }, onClick = {
                        viewModel.updateLanguage(lng)
                        showLangMenu = false
                    })
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // Retention days stepper
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Retention Days", fontSize = 16.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { if (retentionDays > 1) viewModel.updateRetentionDays(retentionDays - 1) }) {
                Icon(imageVector = Remove, contentDescription = "Minus")
            }
            Text(text = "${retentionDays}", fontSize = 16.sp)
            IconButton(onClick = { viewModel.updateRetentionDays(retentionDays + 1) }) {
                Icon(imageVector = Add, contentDescription = "Plus")
            }
        }
        Spacer(modifier = Modifier.height(24.dp))

        // Close button (settings persist instantly)
        Button(
            onClick = onNavigateBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Close", fontSize = 16.sp)
        }
    }
}
