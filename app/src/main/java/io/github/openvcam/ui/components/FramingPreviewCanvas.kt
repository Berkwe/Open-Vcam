package io.github.openvcam.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.openvcam.model.FramingState
import io.github.openvcam.model.MediaType
import kotlin.math.roundToInt

/**
 * Interactive preview canvas supporting direct one-finger pan and two-finger
 * pinch-to-zoom, synchronized with the sliders and live virtual camera feed.
 */
@Composable
fun FramingPreviewCanvas(
    bitmap: Bitmap?,
    state: FramingState,
    onTransform: (panDxPx: Float, panDyPx: Float, zoomFactor: Float, viewSize: IntSize) -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val latestOnTransform by rememberUpdatedState(onTransform)

    val shape = RoundedCornerShape(24.dp)
    val frameAccent = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, borderColor, shape)
            .onSizeChanged { boxSize = it }
            .then(
                if (bitmap == null) {
                    Modifier.clickable { onPickImage() }
                } else {
                    Modifier.pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (boxSize.width > 0 && boxSize.height > 0) {
                                latestOnTransform(pan.x, pan.y, zoom, boxSize)
                            }
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap == null || bitmap.isRecycled) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Tap to choose photo or video",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Drag to pan • Pinch to zoom",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width.toInt()
                val h = size.height.toInt()
                if (w > 0 && h > 0) {
                    drawIntoCanvas { canvas ->
                        state.drawToCanvas(canvas.nativeCanvas, bitmap, w, h)
                    }

                    val rotated90 = state.rotationDegrees == 90 || state.rotationDegrees == 270
                    val effW = (if (rotated90) bitmap.height else bitmap.width).toFloat()
                    val effH = (if (rotated90) bitmap.width else bitmap.height).toFloat()
                    val vp = state.computeViewportRect(size.width, size.height, effW, effH)

                    // Active output framing border
                    drawRect(
                        color = frameAccent.copy(alpha = 0.85f),
                        topLeft = Offset(vp.left, vp.top),
                        size = Size(vp.width(), vp.height()),
                        style = Stroke(width = 1.75.dp.toPx())
                    )

                    // Subtle rule-of-thirds guides
                    val guideColor = Color.White.copy(alpha = 0.22f)
                    val strokePx = 0.75.dp.toPx()
                    for (i in 1..2) {
                        val x = vp.left + vp.width() * i / 3f
                        val y = vp.top + vp.height() * i / 3f
                        drawLine(guideColor, Offset(x, vp.top), Offset(x, vp.bottom), strokePx)
                        drawLine(guideColor, Offset(vp.left, y), Offset(vp.right, y), strokePx)
                    }
                }
            }

            // Compact live framing badge
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.mediaType == MediaType.VIDEO) {
                        Text(
                            text = "MP4",
                            style = MaterialTheme.typography.labelSmall,
                            color = frameAccent
                        )
                    }
                    Text(
                        text = "${(state.zoom * 100f).roundToInt()}% · ${state.rotationDegrees}°" +
                            if (state.mirror) " · M" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}
