# Me'haz Rehberi
Uygulamanın özellikleri, ekran ekran, sade dille (4.3.2). Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

Me'haz telefonunda çalışan bir İslami ilimler kütüphanesidir. Alt çubukta dört sekme vardır: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır'la açılır; orada iki kez geri kaydırınca çıkılır. Simgesine uzun basınca **Bul · Sor · Son kitap** kısayolları çıkar.

## 1. Araştır
### Bul
Kitaplarında kelime araması; internetsiz. Hareke ve ş/s gibi farklardan etkilenmez.
- **+**: *Tam ifade* ya da *Tüm kelimeler*; dil; ilim dalı, müellif, eser.
- Sonuçlar ilim dalına göre dizilir, her kitap ayrı karttır; üç yer görünür, gerisi **Devamı**'ndadır. Dokununca kitap o sayfada, kelime boyalı açılır.
- Aynı eserin Arapçası ve Türkçesi alt alta iki karttır. Yanlış eşleşirse kitabın bilgilerinden düzelt.
- Yandaki simge yeri Defterim'e kaydeder; **N yeri kaydet** hepsini kaydeder.
- Başka bir uygulamada yazı seçip **Me'haz'da ara** dersen burada aranır.

### Sor
Sorunu günlük dille yaz: "Burnum kanadı, abdestim gitti mi?" Kitaplarının hepsinde arar; kısa cevap yazar. Her cümle, dayandığı kitabın kartındadır; dokununca o yer açılır. Kitaplarında yoksa "bulunamadı" der. Yapay zekâ yanılabilir; kitaptan oku.
- **Devam sorusu:** "Peki seferî olan?" gibi, öncekini hatırlayarak sor.
- **Paylaş** cevabı kitap adı ve sayfasıyla gönderir. **Yenile** yeniden sorar.
- **Eski sorular** telefonda durur; aynısını sorarsan hemen, internetsiz açılır. ✕ birini siler.
- Yapay zekâya ulaşılamazsa yine bulunan yerleri gösterir.

## 2. Kütüphane
- En üstte kaldığın kitap. Altında ilim dallarına göre raflar (13 dal; sonuncusu Kürtçe Eserler).
- Kapağa dokun: kaldığın yerden açılır. Uzun bas: düzenle, arşivle, künyeyi kopyala, orijinal dosya, bilgi, sil.
- **Kitap ekle (+):** Dosya, Klasör, Fotoğraf, Kamera, **Hugging Face**, **Şamile**. PDF (taranmış ve parolalı da), EPUB, Word, TXT, MD, HTML, OpenITI. WhatsApp'tan Paylaş ile de eklenir.
- Taranmış sayfayı telefon okur (OCR). Uzun iş durur ve sürer; uygulama kapansa da kaldığı yerden devam eder.
- **Hugging Face:** kendi kitap deponun listesi. Klasörü aç, kitaba dokun, insin. Yeni kitabı depoya koyunca burada kendiliğinden görünür.
- **Şamile:** 8.589 kitap; Türkçe harfle de aranır ("mülteka").
- **Eksik kitaplar:** yedekten döndükten sonra dosyası olmayan kitaplar burada durur. **Hepsini indir** de; kaldığın yer, notların yerine oturur.
- Çok ciltli eser tek kapaktır. Kaldırdığın kitabın notları kalır; **Kaldırılanlar**'dan geri yüklenir.

## 3. Okuyucu
- Boş yere dokununca çubuklar gizlenir. Kaydırarak sayfa çevrilir; Arapça kitapta sağdan sola.
- **aA:** tema, yazı boyutu, satır aralığı, kenar boşluğu ve ötekiler.
- **Renklendirdiğini geri al:** renkli yere dokun, çöp kutusuna bas; ya da renkli yeri seç, baştaki çöp kutusuna bas. Notlu olsa da kalkar.
- **Yazı seçince:** vurgu, not, kaynaklı kopyala, paylaş, başlık olarak ekle; Arapçada **Mana**.
- **Tercüme:** her ibarenin altına Türkçe kırık manası gelir. Çevrilen sayfa telefonda kalır. Manayı yapay zekâ yazar, yanılabilir.
- **İkinci kitap:** metin üstte, şerhi altta. **Üstteki bahse git** aynı başlığı bulur.
- **Özgün sayfa · Kontrol et:** taranmış sayfanın aslını görür, yazısını düzeltirsin. Kontrol edilmemiş sayfada "OCR – kontrol edilmedi" yazar.

## 4. Defterim
Notlar, vurgular, yer imleri, pasajlar. Ara, sırala, etiket ver; dokununca tam yerine gider. Kitap silinse bile kayıtların kalır.
Sağ üstteki menü: süzgeç, **dışa aktar**, sil. Word dosyasının sonunda kaynakça olur; metin ve Markdown da vardır.

## 5. Ayarlar
Beş satırdır. Bir sorun varsa en üstte kırmızı yazar.
- **Görünüm:** tema, yazı tipi ve boyutu, cam, hareket.
- **Yapay zekâ:** **Sağlayıcı ekle** de, birini seç, anahtarını gir. Eklediğin burada satır olur; yanındaki düğme açar kapatır. O an kullanılanın yanında **Etkin** yazar; hakkı bitince sıradakine kendiliğinden geçer. Ücretlilerde **Günlük sınır** vardır. En az bir anahtar gerekir; Gemini ücretsizdir.
  - **Telefon modeli:** internet ya da hak yokken çeviriyi telefon yapar. **Model bul** de, Önerilen'i indir. Listede yalnız telefonunda çalışacak olanlar vardır. İnternettekiler kadar iyi değildir, Sor'da cevap yazmaz.
  - **İyileştirme:** Sor'un daha iyi bulması için kitaplar arka planda taranır; ilerlemesi buradadır.
- **Kitaplar:** **Hugging Face** bağlantısı (**Anahtar oluştur** siteyi açar; türünü **Read** seç, çıkan anahtarı **Anahtar**'a yapıştır), yazı tanıma, kelime dizini, **Yalnız Wi-Fi**.
- **Veriler:** yedekleme, kaplanan yer, orijinaller, temizlik. Yedek *Kişisel* (notlar, ayarlar, kitap listesi) ya da *Tam* (kitaplar ve orijinal dosyalar da). **Haftalık** seçtiğin klasöre kendiliğinden yazar.
- **Hakkında:** bakım, gizlilik, lisanslar.

## Gizlilik
Notların, vurguların ve Defterim telefondan çıkmaz. Tercüme ettiğin sayfa, Sor'a yazdığın soru ve kitap sayfaları anahtarını girdiğin yapay zekâ şirketine gider. Kitap depondan yalnız okunur. Anahtarların şifreli durur, yedeğe girmez.
