package io.github.openvcam.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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

/**
 * Interactive preview area supporting direct finger pan (drag) and
 * two-finger pinch-to-zoom, updating [FramingState] in real time.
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

    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .onSizeChanged { boxSize = it }
            .pointerInput(bitmap != null) {
                if (bitmap == null) return@pointerInput
                detectTransformGestures { _, pan, zoom, _ ->
                    if (boxSize.width > 0 && boxSize.height > 0) {
                        latestOnTransform(pan.x, pan.y, zoom, boxSize)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap == null || bitmap.isRecycled) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.AddPhotoAlternate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Select an image to frame",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        color = Color(0xCC38BDF8),
                        topLeft = Offset(vp.left, vp.top),
                        size = Size(vp.width(), vp.height()),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Subtle rule-of-thirds guides
                    val guideColor = Color(0x38FFFFFF)
                    val strokePx = 1.dp.toPx()
                    for (i in 1..2) {
                        val x = vp.left + vp.width() * i / 3f
                        val y = vp.top + vp.height() * i / 3f
                        drawLine(guideColor, Offset(x, vp.top), Offset(x, vp.bottom), strokePx)
                        drawLine(guideColor, Offset(vp.left, y), Offset(vp.right, y), strokePx)
                    }
                }
            }
        }
    }
}
