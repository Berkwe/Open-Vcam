# Open-Vcam

[Türkçe](README_TR.md) · [GitHub Releases](https://github.com/Berkwe/Open-Vcam/releases)

Android virtual camera module for **LSPosed / Vector**. Download the APK from GitHub Releases.

## Overview

Open-Vcam is an open-source Android virtual camera and a modern LSPosed / Vector module. It supplies a selected local image or MP4 as camera video to compatible apps in the module’s scope. It can be used for test fixtures, interface demos, and controlled QR scanning tests.

**Origin:** DRVCAM (DRV) was reverse-engineered to understand its behavior. Based on that analysis, Open-Vcam is an **independent reimplementation written from scratch in Kotlin and Jetpack Compose**. It does not patch or distribute the original DRVCAM APK, proprietary source code, or `.so` files. It is neither affiliated with nor endorsed by the DRVCAM developers.

## Features

- **Studio:** Drag to pan, pinch to zoom, rotate freely or in 90° increments, mirror, and select an aspect ratio. Zoom, rotation, horizontal position, and vertical position can be locked independently. Tap a value to enter it precisely.
- **MP4:** Live Studio preview and video output for compatible camera apps. Play/pause, restart, timeline seek, ±5-second jumps, loop, 0.5×–2× speed, and freeze frame.
- **Audio:** “Preview sound” plays the MP4’s embedded audio in Studio. It does not route audio into the target app’s microphone input.
- **Library:** Images and videos are stored locally. Four framing presets and a playlist are available.
- **Floating controller:** Adjust framing, source, and playback without leaving the target app. Shows confirmed stream status when available. Overlay permission is optional.
- **Camera compatibility:** Camera2, CameraX, and legacy Camera1 paths; YUV output for supported `ImageAnalysis` clients and QR scanners. Front/back lens filtering and configurable target FPS. Support varies by app, device, and codec.
- **Diagnostics:** Optional keep-alive, boot start, and local diagnostics export.

## Installation and usage

1. Use Android 8.0+ (API 26+) and a compatible modern LSPosed / Vector installation. Studio preview runs inside Open-Vcam; supplying frames to another app requires the enabled module.
2. Download the APK below, verify its SHA-256, then install it.
3. Enable **OpenVCam** in LSPosed / Vector Manager. Scope the module only to the camera apps you want to test.
4. Force-stop the target app. Before reopening it, choose an image or MP4 in OpenVCam → **Studio** → **Change media** and confirm the main toggle is on.
5. Adjust framing and open the target app’s camera. Enable the **Floating controller** if wanted. If nothing changes, check module scope, activation, and the lens filter, then force-stop and reopen the target app.

## PC Live Stream (USB, development build)

The Studio **PC Live Stream** switch receives H.264 from a PC via `adb reverse`. A sender can use a Linux V4L2 device (including `/dev/video20`), X11 capture, or an FFmpeg input. With KDE/GNOME Wayland, capture the chosen window/display in OBS using PipeWire and use its virtual camera as the sender input. The bridge transfers video only.

Connect the phone via USB, authorize ADB, start the sender, then select **PC Live Stream** in Studio. After Studio reports a connection, reopen the scoped Camera2/CameraX app. The target app still opens a physical camera session. The same-phone front/rear hybrid mode is experimental. On the tested Nothing A063, the stock camera cannot open the same rear camera while scrcpy owns it. For the same-phone loop, use opposite lenses: on the Nothing A063, scrcpy and Nothing Camera could open front and rear concurrently with scrcpy at 720p/30 FPS. Under **Settings → Experimental features → Hybrid camera (front + rear)**, choose the lens opened in the target app. This does not switch the lens in that app or in scrcpy.

## Download and SHA-256 verification

[Latest release](https://github.com/Berkwe/Open-Vcam/releases/latest) · [Release build logs](https://github.com/Berkwe/Open-Vcam/actions/workflows/release.yml)

Download the release’s `Open-Vcam-v*.apk` and `SHA256SUMS.txt` to the same directory. The SHA-256 is also printed in the release notes. GitHub Actions builds and signs the APK from the tagged source.

```bash
# Linux / Android (Termux)
sha256sum -c SHA256SUMS.txt
# macOS
shasum -a 256 -c SHA256SUMS.txt
```

On Windows PowerShell, run `Get-FileHash -Algorithm SHA256 .\Open-Vcam-v1.0.0.apk` and compare the result with the published value. Adjust the filename for your release. Do not install if the hashes differ. A previously installed local debug APK may have a different signing key; Android will not update an app with a differently signed APK. Uninstalling can remove the local library and settings.

## Disclaimer

The software is provided **as is**, without warranty, under the MIT License. Use it only on devices and apps you are authorized to test, with the relevant permissions and consent. Do not use it to circumvent identity checks, security controls, or app rules. The module changes camera behavior in scoped apps and may cause incompatibilities. Review diagnostic exports before sharing them.

## Source and license

- **Open-Vcam source code:** [Berkwe/Open-Vcam](https://github.com/Berkwe/Open-Vcam). Under `app/src/main/java/io/github/openvcam/`, `ui/` contains Studio, `store/` handles media and settings, `xposed/` integrates with cameras, and `engine/` handles rendering and image formats.
- **Analyzed reference:** The DRVCAM Android app (reverse-engineering reference; its binaries are not included here).
- **Build locally:** With JDK 17, Android SDK 34, and the Gradle Wrapper, run `./gradlew assembleDebug`. Output: `app/build/outputs/apk/debug/app-debug.apk`.
- **License:** [MIT](LICENSE). Release automation: [`.github/workflows/release.yml`](.github/workflows/release.yml).
