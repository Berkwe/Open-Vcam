package io.github.openvcam.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/**
 * Immutable framing configuration shared between the Compose UI,
 * the live EGL/YUV renderer, and connected camera clients.
 *
 * - [zoom]: 1.0f (fit/fill base) .. 5.0f (500%)
 * - [horizontal]: -1.0f (far left) .. +1.0f (far right)
 * - [vertical]: -1.0f (far top) .. +1.0f (far bottom)
 * - [rotationDegrees]: 0, 90, 180, 270
 * - [mirror]: horizontal flip
 */
data class FramingState(
    val enabled: Boolean = true,
    val imagePath: String? = null,
    val imageVersion: Long = 0L,
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.CAMERA_FRAME,
    val zoom: Float = 1.0f,
    val horizontal: Float = 0.0f,
    val vertical: Float = 0.0f,
    val rotationDegrees: Int = 0,
    val mirror: Boolean = false,
    val lensFilter: CameraLensFilter = CameraLensFilter.ALL,
    val targetFps: Int = 30,
    val mediaType: MediaType = MediaType.IMAGE,
    val playing: Boolean = true,
    val loop: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val freezeFrame: Boolean = false,
    val restartToken: Long = 0L
) {
    fun clamped(): FramingState = copy(
        zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM),
        horizontal = horizontal.coerceIn(-1f, 1f),
        vertical = vertical.coerceIn(-1f, 1f),
        rotationDegrees = ((rotationDegrees % 360) + 360) % 360 / 90 * 90,
        targetFps = targetFps.coerceIn(10, 60),
        playbackSpeed = playbackSpeed.coerceIn(0.5f, 2.0f)
    )

    /**
     * Renders [source] into [targetCanvas] of size [outWidth] x [outHeight]
     * applying aspect ratio, rotation, mirror, zoom, and pan consistently
     * across both the UI preview and virtual camera outputs.
     */
    fun drawToCanvas(
        targetCanvas: Canvas,
        source: Bitmap,
        outWidth: Int,
        outHeight: Int,
        paint: Paint = DEFAULT_PAINT
    ) {
        if (outWidth <= 0 || outHeight <= 0 || source.isRecycled) return

        targetCanvas.drawColor(Color.BLACK)

        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return

        val rotated90 = rotationDegrees == 90 || rotationDegrees == 270
        val effSrcW = if (rotated90) srcH else srcW
        val effSrcH = if (rotated90) srcW else srcH

        val targetRect = computeViewportRect(outWidth.toFloat(), outHeight.toFloat(), effSrcW, effSrcH)

        targetCanvas.save()
        targetCanvas.clipRect(targetRect)

        // Base scale: center-crop (fill) inside the active framing viewport
        val baseScale = max(targetRect.width() / effSrcW, targetRect.height() / effSrcH)
        val totalScale = baseScale * zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

        val scaledW = effSrcW * totalScale
        val scaledH = effSrcH * totalScale

        // Maximum pan travel in pixels while keeping viewport covered
        val maxPanX = max(0f, (scaledW - targetRect.width()) * 0.5f)
        val maxPanY = max(0f, (scaledH - targetRect.height()) * 0.5f)

        // Fallback pan allowance even when zoomed at 1.0 so slider/drag stays responsive
        val panRangeX = if (maxPanX > 1f) maxPanX else targetRect.width() * 0.35f
        val panRangeY = if (maxPanY > 1f) maxPanY else targetRect.height() * 0.35f

        val tx = targetRect.centerX() + horizontal.coerceIn(-1f, 1f) * panRangeX
        val ty = targetRect.centerY() + vertical.coerceIn(-1f, 1f) * panRangeY

        val matrix = Matrix()
        matrix.postTranslate(-srcW * 0.5f, -srcH * 0.5f)
        if (rotationDegrees != 0) {
            matrix.postRotate(rotationDegrees.toFloat())
        }
        if (mirror) {
            matrix.postScale(-1f, 1f)
        }
        matrix.postScale(totalScale, totalScale)
        matrix.postTranslate(tx, ty)

        targetCanvas.drawBitmap(source, matrix, paint)
        targetCanvas.restore()
    }

    /**
     * Computes the active output rectangle inside [outW] x [outH] according to [aspectRatio].
     */
    fun computeViewportRect(
        outW: Float,
        outH: Float,
        effSrcW: Float,
        effSrcH: Float
    ): RectF {
        val desiredRatio = when (aspectRatio) {
            AspectRatioPreset.CAMERA_FRAME -> outW / outH
            AspectRatioPreset.ORIGINAL -> effSrcW / effSrcH
            else -> aspectRatio.ratio ?: (outW / outH)
        }
        val outRatio = outW / outH
        return if (desiredRatio > outRatio) {
            val h = outW / desiredRatio
            val top = (outH - h) * 0.5f
            RectF(0f, top, outW, top + h)
        } else {
            val w = outH * desiredRatio
            val left = (outW - w) * 0.5f
            RectF(left, 0f, left + w, outH)
        }
    }

    /**
     * Computes the pan delta in normalized [-1, 1] units corresponding to a drag
     * of ([dxPx], [dyPx]) pixels on a preview surface of size ([viewW], [viewH]).
     */
    fun applyDragPixels(
        dxPx: Float,
        dyPx: Float,
        viewW: Float,
        viewH: Float,
        srcW: Int,
        srcH: Int
    ): FramingState {
        if (viewW <= 0f || viewH <= 0f || srcW <= 0 || srcH <= 0) return this
        val rotated90 = rotationDegrees == 90 || rotationDegrees == 270
        val effSrcW = (if (rotated90) srcH else srcW).toFloat()
        val effSrcH = (if (rotated90) srcW else srcH).toFloat()

        val rect = computeViewportRect(viewW, viewH, effSrcW, effSrcH)
        val baseScale = max(rect.width() / effSrcW, rect.height() / effSrcH)
        val totalScale = baseScale * zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val maxPanX = max(0f, (effSrcW * totalScale - rect.width()) * 0.5f)
        val maxPanY = max(0f, (effSrcH * totalScale - rect.height()) * 0.5f)
        val panRangeX = if (maxPanX > 1f) maxPanX else rect.width() * 0.35f
        val panRangeY = if (maxPanY > 1f) maxPanY else rect.height() * 0.35f

        val nextH = (horizontal + dxPx / max(panRangeX, 1f)).coerceIn(-1f, 1f)
        val nextV = (vertical + dyPx / max(panRangeY, 1f)).coerceIn(-1f, 1f)
        return copy(horizontal = nextH, vertical = nextV)
    }

    companion object {
        const val MIN_ZOOM = 1.0f
        const val MAX_ZOOM = 5.0f

        private val DEFAULT_PAINT = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        fun normalizeScale(value: Float): Float = min(MAX_ZOOM, max(MIN_ZOOM, value))
    }
}
