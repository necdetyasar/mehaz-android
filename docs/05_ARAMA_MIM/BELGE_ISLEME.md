# Belge işleme (v3.0): TXT, PDF, OCR, tasnif
v1'de tek kitap kaynağı `Kütüphane.html`'dir (`docs/03_OKUYUCU/KITAP_BICIMI.md`). Bu belge sonraki aşamalar içindir. Eklenen her kitap sonunda **aynı kitap biçimine** dönüştürülür; böylece tek okuyucu kalır.

## Akış
Kullanıcı yalnız dosya seçer, önerilen bilgileri gerekirse düzeltir, başlatır.

| Adım | İş | Ekranda |
|---|---|---|
| 1 | Erişim, tür sınırları, akışlı kopya + özet, atomik kayıt | Kitap yüklendi |
| 2 | Tür imzası, şifre/bozukluk, birim sayısı | Kaynak türü: PDF / TXT |
| 3 | Yerel meta veri ve dosya adı analizi; eser, müellif, cilt, dil, ilim dalı önerisi | Kaynak bilgileri hazır |
| 4 | Sayfa sayfa dijital / taranmış / karma analizi | Sayfalar inceleniyor |
| 5 | Dijital metin çıkarımı; gerekirse OCR | Metin çıkarıldı / OCR gerekmedi |
| 6 | Blok, başlık, paragraf, dipnot; konumlar; kitap biçimine yazım | Yapı kuruldu |
| 7 | Kalite kontrolü, şüpheli sayfa işaretleri | Kontrol / inceleme bekliyor |
| 8 | Lafız dizini (ve model varsa anlam dizini) | Arama hazır |
| 9 | Son kontrol, katalog durumu | Kitap hazır |

- Tik yalnız gerçek başarıda. Atlanan OCR "Gerekmedi". Kısmî başarı tam başarı sayılmaz. Sayfa sayısı bilinmiyorsa belirsiz ilerleme.
- İş: kira + kontrol noktası; durumlar: sırada → çalışıyor → tamamlandı; duraklatıldı / engellendi (pil, ısı, izin, eksik dil dosyası); başarısız → yeniden dene (yalnız başarısız birimler). İptal güvenli kontrol noktasında durur, tamamlanan sayfalar kalır.
- Varsayılan tek ağır iş. Uzun iş bildirimli ön plan hizmetiyle; kesintisiz arka plan garanti edilmez. 946 sayfalık kitapta bellek sınırlı kalır, bütün sayfalar aynı anda açılmaz.
- Şüpheli sayfalar kitap bazında özetlenir; bütün kitap tek tek onaylatılmaz. Elle sayfa sayfa "sıradakini işle" düğmesi yoktur.

## PDF
- Önce Görev 8.1 denemesi: `PdfRenderer` metni (minSdk 35) Türkçe ve Arapçada doğru sırada mı, konum bilgisi, içindekiler (outline). Yetersizse lisansı uygun kütüphane; karar KARARLAR'a.
- Arapça PDF'lerde metin katmanı ters veya kopuk olabilir; "metin var" yeterli değildir, kalite kontrolü şarttır.
- Özgün sayfa görünümü (Görev 8.4): kullanıcı metin ile özgün sayfa arasında geçer; yerleşim önce onaylatılır.

## OCR
- Sayfada dijital katman yoksa veya yetersizse OCR. Karma sayfada bölge bazlı; ham katmanlar ayrı; aynı metin iki kez dizinlenmez.
- Yalnız gereken sayfa, sınırlı çözünürlükte işlenir; yön, kırpma, eğiklik, kontrast. Özgün görüntü korunur.
- Klasik Arapçada çok sütun ve sağdan sola okuma sırası korunur.
- Motor değiştirilebilir (`OcrProvider`); başlangıç Tesseract `ara` + `tur`. Dil dosyası eksikse açık uyarı ve içe aktarma.
- Her sonuç: motor/sürüm, kelime konumları, güven (varsa), işlem adımları, ham metin, kalite işaretleri.
- Kalite: metin yok/az, kırık karakter, yazı sistemi uyuşmazlığı, okuma sırası, tekrar, satır kaybı, sayı/hareke. Güven puanı insan onayı değildir.
- Kontrol edilmemiş OCR: "OCR – kontrol edilmedi". "Kontrol edildi" yalnız kullanıcı özgün sayfayla gerçekten karşılaştırırsa. Düzeltme yeni metin sürümü + hedefli dizin güncellemesi; eski onay yeni sürüme taşınmaz.
- Ölçüm: CER/WER; modern Türkçe/Arapça, klasik Arapça/Osmanlıca, tek/çift sütun, harekeli/harekesiz ayrı. Test olmadan başarı iddiası yok.
- **2.6.0 (K75) uygulanan:** Tesseract 5.5.1 (Tesseract4Android 4.9.0) + tessdata_fast `tur`, `ara`. 20 harften az metinli sayfa baştan; metin katmanında okunamayan satır yalnız kendi kutusu (300 dpi kırpma, `tur+ara`, güven ≥ 50). Dil kitabın kendi metninden ya da ilk 3 OCR sayfasından. `OcrDuzeni` hareke gürültüsünü gövde yüksekliğiyle ayıklar, başlığı boydan, paragrafı boşluktan bulur. Önbellek `files/ocr-onbellek/` (kaldığı yerden), ön plan hizmeti ve bildirim. Şema v11 `page.ocr/ocr_conf/edited_at`; düzeltme `SayfaDuzeltme` (hedefli `page_fts` güncellemesi, o sayfanın vurguları "metin değişti"). Özgün PDF `files/ozgun/<sha>.pdf`. Bilgisayarda uydurma sayfalarla kelime isabeti (fast) Türkçe ~0,96, karma Türkçe+Arapça ~0,92 (best: 0,96 ve 0,94); telefonda ölçülmedi.

## Tasnif
Öncelik: kullanıcının onayladığı bilgi > güvenilir gömülü meta veri > klasör/dosya adı ipuçları > başlık sayfası / içindekiler analizi > yerel sözlük (+ isteğe bağlı model önerisi). Model yokken de çalışır.
- Her öneri: kaynak, güven seviyesi, düzenlenebilir. Çelişkide öneri gösterilir; müellif, mezhep, baskı uydurulmaz.
- Dosya adındaki `ج ١`, `المجلد`, `cilt`, `vol`, `01` gibi kalıplar ihtiyatla (sayfa veya baskı numarası olabilir).
- Aynı özet = aynı dosya; aynı eserin farklı baskısı otomatik birleştirilmez.
- `veri/taxonomy.json`: 12 ana dal ve alt dallar (K24); düzenlenebilir, çoklu atama; kapak rengi birincil daldan.
- Kullanıcının ataması güncellemeyle ezilmez.

## Ortak kitap biçimi (ileri hedef)
Uzun vadede `docs/04_MIMARI/semalar/core-draft.sql` ve `mdf-manifest.schema.json`: eser, baskı, cilt, belge, birim (fiziksel sayfa), metin sürümü, blok, pasaj, kalite kontrolü. Özgün dosya asla değişmez. Bu geçiş Aşama 8'de, v1 kitapları korunarak yapılır.
