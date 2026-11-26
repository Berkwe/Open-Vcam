package io.github.openvcam.xposed

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.openvcam.engine.YuvJpegConverter
import io.github.openvcam.model.AspectRatioPreset
import io.github.openvcam.model.CameraLensFilter
import io.github.openvcam.model.FramingState
import io.github.openvcam.store.FramingRepository

/**
 * Reads live framing configuration and the active image inside the hooked target app
 * directly via libXposed's RemotePreferences and RemoteFile APIs — bypassing Android 11+
 * package visibility restrictions with zero extra permissions.
 */
object RemoteConfigBridge {
    private const val TAG = "OpenVCam-Bridge"

    @Volatile
    private var moduleRef: XposedModule? = null

    @Volatile
    private var remotePrefs: SharedPreferences? = null

    @Volatile
    var currentState: FramingState = FramingState(enabled = false)
        private set

    @Volatile
    private var cachedBitmap: Bitmap? = null

    @Volatile
    private var cachedVersion: Long = -1L

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, _ ->
        refreshStateFrom(prefs)
    }

    fun init(module: XposedModule) {
        moduleRef = module
        runCatching {
            val prefs = module.getRemotePreferences(FramingRepository.REMOTE_PREFS_GROUP)
            remotePrefs = prefs
            prefs.registerOnSharedPreferenceChangeListener(prefsListener)
            refreshStateFrom(prefs)
            module.log(
                Log.INFO,
                TAG,
                "RemotePrefs initialized: enabled=${currentState.enabled} ver=${currentState.imageVersion}"
            )
        }.onFailure {
            module.log(Log.WARN, TAG, "Failed to init RemotePreferences: ${it.message}")
        }
    }

    fun isActive(): Boolean {
        remotePrefs?.let { refreshStateFrom(it) }
        val st = currentState
        if (!st.enabled || st.imageVersion <= 0L) return false
        return getActiveBitmap() != null
    }

    fun getActiveBitmap(): Bitmap? {
        val st = currentState
        if (st.imageVersion <= 0L) return null
        val bmp = cachedBitmap
        if (bmp != null && !bmp.isRecycled && cachedVersion == st.imageVersion) {
            return bmp
        }
        val mod = moduleRef ?: return null
        return synchronized(this) {
            val again = cachedBitmap
            if (again != null && !again.isRecycled && cachedVersion == st.imageVersion) {
                return@synchronized again
            }
            runCatching {
                mod.openRemoteFile(FramingRepository.REMOTE_IMAGE_NAME).use { pfd ->
                    BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor)
                }
            }.onFailure {
                Log.w(TAG, "openRemoteFile failed: ${it.message}")
            }.getOrNull()?.also { decoded ->
                cachedBitmap = decoded
                cachedVersion = st.imageVersion
                Log.i(TAG, "Loaded remote image ${decoded.width}x${decoded.height} ver=${st.imageVersion}")
            }
        }
    }

    fun renderNv21(width: Int, height: Int): ByteArray? {
        val src = getActiveBitmap() ?: return null
        val st = currentState
        val w = width.coerceIn(64, 4096)
        val h = height.coerceIn(64, 4096)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        st.drawToCanvas(Canvas(out), src, w, h)
        val bytes = YuvJpegConverter.bitmapToNv21(out, w, h)
        out.recycle()
        return bytes
    }

    fun renderJpeg(width: Int, height: Int, quality: Int = 92): ByteArray? {
        val src = getActiveBitmap() ?: return null
        val st = currentState
        val w = width.coerceIn(64, 4096)
        val h = height.coerceIn(64, 4096)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        st.drawToCanvas(Canvas(out), src, w, h)
        val bytes = YuvJpegConverter.bitmapToJpeg(out, quality)
        out.recycle()
        return bytes
    }

    private fun refreshStateFrom(prefs: SharedPreferences) {
        currentState = FramingState(
            enabled = prefs.getBoolean(FramingRepository.KEY_ENABLED, false),
            imagePath = null,
            imageVersion = prefs.getLong(FramingRepository.KEY_IMAGE_VERSION, 0L),
            aspectRatio = AspectRatioPreset.fromName(prefs.getString(FramingRepository.KEY_ASPECT, null)),
            zoom = prefs.getFloat(FramingRepository.KEY_ZOOM, 1.0f),
            horizontal = prefs.getFloat(FramingRepository.KEY_HORIZONTAL, 0.0f),
            vertical = prefs.getFloat(FramingRepository.KEY_VERTICAL, 0.0f),
            rotationDegrees = prefs.getInt(FramingRepository.KEY_ROTATION, 0),
            mirror = prefs.getBoolean(FramingRepository.KEY_MIRROR, false),
            lensFilter = CameraLensFilter.fromName(prefs.getString(FramingRepository.KEY_LENS_FILTER, null)),
            targetFps = prefs.getInt(FramingRepository.KEY_TARGET_FPS, 30)
        ).clamped()
    }
}
