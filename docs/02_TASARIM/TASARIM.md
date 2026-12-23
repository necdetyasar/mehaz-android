# Tasarım sistemi
Renk ve ölçülerin tek kaynağı `DESIGN_TOKENS.json`; Kotlin tokenları ondan üretilir ve eşitlik testiyle korunur. Okuyucu kendi kurallarına sahiptir (`docs/03_OKUYUCU`); bu belge Compose ekranları içindir.

## 1. Yön
- Sade, sıcak bir kitaplık havası: derin orman yeşili, mat altın, sıcak krem. Gösterişli süs, desen ve gradyan yok.
- Bileşen dili **Material 3 Expressive**, yalnız kararlı sürüm (material3 sürümü sabit). Yuvarlak, yumuşak biçimler; yay (spring) hareketleri; kenardan kenara (edge-to-edge) yerleşim; tahmini geri hareketi (predictive back).
- Cam yalnız yüzen parçalarda: alt çubuk, alt paneller, okuyucu çubukları. İçerik, liste ve kartlar düz ve nettir.
- Temalar: açık, koyu, sepya, sistem. Android dinamik rengi (duvar kâğıdından renk) kullanılmaz.
- Görsel yön referansı: `referans/estetik/01_eski_acik_koyu_estetik.png` yalnız havası için; birebir hedef değildir.

## 2. Ölçüler
- Boşluk: 4 / 8 / 12 / 16 / 20 / 24 / 32. Kenar 16dp, kartlar arası 12dp.
- Köşe: kart 20dp, giriş alanı 16dp, alt panel 28dp.
- Yazı: başlık 24sp, bölüm 18sp, gövde 16sp, açıklama 12sp. Her metin kalın değildir.
- Dokunma hedefi en az 48dp. Sistem yazı ölçeğine uyulur; büyük yazıda yerleşim sarar veya 2×2'ye geçer, taşma olmaz.
- Düğme sırası: birincil dolu, ikincil tonlu/çerçeveli, üçüncül metin/simge. Bir grupta tek birincil.
- Altın (accent) açık ve sepya temada metin rengi olarak kullanılmaz; yalnız süs ve büyük yüzey.

## 3. Yazı tipleri
Google Sans Flex (arayüz), Amiri (Arapça metin), Amiri Quran (Kur'an ve Arapça kitaplar). Resmî tam dosyalar OFL lisans metniyle eklenir; referanstaki dosyalar alt kümedir. Arapça şekillendirme, sağdan sola ve karışık yön (BiDi) desteklenir; Türkçe arayüz yönü ile Arapça içerik yönü ayrıdır.

## 4. Simgeler ve alt çubuk
- Tek aile, çizgisel 24dp vektör, çizgi ~1.75–2dp, yuvarlak uç. Emoji yok. Aynı işlev her yerde aynı simge; farklı işlevler farklı.
- Alt çubuk: Araştır büyüteç, Kütüphane iki dik bir eğik kitap, Defterim not defteri, Ayarlar; seçilince dolu simge.
- Diğerleri: Defterim not defteri-kalem, Görünüm palet, Yönetim kaydırıcılar, Sistem nabız, Hakkında bilgi, Vird ses dalgası, Model işlemci, Kitap ekle dosya-artı, OCR taranmış metin, yedek veritabanı-ok, yer imi, filtre, geçmiş, hata.
- Alt çubuk: yüzen hap, 56dp (yalnız simge, K33; 12.12.2026 inceltildi), kenarlardan 12dp; 4 veya 5 eşit hücre; seçili hücrede opak kapsül, yatay kayarak geçer. Klavye, okuyucu ve tam ekran panellerde gizlenir. İçeriğin alt boşluğu çubuk yüksekliği + güvenli alandan büyüktür.
- Logo: `brand/` klasöründeki biçim korunur; açık/koyu sürümler oradadır.
- Vird logosu (K44): `brand/vird.svg` — 120×120 görünüm kutusu, V (çizgi 15, yuvarlak uç), iki gülen göz (yarıçap 5.5, çizgi 5.5) ve gülümseme (çizgi 4.5). Tek renk; uygulamada temanın ana rengiyle (`ic_vird.xml`).

## 5. Cam
- Gerçek arka plan bulanıklığı: **Haze** kütüphanesi (github.com/chrisbanes/haze), kararlı sürüm, sabit, lisans kayıtlı. Kararlı sürüm uygun değilse kullanıcıya sorulur.
- Başlangıç değerleri: bulanıklık 22dp (16–28), renk örtüsü saydamlığı açık 0.60 / koyu 0.72 / sepya 0.71, 1dp ince kenar, 6dp yumuşak gölge. Bu değerlerle en kötü arka planda bile ana metin 4.5:1 kontrastı korur.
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
- Renk: kitabın birincil ilim dalının `coverColor` değeri (`docs/05_ARAMA_MIM/veri/taxonomy.json`, 12 dal). Alt dal aynı rengi taşır.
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
- **Pil ısısı** (termometre ve derece) yalnız ağır iş sürerken o işin yanındadır: kitap taraması, kitap ekleme, Sor, Mana, Nuqta, karşılaştırma (Mim'in mesajlarında yoktur, K88), ilerleme bildirimi. 38°'ye kadar yeşil, 38–42° sarı, üstü kırmızı; renkle birlikte derece de yazar.
- Mim'in her yerdeki işareti mim harfidir (`mehaz_mim_harf`); Sor mim harfi taşımaz.

## 10. Onay süreci
Ekranlar önce uygulamanın içinde "Örnek" etiketli veriyle yapılır (Görev 1.3), kullanıcı telefonda onaylar. Onaylanan ekran görüntüleri görsel karşılaştırma (golden) testi olur. Ayrı bir "UI Lab" uygulaması yoktur.
