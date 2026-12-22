# Me'haz Rehberi
Uygulamanın özellikleri, ekran ekran, sade dille (3.0.0). Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

## Kısaca Me'haz
Telefonunda çalışan, internete hiç bağlanmayan bir İslami ilimler kütüphanesi. Alt çubukta dört sekme vardır: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır'la açılır; Araştır'da iki kez geri kaydırınca çıkılır.

3.1.0 ile **Mim › Sor** geldi (en alttaki bölüm).

## 1. Araştır
Kitaplarında kelime araması; Türkçe ve Arapça. Hareke ve ş/s gibi farklardan etkilenmez.
- **+** ile arama seçenekleri: *Tam ifade* ya da *Tüm kelimeler*; Dil (Hepsi · Türkçe · Arapça); kapsam (ilim dalı), müellif, eser.
- Sonuçlar ilim dalına göre dizilir. Pasaja dokununca kitap o sayfada, kelime boyalı açılır; geri dönünce sonuçlar yerindedir.
- Pasajın yanındaki simge onu Defterim › Pasajlar'a kaydeder.

## 2. Kütüphane
Kitapların raflarda.
- En üstte **"Kaldığın yerden devam et"**: son kitap, sayfası ve yüzde çubuğu.
- Her ilim dalı (Kur'an-ı Kerim, Tefsir, Hadis, Fıkıh… 12 ana dal, her birinin alt dalları) ayrı bir raf; yanında "Tümünü gör".
- **Kapaklar:** Bütün kitaplar aynı boy ve tasarımda (2:3). Rengi ilim dalından gelir; üzerinde eser adı, müellif, varsa cilt numarası yazar. Sen yalnız bilgileri girersin ya da önerilenleri onaylarsın; kapak kendiliğinden oluşur. Bilgiyi değiştirirsen kapak da değişir.
- Kapağa dokun: kitap kaldığın yerden açılır. Uzun bas: kitap bilgileri, düzenle, arşivle.
- Ara, filtrele, sırala.
- **Kitap ekle (3.0.0):** Ayarlar › Kütüphane › İçe aktarma. PDF (metinli, taranmış, parolalı), EPUB, Word (DOCX), TXT, MD, OpenITI; **Fotoğraflardan** ya da **Kamerayla çek** (her fotoğraf bir sayfa). Taranmış sayfa ve fotoğraf telefonda OCR ile okunur: Türkçe Tesseract, Arapça Waraqa; Nuqta modeli isteğe bağlıdır, kitap eklerken çalışmaz: kötü okunan sayfada **Kontrol et › Nuqta ile yeniden oku** ile yalnız o sayfayı okur, beğenirsen kaydedersin (dosyaları Ayarlar › Kütüphane › OCR'dan eklenir). Uzun OCR'ı **Duraklat**, sonra **Sürdür**; düğmeler dosya kartının altındadır. Arapça PDF'in harfleri bozuksa uygulama birkaç örnek sayfayı OCR ile okuyup yazı tipini öğrenir; tutmazsa o yazılar OCR'a gider.
- **Bilgileri düzenle › Dil:** Türkçe · Arapça · Karma (Türkçe metinde çok Arapça varsa; Araştır'da iki dil süzgecinde de çıkar).
- **Birden çok kitap (3.0.3):** birkaç dosyayı birlikte seç; sırayla eklenir. WhatsApp ya da dosya yöneticisinden **Paylaş / Birlikte aç › Me'haz** ile de eklenir. Bitince bildirim gelir; uygulama kapanırsa iş "Duraklatıldı" olarak bekler.
- **Orijinal dosyalar (3.0.3):** eklediğin her dosyanın aslı uygulamada saklanır. PDF ve fotoğrafta okuyucudaki **Özgün sayfa**, öbürlerinde kitap bilgilerindeki **Özgün dosyayı aç**. Ayarlar › Kütüphane › **Orijinal dosyalar**'dan silebilirsin; kitabın metni ve notların kalır. Yedeğe girmez.
- Orijinali olmayan (eski, yedekten dönen, silinmiş) kitapta aynı dosyayı yeniden seç; notlar kalır, dosya bağlanır.
- **Kontrol takibi (3.0.3):** kitap bilgilerinde "180/200 sayfa kontrol edildi"; **Sıradaki kontrol edilmemiş sayfa** ya da **En şüpheli sayfadan başla**.
- **Metin dosyası olarak kaydet (3.0.3):** kitabın düzelttiğin metnini .txt olarak yazar.

## 3. Okuyucu
Eski `Kütüphane.html` okuyucunun birebir aynısı; aynı kod kullanılıyor.
- Üstte ve altta yüzen buzlu cam çubuklar; boş yere dokununca gizlenir.
- Üst: geri, kitap ve bölüm adı, kitapta ara, içindekiler, yer imi, **aA** (okuma ayarları).
- Alt: önceki/sonraki, sayfa kaydırıcısı, "sayfa / son" (dokununca sayfaya git).
- Kaydırarak sayfa çevirme; Arapça kitapta sağdan sola.
- **Okuma ayarları:** 5 tema (Otomatik, Kâğıt, Sepya, Gece, Siyah), Türkçe ve Arapça için ayrı yazı boyutu, satır aralığı, yazı kalınlığı, kenar boşluğu, hizalama, kaydırma yönü, kopyalarken kaynak ekleme, ekran açık kalsın.
- **Metin seçince:** sarı/yeşil/pembe vurgu, not, kaynaklı kopyala ("— Kitap adı, s. 45"), kaynağıyla başka uygulamaya paylaş (3.0.3).
- İçindekiler, dipnotlar, ilgili yazılar, kitapta arama ("3 / 17" ile eşleşmeler arası gezinme). 3.0.0: seçtiğin satırı **Başlık olarak ekle**; İçindekiler › **Düzenle** ile başlık adlandır, sil ya da gizle.
- OCR ile okunmuş sayfanın üstünde **OCR – kontrol edilmedi**; böyle sayfadan kopyaladığın metin ve Defterim kaydı da bu notu taşır.
- Kapatıp açınca aynı sayfadan devam.

## 4. Defterim ve Ayarlar
- **Defterim (alt çubukta kendi sekmesi):** Notlar, Vurgular, Yer İmleri, Pasajlar tek yerde; kitaba göre gruplu. Ara, sırala; dokununca tam yerine gider. Metin veya Markdown olarak dışa aktarabilirsin. Kitap silinse bile notların kalır.
- **Ayarlar (2.2.0):** Görünüm (tema, cam efekti, yazı boyutu, hareketi azalt) · Kütüphane (kitap ekle, arşiv, içe aktarma, orijinal dosyalar, OCR, arama dizini) · Veriler (boyut, yedekleme ve geri yükleme, temizlik, sistem bakımı, hatalar ve kayıtlar) · Hakkında (sürüm, lisanslar, teknik bilgiler, gizlilik). Uygulama her zaman Araştır'la açılır; ilk açılış ekranı yok.

## Gizlilik
İnternet izni yoktur. Kitapların ve notların yalnız telefonunda durur; buluta gitmez. Yedeği nereye alacağını sen seçersin.

---
## Mim (3.2.0)
Araştır'da **+** düğmesinde üç seçenek var:
- **Bul:** yazdığın kelimeyi arar (eskisi gibi).
- **Sor:** sorunu yazarsın, kitaplarında anlamca en yakın yerleri gösterir; Türkçe ve Arapça kitaplardan ayrı ayrı. Cevap yazmaz. Yazdığın kelime kitaplarında yoksa "bulunamadı" der (altta düğmeyle yine de en yakın yerleri açabilirsin). Yere dokununca kitap o sayfada, yeri boyalı açılır. **İlgili / İlgisiz** ile işaretleyebilirsin.
- **Konuş:** seninle dertleşen arkadaş (Dil modeli gerekir). Üstten tonunu seçersin: Yumuşak, Dengeli, Sert; "bana sert ol" diye de yazabilirsin.
  - Söylediğin önemli bir şeyi "Bunu hatırlayayım mı?" diye sorar; **Hatırla** demezsen yazmaz. "Bunu hatırla: …" yazarsan sormadan yazar. Hepsi **Hafızam**'da (defter simgesi): düzeltir, siler ya da "Hepsini unut" dersin.
  - Dinî soruyu cevaplamaz, **Sor'da ara** düğmesini çıkarır.
  - Konuşmalar telefonda saklanır (saat simgesi); tek tek ya da toplu silinir. Hafızam yedeğe yalnız Yedekleme'de seçersen girer.
  - Söz verdiysen ("yarın çalışacağım") vakti geçince Konuş'u açtığında "Yaptın mı?" diye sorar. Bildirim göndermez.

### İlk kurulum
1. Tarayıcıda `huggingface.co/ggml-org/embeddinggemma-300M-GGUF` sayfasından `embeddinggemma-300M-Q8_0.gguf` (334 MB) dosyasını indir.
2. **Ayarlar › Mim › Anlam › Model ekle** ile seç.
3. **Taranacak kitaplar**'dan önce birkaç kitap seç; tarama bitince Sor'u dene. Sonra "Hepsi" yap, gece şarjda sürsün.
4. İstersen Arapça için `huggingface.co/ggml-org/gemma-4-E4B-it-GGUF` sayfasından `gemma-4-E4B-it-Q4_0.gguf` (4,6 GB) dosyasını indirip **Dil** bölümüne ekle. Soruyu Arapçaya da çevirir; Arapça kitaplarda daha iyi bulur. Mana da bununla çalışır.

Eklenen dosya uygulamaya kopyalanır; indirdiğin kopyayı silebilirsin. Başka bir model denemek için onu da ekle, **Modelleri karşılaştır**'da aynı soruyu ikisine sor.

### Mana
Okurken Arapça bir yeri seç, çıkan çubukta **Mana**'ya dokun. Alttan açılan kartta **kırık mana** (ibare ibare) ve altında **toplu mana**, en altta kitaplarındaki yakın yerler çıkar. Dil modeli gerekir. Arapça hep kitaptaki metindir; manayı model yazar, yanılabilir. Bir seferde birkaç cümle seç; uzun yer kısımlara bölünür; üstteki çubuk kaç kısmın bittiğini, sonunda "Tamamlandı"yı gösterir.

### Sırada
Ezber defteri ve hatırlatma (3.3.1), Ses (3.4.0). Her biri önceki telefonda onaylanınca yapılır. Ayetler yapay sesle okunmaz.
