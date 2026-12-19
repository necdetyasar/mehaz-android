# Me'haz Rehberi
Uygulamanın bütün özellikleri, ekran ekran, sade dille. Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

## Kısaca Me'haz
Telefonunda çalışan, internete hiç bağlanmayan bir İslami ilimler kütüphanesi. Üç parçadan oluşur:
- **Kütüphane ve okuyucu:** Kitaplarını eklersin, eski HTML okuyucunun birebir aynısıyla okursun.
- **Araştır (Mim):** Kitaplarında arama ve kaynaklı cevap tek ekranda. **+** menüsü: **Me'haz › Bul** (kelime ve anlam araması, model yazmaz) ve **Mim › Sor · Sohbet · Vird** (Sor: kütüphaneden alıntılı ve sayfalı cevap; Sohbet: genel konuşma, kaynak değil; Vird: sesli ezber eşlikçisi, v2.5).

Alt çubukta dört sekme vardır, yalnız simge: **Araştır · Kütüphane · Defterim · Ayarlar** (1.19.0, K60). Bütün ayarlar Ayarlar sekmesindedir; her ayar sayfasında sol üstteki yuvarlak ok ya da kenardan geri kaydırma bir önceki sayfaya döner. Araştır'da iki kez geri kaydırınca uygulamadan çıkılır.

## Sürümler (neyin ne zaman geleceği)
| Sürüm | Gelenler |
|---|---|
| v1.0 | Kitaplar, okuyucu, Lafız araması, Defterim, yedek |
| v1.5 | Hıfz sekmesi (plan, tekrar, ezber, hatırlatma) |
| v2.0 | Yapay zekâ: Hibrit ve Nakil arama, MİM |
| v2.5 | Vird: sesli sohbet, hafıza |
| v3.0 | PDF/TXT ekleme, taranmış kitaplar (OCR) |
| v3.5 | Ezber kontrolü (okumanı dinleyip hata gösterme) |

Henüz gelmemiş özellik ekranda görünmez; çalışmayan düğme olmaz.

---
## 1. Araştır (1.19.0, K59)
Uygulama bu ekranla açılır. Ortada Me'haz logosu, altta Claude'daki gibi bir yazma kutusu. Solda **+** ile ne yapacağını seçersin; kutunun altındaki haplar seçili kipi ve kapsamı gösterir.

