package io.github.openvcam.xposed

import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.media.ImageReader
import android.util.Log
import android.view.Surface
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Field
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * Hooks Android Camera2 internals (also used underneath by CameraX) to redirect
 * preview surfaces and ImageReader (YUV_420_888 / JPEG) surfaces to OpenVCam.
 */
object Camera2Hook {
    private const val TAG = "OpenVCam-Cam2"

    private data class SurfaceMeta(
        val width: Int,
        val height: Int,
        val format: Int
    )

    private class DeviceSession(
        val dummyTexture: SurfaceTexture,
        val dummySurface: Surface,
        val streamIds: MutableList<String> = mutableListOf()
    ) {
        fun release() {
            streamIds.forEach { StreamClient.detach(it) }
            streamIds.clear()
            runCatching { dummySurface.release() }
            runCatching { dummyTexture.release() }
        }
    }

    private val surfaceMetaMap = ConcurrentHashMap<Int, SurfaceMeta>()
    private val deviceSessions = ConcurrentHashMap<Int, DeviceSession>()

    @Volatile
    private var surfaceSetField: Field? = null

    fun install(module: XposedModule) {
        hookImageReader(module)
        hookCameraDeviceImpl(module)
        hookCaptureSessionClose(module)
    }

    private fun hookImageReader(module: XposedModule) {
        runCatching {
            val getSurfaceMethod = ImageReader::class.java.getDeclaredMethod("getSurface")
            module.hook(getSurfaceMethod).intercept { chain ->
                val result = chain.proceed()
                val reader = chain.thisObject as? ImageReader
                val surface = result as? Surface
                if (reader != null && surface != null) {
                    surfaceMetaMap[System.identityHashCode(surface)] = SurfaceMeta(
                        width = reader.width,
                        height = reader.height,
                        format = reader.imageFormat
                    )
                }
                result
            }
        }.onFailure {
            module.log(Log.WARN, TAG, "ImageReader.getSurface hook failed: ${it.message}")
        }
    }

    private fun hookCameraDeviceImpl(module: XposedModule) {
        val deviceImplClass = runCatching {
            Class.forName("android.hardware.camera2.impl.CameraDeviceImpl")
        }.getOrNull() ?: return

        // 1. Hook createCaptureSessionInternal (unified entry across API 26..36)
        val createMethods = deviceImplClass.declaredMethods.filter { m ->
            m.name == "createCaptureSessionInternal" &&
                m.parameterTypes.any { it == List::class.java }
        }

        for (method in createMethods) {
            val listArgIndex = method.parameterTypes.indexOfFirst { it == List::class.java }
            if (listArgIndex < 0) continue

            module.hook(method)
                .setExceptionMode(XposedInterface.ExceptionMode.PASSTHROUGH)
                .intercept { chain ->
                    if (!StreamClient.isActive()) {
                        return@intercept chain.proceed()
                    }
                    val device = chain.thisObject ?: return@intercept chain.proceed()
                    val origArgs = chain.args.toTypedArray()
                    val outputConfigs = origArgs[listArgIndex] as? List<*>
                        ?: return@intercept chain.proceed()

                    val targetSurfaces = mutableListOf<Surface>()
                    for (item in outputConfigs) {
                        if (item is OutputConfiguration) {
                            item.surfaces.forEach { s ->
                                if (s != null && s.isValid) targetSurfaces.add(s)
                            }
                        }
                    }
                    if (targetSurfaces.isEmpty()) {
                        return@intercept chain.proceed()
                    }

                    val deviceKey = System.identityHashCode(device)
                    deviceSessions.remove(deviceKey)?.release()

                    val dummyTex = SurfaceTexture(false).apply {
                        setDefaultBufferSize(640, 480)
                    }
                    val dummySurface = Surface(dummyTex)
                    val session = DeviceSession(dummyTex, dummySurface)

                    for (surface in targetSurfaces) {
                        val meta = surfaceMetaMap[System.identityHashCode(surface)]
                        val streamId = StreamClient.attach(
                            surface = surface,
                            width = meta?.width ?: 0,
                            height = meta?.height ?: 0,
                            format = meta?.format ?: ImageFormat.PRIVATE
                        )
                        if (streamId != null) {
                            session.streamIds.add(streamId)
                        }
                    }

                    if (session.streamIds.isEmpty()) {
                        session.release()
                        return@intercept chain.proceed()
                    }

                    deviceSessions[deviceKey] = session
                    origArgs[listArgIndex] = listOf(OutputConfiguration(dummySurface))
                    Log.i(TAG, "Redirected ${session.streamIds.size} Camera2 surface(s) to OpenVCam")
                    chain.proceed(origArgs)
                }
        }

        // 2. Hook submitCaptureRequest to remap CaptureRequest targets to dummySurface
        val submitMethods = deviceImplClass.declaredMethods.filter { m ->
            m.name == "submitCaptureRequest" &&
                m.parameterTypes.isNotEmpty() &&
                m.parameterTypes[0] == List::class.java
        }

        for (method in submitMethods) {
            module.hook(method)
                .setExceptionMode(XposedInterface.ExceptionMode.PASSTHROUGH)
                .intercept { chain ->
                    val device = chain.thisObject ?: return@intercept chain.proceed()
                    val session = deviceSessions[System.identityHashCode(device)]
                        ?: return@intercept chain.proceed()

                    val requests = chain.args[0] as? List<*> ?: return@intercept chain.proceed()
                    val originals = IdentityHashMap<CaptureRequest, Set<Surface>>()

                    try {
                        for (reqObj in requests) {
                            val req = reqObj as? CaptureRequest ?: continue
                            val origSet = swapRequestSurfaces(req, session.dummySurface)
                            if (origSet != null) {
                                originals[req] = origSet
                            }
                        }
                        return@intercept chain.proceed()
                    } finally {
                        for ((req, origSet) in originals) {
                            restoreRequestSurfaces(req, origSet)
                        }
                    }
                }
        }

        // 3. Hook CameraDeviceImpl.close()
        runCatching {
            val closeMethod = deviceImplClass.getDeclaredMethod("close")
            module.hook(closeMethod).intercept { chain ->
                val device = chain.thisObject
                if (device != null) {
                    deviceSessions.remove(System.identityHashCode(device))?.release()
                }
                chain.proceed()
            }
        }
    }

    private fun hookCaptureSessionClose(module: XposedModule) {
        runCatching {
            val sessionImpl = Class.forName("android.hardware.camera2.impl.CameraCaptureSessionImpl")
            val closeMethod = sessionImpl.getDeclaredMethod("close")
            module.hook(closeMethod).intercept { chain ->
                chain.proceed()
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun getSurfaceSetField(): Field? {
        surfaceSetField?.let { return it }
        val field = runCatching {
            CaptureRequest::class.java.getDeclaredField("mSurfaceSet").apply { isAccessible = true }
        }.getOrNull()
        surfaceSetField = field
        return field
    }

    @Suppress("UNCHECKED_CAST")
    private fun swapRequestSurfaces(req: CaptureRequest, dummySurface: Surface): Set<Surface>? {
        val field = getSurfaceSetField() ?: return null
        return runCatching {
            val current = field.get(req) as? Set<Surface> ?: return null
            val copy = LinkedHashSet(current)
            val replacement = Collections.singleton(dummySurface)
            field.set(req, replacement)
            copy
        }.getOrNull()
    }

    private fun restoreRequestSurfaces(req: CaptureRequest, origSet: Set<Surface>) {
        val field = getSurfaceSetField() ?: return
        runCatching { field.set(req, origSet) }
    }
}
