# Me'haz Rehberi
Uygulamanın özellikleri, ekran ekran, sade dille (4.0.0). Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

## Kısaca Me'haz
Telefonunda çalışan bir İslami ilimler kütüphanesi. Me'haz internete bağlanmaz; yalnız kitap indirirken ve tercümede yanındaki **Me'haz Yardımcı** bağlanır. Alt çubukta dört sekme vardır: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır'la açılır; Araştır'da iki kez geri kaydırınca çıkılır.

Araştır'ın üç kipi vardır: **Bul · Sor · Tercüme**. Sor ve Tercüme en altta anlatılır.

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
- **Şamile:** sağ üstteki **+** → **Şamile**. 8.589 kitabın listesi uygulamanın içinde; Türkçe harfle de aranır ("mülteka", "ibni abidin"), dala göre süzülür, ada, vefat yılına ya da boya göre sıralanır. **İndir** de; kitap tarayıcı açılmadan iner ve rafa gelir. Bir dalı süzüp **Hepsini indir** diyebilirsin. (Me'haz Yardımcı kurulu olmalı.)
- **Kaldır / Geri yükle:** istemediğin kitabı kaldırırsın; notların ve özgün dosyası kalır. Rafların altındaki **Kaldırılanlar**'dan geri yüklersin.
- **Klasör:** içinde kitap dosyaları olan klasörü seç, hepsi sırayla eklenir.
- **Ciltler:** çok ciltli eser rafta tek kapaktır; dokununca ciltleri çıkar.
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
- **Türkçe:** Arapça kitapta sayfanın tercümesini açar (aşağıda).
- **İkinci kitap (3.8.0):** alttaki düğmeyle ikinci kitabı seç; metin üstte, şerhi altta açılır. Aradaki çizgiyi sürükle. Alttakinde **Üstteki bahse git** aynı başlığı bulur.
- OCR ile okunmuş sayfanın üstünde **OCR – kontrol edilmedi**; böyle sayfadan kopyaladığın metin ve Defterim kaydı da bu notu taşır.
- Kapatıp açınca aynı sayfadan devam.

## 4. Defterim ve Ayarlar
- **Etiket:** kaydın altındaki düğmeyle "namaz", "ders" gibi etiket ver; süzgeçten seç ya da aramaya #namaz yaz.
- **Defterim (alt çubukta kendi sekmesi):** Notlar, Vurgular, Yer İmleri, Pasajlar tek yerde; kitaba göre gruplu. Ara, sırala; dokununca tam yerine gider. Metin veya Markdown olarak dışa aktarabilirsin. Kitap silinse bile notların kalır.
- **Ayarlar:** Görünüm · Modeller, Arama, Tercüme · Yedekleme, Depolama, Bakım · Hakkında. Her satırın sağında o anki durum yazar. Uygulama her zaman Araştır'la açılır.

## Gizlilik
Me'haz'ın internet izni yoktur. Kitapların, notların ve soruların yalnız telefonunda durur. İki şeyde internete **Me'haz Yardımcı** çıkar: Şamile'den kitap indirirken ve tercüme isterken. Tercümede o sayfanın metni seçtiğin yapay zekâ şirketine gider; notların gitmez.

---
## Sor
Sorunu günlük dille yaz: "Burnum kanadı, abdestim gitti mi?" Kitaplarındaki ilgili yerleri gösterir; cevap yazmaz. Önce Türkçe soruyla arar, sonra soruyu Arapçaya çevirip kitapların başlıklarından doğru bölümü seçer ve sıralamayı yeniler. Kitaplarında yoksa "bulunamadı" der. Yanılabilir; yere dokun, kitaptan oku.

Üç model ister (Ayarlar › Modeller, internetsiz çalışır):
1. **Anlam:** `huggingface.co/ggml-org/embeddinggemma-300M-GGUF` → `embeddinggemma-300M-Q8_0.gguf` (334 MB)
2. **Eleyici:** `huggingface.co/Q-P1NG/multilingual-reranker-small-GGUF` → `multilingual-reranker-small-v1.2-Q8_0.gguf` (157 MB)
3. **Dil:** `huggingface.co/litert-community/gemma-4-E4B-it-litert-lm` → `gemma-4-E4B-it.litertlm` (3,2 GB)

Sonra **Ayarlar › Arama › Taranacaklar**'dan önce birkaç kitap seç; tarama bitince Sor'u dene. Sonra "Hepsi" yap, gece şarjda sürsün. Modelin yanındaki anahtar onu kapatır; dosyası kalır. Bul modelsiz de çalışır.

**Pil ısısı:** ağır iş sürerken termometre ve derece görünür. Tarama 38 derecede yavaşlar, 40'ta durup "Soğuyor" yazar, 37'ye inince kendisi sürer.

## Tercüme
1. **Me'haz Yardımcı** uygulamasını kur.
2. `aistudio.google.com/apikey` sayfasından anahtar al.
3. **Ayarlar › Tercüme › Anahtar** kutusuna yapıştır, **Dene** de.

Arapça kitapta **Türkçe** düğmesine bas ya da Araştır'da **Tercüme** kipinden kitabı seç. **Akıcı** düzgün Türkçe verir, **Kırık mana** ibare ibare. Çevrilen sayfa telefonda kalır, internetsiz de açılır. Başka şirketin anahtarını da deneyebilirsin: **Sağlayıcı**'dan seç. Tercümeyi yapay zekâ yazar, yanılabilir; asıl olan üstteki Arapçadır.
