# Me'haz Rehberi
Uygulamanın özellikleri, ekran ekran, sade dille (3.0.0). Bu belge senin okuman içindir; kodlama için kaynak `PLAN.md` ve `docs/`'tur.

## Kısaca Me'haz
Telefonunda çalışan, internete hiç bağlanmayan bir İslami ilimler kütüphanesi. Alt çubukta dört sekme vardır: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır'la açılır; Araştır'da iki kez geri kaydırınca çıkılır.

Mim ve Vird şu an uygulamada yoktur; sıradaki iştir (en alttaki bölüm).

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
## Sırada: Mim ve Vird
Bu bölüm plandır, henüz uygulamada yoktur.

### Mim
Kütüphanenden kaynaklı araştırma asistanı. Türkçe sorarsın; Türkçe ve Arapça kitaplarda bulduğu yerleri eser, müellif, sayfa ve özgün metinle gösterir. Kaynak bulamazsa uydurmaz. Arapça alıntının anlamını vermeye yardım eder; model metni hiçbir zaman kaynak sayılmaz. Sohbet cevapları "Kütüphane kaynağı değil" etiketlidir.

### Vird
Ezber yolculuğunda yanındaki ses.
- **Sesli konuşma:** Düğmeye basıp konuşursun, Vird yazıya çevirir (düzeltebilirsin), cevaplar ve istersen sesli okur. Konuşurken araya girebilirsin. Her şey telefonda olur; birkaç saniye sürebilir.
- **Motivasyon:** "Planladığımız vakit geldi, iki dakikayla başlayalım mı?" gibi kısa, suçlamayan sözler. Seni ve hedeflerini hatırlar.
- **Tekrar yardımı:** Hangi bölümün zayıf olduğunu, bugün neye öncelik vermen gerektiğini söyler.
- **Sohbet:** Canın sıkıldığında konuşabilirsin. Bir dostun ya da hocanın yerini tutmaz; bunu bilir ve gerektiğinde söyler.
- **Dinî soru:** Vird cevap uydurmaz. Soruyu Mim › Sor'a gönderir, kaynaklı cevabı gösterir ve sesli okur.
- **Ayetler:** Ayetler yapay sesle okunmaz; senin eklediğin kârinin sesiyle çalınır.
- **Haftalık muhasebe:** Haftada bir, istediğin zaman, son haftanı özetler ve tek küçük öneri yapar (ör. "Akşam oturumların daha verimli, saati değiştirelim mi?"). Kabul etmezsen bir şey değişmez.
- **Hafıza:** Varsayılan kapalıdır. Açarsan Vird tercihlerini ve verdiğin sözleri hatırlar ("yarın Mülk'ü bitireceğim"). Konuşmadan bir şey öğrenmek isterse önce "Hatırlayayım mı?" diye sorar. Sağlık, ibadet veya duygu hakkında kendiliğinden bir şey kaydetmez.
- Mikrofon yalnız sen bastığında açılır; açıkken ekranda görünür.

### Yapay zekâ modelleri
Mim ve Vird'in modelleri uygulamanın içinde gelmez; dosyalarını sen indirip eklersin. Adaylar (telefonda denenip en iyisi seçilecek):
| İş | Model |
|---|---|
| MİM ve Vird'in beyni | Gemma 4 E4B veya Qwen3.5 4B |
| Anlam araması ve Vird'in hafızası | EmbeddingGemma |
| Türkçe dinleme | seda-v0.2-tiny veya Türkçe Whisper |
| Türkçe konuşma | Zerre, Okur veya seda-tts (sen dinleyip seçersin) |
Telefonun RAM'i büyüdükçe daha büyük model kullanılabilir; kod değişmez.
