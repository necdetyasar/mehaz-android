# Tasarım sistemi
Renk ve ölçülerin tek kaynağı `DESIGN_TOKENS.json`; Kotlin tokenları ondan üretilir ve eşitlik testiyle korunur. Okuyucu kendi kurallarına sahiptir (`docs/03_OKUYUCU`); bu belge Compose ekranları içindir.

## 1. Yön
- Sade, sıcak bir kitaplık havası: derin orman yeşili, mat altın, sıcak krem. Gösterişli süs, desen ve gradyan yok.
- Bileşen dili **Material 3 Expressive**, yalnız kararlı sürüm (material3 sürümü sabit). Yuvarlak, yumuşak biçimler; yay (spring) hareketleri; kenardan kenara (edge-to-edge) yerleşim; tahmini geri hareketi (predictive back).
- Cam, içeriğin üstünde duran parçalardadır (4.3.0, K106): alt çubuk, sayfa üstündeki düğmeler, sekmeler ve arama kutusu, menüler, pencereler, paneller, okuyucu çubukları. İçerik, liste ve kartlar düz ve nettir. Sayfa başlığının ve saatin arkası doludur; kayan yazı orada görünmez (K107).
- Temalar: açık, koyu, sepya, sistem. Android dinamik rengi (duvar kâğıdından renk) kullanılmaz.

## 2. Ölçüler
- Boşluk: 4 / 8 / 12 / 16 / 20 / 24 / 32. Kenar 16dp, kartlar arası 12dp.
- Köşe: kart 22dp, düğme ve giriş alanı 16dp, menü 26dp, pencere ve alt panel 28dp.
- Yazı: ölçüler `MehazType.kt`'dedir. Başlıklar ve düğmeler orta (500); satır adları, grup başlıkları, gövde ve durum yazısı normal (400) (K107). Yarı kalın yalnız seçili sekmenin adında ve kapaktadır.
- Kart: düz yüzey, ince kenar; satırlar arasında içeriden başlayan ince çizgi (`Kart`, `KartAyraci`). Her grup tek karttır.
- Dokunma hedefi en az 48dp. Sistem yazı ölçeğine uyulur; büyük yazıda yerleşim sarar veya 2×2'ye geçer, taşma olmaz.
- Düğme sırası: birincil dolu, ikincil tonlu/çerçeveli, üçüncül metin/simge. Bir grupta tek birincil.
- Altın (accent) açık ve sepya temada metin rengi olarak kullanılmaz; yalnız süs ve büyük yüzey. Altın yazı gerekirse `altinYazi` (açık zeminde koyu altın).

