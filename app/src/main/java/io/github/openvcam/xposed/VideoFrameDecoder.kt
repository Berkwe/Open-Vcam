package io.github.openvcam.xposed

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.ParcelFileDescriptor
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.openvcam.store.FramingRepository
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure Android SDK (MediaExtractor + MediaCodec) MP4 decoder running inside
 * the hooked camera process. Decodes frames to ARGB_8888 [Bitmap] while respecting
 * play/pause, loop, speed, freeze-frame, and restart controls from [RemoteConfigBridge].
 */
class VideoFrameDecoder(private val module: XposedModule) {
    private val running = AtomicBoolean(false)
    private var worker: Thread? = null

    @Volatile
    var latestFrame: Bitmap? = null
        private set

    @Volatile
    private var loadedVersion: Long = -1L

    fun ensureRunning(videoVersion: Long) {
        if (running.get() && loadedVersion == videoVersion) return
        stop()
        loadedVersion = videoVersion
        if (!running.compareAndSet(false, true)) return
        worker = Thread({ decodeLoop(videoVersion) }, "OpenVCam-VideoDec").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        worker?.interrupt()
        worker = null
    }

    private fun decodeLoop(version: Long) {
        var pfd: ParcelFileDescriptor? = null
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        var lastRestartToken = RemoteConfigBridge.currentState.restartToken
        var lastSeekToken = RemoteConfigBridge.currentState.seekToken
        var decodeOneSeekFrame = false

        try {
            pfd = module.openRemoteFile(FramingRepository.REMOTE_VIDEO_NAME)
            extractor = MediaExtractor().apply {
                setDataSource(pfd.fileDescriptor)
            }
            var videoTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoTrack = i
                    format = f
                    break
                }
            }
            if (videoTrack < 0 || format == null) {
                Log.w(TAG, "No video track found in remote MP4")
                return
            }
            extractor.selectTrack(videoTrack)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(format, null, null, 0)
                start()
            }
            val bufferInfo = MediaCodec.BufferInfo()
            var inputEos = false
            var lastPtsUs = -1L
            var lastWallMs = System.currentTimeMillis()

            Log.i(TAG, "Video decoder started: mime=$mime ver=$version")

            while (running.get() && RemoteConfigBridge.currentState.imageVersion == version) {
                val st = RemoteConfigBridge.currentState

                // Handle restart request
                if (st.restartToken != lastRestartToken) {
                    lastRestartToken = st.restartToken
                    extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                    inputEos = false
                    lastPtsUs = -1L
                    decodeOneSeekFrame = true
                }

                // Handle seek request
                if (st.seekToken != lastSeekToken) {
                    lastSeekToken = st.seekToken
                    val targetUs = (st.seekTargetMs.coerceAtLeast(0L)) * 1000L
                    extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                    inputEos = false
                    lastPtsUs = -1L
                    decodeOneSeekFrame = true
                }

                // Pause or freeze frame (still allow decoding 1 frame after a seek)
                if ((!st.playing || st.freezeFrame) && !decodeOneSeekFrame) {
                    Thread.sleep(40L)
                    lastWallMs = System.currentTimeMillis()
                    continue
                }

                if (!inputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx >= 0) {
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    val img = runCatching { codec.getOutputImage(outIdx) }.getOrNull()
                    if (img != null) {
                        try {
                            val bmp = yuvImageToBitmap(img)
                            if (bmp != null) {
                                latestFrame = bmp
                                decodeOneSeekFrame = false
                            }
                        } finally {
                            img.close()
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)

                    // Pace playback according to PTS and playbackSpeed
                    if (lastPtsUs >= 0L && bufferInfo.presentationTimeUs > lastPtsUs) {
                        val deltaMs = ((bufferInfo.presentationTimeUs - lastPtsUs) / 1000L)
                        val speed = st.playbackSpeed.coerceIn(0.5f, 2.0f)
                        val targetDelayMs = (deltaMs / speed).toLong().coerceIn(5L, 250L)
                        val elapsed = System.currentTimeMillis() - lastWallMs
                        if (targetDelayMs > elapsed) {
                            Thread.sleep(targetDelayMs - elapsed)
                        }
                    }
                    lastPtsUs = bufferInfo.presentationTimeUs
                    lastWallMs = System.currentTimeMillis()

                    if (isEos) {
                        if (st.loop) {
                            extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                            codec.flush()
                            inputEos = false
                            lastPtsUs = -1L
                        } else {
                            Thread.sleep(100L)
                        }
                    }
                }
            }
        } catch (_: InterruptedException) {
            // shutdown
        } catch (t: Throwable) {
            Log.w(TAG, "Video decode error: ${t.message}")
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
            runCatching { pfd?.close() }
            running.set(false)
        }
    }

    private fun yuvImageToBitmap(image: Image): Bitmap? {
        val w = image.width
        val h = image.height
        if (w <= 0 || h <= 0 || image.planes.size < 3) return null

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride

        // Downscale 2x if > 1280 to keep CPU light on mobile devices
        val step = if (w > 1280 || h > 1280) 2 else 1
        val outW = w / step
        val outH = h / step
        val pixels = IntArray(outW * outH)

        var idx = 0
        for (j in 0 until outH) {
            val sy = j * step
            val yRow = sy * yRowStride
            val uvRow = (sy shr 1)
            val uRow = uvRow * uRowStride
            val vRow = uvRow * vRowStride

            for (i in 0 until outW) {
                val sx = i * step
                val y = (yBuf.get(yRow + sx * yPixStride).toInt() and 0xFF) - 16
                val uvCol = sx shr 1
                val u = (uBuf.get(uRow + uvCol * uPixStride).toInt() and 0xFF) - 128
                val v = (vBuf.get(vRow + uvCol * vPixStride).toInt() and 0xFF) - 128

                val y1192 = if (y < 0) 0 else 1192 * y
                var r = (y1192 + 1634 * v) shr 10
                var g = (y1192 - 833 * v - 400 * u) shr 10
                var b = (y1192 + 2066 * u) shr 10

                if (r < 0) r = 0 else if (r > 255) r = 255
                if (g < 0) g = 0 else if (g > 255) g = 255
                if (b < 0) b = 0 else if (b > 255) b = 255

                pixels[idx++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, outW, 0, 0, outW, outH)
        return bmp
    }

    companion object {
        private const val TAG = "OpenVCam-VideoDec"
    }
}
