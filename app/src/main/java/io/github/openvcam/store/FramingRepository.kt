package io.github.openvcam.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import io.github.openvcam.model.AspectRatioPreset
import io.github.openvcam.model.FramingState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

object FramingRepository {
    private const val PREFS_NAME = "openvcam_framing"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_IMAGE_PATH = "image_path"
    private const val KEY_ASPECT = "aspect"
    private const val KEY_ZOOM = "zoom"
    private const val KEY_HORIZONTAL = "horizontal"
    private const val KEY_VERTICAL = "vertical"
    private const val KEY_ROTATION = "rotation"
    private const val KEY_MIRROR = "mirror"
    private const val ACTIVE_IMAGE_FILENAME = "active_source.png"
    private const val MAX_DECODE_DIM = 2048

    private val _state = MutableStateFlow(FramingState())
    val state: StateFlow<FramingState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedBitmap: Bitmap? = null

    @Volatile
    private var cachedVersion: Long = -1L

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val app = context.applicationContext
            appContext = app
            val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedPath = prefs.getString(KEY_IMAGE_PATH, null)
            val validPath = savedPath?.takeIf { File(it).isFile }
            val loaded = FramingState(
                enabled = prefs.getBoolean(KEY_ENABLED, true),
                imagePath = validPath,
                imageVersion = if (validPath != null) File(validPath).lastModified() else 0L,
                aspectRatio = AspectRatioPreset.fromName(prefs.getString(KEY_ASPECT, null)),
                zoom = prefs.getFloat(KEY_ZOOM, 1.0f),
                horizontal = prefs.getFloat(KEY_HORIZONTAL, 0.0f),
                vertical = prefs.getFloat(KEY_VERTICAL, 0.0f),
                rotationDegrees = prefs.getInt(KEY_ROTATION, 0),
                mirror = prefs.getBoolean(KEY_MIRROR, false)
            ).clamped()
            _state.value = loaded
            if (validPath != null) {
                loadBitmapInternal(validPath, loaded.imageVersion)
            }
            initialized = true
        }
    }

    fun update(transform: (FramingState) -> FramingState) {
        val next = transform(_state.value).clamped()
        if (next == _state.value) return
        _state.value = next
        persist(next)
    }

    fun resetFraming() {
        update {
            it.copy(
                zoom = 1.0f,
                horizontal = 0.0f,
                vertical = 0.0f,
                rotationDegrees = 0,
                mirror = false
            )
        }
    }

    fun importImage(context: Context, uri: Uri): Boolean {
        ensureInitialized(context)
        val app = context.applicationContext
        val decoded = decodeOrientedBitmap(app, uri) ?: return false
        val targetFile = File(app.filesDir, ACTIVE_IMAGE_FILENAME)
        val tmpFile = File(app.filesDir, "$ACTIVE_IMAGE_FILENAME.tmp")
        FileOutputStream(tmpFile).use { out ->
            decoded.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (!tmpFile.renameTo(targetFile)) {
            tmpFile.copyTo(targetFile, overwrite = true)
            tmpFile.delete()
        }
        val version = System.currentTimeMillis()
        synchronized(this) {
            cachedBitmap = decoded
            cachedVersion = version
        }
        update {
            it.copy(
                imagePath = targetFile.absolutePath,
                imageVersion = version,
                zoom = 1.0f,
                horizontal = 0.0f,
                vertical = 0.0f
            )
        }
        return true
    }

    fun getActiveBitmap(context: Context): Bitmap? {
        ensureInitialized(context)
        val current = _state.value
        val path = current.imagePath ?: return null
        val bmp = cachedBitmap
        if (bmp != null && !bmp.isRecycled && cachedVersion == current.imageVersion) {
            return bmp
        }
        return loadBitmapInternal(path, current.imageVersion)
    }

    private fun loadBitmapInternal(path: String, version: Long): Bitmap? = synchronized(this) {
        val file = File(path)
        if (!file.isFile) return null
        val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        cachedBitmap = decoded
        cachedVersion = version
        decoded
    }

    private fun decodeOrientedBitmap(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > MAX_DECODE_DIM ||
            bounds.outHeight / sampleSize > MAX_DECODE_DIM
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val orientation = context.contentResolver.openInputStream(uri)?.use {
            runCatching {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return raw
        }
        val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (oriented !== raw) raw.recycle()
        return oriented
    }

    private fun persist(state: FramingState) {
        val app = appContext ?: return
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, state.enabled)
            .putString(KEY_IMAGE_PATH, state.imagePath)
            .putString(KEY_ASPECT, state.aspectRatio.name)
            .putFloat(KEY_ZOOM, state.zoom)
            .putFloat(KEY_HORIZONTAL, state.horizontal)
            .putFloat(KEY_VERTICAL, state.vertical)
            .putInt(KEY_ROTATION, state.rotationDegrees)
            .putBoolean(KEY_MIRROR, state.mirror)
            .apply()
    }
}
