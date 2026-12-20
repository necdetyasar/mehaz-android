# Arapça PDF: sorun, araştırma, deneme ve öneri (20.12.2026)

Kaynak: kullanıcının 2.4.0 telefon denemesi (5 ekran görüntüsü). Türkçe PDF, TXT ve MD sorunsuz. Arapça tarafta iki **ayrı** sorun var.

## 1. İki ayrı sorun

| # | Nerede | Görünen | Gerçek neden |
|---|---|---|---|
| A | Türkçe PDF içindeki Arapça dua/ayet (Halil Günenç) | `äÛ ¤¡ Ü£Ûa åß¡` gibi Latin işaretleri | PDF, Unicode öncesi (eski) Arapça yazı tipiyle dizilmiş; harf→Unicode tablosu (`/ToUnicode`) yok ya da Latin yuvalarını gösteriyor. Hangi okuyucu kullanılırsa kullanılsın metin katmanı **yanlış**; düzeltme yazı tipinin harf eşlemesini bilmekle (tablo) ya da OCR ile olur. |
| B | Arapça PDF (Muğni'l-Muhtâc, Şâmile çıktısı) | Harekesiz sayfa doğru; harekeli sayfada harfler ayrık, araya boşluk ve satır kırılması giriyor, kelime sırası bozuk; İçindekiler yok | Metin katmanı doğru harfleri taşıyor ama harekeler ayrı glif (çizim parçası) olarak, kendi konumlarıyla yazılmış. PdfRenderer'ın satır kurucusu bunları ayrı kelime/satır sanıyor. İçindekiler PDF'in yer imlerinde (outline) var ama PdfRenderer bunu vermiyor. |

## 2. Burada yapılan deneme (kanıt)

Uydurma, harekeli bir Arapça + Türkçe sayfa Chromium ile PDF'e basıldı (Amiri ve Noto Naskh yazı tipi, başlıklar yer imi olarak).

1. **pdfium'un düz metni** (Android PdfRenderer'ın içindeki motor; `pypdfium2` ile): telefondaki bozulmanın aynısı. Harekeler ayrı satırlara saçıldı, kelimeler parçalandı. Yer imleri (İçindekiler) ise pdfium'da **okunabiliyor**.
2. **Apache PDFBox 2.0.27** (`PDFTextStripper`, PdfBox-Android'in temeli): daha kötü. Birden çok harfe karşılık gelen glifleri `U+0000` olarak verdi, harfler kayboldu. Yer imleri okunuyor. → **PDFBox'a geçmek tek başına çözüm değil.**
3. **Glif konumundan yeniden kurma** (pdfium'un harf harf verisi + yazdığımız Kotlin kurucu, `java.text.Bidi`): satırlar doğru, harekeler harflerinde, kelime sırası doğru, sayı ve parantez yönü doğru (`(٩٧٧ هـ)`), Türkçe satır içindeki Arapça doğru sırada. Örnek çıktı:
   `قَالَ الْمُصَنِّفُ رَحِمَهُ اللَّهُ: لَا يَجُوزُ رَفْعُ الْحَدَثِ …` ve `İmam şu duayı okur: اللَّهُمَّ اسْقِنَا غَيْثًا مُغِيثًا ve cemaat âmin der.`
   Kalan kusurlar: Chromium'a özgü çift glif (`كتتاب`) ve geniş harflerde ara ara fazladan boşluk. Bunlar gerçek kitap dosyalarıyla ayarlanmalı.

Deneme dosyaları depoya girmedi (geçici çalışma klasöründe).

## 3. Araştırma (GitHub, PyPI, HF; Reddit'te özgül bir başlık bulunamadı)

| Proje | Ne yapıyor | Lisans | Bize faydası |
|---|---|---|---|
| [ieasybooks/waraqa](https://github.com/ieasybooks/waraqa) | Klasik (türâs) Arapça baskı OCR'ı, hareke korur, 24 MB ONNX (int8 ~14 MB), CPU | Apache-2.0 | Paket B'de Arapça OCR için ilk aday. Çok yeni; başarı rakamları kendi ölçümleri. Kendi PDF'ine yazdığı metin katmanında bile harekeler aynı sorunu çıkarıyor (issue #5). Bu, sorunun yaygın olduğunu gösteriyor. |
| [asebaq/harfix](https://github.com/asebaq/harfix) | Arapça metin katmanı **kalite kapısı**: sayfa sayfa "tamam / onar / yeniden çıkar / OCR". Eski `AXt…`/`Adv…` yazı tipleri için öğrenilmiş harf tablosu. Şâmile PDF'leriyle ölçülmüş. | Apache-2.0 | Kalite kapısı fikri ve eski yazı tipi çözme yöntemi (sorun A). Python; mantığı Kotlin'e uyarlanır. |
| [velnixdev/arabic-pdf-repair](https://github.com/velnixdev/arabic-pdf-repair) | `/ToUnicode` tablosu olmayan eski Arapça PDF'lere tabloyu yeniden yazar (glif adları, Windows-1256 Latin yuvaları, Diwan XT) | Apache-2.0 | Sorun A'nın bir kısmı (glif adı ve kod sayfası olanlar) OCR'sız ve kesin çözülebilir. |
| [Ifazawezk/arabic-pdf](https://github.com/Ifazawezk/arabic-pdf) (arpdf) | Glif konumundan okuma: çift glifi at, harekeyi harfe bağla, satırı bidi ile çevir, sonra sunum biçimlerini katla | MIT | Bizim kurucunun yöntemiyle aynı; "önce sırala, sonra NFKC" kuralı (yoksa `لا` → `ال` olur). |
| [misraj-ai/qalam](https://github.com/misraj-ai/qalam) | Aynı yöntem, Rust; sayfa başına "ok / degraded / needs_ocr" | GPL-3.0 | Yalnız fikir; kodu alınmaz (lisans uyumsuz). |
| [bblanchon/pdfium-binaries](https://github.com/bblanchon/pdfium-binaries) | Hazır pdfium kütüphanesi; Android arm64 | MIT (+ bileşen lisansları: BSD, Apache, FreeType, ICU…) | Sürüm 161.0.8206 indirildi, incelendi: `libpdfium.so` 7,0 MB (sıkıştırılmış ~3,5 MB), **16 KB sayfa hizalı**. Harf harf veri (`FPDFText_GetUnicode`, `GetCharBox`, `GetCharOrigin`, `GetFontSize`, `GetFontInfo`), **eşleme hatası bayrağı** (`FPDFText_HasUnicodeMapError`), **yer imleri** (`FPDFBookmark_*`) ve **basılı sayfa etiketi** (`FPDF_GetPageLabel`) dışa açık. |
| Android `PdfRenderer` API 35 | `getTextContents()` satır başına metin + dikdörtgen | Platform | Harf konumu vermiyor, yer imi vermiyor. Arapça için yetersiz. |
| [TomRoush/PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) | Saf Java PDFBox 2.0.27 | Apache-2.0 | Denemede harf kaybı. Önerilmiyor. |
| Şâmile → EPUB ([shamela2epub](https://pypi.org/project/shamela2epub/)), OpenITI mARkdown | Şâmile metninin kendisi (Unicode, cilt/sayfa no işaretli: `PageV01P005`) | Kişisel kullanım / açık derlem | Klasik Arapça kitapta **en temiz kaynak PDF değil, Şâmile'nin metnidir.** EPUB/OpenITI ekleme ileride ayrı kart. |

## 4. Öneri: Paket A2 "Arapça PDF onarımı" (Paket B'den önce)

1. **pdfium köprüsü** (yeni `core/pdf` modülü, küçük C/JNI): sürüm 161.0.8206, SHA-256 sabit, CI'da indirilir; depoya ikili dosya girmez. PdfRenderer görüntü için kalabilir; metin, yer imi ve sayfa etiketi pdfium'dan gelir. APK yaklaşık 13 MB'tan 17 MB'a çıkar (sınır 50 MB).
2. **Satır kurucu** (saf Kotlin, `core/database/kitap`): glif kümeleri, harekeyi taban harfe bağlama, taban çizgisinden satır, boşluk tahmini, `java.text.Bidi` ile görsel→mantıksal sıra, ayna parantez, sonra yalnız Arapça sunum biçimlerini (FB50–FEFF) katlama, tatvil (kâşide) silme. Türkçe sayfalar da bu yoldan geçer ama Türkçe için davranış değişmemeli (regresyon testi).
3. **Kalite kapısı**: sayfa ve bölge bazında karar: *temiz / onarıldı / okunamadı*. Eşleme hatası bayrağı + yazı tipi adı + "Latin çöp" puanı ile sorun A tespit edilir. O bölge çöp metin yerine işaretli bir blokla yazılır ("Arapça metin bu PDF'te okunamıyor · OCR bekliyor"), konumu saklanır, Paket B'de yalnız o bölge OCR'lanır. Kod sayfası veya glif adı taşıyan yazı tipleri kesin olarak çözülür (arabic-pdf-repair yöntemi). Bilinen eski yazı tipi tablosu (harfix `AXt`), kullanıcının dosyasında o yazı tipi çıkarsa eklenir.
4. **İçindekiler** PDF yer imlerinden (iç içe, sayfa hedefli). **Basılı sayfa no** (sayfa etiketi) saklanır (8.4 için hazırlık).
5. **Yeniden işle**: 2.4.0 ile eklenmiş bozuk kitap, aynı dosya seçilince "Bu kitap eski yöntemle eklenmiş, yenilensin mi?" diye sorulur. Kitap kimliği ve sayfa numaraları korunur, yer imleri ve notlar kaybolmaz; değişen paragraf işaretleri için uyarı verilir.
6. **Test**: uydurma glif verisiyle birim testler (hareke, lam-elif, sayı, karışık satır, iki sütun), Chromium'la üretilmiş uydurma PDF'ten glif dökümü. Gerçek kitap yalnız kullanıcının telefonunda ve sohbete gönderdiği örnek sayfalarla denenir; depoya girmez.

Zorluk: **Zor** (native kod + yeni bağımlılık + Arapça sıralama). Denetçi zorunlu.

## 5. Paket B'ye etkisi
- Arapça OCR adayı sırası: Waraqa int8 (klasik, harekeli) → PaddleOCR Arabic v5 mobile → Tesseract `ara` (yedek). Tesseract'ın hareke başarısı zayıf diye biliniyor (bağımsız ölçüm yok). Seçim Xiaomi 14'te aynı sayfalarla ölçülerek yapılır.
- Karma sayfa: A2'nin kalite kapısı "okunamadı" dediği bölge OCR'a gider. Sağlam metin iki kez yazılmaz (02 metnindeki şart).

## 6. Uygulanan (2.5.0, K74)
Kod `core/pdf` modülünde; belgeye/üreticiye özgü ayar yok, her karar belgenin kendi kanıtıyla verilir.

| Parça | Dosya | Ne yapar |
|---|---|---|
| pdfium köprüsü | `src/main/cpp/mehaz_pdf_jni.c`, `PdfYerel.kt`, `PdfBelgesi.kt` | Glif başına Unicode, dar/geniş kutu, çıkış noktası, boyut, açı, kalınlık, yazı tipi, üretilmiş/eşleme hatası bayrağı; yer imleri (DFS), sayfa etiketleri |
| Dil ölçer | `DilOlcer.kt` | Arapça (edat, "ال" başta, işaret yeri; düz ve ters yönde), Latin/Türkçe (çöp karakter oranı, edat) |
| Kod çözücü | `KodCozucu.kt` | Glif → bayt (1252 / Mac Roman / sembol U+F0xx) → Arapça kod sayfası (1256 / 8859-6 / Mac Arabic); tablolar Java'nın kod sayfalarıyla sınanır |
| Satır kurucu | `SatirKurucu.kt` | Birim (aynı glif), yineleme ayıklama, hareke bağlama, sütun, taban çizgisi, paragraf, görsel sıra + Bidi, tek harf birleştirme |
| Çakı | `PdfCozucu.kt` | Yazı tipi kararları (normal / çöz / okunamaz), temiz Türkçe parça muafiyeti, sandviç kuralı, mürekkepli boşluk yuvası, sıralama seçimi, başlık ipucu |
| Uygulama | `app/.../PdfMetni.kt`, `IceAktarma.kt`, `core/database/.../BelgeMetni.kt`, `BelgeYazici.kt` | Kitap biçimi, okunamadı işareti, İçindekiler (yer imi), "s. X" sayfa başlığı, eski PDF'i yerinde yenileme |

Deneme seti (`core/pdf/src/test/pdf`, `uret.py` ile üretilir; hepsi uydurma metin): Chromium harekeli (mantıksal sıra, ayrı hareke, yer imi), reportlab görsel sıra + sunum biçimleri, elle yazılmış eski kodlamalı PDF'ler (Windows-1256, ters bayt sırası, Mac Arabic; gömülü Type3 yazı tipi, Türkçe ile aynı adlı yazı tipi), bilinmeyen yazı tipi düzeni (okunamadı işareti), iki sütun, sahte kalın, sayfa etiketleri + iç içe yer imleri, düz Türkçe. Ölçü: sıralı kelime eşleşmesi ≥ %97 (Chromium ≥ %93) ve çöp karakter yok.

Bilinen sınırlar: Chromium/skia çok harfli glif kutularını harflere böler; hattat yazı tipinde kelime aralığı yaklaşık kalır (denemede %94). Tanınmayan (eşlemesi bozuk) yazı tipi metni ancak OCR ile gelir (Paket B). Gerçek kitaplarla deneme telefonda.

## 7. 2.5.0 telefon geri bildirimi ve düzeltmeler (2.6.0, K75)
- **"الل□ه" (kutu, ayrık ه):** sunum biçimlerinden yalnız hareke taşıyanlar (ﱣ şedde+üstün elif, ﹼ, ﹽ…) NFKC'de "boşluk + hareke" ya da "tatvil + hareke" oluyordu; boşluk kelimeyi bölüyor, hareke yetim kalıyordu. Artık bu biçimler doğrudan hareke olarak harfine bağlanır (`Yazi.isaretBicimi`, `PdfCozucu`), `sonHal` da boşluk bırakmaz.
- **"اللَّه" → "اله":** sahte kalın ayıklaması yarı örtüşen iki aynı harfi kopya sayıyordu; bitişik iki lam silinip harekesi ه'ye kayıyordu. Tek harflik birimde artık kutular neredeyse aynı olmalı (%80 örtüşme, küçük kayma); birden çok harfli kümenin (Chromium'un harf+hareke kopyası) yarı örtüşmesi yine kopya sayılır.
- **2.433 sayfalık PDF'te "Bellek yetersiz" ve kapanma:** gövde yazı boyutu için her harfe ayrı kutulu sayı tutuluyordu (milyonlarca nesne). Sayım tablosuyla hesaplanıyor; uygulama `largeHeap` istiyor. Test: `ArapcaGlifTest.binlerceSayfaBellegiTuketmez` (2.500 sayfa, 192 MB yığın; eski kod bu sınırda taşıyordu).
- Bu düzeltmeler önceden eklenmiş kitaplara kendiliğinden geçmez: PDF yeniden seçilince kitap yerinde yenilenir (metin sürümü 3; yer imi ve notlar korunur).
