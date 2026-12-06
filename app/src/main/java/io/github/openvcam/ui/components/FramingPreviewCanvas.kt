package io.github.openvcam.ui.components

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.openvcam.R
import io.github.openvcam.model.FramingState
import io.github.openvcam.model.MediaType
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Interactive preview canvas supporting one-finger pan, two-finger pinch-to-zoom,
 * and two-finger free rotation with magnetic 90° snap + haptic feedback.
 */
@Composable
fun FramingPreviewCanvas(
    bitmap: Bitmap?,
    liveFrames: androidx.compose.runtime.State<Bitmap?>? = null,
    videoPath: String?,
    videoAudible: Boolean,
    rotationLocked: Boolean,
    state: FramingState,
    onTransform: (
        panDxPx: Float,
        panDyPx: Float,
        zoomFactor: Float,
        newRotationDegrees: Float?,
        viewSize: IntSize
    ) -> Unit,
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val latestOnTransform by rememberUpdatedState(onTransform)
    val view = LocalView.current

    // Track unsnapped angle so users can smoothly pull away from magnetic cardinal angles
    var rawRotation by remember { mutableFloatStateOf(state.rotationDegrees) }
    var wasSnapped by remember { mutableStateOf(FramingState.snapAngle(state.rotationDegrees).second) }

    // Keep rawRotation in sync when rotation changes externally (90° button, Reset, Slider, Preset)
    LaunchedEffect(state.rotationDegrees) {
        val (snappedRaw, _) = FramingState.snapAngle(rawRotation)
        if (FramingState.angularDistance(snappedRaw, state.rotationDegrees) > 0.5f) {
            rawRotation = state.rotationDegrees
            wasSnapped = FramingState.snapAngle(state.rotationDegrees).second
        }
    }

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
                if (bitmap == null && videoPath == null && liveFrames == null) {
                    Modifier.clickable { onPickImage() }
                } else {
                    Modifier.pointerInput(rotationLocked) {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            if (boxSize.width > 0 && boxSize.height > 0) {
                                var nextRot: Float? = null
                                if (!rotationLocked && abs(rotation) > 0.01f) {
                                    rawRotation = FramingState.normalizeRotation(rawRotation + rotation)
                                    val (snapped, isSnapped) = FramingState.snapAngle(rawRotation)
                                    if (isSnapped && !wasSnapped) {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                    wasSnapped = isSnapped
                                    nextRot = snapped
                                }
                                latestOnTransform(pan.x, pan.y, zoom, nextRot, boxSize)
                            }
                        }
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if ((bitmap == null || bitmap.isRecycled) && videoPath == null && liveFrames == null) {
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
                    text = stringResource(R.string.preview_empty_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.preview_empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        } else {
            if (liveFrames != null || (bitmap != null && !bitmap.isRecycled)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        val src = liveFrames?.value ?: bitmap
                        if (src != null) state.drawToCanvas(canvas.nativeCanvas, src, size.width.toInt(), size.height.toInt())
                    }
                }
            }
            if (videoPath != null) {
                StudioVideoPreview(videoPath, state, videoAudible, Modifier.fillMaxSize())
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width > 0 && size.height > 0) {
                    val (effW, effH) = state.effectiveSourceBounds(
                        (liveFrames?.value ?: bitmap)?.width?.toFloat() ?: size.width,
                        (liveFrames?.value ?: bitmap)?.height?.toFloat() ?: size.height
                    )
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
            val mirrorBadge = stringResource(R.string.badge_mirror_short)
            val rotInt = state.rotationDegrees.roundToInt() % 360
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
                    if (videoPath != null) {
                        Text(
                            text = stringResource(R.string.badge_mp4),
                            style = MaterialTheme.typography.labelSmall,
                            color = frameAccent
                        )
                    }
                    Text(
                        text = "${(state.zoom * 100f).roundToInt()}% · $rotInt°" +
                            if (state.mirror) " · $mirrorBadge" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}
