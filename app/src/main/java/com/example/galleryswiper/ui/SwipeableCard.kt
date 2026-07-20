package com.example.galleryswiper.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.galleryswiper.data.MediaItem
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SwipeableCard(
    item: MediaItem,
    onSwipedLeft: () -> Unit,
    onSwipedRight: () -> Unit,
    swipeTrigger: String? = null,
    onSwipeTriggerHandled: () -> Unit = {},
    vibrate: () -> Unit = {},
    isCropMode: Boolean = true,
    onLongPress: (MediaItem) -> Unit = {},
    isShaking: Boolean = false,
    fadeAlpha: Float = 1f,
    cardElevation: androidx.compose.ui.unit.Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val screenWidthPx = with(LocalDensity.current) { configuration.screenWidthDp.dp.toPx() }
    
    // Swipe animation states
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }

    var isHeldPressed by remember { androidx.compose.runtime.mutableStateOf(false) }
    val animatedCardScale by animateFloatAsState(if (isHeldPressed) 1.08f else 1f)

    // Threshold for swipe trigger
    val swipeThreshold = screenWidthPx * 0.35f

    // React to programmatic swipe triggers
    LaunchedEffect(swipeTrigger) {
        swipeTrigger?.let { direction ->
            vibrate()
            if (direction == "left") {
                offsetX.animateTo(-screenWidthPx * 1.5f, spring())
                onSwipedLeft()
            } else if (direction == "right") {
                offsetX.animateTo(screenWidthPx * 1.5f, spring())
                onSwipedRight()
            }
            onSwipeTriggerHandled()
        }
    }

    Card(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
            .graphicsLayer {
                // Rotate based on x offset
                rotationZ = (offsetX.value / screenWidthPx) * 45f
                scaleX = animatedCardScale
                scaleY = animatedCardScale
            }
            .then(
                if (isShaking) Modifier else Modifier
                    .pointerInput(item.id) {
                        detectTapGestures(
                            onPress = {
                                isHeldPressed = true
                                tryAwaitRelease()
                                isHeldPressed = false
                            },
                            onLongPress = {
                                onLongPress(item)
                            }
                        )
                    }
                    .pointerInput(item.id) {
                        detectDragGestures(
                            onDragEnd = {
                                coroutineScope.launch {
                                    if (offsetX.value < -swipeThreshold) {
                                        // Swipe Left (Delete)
                                        vibrate()
                                        offsetX.animateTo(-screenWidthPx * 1.5f, spring())
                                        onSwipedLeft()
                                    } else if (offsetX.value > swipeThreshold) {
                                        // Swipe Right (Keep)
                                        vibrate()
                                        offsetX.animateTo(screenWidthPx * 1.5f, spring())
                                        onSwipedRight()
                                    } else {
                                        // Snap back to center
                                        launch { offsetX.animateTo(0f, spring()) }
                                        launch { offsetY.animateTo(0f, spring()) }
                                    }
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                coroutineScope.launch {
                                    offsetX.snapTo(offsetX.value + dragAmount.x)
                                    offsetY.snapTo(offsetY.value + dragAmount.y)
                                }
                            }
                        )
                    }
            ),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2C2C35)),
        elevation = CardDefaults.cardElevation(defaultElevation = cardElevation)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Main image filling the card
            AsyncImage(
                model = item.uri,
                contentDescription = item.name,
                contentScale = if (isCropMode) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(fadeAlpha)
                    .clip(RoundedCornerShape(24.dp))
            )

            if (!isShaking) {
                // Bottom details bar with metadata
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = item.name,
                        color = Color.White,
                        fontSize = 13.sp,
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
                            fontSize = 11.sp
                        )
                        Text(
                            text = formatBytes(item.size),
                            color = Color.LightGray,
                            fontSize = 11.sp
                        )
                    }
                }

                // Dynamic overlays for swipes
                val dragRatio = (offsetX.value / swipeThreshold).coerceIn(-1f, 1f)

                // Swipe Left / Trash Overlay
                if (dragRatio < 0) {
                    val trashAlpha = abs(dragRatio)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Red.copy(alpha = trashAlpha * 0.25f))
                            .clip(RoundedCornerShape(24.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Trash",
                            tint = Color.Red,
                            modifier = Modifier
                                .size(100.dp)
                                .align(Alignment.Center)
                                .alpha(trashAlpha)
                        )
                    }
                }

                // Swipe Right / Keep Overlay
                if (dragRatio > 0) {
                    val keepAlpha = dragRatio
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Green.copy(alpha = keepAlpha * 0.25f))
                            .clip(RoundedCornerShape(24.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Keep",
                            tint = Color.Green,
                            modifier = Modifier
                                .size(100.dp)
                                .align(Alignment.Center)
                                .alpha(keepAlpha)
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
