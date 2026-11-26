# OpenVCam

Open-source Android virtual camera built from scratch with **Kotlin**, **Jetpack Compose (Material 3)**, and **modern libXposed API (101/102)** — featuring real-time touch framing, a draggable floating overlay controller, multi-source library, presets, lens filtering, and MP4 video playback.

## Features

- **Interactive Touch Framing**: Drag with one finger to pan and pinch with two fingers to zoom directly on the preview canvas. Changes immediately sync to the sliders and the live virtual camera feed.
- **Floating Overlay Controller (`SYSTEM_ALERT_WINDOW`)**: Draggable, collapsible bubble & translucent panel over any camera/QR app with hold-to-repeat pan/zoom (`↑ ↓ ← →`, `+ / −`), `90°` rotate, `Mirror`, `Reset`, `ON/OFF`, opacity levels, `P1–P4` preset buttons, and video controls.
- **Media Library & Quick Presets (`P1–P4`)**: Store multiple images and MP4 videos locally, switch sources live with one tap, and save/apply up to 4 complete framing presets.
- **Video (MP4) Playback**: Hardware-accelerated `MediaExtractor` + `MediaCodec` video decoding with `Play/Pause`, `Restart`, `Loop`, `Speed (0.5×–2×)`, and `Freeze frame`.
- **Studio preview audio**: Play the embedded audio on the device with the Studio sound toggle. Camera clients receive video frames only; OpenVCam does not replace their microphone input.
- **Aspect Ratio Presets**: `Original`, `Camera frame`, `1:1`, `4:3`, `3:4`, `16:9`, `9:16`.
- **Orientation & Camera Controls**: `0° / 90° / 180° / 270°` rotation, horizontal `Mirror`, target lens filter (`All cameras`, `Back only`, `Front only`), selectable output FPS (`15 / 24 / 30 / 60`), and LSPosed scope quick-launcher.
- **Camera2, CameraX, QR / ImageAnalysis & Camera1 Support**:
  - Hooks `CameraDeviceImpl` + `ImageReader` for Camera2 and CameraX apps.
  - Feeds `YUV_420_888` `ImageReader` surfaces via `ImageWriter` for **QR code scanners and CameraX ImageAnalysis**.
  - Feeds preview surfaces via pure-Kotlin `EGL14` / OpenGL ES 2.0 (zero proprietary `.so` dependencies).
  - Supports legacy `android.hardware.Camera` preview, NV21 callbacks, and JPEG `takePicture`.
- **100% Open Source**: MIT licensed, no ads, no telemetry, no signature checks.

## Architecture

- **UI (`ui/`)**: Jetpack Compose Material 3 with shared `FramingState.drawToCanvas` math for pixel-accurate parity between preview and camera output.
- **Overlay (`overlay/`)**: Android 14+ compliant `specialUse` foreground service (`FloatingControlService`) using `FLAG_NOT_FOCUSABLE` so target camera apps retain full focus and touch control.
- **IPC (`store/` & `xposed/RemoteConfigBridge.kt`)**: Uses `libXposed` `RemotePreferences` + `RemoteFile` (`io.github.libxposed:service:102.0.0`) to sync framing parameters and media across processes in real time without Android 11+ package-visibility issues.
- **Render Engine (`engine/` & `xposed/LocalSurfaceFeeder.kt`, `xposed/VideoFrameDecoder.kt`)**: Pure-Kotlin `EglSurfaceRenderer` (EGL14/GLES20), `ImageWriter` + `YuvJpegConverter` (`YUV_420_888`, `NV21`, `JPEG`), and `MediaCodec` MP4 frame decoder.
- **LSPosed Module (`xposed/`)**: `VirtualCameraModule` (`libXposed` API 101/102), `Camera2Hook`, and `Camera1Hook`.

## Build

Requires JDK 17 and Android SDK (API 34):

```bash
./gradlew assembleDebug
```

The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Installation & LSPosed Activation

1. Install the APK on a rooted Android device running a modern **LSPosed / Vector** framework (libXposed API 101/102).
2. Enable **OpenVCam** in LSPosed Manager and select target camera / QR apps in its scope.
3. Force-stop the target app once.
4. Open **OpenVCam**, pick an image or MP4 video, optionally grant Overlay permission to enable **Floating controller**, and launch your target camera app.

## License

MIT License — see [LICENSE](LICENSE).
