# Open-Vcam

[English](README.md) · [GitHub Sürümleri](https://github.com/Berkwe/Open-Vcam/releases)

**LSPosed / Vector** için Android sanal kamera modülü. APK, GitHub Sürümleri bölümünden indirilebilir.

## Açıklama

Open-Vcam, Android için açık kaynaklı bir sanal kamera ve modern bir LSPosed / Vector modülüdür. Telefonda seçtiğiniz bir görseli veya MP4 videoyu, modül kapsamına aldığınız uyumlu uygulamalara kamera görüntüsü olarak sağlar. Test verileri, arayüz demoları ve kontrollü QR tarama testleri için kullanılabilir.

**Köken:** DRVCAM (DRV), davranışını anlamak için tersine mühendislikle incelendi. Open-Vcam, bu incelemeyi temel alarak **Kotlin ve Jetpack Compose ile baştan yazılmış bağımsız bir yeniden uygulamadır**. DRVCAM APK’sına yama değildir; orijinal APK’yı, kapalı kaynak kodunu veya `.so` dosyalarını dağıtmaz. DRVCAM geliştiricileriyle bağlantılı veya onlar tarafından onaylanmış değildir.

## Özellikler

- **Stüdyo:** Dokunarak kadraj kaydırma, sıkıştırarak yakınlaştırma, serbest döndürme, 90° döndürme, ayna ve en-boy oranı seçenekleri. Yakınlaştırma, açı, yatay ve dikey konum ayrı ayrı kilitlenebilir; değer etiketine dokunarak sayı girilebilir.
- **MP4:** Canlı önizleme ve uyumlu kamera uygulamalarına görüntü akışı. Oynat/duraklat, başa sar, zaman çizelgesinde konum seç, ±5 sn, döngü, 0,5×–2× hız ve kare dondurma.
- **Ses:** “Önizleme sesi”, MP4’ün yerleşik sesini Stüdyo’da çalar. Hedef uygulamanın mikrofon girişine ses aktarılmaz.
- **Kütüphane:** Görseller ve videolar yerel olarak tutulur. Dört kadraj ön ayarı ve bir oynatma listesi vardır.
- **Yüzen kumanda:** Hedef uygulamadan ayrılmadan kadrajı, kaynağı ve oynatmayı yönetme; çalıştığında doğrulanmış akış durumu. Ekran üstü gösterim izni isteğe bağlıdır.
- **Kamera uyumluluğu:** Camera2, CameraX ve eski Camera1 yolları; desteklenen `ImageAnalysis` ve QR tarayıcıları için YUV çıkışı. Ön/arka kamera filtresi ve hedef FPS ayarı. Uyumluluk uygulamaya, cihaza ve codec’e göre değişebilir.
- **Tanılama:** İsteğe bağlı çekirdeği açık tutma, açılışta başlatma ve yerel tanılama dışa aktarma.

## Kurulum ve kullanım

1. Android 8.0+ (API 26+) bir cihaz ve uyumlu, modern bir LSPosed / Vector kurulumu kullanın. Stüdyo önizlemesi Open-Vcam içinde çalışır; başka bir uygulamaya kamera görüntüsü vermek için modülün etkin olması gerekir.
2. APK’yı aşağıdaki bağlantıdan indirin, SHA-256 değerini doğrulayın ve kurun.
3. LSPosed / Vector yöneticisinden **OpenVCam** modülünü açın. Kapsama yalnızca test etmek istediğiniz kamera uygulamalarını ekleyin.
4. Hedef uygulamayı tamamen kapatın (**Zorla durdur**) ve yeniden açmadan önce OpenVCam → **Stüdyo** → **Medya değiştir** yoluyla bir görsel veya MP4 seçin. OpenVCam’in ana anahtarının açık olduğundan emin olun.
5. Kadrajı ayarlayın ve hedef uygulamanın kamerasını açın. İsterseniz **Yüzen kumanda** seçeneğini açın. Sorun varsa kapsamı, modül durumunu ve kamera filtresini kontrol edin; hedef uygulamayı tekrar zorla durdurup açın.

## PC Canlı Akış (USB, geliştirme sürümü)

Stüdyo’daki **PC Canlı Akış** seçeneği, PC’den `adb reverse` üzerinden H.264 görüntü alır. Gönderici, Linux V4L2 aygıtı (`/dev/video20` dahil), X11 ekranı veya FFmpeg girdisi kullanabilir. KDE/GNOME Wayland’de seçtiğiniz pencereyi ya da ekranı OBS’nin PipeWire kaynağıyla yakalayıp OBS sanal kamerasını göndericiye verebilirsiniz. Köprü ses taşımaz.

Telefonu USB ile bağlayıp ADB iznini onaylayın, PC göndericisini başlatın ve Stüdyo’da **PC Canlı Akış** seçin. Bağlandığını gördükten sonra kapsamdaki Camera2/CameraX uygulamasını yeniden açın. Hedef uygulama yine fiziksel kamera oturumu açar. Aynı telefonun ön ve arka lenslerini kullanan hibrit mod deneyseldir. Test edilen Nothing A063’te scrcpy arka kamerayı tutarken yerleşik kamera uygulaması aynı kamerayı açamadı. Aynı telefonla döngü için zıt lensleri kullanın: Nothing A063 üzerinde scrcpy 720p/30 FPS ayarındayken ön ve arka lensler birlikte açıldı. **Ayarlar → Deneysel özellikler → Hibrit kamera (ön + arka)** altında hedef uygulamanın açtığı lensi seçin. Bu filtre hedef uygulamanın veya scrcpy’nin fiziksel lensini değiştirmez.

## İndirme ve SHA-256 doğrulaması

[Son sürümü aç](https://github.com/Berkwe/Open-Vcam/releases/latest) · [Sürüm derleme kayıtları](https://github.com/Berkwe/Open-Vcam/actions/workflows/release.yml)

Sürümdeki `Open-Vcam-v*.apk` ve `SHA256SUMS.txt` dosyalarını aynı klasöre indirin. SHA-256 değeri, ayrıca sürüm notlarında bulunur. APK, etiketlenen kaynaktan GitHub Actions ile derlenir ve imzalanır.

```bash
# Linux / Android (Termux)
sha256sum -c SHA256SUMS.txt
# macOS
shasum -a 256 -c SHA256SUMS.txt
```

Windows PowerShell: `Get-FileHash -Algorithm SHA256 .\Open-Vcam-v1.0.0.apk` çıktısını ilgili sürümdeki SHA-256 ile karşılaştırın. Dosya adını indirdiğiniz sürüme göre değiştirin. Eşleşmiyorsa APK’yı kurmayın. Daha önce yerel bir debug APK kurduysanız imza farklı olabilir; Android, farklı imzalı güncellemeyi kabul etmez. Kaldırma yerel kütüphaneyi ve ayarları silebilir.

## Sorumluluk reddi

Yazılım MIT lisansı kapsamında, **olduğu gibi**, garanti verilmeden sunulur. Modülü yalnızca yetkili olduğunuz cihaz ve uygulamalarda, gerekli izin ve rızayla kullanın. Kimlik doğrulamasını, güvenlik kontrollerini veya uygulama kurallarını atlatmak için kullanmayın. Modül, kapsam içindeki uygulamaların kamera davranışını değiştirir ve uyumsuzluklara yol açabilir. Tanılama dosyalarını paylaşmadan önce içeriğini gözden geçirin.

## Kaynak ve lisans

- **Open-Vcam kaynak kodu:** [Berkwe/Open-Vcam](https://github.com/Berkwe/Open-Vcam). Studio arayüzü `ui/`, medya deposu `store/`, kamera entegrasyonu `xposed/`, render ve görüntü biçimleri `engine/` altında, `app/src/main/java/io/github/openvcam/` içindedir.
- **İncelenen referans:** DRVCAM Android uygulaması (tersine mühendislik referansı; ikili dosyaları bu repoda yoktur).
- **Yerel derleme:** JDK 17, Android SDK 34 ve Gradle Wrapper ile `./gradlew assembleDebug`. Çıktı: `app/build/outputs/apk/debug/app-debug.apk`.
- **Lisans:** [MIT](LICENSE). Sürüm otomasyonu: [`.github/workflows/release.yml`](.github/workflows/release.yml).
