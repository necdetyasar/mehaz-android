# Me'haz Rehberi
Uygulamanın özellikleri, ekran ekran, sade dille (4.2.1). Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

## Kısaca Me'haz
Telefonunda çalışan bir İslami ilimler kütüphanesi. İnternete yalnız Şamile'den kitap indirirken ve yapay zekâ için bağlanır. Alt çubukta dört sekme vardır: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır'la açılır; Araştır'da iki kez geri kaydırınca çıkılır.

Araştır'ın iki kipi vardır: **Bul · Sor**. Sor ve okuyucudaki Tercüme en altta anlatılır.

## 1. Araştır
Kitaplarında kelime araması; Türkçe ve Arapça. Hareke ve ş/s gibi farklardan etkilenmez.
- **+** ile arama seçenekleri: *Tam ifade* ya da *Tüm kelimeler*; Dil (Hepsi · Türkçe · Arapça); kapsam (ilim dalı), müellif, eser.
- Sonuçlar ilim dalına göre dizilir, her kitap ayrı karttır; üç yer görünür, gerisi **Devamı**'ndadır. Pasaja dokununca kitap o sayfada, kelime boyalı açılır; geri dönünce sonuçlar yerindedir.
- Aynı eserin Arapçası ve Türkçesi varsa alt alta iki kart olur, önce Arapçası. Yanlış eşleşirse **Bilgileri düzenle**'den düzelt.
- Pasajın yanındaki simge onu Defterim › Pasajlar'a kaydeder. **N yeri kaydet** ekrandaki yerlerin hepsini kaydeder; **Geri al** onları siler.

