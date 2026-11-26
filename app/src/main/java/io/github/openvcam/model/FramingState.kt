package io.github.openvcam.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class FramingParameter { ZOOM, ROTATION, HORIZONTAL, VERTICAL }

/**
 * Immutable framing configuration shared between the Compose UI,
 * the live EGL/YUV renderer, and connected camera clients.
 *
 * - [zoom]: 1.0f (fit/fill base) .. 5.0f (500%)
 * - [horizontal]: -1.0f (far left) .. +1.0f (far right)
 * - [vertical]: -1.0f (far top) .. +1.0f (far bottom)
 * - [rotationDegrees]: free angle in [0f, 360f)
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
    val rotationDegrees: Float = 0f,
    val mirror: Boolean = false,
    val lensFilter: CameraLensFilter = CameraLensFilter.ALL,
    val targetFps: Int = 30,
    val mediaType: MediaType = MediaType.IMAGE,
    val playing: Boolean = true,
    val loop: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val freezeFrame: Boolean = false,
    val restartToken: Long = 0L,
    val videoDurationMs: Long = 0L,
    val seekTargetMs: Long = 0L,
    val seekToken: Long = 0L,
    val videoAnchorPosition: Long = 0L,
    val videoAnchorTime: Long = 0L
) {
    fun clamped(): FramingState = copy(
        zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM),
        horizontal = horizontal.coerceIn(-1f, 1f),
        vertical = vertical.coerceIn(-1f, 1f),
        rotationDegrees = normalizeRotation(rotationDegrees),
        targetFps = targetFps.coerceIn(10, 60),
        playbackSpeed = playbackSpeed.coerceIn(0.5f, 2.0f),
        videoDurationMs = videoDurationMs.coerceAtLeast(0L),
        seekTargetMs = if (videoDurationMs > 0L) seekTargetMs.coerceIn(0L, videoDurationMs) else seekTargetMs.coerceAtLeast(0L)
    )

    /**
     * Advances rotation cleanly to the next cardinal 90° multiple (0° -> 90° -> 180° -> 270° -> 0°).
     */
    fun rotatedBy90(): FramingState {
        val next = (floor((normalizeRotation(rotationDegrees) + 0.5f) / 90f) + 1f) * 90f
        return copy(rotationDegrees = normalizeRotation(next))
    }

    /**
     * Computes effective bounding dimensions of [srcW] x [srcH] under [rotationDegrees].
     * Matches exact swapped dimensions at 90°/270° and transitions smoothly at arbitrary angles.
     */
    fun effectiveSourceBounds(srcW: Float, srcH: Float): Pair<Float, Float> {
        val rad = Math.toRadians(rotationDegrees.toDouble())
        val c = abs(cos(rad)).toFloat()
        val s = abs(sin(rad)).toFloat()
        val effW = max(1f, srcW * c + srcH * s)
        val effH = max(1f, srcW * s + srcH * c)
        return effW to effH
    }

    /**
     * Renders [source] into [targetCanvas] of size [outWidth] x [outHeight]
     * applying aspect ratio, free rotation, mirror, zoom, and pan consistently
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

        val (effSrcW, effSrcH) = effectiveSourceBounds(srcW, srcH)
        val targetRect = computeViewportRect(outWidth.toFloat(), outHeight.toFloat(), effSrcW, effSrcH)

        targetCanvas.save()
        targetCanvas.clipRect(targetRect)
        targetCanvas.drawBitmap(source, sourceMatrix(srcW, srcH, targetRect, effSrcW, effSrcH), paint)
        targetCanvas.restore()
    }

    fun sourceMatrix(srcW: Float, srcH: Float, targetRect: RectF, effSrcW: Float, effSrcH: Float): Matrix {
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
        if (rotationDegrees != 0f) {
            matrix.postRotate(rotationDegrees)
        }
        if (mirror) {
            matrix.postScale(-1f, 1f)
        }
        matrix.postScale(totalScale, totalScale)
        matrix.postTranslate(tx, ty)

        return matrix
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
        val (effSrcW, effSrcH) = effectiveSourceBounds(srcW.toFloat(), srcH.toFloat())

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
        const val SNAP_THRESHOLD_DEGREES = 4.5f

        private val CARDINAL_ANGLES = floatArrayOf(0f, 90f, 180f, 270f)
        private val DEFAULT_PAINT = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        fun normalizeScale(value: Float): Float = min(MAX_ZOOM, max(MIN_ZOOM, value))

        fun normalizeRotation(degrees: Float): Float {
            if (!degrees.isFinite()) return 0f
            val mod = ((degrees % 360f) + 360f) % 360f
            return if (mod >= 359.95f || mod < 0.05f) 0f else mod
        }

        /**
         * Snaps [rawDegrees] to the nearest cardinal angle (0°, 90°, 180°, 270°)
         * if within [threshold] degrees. Returns (angle, didSnap).
         */
        fun snapAngle(rawDegrees: Float, threshold: Float = SNAP_THRESHOLD_DEGREES): Pair<Float, Boolean> {
            val norm = normalizeRotation(rawDegrees)
            for (cardinal in CARDINAL_ANGLES) {
                val dist = angularDistance(norm, cardinal)
                if (dist <= threshold) {
                    return cardinal to true
                }
            }
            return norm to false
        }

        fun angularDistance(a: Float, b: Float): Float {
            val diff = abs(normalizeRotation(a) - normalizeRotation(b))
            return min(diff, 360f - diff)
        }
    }
}
