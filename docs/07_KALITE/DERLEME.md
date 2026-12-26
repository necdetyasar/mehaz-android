# Derleme, imza, performans, riskler

## Derleme
- Depo `mehaz-android`, tek dal `main`; uygulama kimliği `tr.mehaz.app`. Gradle (Kotlin DSL, version catalog), AGP, Kotlin, SDK, NDK, CMake sürümleri sabit. minSdk 35.
- ABI: arm64-v8a (test için x86_64). Yerel kütüphaneler 16 KiB hizalı.
- **GitHub Actions** her gönderimde: derleme, birim test, lint, birleştirilmiş manifestte INTERNET izni kontrolü (varsa başarısız), indirilebilir APK. Release APK'ları (Me'haz ve Yardımcı) aynı anahtarla imzalı ve SHA-256 özetli; INTERNET izni Yardımcı'da olmalı, Me'haz'da olmamalıdır.
- Claude Code bulut oturumunda derleme denenir (Görev 0.1). Android SDK/NDK o ortamda yoksa derlemenin tek kaynağı Actions'tır; sonuçlar Actions günlüğünden okunur.
- **llama.cpp (K76):** Sor'un modelleri ve Nuqta OCR için, alt modül `native/nuqta/llama.cpp` (`git submodule update --init`).
- `referans/` APK'ya olduğu gibi girmez; okuyucu dosyaları Görev 2.1'de `app` varlıklarına uyarlanır.

## İmza
- İlk günden **tek ve sabit** imza anahtarı. GitHub Secrets'ta ve kullanıcıda iki ayrı yerde yedekli; depoya, günlüğe, artifact'a girmez. Anahtar kaybolursa uygulama üzerine kurulamaz, veri ancak yedekle taşınır.
- `versionCode` her sürümde artar.
- Mağaza yayını yok. Google'ın geliştirici doğrulaması yandan yüklemeyi de kapsayacak şekilde yayılıyor; paket adı ve imza ücretsiz sınırlı dağıtım hesabıyla kaydedilmeli (şartlar kayıt sırasında kontrol edilir).

### Kurulum
Anahtar 10.12.2026'da oluşturuldu ve GitHub Secrets'ta kayıtlıdır (`MEHAZ_KEYSTORE_BASE64`, `MEHAZ_KEYSTORE_PASSWORD`). Yeniden oluşturulmaz: yeni anahtarla imzalanan APK eskisinin üzerine kurulamaz.

Sonrasında her gönderimde `mehaz-release-apk` (imzalı) üretilir. Sertifikanın SHA-256 parmak izi `imza/sertifika-sha256.txt` içinde kayıtlıdır (gizli değildir); CI farklı anahtarla imzalanmış release APK'yı reddeder.

## Teslim
Kurulabilir APK, SHA-256, CI sonucu, bilinen sınırlar, üçüncü taraf lisans bildirimi (Hakkında ekranı).

## Performans
- Referans: Xiaomi 14 (Android 16), 8 çekirdek ARM64, 12 GB fiziksel RAM; uygulamaya açık boş bellek değişken (~4–5 GiB gözlendi). Sanal bellek bütçe sayılmaz. Daha güçlü cihazlarda aynı kod daha büyük model kullanır.
- Ana iş parçacığında uzun G/Ç yok; listeler tembel; kitaplar akışla; tüm kitap/model belleğe alınmaz; tam ekran sürekli bulanıklık yok.
- Varsayılan tek ağır iş. Isı/pil kısıtında gereksiz arka plan işi durur, efektler ve iş parçacıkları azalır.
- Hedefler başlangıç önerisidir, ölçüm sonrası sabitlenir: kaydırmada ~60 fps; 10.647 sayfada Lafız araması hızlı; okuyucu sayfa geçişi akıcı.
- Ölç: ilk belirteç süresi, belirteç/sn, bellek, dizin kurma süresi ve boyutu, sorgu gecikmesi, OCR CER/süre, pil/ısı, takılma.

## Bilinen riskler
- Xiaomi arka plan işlerini kısabilir; indirme ve tarama uygulama açıkken güvenilirdir.
- Sor'un ve tercümenin telefondaki süresi ölçülmedi.
- Xiaomi yardımcı uygulamayı arka planda başlatmayabilir; Me'haz bunun için onun görünmez uyanma ekranını açar.
- Arapça PDF'lerde metin katmanı ters/kopuk olabilir; tarihî Arapça ve Osmanlıca OCR kalitesi belirsiz.