## 2. Kütüphane
Kitapların raflarda.
- En üstte **"Kaldığın yerden devam et"**: son kitap, sayfası ve yüzde çubuğu.
- Her ilim dalı (Kur'an-ı Kerim, Tefsir, Hadis, Fıkıh… 12 ana dal, her birinin alt dalları) ayrı bir raf; yanında "Tümünü gör".
- **Kapaklar:** Bütün kitaplar aynı boy ve tasarımda (2:3). Rengi ilim dalından gelir; üzerinde eser adı, müellif, varsa cilt numarası yazar. Sen yalnız bilgileri girersin ya da önerilenleri onaylarsın; kapak kendiliğinden oluşur. Bilgiyi değiştirirsen kapak da değişir.
- Kapağa dokun: kitap kaldığın yerden açılır. Uzun bas: kitap bilgileri, düzenle, kaldır.
- Ara, filtrele (sıralama da Filtre'nin içinde).
- **Kitap ekle:** sağ üstteki yeşil **+** → Dosya, Klasör, Fotoğraf, Kamera ya da Şamile. Eklenirken üstte tek satır görünür; dokununca ayrıntısı açılır. PDF (metinli, taranmış, parolalı), EPUB, Word (DOCX), TXT, MD, OpenITI; fotoğraf ve kamera (her fotoğraf bir sayfa). Taranmış sayfa ve fotoğraf telefonda OCR ile okunur: Türkçe Tesseract, Arapça Waraqa; Nuqta modeli isteğe bağlıdır, kitap eklerken çalışmaz: kötü okunan sayfada **Kontrol et › Nuqta ile oku** ile yalnız o sayfayı okur, beğenirsen kaydedersin (dosyaları Ayarlar › Okuma'dan eklenir). Uzun OCR'ı **Duraklat**, sonra **Sürdür**; düğmeler ayrıntıdadır. Arapça PDF'in harfleri bozuksa uygulama birkaç örnek sayfayı OCR ile okuyup yazı tipini öğrenir; tutmazsa o yazılar OCR'a gider.
- **Bilgileri düzenle › Dil:** Türkçe · Arapça · Karma (Türkçe metinde çok Arapça varsa; Araştır'da iki dil süzgecinde de çıkar).
- **Birden çok kitap:** birkaç dosyayı birlikte seç; sırayla eklenir. WhatsApp ya da dosya yöneticisinden **Paylaş / Birlikte aç › Me'haz** ile de eklenir. Bitince bildirim gelir; uygulama kapanırsa iş yeniden açılınca kendiliğinden sürer.
- **Orijinal dosyalar:** eklediğin her dosyanın aslı uygulamada saklanır. PDF ve fotoğrafta okuyucudaki **Özgün sayfa**, öbürlerinde kitap bilgilerindeki **Özgün dosyayı aç**. Ayarlar › Depolama › **Orijinaller**'den silebilirsin; kitabın metni ve notların kalır. Yedeğe girmez.
- Orijinali olmayan (eski, yedekten dönen, silinmiş) kitapta aynı dosyayı yeniden seç; notlar kalır, dosya bağlanır.
- **Kontrol takibi:** kitap bilgilerinde "180/200 sayfa kontrol edildi"; **Sıradaki kontrol edilmemiş sayfa** ya da **En şüpheli sayfadan başla**.
- **Şamile:** sağ üstteki **+** → **Şamile**. 8.589 kitabın listesi uygulamanın içinde; Türkçe harfle de aranır ("mülteka", "ibni abidin"), dala göre süzülür, ada, vefat yılına ya da boya göre sıralanır. **İndir** de; kitap tarayıcı açılmadan iner ve rafa gelir. Bir dalı süzüp **Hepsini indir** diyebilirsin.
- **Kaldır / Geri yükle:** istemediğin kitabı kaldırırsın; notların ve özgün dosyası kalır. Rafların altındaki **Kaldırılanlar**'dan geri yüklersin.
- **Klasör:** içinde kitap dosyaları olan klasörü seç, hepsi sırayla eklenir.
- **Ciltler:** çok ciltli eser rafta tek kapaktır; dokununca ciltleri çıkar.
- **Metin dosyası olarak kaydet:** kitabın düzelttiğin metnini .txt olarak yazar.

## 3. Okuyucu
Eski `Kütüphane.html` okuyucunun birebir aynısı; aynı kod kullanılıyor.
- Üstte ve altta yüzen buzlu cam çubuklar; boş yere dokununca gizlenir.
- Üst: geri, kitap ve bölüm adı, kitapta ara, içindekiler, yer imi, **aA** (okuma ayarları).
- Alt: önceki/sonraki, sayfa kaydırıcısı, "sayfa / son" (dokununca sayfaya git).
- Kaydırarak sayfa çevirme; Arapça kitapta sağdan sola.
- **Okuma ayarları:** 5 tema (Otomatik, Kâğıt, Sepya, Gece, Siyah), Türkçe ve Arapça için ayrı yazı boyutu, satır aralığı, yazı kalınlığı, kenar boşluğu, hizalama, kaydırma yönü, kopyalarken kaynak ekleme, ekran açık kalsın.
- **Metin seçince:** sarı/yeşil/pembe vurgu (vurguya dokununca çöp kutusuyla kalkar), not, kaynaklı kopyala ("— Kitap adı, s. 45"), kaynağıyla başka uygulamaya paylaş.
- İçindekiler, dipnotlar, ilgili yazılar, kitapta arama ("3 / 17" ile eşleşmeler arası gezinme). Seçtiğin satırı **Başlık olarak ekle**; İçindekiler › **Düzenle** ile başlık adlandır, sil ya da gizle.
- **Tercüme:** Arapça kitapta sayfanın tercümesini açar (aşağıda).
- **İkinci kitap:** alttaki düğmeyle ikinci kitabı seç; metin üstte, şerhi altta açılır. Aradaki çizgiyi sürükle. Alttakinde **Üstteki bahse git** aynı başlığı bulur.
- OCR ile okunmuş sayfanın üstünde **OCR – kontrol edilmedi**; böyle sayfadan kopyaladığın metin ve Defterim kaydı da bu notu taşır.
- Kapatıp açınca aynı sayfadan devam.

## 4. Defterim ve Ayarlar
- **Etiket:** kaydın altındaki düğmeyle "namaz", "ders" gibi etiket ver; süzgeçten seç ya da aramaya #namaz yaz.
- **Defterim (alt çubukta kendi sekmesi):** Notlar, Vurgular, Yer İmleri, Pasajlar tek yerde; kitaba göre gruplu. Ara, sırala; dokununca tam yerine gider. Metin veya Markdown olarak dışa aktarabilirsin. Kitap silinse bile notların kalır.
- **Ayarlar:** Görünüm · Yapay zekâ, Arama, Okuma · Yedekleme, Depolama, Bakım · Hakkında. Her satırın sağında o anki durum yazar. Uygulama her zaman Araştır'la açılır.

## Gizlilik
Kitapların ve notların telefonunda durur. İnternete iki şeyde bağlanır: Şamile'den kitap indirirken ve yapay zekâ için. Tercüme ettiğin sayfa, Sor'a yazdığın soru ve kitaplarının sayfaları seçtiğin yapay zekâ şirketine gider. Notların, vurguların ve Defterim hiç gitmez.

---
## Yapay zekâ anahtarı
1. `aistudio.google.com/apikey` sayfasından ücretsiz anahtar al.
2. **Ayarlar › Yapay zekâ › Anahtar** kutusuna yapıştır, **Dene** de.

**Yedek:** Sağlayıcı'dan OpenRouter'ı seç, `openrouter.ai/keys` anahtarını da gir, sonra Sağlayıcı'yı yeniden Gemini yap. Gemini'nin hakkı bitince uygulama kendiliğinden OpenRouter'a geçer.

**Telefon modeli (isteğe bağlı):** ikisine de ulaşılamayınca çeviriyi telefon yapar.
1. **Model ekle**'ye bas, **Adresi kopyala** de; tarayıcıda açıp adı yazan dosyayı indir (5,1 GB; Wi-Fi iyi olur).
2. Yeniden **Model ekle › Dosya seç** de, inen dosyayı seç. Bir kez yapılır; sonra indirilen dosyayı silebilirsin.

İnternetteki modeller kadar iyi değildir ve yavaştır: Tercüme'de paragrafın altına toplu mana yazar, Sor'da sorunu Arapçaya çevirip arar, cevap yazmaz.

## Sor
Sorunu günlük dille yaz: "Burnum kanadı, abdestim gitti mi?" Kitaplarının hepsinde arar; Türkçe ve Arapça sayfalardan kısa cevap yazar. Cevap, dayandığı kitabın kartında yazar; dokununca o yer açılır. Yapay zekâya ulaşılamazsa yine bulunan yerleri gösterir. Kitaplarında yoksa "bulunamadı" der. Yapay zekâ yanılabilir; kaynağa dokun, kitaptan oku.

**Eski sorular:** Her soru cevabıyla telefonda durur. Aynısını yeniden sorarsan hemen, internetsiz açılır. Yazarken benzeyen eski soruların kutunun altında çıkar; dokun, cevabı açılsın. ✕ birini, **Hepsini sil** hepsini siler. Yeni kitap eklediysen **Yenile** de. **Paylaş** cevabı kitap adı ve sayfasıyla gönderir. Yedeğe de girer.

**Örnekler:** Uygulamayı her açışında, kitabın olan dallardan üç yeni örnek soru görürsün.

Kitap eklediğin anda aranır. Uygulama arka planda Sor'u iyileştirir, beklemen gerekmez; ilerlemesi **Ayarlar › Arama**'dadır, istersen durdurursun. Günde en çok 4.000 sayfa hazırlanır; ücretsiz hak azalırsa daha az.

## Tercüme
Arapça kitabı okurken alttaki **Tercüme** düğmesine bas: her ibarenin altına Türkçe kırık manası gelir. Çevrilen sayfa telefonda kalır, internetsiz de açılır. Manayı yapay zekâ yazar, yanılabilir; asıl olan Arapçasıdır.

Yalnız bir yerin manası için o yeri parmağınla seç, **Mana** de. Kaldırmak için aynı yeri seçip yeniden **Mana** de.