**Bul (Me'haz):** Kitaplarda arama; model yazmaz, sohbet açmaz, geçmiş tutmaz.
- **Lafız:** Yazdığını harfiyen arar (Türkçe ve Arapça; hareke ve ş/s farkından etkilenmez). *Tam ifade* · *Tüm kelimeler*.
- **Hibrit:** Lafız + anlam araması ("sabır" yazınca "tahammül" geçen sayfa da gelir). Anlam modeli gerekir.
- **Kapsam ve süzgeç:** ilim dalı, müellif, eser, dil. Okuyucudaki *Kitapta ara* Bul'u yalnız o kitapla açar.
- Sonuçlar ilim dalına ve esere göre dizilir; pasaja dokununca kitap o sayfada, kelime boyalı açılır. Geri ile sonuçlara dönersin; yeni aramada ya da sekme değişince sonuçlar gider.

**Sor (Mim):** Kütüphanende arar, cevabı kaynak kartlarıyla verir (eser, müellif, sayfa, özgün metin; "Kitapta aç", "Künyeyle kopyala"). Bul ile aynı Kapsam ve Süzgeç'i kullanır. Kaynak bulamazsa uydurmaz. 1.20.0'dan beri iki dilli: dil modeli sorudan Türkçe ve Arapça arama terimleri çıkarır ("Aranan: …" satırında görünür, kaynak değildir), kütüphane iki dilde aranır, model ilgisiz pasajları eler, cevap Türkçe ve [n] atıflı yazılır. Kart yalnız kullanılan pasajlar; ötekiler kapalı "Diğer bulunan pasajlar"da. Aşamalar ekranda: Soru çözülüyor · Kütüphanede aranıyor · Pasajlar okunuyor · Yazıyor; Durdur her an çalışır. Dil modeli yoksa yalnız Türkçe kelimelerle aranır ve bu söylenir.

**1.22.0'dan beri Sor:** Model artık soruyu çözmeye uğraşmaz; kitaplarda kelime ve anlam araması birlikte yapılır, en uygun 3 pasaj seçilir, model yalnız cevabı yazar. Arapça kitaplar harekesiz dizinlenir (yeni kurulumda anlam dizini bir kez yeniden hazırlanır). Kartlarda üç düğme: **Kitapta aç · Künyeyle kopyala · Mana** (Mana: Arapça alıntının kelime kelime anlamı, sonunda aynı kartta **Tam mana** — düzgün Türkçe tercüme; ikisi de "Mim tercümesi · kaynak değil"). Mana satırındaki Arapça kelimeye dokununca **Lügat**: ilim dalı *Sözlük* olan kitaplarında o kelime aranır. **1.23.1:** Arapça kitaplar ayrıca aranır (sonuç satırında "en yakın Arapça 0,xx"); model kaynakta cevap bulamazsa "Mim kaynaklarda doğrudan cevap bulamadı" yazar; kartta cevabın dayandığı cümle görünür. Beklerken saniye sayacı görünür; cevap yazılırken bildirim çıkar, uygulamadan çıksan da iş sürer; geri dönünce sohbet açık gelir. Dil modeli olarak `.litertlm` dosyası eklersen model telefonun grafik işlemcisinde (GPU) çalışır, çok daha hızlıdır; olmazsa işlemcide çalışır.

**1.24.0'dan beri Sor:** Mim artık cevap yazmaz; yalnız kütüphanende bulduğu yerleri kart kart gösterir (en uygun olan üstte, Türkçe ve Arapça; ötekiler "Diğer bulunan pasajlar"da). Kart düğmeleri: **Aç** (kitap o sayfada açılır, alıntı renkli işaretlidir ve ekran oraya kayar) · **Kaynakla kopyala** (alıntı + müellif, eser, cilt, baskı, sayfa) · **Defterim'e kaydet** (Defterim › Pasajlar) · **Mana** (yalnız Arapçada; kelime grubu kelime grubu kırık mana, "Mim tercümesi · kaynak değil"). Daha iyi Arapça tercüme için Ayarlar › Kurulum › Model ekle ile bir tercüme modeli (ör. TranslateGemma 4B) ekleyip ⋯ menüsünden **Mana için kullan** de. Okuyucuda Arapça bir yeri seçince çubukta **Mana** çıkar. Kitap › Düzenle'de **Baskı** ve **Şerh ettiği kitap** girilebilir; o zaman kartta **Metni aç / Şerhini aç** görünür. Yazarak istek türleri: **Tahric: <ayet/hadis>** (hangi kitaplarda, sayfasıyla), **… görüşleri** ya da **Karşılaştır: …** (her eserden bir pasaj), **Konu taraması: …** (kitap kitap), **… nedir / Istılah: …** (önce tarif pasajları).

**Sohbet (Mim):** Genel konuşma; cevaplar "Kütüphane kaynağı değil" etiketlidir.

**Vird (Mim):** Sesli eşlikçi; v2.5'te gelir.

Sol üstteki menü: Yeni sohbet, Son sohbetler, sohbetlerde arama. Sohbetler yalnız telefonda durur.

## 3. Hıfz
Hafızlık bölümü. Yapay zekâ olmadan da tam çalışır. Üstte dört bölüm: **Bugün · Ezber · Gelişim · Hafızam.**

**Kurulum (ilk açılış):** Ne kadar ezberin var, günde kaç dakika ayırabilirsin, hocanın düzeni ne (günlük yeni ders miktarı, eski tekrar dönüşü). Kur'an metnini (Tanzil) ve istediğin kârinin tilavet seslerini telefondan seçersin.

**Bugün:** Günün planı. Tek büyük düğme: "2 dakikayla başla". Altında bugünkü görevler:
- **Yeni Ders** — bugün ezberleyeceğin yer.
- **Yakın Tekrar** — son iki haftada ezberlediklerin.
- **Eski Tekrar** — eski ezberin sırayla tekrarı.
Kaçırdığın günler için üst üste bildirim gelmez; plan sakince yeniden düzenlenir.

**Ezber:** Ayetler büyük ve okunaklı (Amiri Quran). Ayetleri gizleyip ilk kelime ipucuyla ezberden okuyabilirsin. Tilavet oynatıcı:
- Her ayeti 1, 3, 5, 7 veya 10 kez tekrar,
- İki ayet arasını döngüye alma (A–B),
- Ayetler arası duraklama, hız.
Ekran kapansa da ses devam eder. Bölüm bitince kendini değerlendirirsin: **Tekrar · Zor · İyi · Kolay** (bitiremediysen *Yarım kaldı*). Uygulama buna göre o bölümü ne zaman tekrar önüne getireceğini hesaplar (FSRS). Yanlış bastıysan geri alırsın.

**Gelişim:** Son 7 ve 30 gün, ezber haritası (cüz ve sure), zorlandığın yerler. Veri azsa "Henüz yeterli veri yok" der; uydurma grafik yok.

**Hatırlatmalar:** Sen açarsan gelir. Sessiz saatlerde (varsayılan 22:00–07:00) gelmez, günde en çok 3 kez, aralarında en az yarım saat. Ertele (10/30 dk), bugün durdur veya tamamen kapat. Kilit ekranında kişisel bilgi görünmez.

**Hafızam:** Vird'in senin hakkında hatırladıkları. Her birinin ne zaman ve nereden geldiğini görür, düzeltir ya da silersin. (v2.5)

## 4. Vird
Hıfz yolculuğunda yanındaki ses. (v2.5) Hıfz ekranının sağ üstündeki düğmeyle veya telefonda uygulama simgesine uzun basarak açılır.
- **Sesli konuşma:** Düğmeye basıp konuşursun, Vird yazıya çevirir (düzeltebilirsin), cevaplar ve istersen sesli okur. Konuşurken araya girebilirsin. Her şey telefonda olur; birkaç saniye sürebilir.
- **Motivasyon:** "Planladığımız vakit geldi, iki dakikayla başlayalım mı?" gibi kısa, suçlamayan sözler. Seni ve hedeflerini hatırlar.
- **Tekrar yardımı:** Hangi bölümün zayıf olduğunu, bugün neye öncelik vermen gerektiğini söyler.
- **Sohbet:** Canın sıkıldığında konuşabilirsin. Bir dostun ya da hocanın yerini tutmaz; bunu bilir ve gerektiğinde söyler.
- **Dinî soru:** Vird cevap uydurmaz. Soruyu Mim › Sor'a gönderir, kaynaklı cevabı gösterir ve sesli okur.
- **Ayetler:** Ayetler yapay sesle okunmaz; senin eklediğin kârinin sesiyle çalınır.
- **Haftalık muhasebe:** Haftada bir, istediğin zaman, son haftanı özetler ve tek küçük öneri yapar (ör. "Akşam oturumların daha verimli, saati değiştirelim mi?"). Kabul etmezsen bir şey değişmez.
- **Hafıza:** Varsayılan kapalıdır. Açarsan Vird tercihlerini ve verdiğin sözleri hatırlar ("yarın Mülk'ü bitireceğim"). Konuşmadan bir şey öğrenmek isterse önce "Hatırlayayım mı?" diye sorar. Sağlık, ibadet veya duygu hakkında kendiliğinden bir şey kaydetmez.
- Mikrofon yalnız sen bastığında açılır; açıkken ekranda görünür.

## 5. Kütüphane
Kitapların raflarda.
- En üstte **"Kaldığın yerden devam et"**: son kitap, sayfası ve yüzde çubuğu.
- Her ilim dalı (Kur'an-ı Kerim, Tefsir, Hadis, Fıkıh… 12 ana dal, her birinin alt dalları) ayrı bir raf; yanında "Tümünü gör".
- **Kapaklar:** Bütün kitaplar aynı boy ve tasarımda (2:3). Rengi ilim dalından gelir; üzerinde eser adı, müellif, varsa cilt numarası yazar. Sen yalnız bilgileri girersin ya da önerilenleri onaylarsın; kapak kendiliğinden oluşur. Bilgiyi değiştirirsen kapak da değişir.
- Kapağa dokun: kitap kaldığın yerden açılır. Uzun bas: kitap bilgileri, düzenle, arşivle.
- Ara, filtrele, sırala.

## 6. Okuyucu
Eski `Kütüphane.html` okuyucunun birebir aynısı; aynı kod kullanılıyor.
- Üstte ve altta yüzen buzlu cam çubuklar; boş yere dokununca gizlenir.
- Üst: geri, kitap ve bölüm adı, kitapta ara, içindekiler, yer imi, **aA** (okuma ayarları).
- Alt: önceki/sonraki, sayfa kaydırıcısı, "sayfa / son" (dokununca sayfaya git).
- Kaydırarak sayfa çevirme; Arapça kitapta sağdan sola.
- **Okuma ayarları:** 5 tema (Otomatik, Kâğıt, Sepya, Gece, Siyah), Türkçe ve Arapça için ayrı yazı boyutu, satır aralığı, yazı kalınlığı, kenar boşluğu, hizalama, kaydırma yönü, kopyalarken kaynak ekleme, ekran açık kalsın.
- **Metin seçince:** sarı/yeşil/pembe vurgu, not, kaynaklı kopyala ("— Kitap adı, s. 45"); v2.0'dan sonra "MİM'e sor".
- İçindekiler, dipnotlar, ilgili yazılar, kitapta arama ("3 / 17" ile eşleşmeler arası gezinme).
- Kapatıp açınca aynı sayfadan devam.

## 7. Defterim ve Ayarlar
- **Defterim (alt çubukta kendi sekmesi):** Notlar, Vurgular, Yer İmleri, Pasajlar tek yerde; kitaba göre gruplu. Ara, sırala; dokununca tam yerine gider. Metin veya Markdown olarak dışa aktarabilirsin. Kitap silinse bile notların kalır.
- **Ayarlar (2.2.0):** Görünüm (tema, cam efekti, yazı boyutu, hareketi azalt) · Kütüphane (kitap ekle, arşiv, içe aktarma önizlemesi, arama dizini) · Veriler (boyut, yedekleme ve geri yükleme, temizlik, sistem bakımı) · Hakkında (sürüm, lisanslar, teknik bilgiler, gizlilik). Uygulama her zaman Araştır'la açılır; ilk açılış ekranı yok.
- **Kurulum** — yapılacak işler tek sayfada, sırayla:
  1. *Modeller* — tek "Model ekle" düğmesi; dosyanın dil modeli mi anlam modeli mi olduğunu uygulama kendisi anlar. Her modelin yanındaki "⋯": Etkinleştir · Test et · Özeti doğrula · Ayrıntı · Sil. Sığmayan modeli yüklemez, sebebini rakamlarla söyler.
  2. *Kitaplar* — Kitap ekle (Kütüphane.html), Arşiv; PDF/TXT ve taranmış PDF önizleme (v3.0). Kitap silmek için Kütüphane'de kapağa uzun bas › "Kitabı sil".
  3. *Dizinler* — kelime dizini (Lafız) ve anlam dizini (Hibrit, Sor) ince çubuklarla. Kitap ya da model ekleyince dizin kendiliğinden başlamaz; **Başlat**'a basınca arka planda (bildirimle) hazırlanır. Anlam dizinini Durdur/Sürdür; "önce dizinlenecek kitaplar".
- **Mim ve Vird** — Açılış kipi, Katı mod, performans profili, modeli bellekte tutma; Vird'in ezber defteri, hatırlatmaları, Hafızam.
- **Görünüm:** Uygulama teması (açık, koyu, sepya, sistem), yazı büyüklüğü, cam efektini kapatma, hareketleri azaltma.
- **Yedek ve gizlilik:** Kişisel ya da Tam yedek al, yedekten geri yükle (önce ne olacağını gösterir, mevcut veriyi önce yedekler); internet yok, klavye ve kopyalama önlemleri.
- **Sistem:** Sağlık (menüde gerçek sorun varsa "N sorun"), Telefon (bellek, depolama, pil), Veritabanı denetimi, Depolama, Temizlik, Kayıtlar, Araçlar › Model denemesi. Onaylamadan hiçbir şey yapmaz; kişisel verine dokunmaz.
- **Hakkında:** Sürüm, kullanılan bütün açık kaynak bileşenlerin ve modellerin lisansları, Tanzil bildirimi, gizlilik.

## Yapay zekâ modelleri (v2.0 ve sonrası)
Uygulamanın içinde model gelmez; dosyalarını sen telefona indirip Model Merkezi'nden eklersin. Plandaki adaylar (telefonda denenip en iyisi seçilecek):
| İş | Model |
|---|---|
| MİM ve Vird'in beyni | Gemma 4 E4B veya Qwen3.5 4B |
| Anlam araması ve Vird'in hafızası | EmbeddingGemma |
| Türkçe dinleme | seda-v0.2-tiny veya Türkçe Whisper |
| Türkçe konuşma | Zerre, Okur veya seda-tts (sen dinleyip seçersin) |
| Ezber kontrolü | FastConformer-Quran veya Tilawi |
Telefonun RAM'i büyüdükçe daha büyük model kullanılabilir; kod değişmez.

## Gizlilik
İnternet izni yoktur. Kitapların, notların, sohbetlerin, Vird'in hafızası ve modeller yalnız telefonunda durur; buluta gitmez. Yedeği nereye alacağını sen seçersin.

## Senden beklenenler
| Ne zaman | Ne |
|---|---|
| Görev 0.2 | İmza anahtarını GitHub'a ekleme (adım adım anlatılacak) ve iki yere yedekleme |
| Görev 1.3 | Ekran tasarımını beğenip onaylama |
| Görev 2.2 | Kütüphane.html dosyasını telefonda seçme |
| Görev 5.1–5.3 | Tanzil Kur'an metni, tilavet sesleri, hocanın düzeni |
| Görev 5.6 | Motivasyon metinlerini okuyup onaylama |
| Görev 6.1 | İki model dosyasını indirip verme |
| Görev 7.5 | Ses adaylarını dinleyip seçme |
| Görev 10.2 | Ezber kontrolünü hocanla deneme |
