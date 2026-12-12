# Derleme, imza, performans, riskler

## Derleme
- Özel depo `mehaz-android`; uygulama kimliği `tr.mehaz.app`. Gradle (Kotlin DSL, version catalog), AGP, Kotlin, SDK, NDK, CMake sürümleri sabit. minSdk 35.
- ABI: arm64-v8a (test için x86_64). Yerel kütüphaneler 16 KiB hizalı.
- **GitHub Actions** her gönderimde: derleme, birim test, lint, birleştirilmiş manifestte INTERNET izni kontrolü (varsa başarısız), indirilebilir APK. Release APK imzalı ve SHA-256 özetli.
- Claude Code bulut oturumunda derleme denenir (Görev 0.1). Android SDK/NDK o ortamda yoksa derlemenin tek kaynağı Actions'tır; sonuçlar Actions günlüğünden okunur.
- **llama.cpp (Görev 6.1):** `native/llm/llama.cpp` git alt modülüdür (commit sabit, `LlamaCpp.COMMIT` ile birim testte eşlenir). Depoyu klonlarken `git submodule update --init` gerekir; CI `submodules: true` ile alır. arm64 derlemesi KleidiAI kaynağını GitHub'dan indirir (MD5 sabit). Yerel derleme her iki ABI ve debug/release için yapıldığından CI süresi uzar (sınır 75 dk). CI, APK'daki her `.so` dosyasının 16 KiB hizalı olduğunu `llvm-readelf` ile denetler.
- `referans/` APK'ya olduğu gibi girmez; okuyucu dosyaları Görev 2.1'de `app` varlıklarına uyarlanır.

## İmza
- İlk günden **tek ve sabit** imza anahtarı. GitHub Secrets'ta ve kullanıcıda iki ayrı yerde yedekli; depoya, günlüğe, artifact'a girmez. Anahtar kaybolursa uygulama üzerine kurulamaz, veri ancak yedekle taşınır.
- `versionCode` her sürümde artar.
- Mağaza yayını yok. Google'ın geliştirici doğrulaması yandan yüklemeyi de kapsayacak şekilde yayılıyor; paket adı ve imza ücretsiz sınırlı dağıtım hesabıyla kaydedilmeli (şartlar kayıt sırasında kontrol edilir).

### Kurulum (Görev 0.2, telefondan, bir kez)
Anahtar GitHub Actions'ta oluşturulur (`.github/workflows/imza-anahtari-olustur.yml`). Dosya PKCS12 biçimindedir ve şifreyle korunur; şifresiz hâli hiçbir yere yazılmaz, şifre günlüğe basılmaz.
1. **Şifre:** En az 16 karakterlik bir şifre belirleyin. İki ayrı yere yazın (ör. şifre yöneticisi + kâğıt).
2. **Secret 1:** GitHub > depo > Settings > Secrets and variables > Actions > New repository secret. Ad: `MEHAZ_KEYSTORE_PASSWORD`, değer: şifre.
3. **Anahtarı oluştur:** Actions > "İmza anahtarı oluştur (tek sefer)" > Run workflow. Bitince sayfanın altındaki `mehaz-imza-anahtari` dosyasını indirin.
4. **Yedek:** İndirilen zip'i (içinde `mehaz-imza.p12`) iki ayrı yere koyun (ör. Google Drive + bilgisayar/USB veya e-postanızdaki taslak). Şifreyi zip'in yanına yazmayın.
5. **Secret 2:** Zip'teki `MEHAZ_KEYSTORE_BASE64.txt` dosyasının tüm metnini kopyalayıp `MEHAZ_KEYSTORE_BASE64` adıyla yeni secret olarak ekleyin.
6. **Temizlik:** Actions'taki o çalışmayı silin (dosya 1 gün sonra kendiliğinden silinir).

Sonrasında her gönderimde `mehaz-release-apk` (imzalı) üretilir. Sertifikanın SHA-256 parmak izi `imza/sertifika-sha256.txt` içinde kayıtlıdır (gizli değildir); CI farklı anahtarla imzalanmış release APK'yı reddeder. Anahtar oluşturma işi, `MEHAZ_KEYSTORE_BASE64` zaten varsa çalışmaz.

## Teslim
Kurulabilir APK, SHA-256, CI sonucu, bilinen sınırlar, üçüncü taraf lisans bildirimi (Hakkında ekranı).

## Performans
- Referans: Xiaomi 14 (Android 16), 8 çekirdek ARM64, 12 GB fiziksel RAM; uygulamaya açık boş bellek değişken (~4–5 GiB gözlendi). Sanal bellek bütçe sayılmaz. Daha güçlü cihazlarda aynı kod daha büyük model kullanır.
- Ana iş parçacığında uzun G/Ç yok; listeler tembel; kitaplar akışla; tüm kitap/model belleğe alınmaz; tam ekran sürekli bulanıklık yok.
- Varsayılan tek ağır iş. Isı/pil kısıtında gereksiz arka plan işi durur, efektler ve iş parçacıkları azalır.
- Hedefler başlangıç önerisidir, ölçüm sonrası sabitlenir: kaydırmada ~60 fps; 10.647 sayfada Lafız araması hızlı; okuyucu sayfa geçişi akıcı.
- Ölç: ilk belirteç süresi, belirteç/sn, bellek, dizin kurma süresi ve boyutu, sorgu gecikmesi, OCR CER/süre, pil/ısı, takılma.

## Bilinen riskler
- Xiaomi arka plan işlerini ve alarmları kısabilir; hatırlatma gecikebilir (Görev 5.5a ölçer).
- Küçük modellerin Türkçe ve Arapça kalitesi telefonda ölçülmedi; MİM çoğu zaman özgün pasaj gösterebilir.
- Türkçe konuşma modelleri telefonda denenmedi; doğallık garanti değil.
- Arapça PDF'lerde metin katmanı ters/kopuk olabilir; tarihî Arapça ve Osmanlıca OCR kalitesi belirsiz.
- Okuyucu WebView davranışları (cam, seçim, güvenli alan) telefonda denenmedi (Görev 2.1).
- Yazı tipi dosyaları referansta alt kümedir; tam resmî dosyalar eklenmeli.
- Tasarım başlangıç kodu ve şemalar Android'de derlenmedi.
- Gemma 4'ün ses girişi llama.cpp'de henüz uçtan uca çalışmıyor.
- FastConformer-Quran lisansı kâr amacını yasaklıyor; uygulama ücretli olursa çıkarılmalı.
