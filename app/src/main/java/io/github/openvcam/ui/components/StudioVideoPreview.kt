package io.github.openvcam.ui.components

import android.content.Context
import android.graphics.Outline
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.openvcam.model.FramingState
import io.github.openvcam.store.FramingRepository

@Composable
internal fun StudioVideoPreview(path: String, state: FramingState, audible: Boolean, modifier: Modifier) {
    val owner = LocalLifecycleOwner.current
    var resumed by remember(owner) { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    AndroidView(
        factory = { VideoTextureView(it) },
        update = { it.configure(path, state, resumed, audible) },
        onRelease = { it.close() },
        onReset = null,
        modifier = modifier
    )
}

private class VideoTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private var path: String? = null
    private var state = FramingState()
    private var resumed = false
    private var audible = false
    private var surface: Surface? = null
    private var player: MediaPlayer? = null
    private var ready = false
    private var seeking = false
    private var pendingSeek: Long? = null
    private var geometry: Geometry? = null
    private var speed = 1f

    private data class Geometry(val w: Int, val h: Int, val srcW: Int, val srcH: Int,
                                val zoom: Float, val x: Float, val y: Float, val angle: Float,
                                val mirror: Boolean, val aspect: io.github.openvcam.model.AspectRatioPreset)

    init {
        isOpaque = false
        alpha = 0f // Keep the poster visible until decoded video is actually rendering.
        surfaceTextureListener = this
    }

    fun configure(nextPath: String, next: FramingState, nextResumed: Boolean, nextAudible: Boolean) {
        val newSource = path != nextPath || state.imageVersion != next.imageVersion
        val command = when {
            next.restartToken != state.restartToken -> 0L
            next.seekToken != state.seekToken -> next.seekTargetMs
            nextResumed && !resumed -> FramingRepository.estimatedVideoPositionMs()
            else -> null
        }
        path = nextPath
        state = next
        resumed = nextResumed
        audible = nextAudible
        if (newSource) {
            closePlayer()
            open()
        } else if (command != null && ready) {
            seek(command)
        }
        updateGeometry()
        applyPlayback()
    }

    private fun open() {
        val input = path ?: return
        val output = surface ?: return
        val p = MediaPlayer()
        player = p
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
            p.setDataSource(input)
            p.setSurface(output)
            p.setOnVideoSizeChangedListener { _, _, _ -> updateGeometry() }
            p.setOnInfoListener { source, what, _ ->
                if (source === player && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) alpha = 1f
                false
            }
            p.setOnErrorListener { source, what, extra ->
                if (source === player) {
                    android.util.Log.w("OpenVCam-Studio", "MediaPlayer error $what/$extra")
                    closePlayer()
                }
                true
            }
            p.setOnSeekCompleteListener { source ->
                if (source === player) {
                    seeking = false
                    val pending = pendingSeek
                    pendingSeek = null
                    if (pending != null) seek(pending) else applyPlayback()
                }
            }
            p.setOnPreparedListener { source ->
                if (source === player) {
                    ready = true
                    updateGeometry()
                    val position = FramingRepository.estimatedVideoPositionMs()
                    if (position > 0) seek(position)
                    applyPlayback()
                }
            }
            p.prepareAsync()
        } catch (error: Exception) {
            android.util.Log.w("OpenVCam-Studio", "Unable to open video", error)
            closePlayer()
        }
    }

    private fun seek(ms: Long) {
        val p = player ?: return
        if (seeking) { pendingSeek = ms; return }
        val position = ms.coerceIn(0, (p.duration.toLong() - 1).coerceAtLeast(0))
        runCatching {
            seeking = true
            if (Build.VERSION.SDK_INT >= 26) p.seekTo(position, MediaPlayer.SEEK_CLOSEST)
            else @Suppress("DEPRECATION") p.seekTo(position.toInt())
        }.onFailure { seeking = false }
    }

    private fun applyPlayback() {
        val p = player?.takeIf { ready } ?: return
        runCatching {
            p.isLooping = state.loop
            val volume = if (audible && resumed) 1f else 0f
            p.setVolume(volume, volume)
            if (resumed && state.playing && !state.freezeFrame && !seeking) {
                val ended = !state.loop && state.videoDurationMs > 0 &&
                    FramingRepository.estimatedVideoPositionMs() >= state.videoDurationMs
                if (!ended) {
                    if (speed != state.playbackSpeed) {
                        p.playbackParams = p.playbackParams.setSpeed(state.playbackSpeed)
                        speed = state.playbackSpeed
                    }
                    if (!p.isPlaying) p.start()
                }
            } else if (p.isPlaying) p.pause()
        }.onFailure { android.util.Log.w("OpenVCam-Studio", "Cannot apply playback", it) }
    }

    private fun updateGeometry() {
        val p = player ?: return
        val w = width
        val h = height
        if (!ready || w <= 0 || h <= 0 || p.videoWidth <= 0 || p.videoHeight <= 0) return
        val key = Geometry(w, h, p.videoWidth, p.videoHeight, state.zoom, state.horizontal,
            state.vertical, state.rotationDegrees, state.mirror, state.aspectRatio)
        if (geometry == key) return
        geometry = key
        val srcW = key.srcW.toFloat()
        val srcH = key.srcH.toFloat()
        val (effW, effH) = state.effectiveSourceBounds(srcW, srcH)
        val rect: RectF = state.computeViewportRect(w.toFloat(), h.toFloat(), effW, effH)
        val matrix = state.sourceMatrix(srcW, srcH, rect, effW, effH)
        // TextureView's starting texture is stretched to the view bounds.
        matrix.preScale(srcW / w, srcH / h)
        setTransform(matrix)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
            }
        }
        clipToOutline = true
    }

    private fun closePlayer() {
        val p = player
        player = null
        ready = false
        seeking = false
        pendingSeek = null
        geometry = null
        speed = 1f
        alpha = 0f
        p?.release()
    }

    fun close() {
        closePlayer()
        surface?.release()
        surface = null
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        surface = Surface(texture)
        open()
    }
    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = updateGeometry()
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) { if (ready && alpha == 0f) alpha = 1f }
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean { close(); return true }
}
