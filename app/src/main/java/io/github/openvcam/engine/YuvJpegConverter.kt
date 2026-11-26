package io.github.openvcam.engine

import android.graphics.Bitmap
import android.media.Image
import java.io.ByteArrayOutputStream

/**
 * Pure Kotlin color-space and encoding helpers for virtual camera outputs:
 * - YUV_420_888 (Camera2 / CameraX ImageAnalysis / QR scanners)
 * - NV21 (Legacy Camera1 PreviewCallback)
 * - JPEG (Camera1 takePicture / Camera2 still capture)
 */
object YuvJpegConverter {

    /**
     * Converts an ARGB_8888 [bitmap] into an Android [Image] of format YUV_420_888
     * respecting each plane's exact rowStride and pixelStride.
     */
    fun writeBitmapToYuv420888(bitmap: Bitmap, image: Image) {
        val width = image.width
        val height = image.height
        val src = if (bitmap.width == width && bitmap.height == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        if (src !== bitmap) src.recycle()

        val planes = image.planes
        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer

        val yRowStride = planes[0].rowStride
        val yPixelStride = planes[0].pixelStride
        val uRowStride = planes[1].rowStride
        val uPixelStride = planes[1].pixelStride
        val vRowStride = planes[2].rowStride
        val vPixelStride = planes[2].pixelStride

        yBuf.rewind()
        uBuf.rewind()
        vBuf.rewind()

        for (j in 0 until height) {
            val yRowOffset = j * yRowStride
            val uvRow = j shr 1
            val uRowOffset = uvRow * uRowStride
            val vRowOffset = uvRow * vRowStride
            val rowIdx = j * width

            for (i in 0 until width) {
                val argb = pixels[rowIdx + i]
                val r = (argb shr 16) and 0xFF
                val g = (argb shr 8) and 0xFF
                val b = argb and 0xFF

                // BT.601 full-range YUV
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yBuf.put(yRowOffset + i * yPixelStride, y.coerceIn(0, 255).toByte())

                if ((j and 1) == 0 && (i and 1) == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    val uvCol = i shr 1
                    val uPos = uRowOffset + uvCol * uPixelStride
                    val vPos = vRowOffset + uvCol * vPixelStride
                    if (uPos < uBuf.capacity()) uBuf.put(uPos, u.coerceIn(0, 255).toByte())
                    if (vPos < vBuf.capacity()) vBuf.put(vPos, v.coerceIn(0, 255).toByte())
                }
            }
        }
    }

    /**
     * Converts an ARGB_8888 [bitmap] to NV21 byte array (Y plane + interleaved VU plane).
     */
    fun bitmapToNv21(bitmap: Bitmap, width: Int, height: Int): ByteArray {
        val src = if (bitmap.width == width && bitmap.height == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)
        if (src !== bitmap) src.recycle()

        val frameSize = width * height
        val nv21 = ByteArray(frameSize + (frameSize / 2))
        var yIndex = 0
        var uvIndex = frameSize

        for (j in 0 until height) {
            val rowIdx = j * width
            for (i in 0 until width) {
                val argb = pixels[rowIdx + i]
                val r = (argb shr 16) and 0xFF
                val g = (argb shr 8) and 0xFF
                val b = argb and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                nv21[yIndex++] = y.coerceIn(0, 255).toByte()

                if ((j and 1) == 0 && (i and 1) == 0 && uvIndex + 1 < nv21.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    nv21[uvIndex++] = v.coerceIn(0, 255).toByte()
                    nv21[uvIndex++] = u.coerceIn(0, 255).toByte()
                }
            }
        }
        return nv21
    }

    /**
     * Compresses an ARGB_8888 [bitmap] into JPEG bytes.
     */
    fun bitmapToJpeg(bitmap: Bitmap, quality: Int = 92): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 100), out)
        return out.toByteArray()
    }
}
