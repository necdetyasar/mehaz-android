# Devir belgesi
Projeyi devralan kişi ya da yapay zekâ oturumu buradan başlar. Kurallar `CLAUDE.md`'dedir ve bağlayıcıdır; bu belge özettir (4.3.0, 02.01.2027).

## Ne
Me'haz (مأخذ): tek kullanıcılı, kişisel İslami ilimler kütüphanesi. Yalnız Android, yalnız yandan kurulum. Sahibi yazılımcı değildir, telefondan çalışır, Türkçe ve kısa yazışma ister. Büyük değişiklikten önce plan ve onay bekler.

## Beş dakikada kod
| İş | Yer |
|---|---|
| Açılış, gezinme | `app/MehazApp.kt`, `MainActivity.kt`, `DisIstek.kt` (kısayol, Me'haz'da ara) |
| Bul ve Sor ekranı | `AraScreen.kt`, `AramaEkrani.kt`, `AraDurumu.kt`, `SorBilesenleri.kt` |
| Sor'un işleyişi | `sor/SorServisi`, `SorIstemi`; `core/database/arama/SorArama` |
| Kütüphane | `KutuphaneScreen.kt`, `SamileEkrani.kt`, `DepoEkrani.kt`, `EksikKitaplar.kt` |
| Kitap ekleme, OCR | `kutuphane/IceAktarma` (kuyruk ve bütün türler), `PdfOcr`, `core/pdf` |
| Okuyucu | `okuyucu/OkuyucuActivity`, `Kopru`; sayfanın kendisi `assets/okuyucu/` |
| Defterim | `MenuScreen.kt`, `DefterListesi`, `DefterAktarimi`, `WordYazici` |
| Yapay zekâ | `yz/` (sağlayıcılar, anahtar, telefon modeli), `tercume/`, `assets/model/*.json` |
| Ağ | yalnız `ag/Ag.kt` |
| Veritabanı, yedek | `core/database` (`KutuphaneSemasi`, `yedek/`) |
| Cam, menü, pencere | `core/designsystem` |

## Dokunulmayacaklar
- Yayımlanmış şema geçişleri ve `docs/04_MIMARI/semalar`: eski yedekler bunlarla açılır.
- `native/nuqta/llama.cpp` alt modülünün kaydı; içinde değişiklik yapılmaz.
- `onnxruntime-android` 1.28.0: sonraki sürümler telemetri getirir.
- İmza anahtarı GitHub Secrets'tadır; yenisi üretilirse telefondaki uygulama güncellenemez (`imza/README.md`).
- Sor'un istemleri (`SorIstemi.SORGU`, `CEVAP`) sınavla ayarlıdır; değişirse sınav yeniden yapılır (`docs/07_KALITE/SOR_SINAVI.md`).

## Denemek
```
git submodule update --init
./gradlew testDebugUnitTest lintDebug assembleDebug
bash araclar/birebir/calistir.sh      # okuyucu, tarayıcıda 41 denetim
```
Anahtarla çalışan sınavlar varsayılan olarak atlanır. `main`'e her gönderimde GitHub Actions derler ve imzalı APK üretir (`[skip ci]` atlar).

## Sürüm çıkarmak
1. `app/build.gradle.kts`: `versionCode` bir artar, `versionName` yazılır.
2. `main`'e gönder, Actions'taki **Android** derlemesinin geçmesini bekle.
3. Yayını kullanıcı yapar: Actions'ta **Yayın**'ı çalıştırır (derleme numarası ve sürümle), oluşan taslakta **Publish release** der. Yapay zekâ oturumu sürüm yayımlayamaz. Sonra `STATUS.md`'ye yaz.

## Kullanıcının elinde olanlar
- İmza anahtarının iki ayrı yedeği. Kaybolursa uygulama üzerine kurulamaz.
- Yapay zekâ anahtarları ve kitap deposunun anahtarı; yalnız telefondadır. Kitaplar kendi özel deposundadır. Hiçbiri bu depoya yazılmaz.
- Google geliştirici kaydı (`imza/README.md`).
- Bu deponun açık ya da gizli olması: Actions ücretsiz kalsın diye açıktır.

## Bilinen eksikler
`STATUS.md` "Açık kalanlar"dadır. En önemlisi: 4.3.0 telefonda denenmedi.

## Ertelenen fikirler
Kullanıcı istemeden başlanmaz: Kur'an ve meal arasında ayet bağı, tefsir karşılaştırma, hadis tahrici (hüküm yalnız kaynağa nispetle), mezhep görüşlerini şartlarıyla karşılaştırma, kaynaklı kavram haritası, aynı kütüphanenin internet sitesi.
