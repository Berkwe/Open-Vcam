# Open-Vcam

[Türkçe](#türkçe) · [English](#english) · [GitHub Releases](https://github.com/Berkwe/Open-Vcam/releases)

## Türkçe

### Açıklama

Open-Vcam, Android için açık kaynaklı bir sanal kamera ve modern bir LSPosed / Vector modülüdür. Telefonda seçtiğiniz bir görseli veya MP4 videoyu, modül kapsamına aldığınız uyumlu uygulamalara kamera görüntüsü olarak sağlar. Test verileri, arayüz demoları ve kontrollü QR tarama testleri için kullanılabilir.

**Köken:** DRVCAM (DRV), davranışını anlamak için tersine mühendislikle incelendi. Open-Vcam, bu incelemeyi temel alarak **Kotlin ve Jetpack Compose ile baştan yazılmış bağımsız bir yeniden uygulamadır**. DRVCAM APK’sına yama değildir; orijinal APK’yı, kapalı kaynak kodunu veya `.so` dosyalarını dağıtmaz. DRVCAM geliştiricileriyle bağlantılı veya onlar tarafından onaylanmış değildir.

### Özellikler

- **Stüdyo:** Dokunarak kadraj kaydırma, sıkıştırarak yakınlaştırma, serbest döndürme, 90° döndürme, ayna ve en-boy oranı seçenekleri. Yakınlaştırma, açı, yatay ve dikey konum ayrı ayrı kilitlenebilir; değer etiketine dokunarak sayı girilebilir.
- **MP4:** Canlı önizleme ve uyumlu kamera uygulamalarına görüntü akışı. Oynat/duraklat, başa sar, zaman çizelgesinde konum seç, ±5 sn, döngü, 0,5×–2× hız ve kare dondurma.
- **Ses:** “Önizleme sesi”, MP4’ün yerleşik sesini Stüdyo’da çalar. Hedef uygulamanın mikrofon girişine ses aktarılmaz.
- **Kütüphane:** Görseller ve videolar yerel olarak tutulur. Dört kadraj ön ayarı ve bir oynatma listesi vardır.
- **Yüzen kumanda:** Hedef uygulamadan ayrılmadan kadrajı, kaynağı ve oynatmayı yönetme; çalıştığında doğrulanmış akış durumu. Ekran üstü gösterim izni isteğe bağlıdır.
- **Kamera uyumluluğu:** Camera2, CameraX ve eski Camera1 yolları; desteklenen `ImageAnalysis` ve QR tarayıcıları için YUV çıkışı. Ön/arka kamera filtresi ve hedef FPS ayarı. Uyumluluk uygulamaya, cihaza ve codec’e göre değişebilir.
- **Tanılama:** İsteğe bağlı çekirdeği açık tutma, açılışta başlatma ve yerel tanılama dışa aktarma.

### Kurulum ve kullanım

1. Android 8.0+ (API 26+) bir cihaz ve uyumlu, modern bir LSPosed / Vector kurulumu kullanın. Stüdyo önizlemesi Open-Vcam içinde çalışır; başka bir uygulamaya kamera görüntüsü vermek için modülün etkin olması gerekir.
2. APK’yı aşağıdaki bağlantıdan indirin, SHA-256 değerini doğrulayın ve kurun.
3. LSPosed / Vector yöneticisinden **OpenVCam** modülünü açın. Kapsama yalnızca test etmek istediğiniz kamera uygulamalarını ekleyin.
4. Hedef uygulamayı tamamen kapatın (**Zorla durdur**) ve yeniden açmadan önce OpenVCam → **Stüdyo** → **Medya değiştir** yoluyla bir görsel veya MP4 seçin. OpenVCam’in ana anahtarının açık olduğundan emin olun.
5. Kadrajı ayarlayın ve hedef uygulamanın kamerasını açın. İsterseniz **Yüzen kumanda** seçeneğini açın. Sorun varsa kapsamı, modül durumunu ve kamera filtresini kontrol edin; hedef uygulamayı tekrar zorla durdurup açın.

### İndirme ve SHA-256 doğrulaması

[Son sürümü aç](https://github.com/Berkwe/Open-Vcam/releases/latest) · [Sürüm derleme kayıtları](https://github.com/Berkwe/Open-Vcam/actions/workflows/release.yml)

Sürümdeki `Open-Vcam-v*.apk` ve `SHA256SUMS.txt` dosyalarını aynı klasöre indirin. SHA-256 değeri, ayrıca sürüm notlarında bulunur. APK, etiketlenen kaynaktan GitHub Actions ile derlenir ve imzalanır.

```bash
# Linux / Android (Termux)
sha256sum -c SHA256SUMS.txt
# macOS
shasum -a 256 -c SHA256SUMS.txt
```

Windows PowerShell: `Get-FileHash -Algorithm SHA256 .\Open-Vcam-v1.0.0.apk` çıktısını ilgili sürümdeki SHA-256 ile karşılaştırın. Dosya adını indirdiğiniz sürüme göre değiştirin. Eşleşmiyorsa APK’yı kurmayın. Daha önce yerel bir debug APK kurduysanız imza farklı olabilir; Android, farklı imzalı güncellemeyi kabul etmez. Kaldırma yerel kütüphaneyi ve ayarları silebilir.

### Sorumluluk reddi

Yazılım MIT lisansı kapsamında, **olduğu gibi**, garanti verilmeden sunulur. Modülü yalnızca yetkili olduğunuz cihaz ve uygulamalarda, gerekli izin ve rızayla kullanın. Kimlik doğrulamasını, güvenlik kontrollerini veya uygulama kurallarını atlatmak için kullanmayın. Modül, kapsam içindeki uygulamaların kamera davranışını değiştirir ve uyumsuzluklara yol açabilir. Tanılama dosyalarını paylaşmadan önce içeriğini gözden geçirin.

### Kaynak ve lisans

- **Open-Vcam kaynak kodu:** [Berkwe/Open-Vcam](https://github.com/Berkwe/Open-Vcam). Studio arayüzü `ui/`, medya deposu `store/`, kamera entegrasyonu `xposed/`, render ve görüntü biçimleri `engine/` altında, `app/src/main/java/io/github/openvcam/` içindedir.
- **İncelenen referans:** DRVCAM Android uygulaması (tersine mühendislik referansı; ikili dosyaları bu repoda yoktur).
- **Yerel derleme:** JDK 17, Android SDK 34 ve Gradle Wrapper ile `./gradlew assembleDebug`. Çıktı: `app/build/outputs/apk/debug/app-debug.apk`.
- **Lisans:** [MIT](LICENSE). Sürüm otomasyonu: [`.github/workflows/release.yml`](.github/workflows/release.yml).

## English

### Overview

Open-Vcam is an open-source Android virtual camera and a modern LSPosed / Vector module. It supplies a selected local image or MP4 as camera video to compatible apps in the module’s scope. It can be used for test fixtures, interface demos, and controlled QR scanning tests.

**Origin:** DRVCAM (DRV) was reverse-engineered to understand its behavior. Based on that analysis, Open-Vcam is an **independent reimplementation written from scratch in Kotlin and Jetpack Compose**. It does not patch or distribute the original DRVCAM APK, proprietary source code, or `.so` files. It is neither affiliated with nor endorsed by the DRVCAM developers.

### Features

- **Studio:** Drag to pan, pinch to zoom, rotate freely or in 90° increments, mirror, and select an aspect ratio. Zoom, rotation, horizontal position, and vertical position can be locked independently. Tap a value to enter it precisely.
- **MP4:** Live Studio preview and video output for compatible camera apps. Play/pause, restart, timeline seek, ±5-second jumps, loop, 0.5×–2× speed, and freeze frame.
- **Audio:** “Preview sound” plays the MP4’s embedded audio in Studio. It does not route audio into the target app’s microphone input.
- **Library:** Images and videos are stored locally. Four framing presets and a playlist are available.
- **Floating controller:** Adjust framing, source, and playback without leaving the target app. Shows confirmed stream status when available. Overlay permission is optional.
- **Camera compatibility:** Camera2, CameraX, and legacy Camera1 paths; YUV output for supported `ImageAnalysis` clients and QR scanners. Front/back lens filtering and configurable target FPS. Support varies by app, device, and codec.
- **Diagnostics:** Optional keep-alive, boot start, and local diagnostics export.

### Installation and usage

1. Use Android 8.0+ (API 26+) and a compatible modern LSPosed / Vector installation. Studio preview runs inside Open-Vcam; supplying frames to another app requires the enabled module.
2. Download the APK below, verify its SHA-256, then install it.
3. Enable **OpenVCam** in LSPosed / Vector Manager. Scope the module only to the camera apps you want to test.
4. Force-stop the target app. Before reopening it, choose an image or MP4 in OpenVCam → **Studio** → **Change media** and confirm the main toggle is on.
5. Adjust framing and open the target app’s camera. Enable the **Floating controller** if wanted. If nothing changes, check module scope, activation, and the lens filter, then force-stop and reopen the target app.

### Download and SHA-256 verification

[Latest release](https://github.com/Berkwe/Open-Vcam/releases/latest) · [Release build logs](https://github.com/Berkwe/Open-Vcam/actions/workflows/release.yml)

Download the release’s `Open-Vcam-v*.apk` and `SHA256SUMS.txt` to the same directory. The SHA-256 is also printed in the release notes. GitHub Actions builds and signs the APK from the tagged source.

```bash
# Linux / Android (Termux)
sha256sum -c SHA256SUMS.txt
# macOS
shasum -a 256 -c SHA256SUMS.txt
```

On Windows PowerShell, run `Get-FileHash -Algorithm SHA256 .\Open-Vcam-v1.0.0.apk` and compare the result with the published value. Adjust the filename for your release. Do not install if the hashes differ. A previously installed local debug APK may have a different signing key; Android will not update an app with a differently signed APK. Uninstalling can remove the local library and settings.

### Disclaimer

The software is provided **as is**, without warranty, under the MIT License. Use it only on devices and apps you are authorized to test, with the relevant permissions and consent. Do not use it to circumvent identity checks, security controls, or app rules. The module changes camera behavior in scoped apps and may cause incompatibilities. Review diagnostic exports before sharing them.

### Source and license

- **Open-Vcam source code:** [Berkwe/Open-Vcam](https://github.com/Berkwe/Open-Vcam). Under `app/src/main/java/io/github/openvcam/`, `ui/` contains Studio, `store/` handles media and settings, `xposed/` integrates with cameras, and `engine/` handles rendering and image formats.
- **Analyzed reference:** The DRVCAM Android app (reverse-engineering reference; its binaries are not included here).
- **Build locally:** With JDK 17, Android SDK 34, and the Gradle Wrapper, run `./gradlew assembleDebug`. Output: `app/build/outputs/apk/debug/app-debug.apk`.
- **License:** [MIT](LICENSE). Release automation: [`.github/workflows/release.yml`](.github/workflows/release.yml).