## 3. Yazı tipleri
Google Sans Flex (arayüz), Amiri (Arapça metin), Amiri Quran (Kur'an ve Arapça kitaplar). Resmî tam dosyalar OFL lisans metniyle eklenir; referanstaki dosyalar alt kümedir. Arapça şekillendirme, sağdan sola ve karışık yön (BiDi) desteklenir; Türkçe arayüz yönü ile Arapça içerik yönü ayrıdır.

## 4. Simgeler ve alt çubuk
- Tek aile, çizgisel 24dp vektör, çizgi ~1.75–2dp, yuvarlak uç. Emoji yok. Aynı işlev her yerde aynı simge; farklı işlevler farklı.
- Alt çubuk: Araştır büyüteç, Kütüphane iki dik bir eğik kitap, Defterim not defteri, Ayarlar; seçilince dolu simge.
- Diğerleri: Defterim not defteri-kalem, Görünüm palet, Yönetim kaydırıcılar, Sistem nabız, Hakkında bilgi, Model işlemci, Kitap ekle dosya-artı, OCR taranmış metin, yedek veritabanı-ok, yer imi, filtre, geçmiş, hata.
- Alt çubuk (K105): yüzen hap, 60dp (K108), kenarlardan 23,4dp; simge 24dp, altında 12dp kalın adı. Seçilinin arkasında 52dp boyunda, açık zeminli hap; yatay kayarak geçer. Çubuk ve hap, arama kutusuyla aynı ince çizgiyi taşır; rengi temaya uyar (K107). Okuyucu ve tam ekran panellerde gizlenir; klavye açılınca altında kalır. İçeriğin alt boşluğu çubuk yüksekliği + güvenli alandan büyüktür.
- HyperOS değişken yazı tipinin kalınlığını uygulamaz; kalın ağırlıklar sabit dosyalardan gelir (`MehazFonts.sans`), her yazıda kendiliğinden çalışır.
- Logo: `brand/` klasöründeki biçim korunur; açık/koyu sürümler oradadır. Araştır'ın ilk ekranında altında talik hattıyla مأخذ durur (`mehaz_hat.xml`, K108); hat yalnız bu kelimededir.

## 5. Cam
- Gerçek arka plan bulanıklığı: **Haze** kütüphanesi (github.com/chrisbanes/haze), kararlı sürüm, sabit, lisans kayıtlı. Kararlı sürüm uygun değilse kullanıcıya sorulur.
- Değerler `DESIGN_TOKENS.json`'dadır: bulanıklık, renk örtüsü (açık ve koyu 0.56, sepya 0.60; uzun yazı taşıyan panel ve pencerede 0.84), doygunluk 1.7, ince kenar, yumuşak gölge.
- Ne bulanıklaşır (`MehazKatman`): alt çubuk, menü, pencere ve panel bütün ekranı; sabit sayfa başlığı altından kayan içeriği. Camın üstündeki cam yeniden bulanıklaştırılmaz, yalnız örtü rengini alır.
- Hazır parçalar: `MehazMenu`, `MehazPencere`, `CamDugme`, `HapSekmeler`, `MehazSearchField`, `MehazGlassPanel`. Yeni menü ya da pencere bunlarla yazılır; malzeme `DropdownMenu` ve `AlertDialog` kullanılmaz.
- Cam üzerindeki yazı ve simgeler ana metin rengini kullanır. Seçili kapsül opaktır.
- `Modifier.blur` arka plan camı için kullanılmaz (elemanın kendisini bulanıklaştırır).
- Opak yüzeye geçiş: kullanıcı kapatınca, pil tasarrufunda, ısınmada, yerel model çalışırken veya takılma ölçüldüğünde. İki hâlde yerleşim aynıdır; opak hâl tam kaliteli bir üretim hâlidir.
- Kabul: Xiaomi 14'te uzun liste kayarken alt çubukta gözle görülür takılma yok, yazılar okunur.

## 6. Hareket
- Süreler: küçük geçiş 180ms, ekran 260ms, alt panel 280ms, sekme kapsülü 200ms. Sistem "hareketi azalt" veya kullanıcı tercihi açıksa sade veya sıfır.
- Sekme değişiminde küçük solma/kayma. Alt paneller dört yolla kapanır (K29): geri, dışına dokunma, tutamaçtan aşağı kaydırma, sol üstte ✕ (başlık ortada). Sonsuz süs animasyonu yok.
- İşlem düğmesi durumları gerçektir: hazır, yükleniyor, başarılı (dolu yeşil + tik + yazı), hata (satır içi sebep).
- Dokunsal geri bildirim yalnız anlamlı seçimlerde; kapatılabilir.

## 7. Kapak
- Tek şablon, **2:3**. Bütün kitaplar aynı boy, çerçeve, yazı tipi, yerleşim. Kapak resmi indirilmez, yapay zekâ kullanılmaz.
- Renk: kitabın birincil ilim dalının `coverColor` değeri (`docs/05_ARAMA_SOR/veri/taxonomy.json`, 13 dal). Alt dal aynı rengi taşır.
- İçerik: derin mat cilt tonu, ince altın çerçeve, sade simetrik süs; eser adı (en çok 2–4 satır, gerekirse küçülür), müellif, varsa cilt; altta küçük Me'haz işareti. Arapça başlık sağdan sola.
- Kitap bilgisi değişince kapak yeniden çizilir (önbellek anahtarı: şablon sürümü + bilgi + renk).
- Renk tek ayırıcı değildir; erişilebilirlik açıklaması tam eser adını içerir.
- Belgenin özgün kapağı kitabın içinde korunur.

## 8. Erişilebilirlik
Normal metinde 4.5:1 kontrast; renk tek gösterge değil (simge + yazı). TalkBack sırası, seçili/devre dışı/yükleniyor durumları, içerik açıklamaları. Döndürme ve tema değişiminde durum korunur. Güvenli alanlar, klavye, kenar hareketleri.

## 9. Yazı ve düzen kuralları (K86)
- **Bir iş, bir yer.** Aynı iş, düğme ya da bilgi iki ekranda bulunmaz. Yeni özellik eklenmeden önce yeri seçilir: günlük işse kendi sekmesi, ayarsa Ayarlar'ın var olan gruplarından biri.
- **Ad bir kelimedir**, olmazsa iki.
- Adın altındaki küçük yazı yalnız **durum** gösterir ("%17 · 2 sa 10 dk", "318 MB · Pasif"). Açıklama, tarif, tanıtım yazılmaz.
- Yol tarif edilmez ("Ayarlar › X'ten aç"); oraya götüren düğme konur.
- Kısa ama duran yazılar: silme ve geri yükleme uyarıları, "OCR – kontrol edilmedi", "yanılabilir" notları, gizlilik.
- Hata yazısı tek kısa cümledir: ne oldu, gerekiyorsa ne yapılacak.
- **Pil ısısı** (termometre ve derece) yalnız ağır iş sürerken o işin yanındadır: kelime dizini, kitap ekleme, Nuqta, ilerleme bildirimi. 38°'ye kadar yeşil, 38–42° sarı, üstü kırmızı; renkle birlikte derece de yazar.

## 10. Onay süreci
Ekranlar önce uygulamanın içinde "Örnek" etiketli veriyle yapılır (Görev 1.3), kullanıcı telefonda onaylar. Onaylanan ekran görüntüleri görsel karşılaştırma (golden) testi olur. Ayrı bir "UI Lab" uygulaması yoktur.
