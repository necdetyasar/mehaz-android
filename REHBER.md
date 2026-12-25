# Me'haz Rehberi
Uygulamanın özellikleri, ekran ekran, sade dille (3.0.0). Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

## Kısaca Me'haz
Telefonunda çalışan, internete hiç bağlanmayan bir İslami ilimler kütüphanesi. Alt çubukta dört sekme vardır: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır'la açılır; Araştır'da iki kez geri kaydırınca çıkılır.

Yapay zekâlı bölümler (Sor, Mim, Mana) en altta anlatılır.

## 1. Araştır
Kitaplarında kelime araması; Türkçe ve Arapça. Hareke ve ş/s gibi farklardan etkilenmez.
- **+** ile arama seçenekleri: *Tam ifade* ya da *Tüm kelimeler*; Dil (Hepsi · Türkçe · Arapça); kapsam (ilim dalı), müellif, eser.
- Sonuçlar ilim dalına göre dizilir. Pasaja dokununca kitap o sayfada, kelime boyalı açılır; geri dönünce sonuçlar yerindedir.
- Pasajın yanındaki simge onu Defterim › Pasajlar'a kaydeder. **N yeri kaydet** ekrandaki yerlerin hepsini kaydeder; **Geri al** onları siler.

## 2. Kütüphane
Kitapların raflarda.
- En üstte **"Kaldığın yerden devam et"**: son kitap, sayfası ve yüzde çubuğu.
- Her ilim dalı (Kur'an-ı Kerim, Tefsir, Hadis, Fıkıh… 12 ana dal, her birinin alt dalları) ayrı bir raf; yanında "Tümünü gör".
- **Kapaklar:** Bütün kitaplar aynı boy ve tasarımda (2:3). Rengi ilim dalından gelir; üzerinde eser adı, müellif, varsa cilt numarası yazar. Sen yalnız bilgileri girersin ya da önerilenleri onaylarsın; kapak kendiliğinden oluşur. Bilgiyi değiştirirsen kapak da değişir.
- Kapağa dokun: kitap kaldığın yerden açılır. Uzun bas: kitap bilgileri, düzenle, arşivle.
- Ara, filtrele (sıralama da Filtre'nin içinde).
- **Kitap ekle (3.0.0):** sağ üstteki yeşil **+** → Dosya, Fotoğraf ya da Kamera. Eklenirken üstte tek satır görünür; dokununca ayrıntısı açılır. PDF (metinli, taranmış, parolalı), EPUB, Word (DOCX), TXT, MD, OpenITI; fotoğraf ve kamera (her fotoğraf bir sayfa). Taranmış sayfa ve fotoğraf telefonda OCR ile okunur: Türkçe Tesseract, Arapça Waraqa; Nuqta modeli isteğe bağlıdır, kitap eklerken çalışmaz: kötü okunan sayfada **Kontrol et › Nuqta ile oku** ile yalnız o sayfayı okur, beğenirsen kaydedersin (dosyaları Ayarlar › Modeller'den eklenir). Uzun OCR'ı **Duraklat**, sonra **Sürdür**; düğmeler ayrıntıdadır. Arapça PDF'in harfleri bozuksa uygulama birkaç örnek sayfayı OCR ile okuyup yazı tipini öğrenir; tutmazsa o yazılar OCR'a gider.
- **Bilgileri düzenle › Dil:** Türkçe · Arapça · Karma (Türkçe metinde çok Arapça varsa; Araştır'da iki dil süzgecinde de çıkar).
- **Birden çok kitap (3.0.3):** birkaç dosyayı birlikte seç; sırayla eklenir. WhatsApp ya da dosya yöneticisinden **Paylaş / Birlikte aç › Me'haz** ile de eklenir. Bitince bildirim gelir; uygulama kapanırsa iş yeniden açılınca kendiliğinden sürer.
- **Orijinal dosyalar (3.0.3):** eklediğin her dosyanın aslı uygulamada saklanır. PDF ve fotoğrafta okuyucudaki **Özgün sayfa**, öbürlerinde kitap bilgilerindeki **Özgün dosyayı aç**. Ayarlar › Depolama › **Orijinaller**'den silebilirsin; kitabın metni ve notların kalır. Yedeğe girmez.
- Orijinali olmayan (eski, yedekten dönen, silinmiş) kitapta aynı dosyayı yeniden seç; notlar kalır, dosya bağlanır.
- **Kontrol takibi (3.0.3):** kitap bilgilerinde "180/200 sayfa kontrol edildi"; **Sıradaki kontrol edilmemiş sayfa** ya da **En şüpheli sayfadan başla**.
- **Şamile (3.8.0):** sağ üstteki **+** → **Şamile**. 8.589 kitabın listesi uygulamanın içinde; Türkçe harfle de aranır ("mülteka", "ibni abidin"), dala göre süzülür, ada, vefat yılına ya da boya göre sıralanır. Kitaba dokun, bilgisini gör, **İndir** de: dosyayı tarayıcın indirir. Sonra aynı sayfada **İnen dosyayı ekle** de. İnternet yalnız indirirken gerekir.
- **Metin dosyası olarak kaydet (3.0.3):** kitabın düzelttiğin metnini .txt olarak yazar.

## 3. Okuyucu
Eski `Kütüphane.html` okuyucunun birebir aynısı; aynı kod kullanılıyor.
- Üstte ve altta yüzen buzlu cam çubuklar; boş yere dokununca gizlenir.
- Üst: geri, kitap ve bölüm adı, kitapta ara, içindekiler, yer imi, **aA** (okuma ayarları).
- Alt: önceki/sonraki, sayfa kaydırıcısı, "sayfa / son" (dokununca sayfaya git).
- Kaydırarak sayfa çevirme; Arapça kitapta sağdan sola.
- **Okuma ayarları:** 5 tema (Otomatik, Kâğıt, Sepya, Gece, Siyah), Türkçe ve Arapça için ayrı yazı boyutu, satır aralığı, yazı kalınlığı, kenar boşluğu, hizalama, kaydırma yönü, kopyalarken kaynak ekleme, ekran açık kalsın.
- **Metin seçince:** sarı/yeşil/pembe vurgu (vurguya dokununca çöp kutusuyla kalkar), not, kaynaklı kopyala ("— Kitap adı, s. 45"), kaynağıyla başka uygulamaya paylaş (3.0.3).
- İçindekiler, dipnotlar, ilgili yazılar, kitapta arama ("3 / 17" ile eşleşmeler arası gezinme). 3.0.0: seçtiğin satırı **Başlık olarak ekle**; İçindekiler › **Düzenle** ile başlık adlandır, sil ya da gizle.
- **Dinle** (altta kulaklık): kitabın Türkçesini okur, Arapçayı atlar, sayfayı kendisi çevirir. Ses modeli ister. Uygulamadan çıkınca susar; dönünce oynat düğmesiyle kaldığı cümleden sürer. Arapça kitapta görünmez.
- **İkinci kitap (3.8.0):** alttaki düğmeyle ikinci kitabı seç; metin üstte, şerhi altta açılır. Aradaki çizgiyi sürükle. Alttakinde **Üstteki bahse git** aynı başlığı bulur.
- OCR ile okunmuş sayfanın üstünde **OCR – kontrol edilmedi**; böyle sayfadan kopyaladığın metin ve Defterim kaydı da bu notu taşır.
- Kapatıp açınca aynı sayfadan devam.

## 4. Defterim ve Ayarlar
- **Etiket:** kaydın altındaki düğmeyle "namaz", "ders" gibi etiket ver; süzgeçten seç ya da aramaya #namaz yaz.
- **Ana ekran aracı:** Ayarlar'da Görünüm sayfasından eklenir; bugünün ezberini ve kaldığın kitabı gösterir.
- **Defterim (alt çubukta kendi sekmesi):** Notlar, Vurgular, Yer İmleri, Pasajlar tek yerde; kitaba göre gruplu. Ara, sırala; dokununca tam yerine gider. Metin veya Markdown olarak dışa aktarabilirsin. Kitap silinse bile notların kalır.
- **Ayarlar:** Görünüm, Bildirimler · Modeller, Arama · Yedekleme, Depolama, Bakım · Hakkında. Her satırın sağında o anki durum yazar. Uygulama her zaman Araştır'la açılır.

## Gizlilik
İnternet izni yoktur. Kitapların ve notların yalnız telefonunda durur; buluta gitmez. Yedeği nereye alacağını sen seçersin.

---
## Bul, Sor, Mim (3.6.0)
Araştır'da **+** düğmesinde üç seçenek var. Mim ayrıca sağ üstteki yeşil düğmeden açılır:
- **Bul:** yazdığın kelimeyi arar (eskisi gibi).
- **Sor:** sorunu yazarsın, kitaplarında anlamca en yakın yerleri gösterir; Türkçe ve Arapça kitaplardan ayrı ayrı. Cevap yazmaz. Yazdığın kelime kitaplarında yoksa "bulunamadı" der (altta düğmeyle yine de en yakın yerleri açabilirsin). Yere dokununca kitap o sayfada, yeri boyalı açılır. **İlgili / İlgisiz** ile işaretleyebilirsin.
- **Mim** (eski adı Konuş): seninle dertleşen arkadaş (Dil modeli gerekir). Tek karakteri var: samimi, dürüst, kararlı. "Yumuşak ol" dersen sesini yumuşatır ama verdiğin sözü unutmaz.
  - Verdiğin sözü ve hedefini kendisi yazar; altında **Geri al** çıkar. Başka önemli şeylerde "Bunu hatırlayayım mı?" diye sorar. "Bunu hatırla: …" yazarsan sormadan yazar. Hepsi **Hafızam**'da (içinde kalp olan baş simgesi): düzeltir, siler ya da "Hepsini unut" dersin.
  - Dinî soruyu cevaplamaz, **Sor'da ara** düğmesini çıkarır.
  - Konuşmalar telefonda saklanır (saat simgesi); tek tek ya da toplu silinir. Hafızam yedeğe yalnız Yedekleme'de seçersen girer.
  - Söz verdiysen ("yarın çalışacağım") vakti geçince Mim'i açtığında "Yaptın mı?" diye sorar. Cevaplarına göre hangi yolun sana iyi geldiğini sayar (Hafızam › Bana iyi gelen).
  - Ezber defterini bilir: bugün ne kaldığını, neyin beklediğini ona sorabilirsin.
  - **Mikrofon:** bas, konuş, yeniden bas; söylediğin kutuya yazılır, düzeltip gönderirsin. Araştır'ın kutusunda da var. Ses saklanmaz.
  - **Dinle:** Mim'in cevabının altındaki hoparlör okur. **Sesli konuşma**da daireye dokunup konuşursun; susunca cevabı sesli gelir. Yeniden konuşmak için dokun.
  - Eski konuşmalarını hatırlar. Konuşmalar'da arama var. Söz bildirimi: Ayarlar › Bildirimler.
  - "Yâsîn 12'ye kadar ezberledim" gibi yazınca **Deftere işle** çıkar.
  - Mesaja uzun bas: **Düzenle**, **Kopyala**, **Sil**. Son cevabı ok simgesiyle yeniden yazdırırsın. Durdurduğun cevap **Devam et** ile kaldığı yerden sürer.
  - **İş yaptır (3.8.0):** "Sabah yediye ezber için uyandır", "Hidaye'nin 45. sayfasını aç", "Kitaplarımda sabırla ilgili yer bul", "Arapça çalışalım", "Ezberime bakayım". Kart çıkar; düğmeye basmadan hiçbir şey olmaz. Kurduğun hatırlatmalar Ayarlar'da **Bildirimler**'dedir.
  - Kilitlemek için **Ayarlar**'daki **Mim kilidi**'ni aç: Mim parmak iziyle açılır.

### Dersler
Mim'de **+ › Dersler**. On Arapça, yirmi İngilizce hazır ders ya da kendi sarf, nahiv kitabın. Anlatır, örnek verir, sana sorar; yazarak ya da konuşarak cevaplarsın. Kaldığın yerden sürer, yanlışların sonra yeniden sorulur; vakti gelenler listede **Tekrar** satırındadır. Harekeye yalnız yazınca bakılır.

### Ezber defteri
**Defterim**'in en üstünde. **+ Yeni ders ekle** ile sure ve ayet seç; ezberinde olanları "Ezberimde var" ile ekle. Mushaftan çalışıp satıra dokun, nasıl geçtiğini seç: ne zaman yeniden geleceğini defter hesaplar. Hatırlatma için sağ üstteki **Düzenim**'den "Bildirim gönder"i aç, saatleri seç (günde en çok 3).

**Benzeyen ayetler (3.8.0):** bölüme dokun; o bölümdeki ayetlerin mushafta karıştırılabilecek benzerleri alt alta çıkar, farklı kelimeler boyalıdır.

**Ezberimi dinle:** bölüme dokun, düğmeye bas, ezberden oku, **Bitir** de. Atladığın kelime kırmızı, farklı okuduğun altı çizili çıkar. Harekeye ve tecvide bakmaz, yanılabilir; son söz hocanındır. Önce modeli ekle: tarayıcıda `huggingface.co/Abdou/quran-asr-small/tree/main` sayfasından `model.int8.onnx` ve `tokens.txt` (36 MB) indir, **Ayarlar › Modeller › Ezber dinleme › Ekle**'de ikisini birlikte seç.

### Pil ve yedek
- **Hız testi (3.8.0):** Ayarlar › Modeller'de Dil modeline dokun; telefonunun saniyede kaç kelime yazdığını ölçer.
- **Ayarlar › Modeller › Pil tasarrufu:** Mim biraz yavaşlar, telefon daha az ısınır. Kitap taramasını **Ayarlar › Arama**'da "Yalnız şarjda" yapabilirsin.
- **Ayarlar › Yedekleme › Haftalık yedek:** bir klasör seç; haftada bir, uygulamayı açınca kendisi yedek alır, son dördünü saklar.

### İlk kurulum
1. Tarayıcıda `huggingface.co/ggml-org/embeddinggemma-300M-GGUF` sayfasından `embeddinggemma-300M-Q8_0.gguf` (334 MB) dosyasını indir.
2. **Ayarlar › Modeller › Anlam › Ekle** ile seç. İlgisiz sonuçlar için **Eleyici** bölümüne de `huggingface.co/Q-P1NG/multilingual-reranker-small-GGUF` sayfasındaki `multilingual-reranker-small-v1.2-Q8_0.gguf` (157 MB) dosyasını ekle.
3. **Ayarlar › Arama › Taranacaklar**'dan önce birkaç kitap seç; tarama bitince Sor'u dene. Sonra "Hepsi" yap, gece şarjda sürsün.
4. İstersen Arapça için `huggingface.co/litert-community/gemma-4-E4B-it-litert-lm` sayfasından `gemma-4-E4B-it.litertlm` (3,2 GB) dosyasını indirip **Dil** bölümüne ekle; telefonun grafik çipinde çalışır, olmazsa işlemciye döner. Eski GGUF dosyası da çalışır. Soruyu Arapçaya da çevirir; Arapça kitaplarda daha iyi bulur. Mana da bununla çalışır.

Eklenen dosya uygulamaya kopyalanır; indirdiğin kopyayı silebilirsin. Başka bir model denemek için onu da ekle, **Karşılaştır**'da aynı soruyu ikisine sor.

**Aktif / Pasif:** modelin yanındaki anahtarı kapatırsan model çalışmaz ve bellekten çıkar, dosyası uygulamada kalır. Anlam pasifken Sor ve tarama, Dil pasifken Mim ve Mana durur; Bul her zaman çalışır.

**Pil ısısı:** ağır iş sürerken yanında termometre ve derece görünür: yeşil rahat, sarı ılık, kırmızı sıcak. Kitap taraması ve kitap ekleme 38 derecede yavaşlar, 40'ta durup "Soğuyor" yazar, 37'ye inince kendisi sürer.

### Mana
Okurken Arapça bir yeri seç, çıkan çubukta **Mana**'ya dokun. Alttan açılan kartta **kırık mana** (ibare ibare) çıkar. **Durdur** dersen **Devam** ile kaldığı yerden sürer. Dil modeli gerekir. Arapça hep kitaptaki metindir; manayı model yazar, yanılabilir. Bir seferde birkaç cümle seç; uzun yer kısımlara bölünür; üstteki çubuk kaç kısmın bittiğini, sonunda "Tamamlandı"yı gösterir.

### Dinleme ve Ses modelleri
Ayarlar › Modeller'de **Ekle** indirme adresini gösterir:
- **Dinleme** (71 MB): `huggingface.co/mihuai/turkish-stt-66m-v2` sayfasındaki dört dosya; seçerken dördünü birlikte işaretle.
- **Ses** (129 MB) ve isteğe bağlı **Arapça dinleme** (475 MB): birer arşiv; açmadan olduğu gibi seç.

Sesi ekleyince aynı yerde **Mim'in sesi** çıkar: beş kadın, beş erkek sesi. Seçince kısa bir selam okur; beğenmezsen başkasını seç. Dersler de bu sesle okunur.

Ayetler yapay sesle okunmaz.
