package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MediaItem
import com.example.data.formatDuration
import com.example.data.rememberThumbnailBitmap

/**
 * AOSP Material Design tonal icon button frame (48dp touch target).
 */
@Composable
fun MaterialFramedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    content: @Composable () -> Unit,
) {
    val baseMod = modifier
        .minimumInteractiveComponentSize()
        .padding(4.dp)
        .let { if (testTag != null) it.testTag(testTag) else it }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = baseMod.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/**
 * Reliable two-finger pinch detector that does NOT block single-finger vertical scrolling
 * and does NOT cancel mid-gesture when grid columns recompose.
 */
@Composable
fun Modifier.pinchStepDetector(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
): Modifier {
    val currentZoomIn by rememberUpdatedState(onZoomIn)
    val currentZoomOut by rememberUpdatedState(onZoomOut)

    return this.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var cumulativeZoom = 1f
            var triggeredThisStep = false
            do {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } >= 2) {
                    val zoomChange = event.calculateZoom()
                    if (zoomChange != 1f) {
                        cumulativeZoom *= zoomChange
                        event.changes.forEach { it.consume() }
                        if (!triggeredThisStep) {
                            when {
                                cumulativeZoom >= 1.26f -> {
                                    currentZoomIn()
                                    cumulativeZoom = 1f
                                    triggeredThisStep = true
                                }
                                cumulativeZoom <= 0.78f -> {
                                    currentZoomOut()
                                    cumulativeZoom = 1f
                                    triggeredThisStep = true
                                }
                            }
                        } else if (cumulativeZoom in 0.90f..1.12f) {
                            triggeredThisStep = false
                        }
                    }
                } else {
                    cumulativeZoom = 1f
                    triggeredThisStep = false
                }
            } while (event.changes.any { it.pressed })
        }
    }
}

@Composable
fun MediaThumbnail(
    item: MediaItem,
    modifier: Modifier = Modifier,
    sizePx: Int = 360,
    contentScale: ContentScale = ContentScale.Crop,
    showBadges: Boolean = true,
) {
    val bitmap = rememberThumbnailBitmap(item = item, sizePx = sizePx)
    val imageBitmap = androidx.compose.runtime.remember(bitmap) { bitmap?.asImageBitmap() }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = item.displayName,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(
                    if (item.isVideo) R.drawable.ic_video else R.drawable.ic_photo,
                ),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(28.dp),
            )
        }

        if (showBadges) {
            if (item.isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (item.durationMs > 0L) formatDuration(item.durationMs) else "VIDEO",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else if (item.isGif) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.92f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "GIF",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}
