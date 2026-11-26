# OpenVCam

Open-source Android virtual camera powered by **Kotlin**, **Jetpack Compose (Material 3)**, and **modern libXposed API (101/102)** — featuring real-time interactive touch framing (drag-to-pan & pinch-to-zoom).

## Features

- **Interactive Touch Framing**: Drag with one finger to pan and pinch with two fingers to zoom directly on the preview canvas. Changes immediately update the sliders and the live virtual camera output.
- **Aspect Ratio Presets**: `Original`, `Camera frame`, `1:1`, `4:3`, `3:4`, `16:9`, `9:16`.
- **Orientation Controls**: Quick `0° / 90° / 180° / 270°` rotation and horizontal `Mirror` toggle to match any camera sensor orientation.
- **Fine-Grained Sliders**: Synchronized `Zoom` (100%–500%), `Horizontal` (-100%–+100%), and `Vertical` (-100%–+100%) sliders with one-tap reset.
- **Camera2, CameraX & Camera1 Support**:
  - Hooks `CameraDeviceImpl` + `ImageReader` for Camera2 and CameraX apps.
  - Feeds `YUV_420_888` `ImageReader` surfaces via `ImageWriter` for **QR code scanners and CameraX ImageAnalysis**.
  - Feeds preview surfaces via pure-Kotlin `EGL14` / OpenGL ES 2.0 (no proprietary native `.so` dependencies).
  - Supports legacy `android.hardware.Camera` preview, NV21 preview callbacks, and JPEG `takePicture`.
- **100% Open Source**: No ads, no telemetry, no signature checks.

## Architecture

- **UI (`ui/`)**: Jetpack Compose Material 3 with shared `FramingState` transformation math (`drawToCanvas`) ensuring pixel-accurate parity between preview and camera output.
- **IPC (`store/` & `xposed/RemoteConfigBridge.kt`)**: Uses modern `libXposed` `RemotePreferences` + `RemoteFile` (`io.github.libxposed:service:102.0.0`) so framing changes and images sync across processes in real time without Android 11+ package-visibility issues.
- **Render Engine (`engine/` & `xposed/LocalSurfaceFeeder.kt`)**: Pure-Kotlin `EglSurfaceRenderer` (EGL14/GLES20) for preview surfaces, plus `ImageWriter` + `YuvJpegConverter` (`YUV_420_888`, `NV21`, `JPEG`) for QR scanners, CameraX `ImageAnalysis`, and still capture.
- **LSPosed Module (`xposed/`)**: `VirtualCameraModule` (`libXposed` API 101/102), `Camera2Hook`, and `Camera1Hook`.

## Build

Requires JDK 17 and Android SDK (API 36):

```bash
./gradlew assembleDebug
```

The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Installation & LSPosed Activation

1. Install the built APK on a rooted Android device with a modern **LSPosed** (libXposed API 101/102) manager installed.
2. Open **LSPosed Manager** → **Modules** → enable **OpenVCam**.
3. Select the target camera or QR scanner apps in the module scope.
4. Force-stop the target app (or reboot once if required by your LSPosed build).
5. Open **OpenVCam**, select an image from your gallery, ensure the toggle is **ON**, and frame the image with touch gestures or sliders.
6. Launch the target camera app — adjustments made in OpenVCam update the live camera feed in real time.

## License

MIT License — see [LICENSE](LICENSE).
