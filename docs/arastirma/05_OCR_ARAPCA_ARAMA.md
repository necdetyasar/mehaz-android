# Araştırma 05 — Arapça OCR, bozuk Arapça PDF, Arapça arama ve son sürüm planı

Tarih: 20.12.2026 · Durum: **nihai plan, kullanıcı onayı bekliyor** (onaylanınca PLAN.md ve KARARLAR'a K76 olarak işlenir).

## 1. Telefondaki sorun (2.6.0, kullanıcı bildirimi)
1. **Metinli Arapça PDF:** Arapça harfler başka karakterlere dönüşüyor, lafzatullah bozuluyor.
2. **Taranmış / fotoğraf PDF:** Tesseract Arapçayı tamamen bozuyor.
3. **İçindekiler** okuyucuda gelmiyor.
4. **Arapça arama yok:** Araştır'da da okuyucudaki "Kitapta ara"da da Arapça yazınca (ör. bir hadis metni) Tam ifade / Tüm kelimeler ile bulunmalı.

## 2. Tanı (kod incelemesi)
- **(1) Metinli PDF:** Arapça PDF'lerin çoğunda yazı tipinin "harf → Unicode" tablosu (ToUnicode) eksik ya da yanlış. Ekranda doğru görünen harf, kopyalanınca başka bir koda karşılık gelir. 2.5.0'daki çözücü 9 eski kod sayfasını deniyor (`KodCozucu`). Yazı tipi bunlardan birine uymuyorsa ya da kısmen uyuyorsa yanlış harf üretiyor. Lafzatullah çoğu yazı tipinde tek glif (ﷲ ya da özel kod); tabloda yoksa bozuluyor. Kural tabanlı tahmin her yazı tipini kapsayamaz.
- **(2) Taranmış sayfa:** Tesseract'ın Arapça modeli zayıf. 2.6.0'da APK sınırı yüzünden üstelik "fast" sürümü kullanıldı. Bağımsız ölçümlerde Tesseract'ın harekeli Arapçadaki karakter hatası %40 civarında (QARI-OCR makalesi: CER 0,436, WER 0,889). Bu yolla düzelmez.
- **(3) İçindekiler:** Yalnız iki kaynaktan geliyor: PDF'in yer imleri ya da büyük/kalın yazılmış başlık satırları (`BelgeMetni`, "h2"). Arapça kitapların çoğunda yer imi yok. Başlıklar gövdeyle aynı boyda. Basılı فهرس (fihrist) sayfası okunmuyor.
- **(4) Arama:** Normalizasyon Arapçayı zaten biliyor (`AramaNormu`: hareke, tatvil, elif/yâ/tâ marbûta). Arapça kitaplar K69 kararıyla bilerek dışarıda bırakılmış (`AraDurumu.kt`: `filter { it.dil != "ar" }`, `Paneller.kt`). Asıl engel bu süzgeç ve bozuk metin. Metin doğru gelince arama kolay açılır.

## 3. Araştırma bulguları
### 3.1 Arapça OCR motorları
| Motor | Lisans | Telefonda | Arapça başarı | Not |
|---|---|---|---|---|
| Tesseract `ara` (şimdiki) | Apache-2.0 | Var | Zayıf; harekeli metinde CER ≈ 0,44 | Türkçe (Latin) için iyi |
| PaddleOCR PP-OCRv5 Arabic mobile | Apache-2.0 | ONNX, 7,6 MB | Resmî satır doğruluğu %81,3. Kitap sayfasında CER %37–42; yeniden boyutlandırma düzeltilince %10–13 | Hareke için ayrı ölçüm yok. ONNX Runtime yeniden gerekir |
| Kraken + OpenITI baskı modeli | Apache-2.0 / CC | Yok (PyTorch, masaüstü) | Klasik baskıda iyi | Android'e taşımak büyük iş |
| QARI-OCR (Qwen2-VL 2B) | açık | Ağır | Harekeli metinde CER 0,061 | 2B, telefonda yavaş |
| **Nuqta-Arabic-OCR 0.8B** | **Apache-2.0** (kod ve model kartı) | **Var: llama.cpp + mtmd, Android uygulaması örnek kodda** | **KITAB-Bench CER 0,117** (4B: 0,106; Gemini-2.0-Flash 0,13). Harekeyi sayfadaki gibi yazar: 100 harfte 0,08–0,16 uydurma hareke. Tam harekeli kitap sayfasında %99,8 (kendi ölçümleri) | GGUF 560 MB + görüntü dosyası, toplam ≈ 765 MB. RAM ≈ 1,6–2 GB. Yalnız Arapça |

Sonuç: Telefonda çalışan, açık lisanslı ve Arapça'da açık ara en iyi aday **Nuqta 0.8B**. Örnek Android uygulamasının yapısı:
- llama.cpp sabit bir commit'te (`5aeac37a`) ve mtmd ile
- CPU'da çalışıyor
- Sayfayı 2,4 MP'e büyütüyor ("Hızlı" ayarda 1 MP)
- Uzun sayfayı yatay şeritlere bölüyor
- Açgözlü kod çözme (greedy), tekrar döngüsü koruması var

Me'haz'da llama.cpp daha önce kullanıldı: `native/llm`, Görev 6.1. K70'te silindi ama kodu git geçmişinde duruyor. Yani yol bilinen bir yol.

Riskler (ölçülmedi):
- **Hız:** Snapdragon 8 Gen 3'te sayfa başına süre yayımlanmamış. Tahminim yoğun bir sayfa için 20–60 sn. 2.433 sayfalık bir kitabı baştan sona OCR'lamak saatler, belki bir gece sürer. Bu yüzden metinli PDF için aşağıdaki "yazı tipi öğrenme" yolu şart.
- **Uydurma:** Görüntü-dil modelidir. Tekrar döngüsü, satır atlama, nadiren uydurma kelime olabilir. Korumalar:
  - döngü koruması
  - satır şeritleri
  - Tesseract ile kelime çakışması denetimi
  - "OCR – kontrol edilmedi" etiketi
  - Özgün sayfa karşılaştırması
  
  Model metni yine kaynak sayılmaz. Kaynak, sayfanın kendisidir.
- **K70 ile ilişki:** K73'e göre OCR yapay zekâ kararının dışında (sohbet etmez, yalnız sayfadakini okur). Nuqta bir dil modeli tabanlı okuyucu olduğu için bu ayrımın kullanıcıdan açıkça onay alması gerekir.

### 3.2 Bozuk metinli PDF
Benzer araçlar (qalam, arafix, arabic-pdf-repair) aynı sonuca varıyor: ToUnicode bozuksa kural tabanlı onarım yalnız bilinen kodlamalarda işe yarıyor. Ötekilerde "bu sayfa OCR ister" demek gerekiyor.

**Önerilen yeni yol: yazı tipi öğrenme.** Bozuk bir yazı tipinde bile her glif kendi içinde tutarlıdır: aynı şekil hep aynı koddur. Adımlar:
1. Kitaptan örnek 8–15 sayfa seçilir. Bu sayfalar Nuqta ile OCR'lanır.
2. Her satırın glif dizisi OCR metniyle hizalanır. Böylece glif → harf tablosu öğrenilir. Tek glif birden çok harf olabilir: lafzatullah, lam-elif, harf+hareke.
3. Tablo, ayrılmış başka sayfalarda OCR ile karşılaştırılarak sınanır. Uyum %98'in üstündeyse bütün kitap bu tabloyla **saniyeler içinde, OCR hatası olmadan** çözülür. Harf sırası zaten geometriden kuruluyor (2.5.0).
4. Uymayan yazı tipi ya da sayfa için o sayfalar tam OCR'a gider.

Böylece Muğnil Muhtaç gibi büyük metinli PDF'ler saatlerce OCR beklemeden doğru gelir. Teknik risk: pdfium'dan glif kimliğinin (karakter kodu ya da şekil özeti) güvenilir alınması. İlk iş olarak uydurma PDF'lerle doğrulanacak.

### 3.3 Hazır metin kaynakları (OCR gerektirmez)
Klasik eserlerin büyük kısmı Şâmile ve OpenITI'de Unicode metin olarak var. OpenITI metinlerinde cilt/sayfa işaretleri var (`PageV01P005`), içe aktarınca basılı sayfa numarası korunur. Bu dosyalar kullanıcı tarafından eklenir, uygulama indirmez (INTERNET yok). En temiz yol budur. EPUB ve OpenITI mARkdown desteği bunu mümkün kılar.

### 3.4 Arapça arama
- Dizin ve sorgu aynı normalize metni kullanıyor (hareke, tatvil, elif, yâ, tâ marbûta yok sayılır). FTS5 trigram alt dizi araması Arapça önekleri (و، ب، ال) de yakalar.
- Gereken işler:
  - Arapça kitapları arama kapsamına geri almak
  - Dil seçeneği eklemek (Hepsi · Türkçe · Arapça)
  - Arapça sonuç pasajında sağdan sola gösterim ve boyama
  - Okuyucuda "Kitapta ara" kutusunun Arapça yazımı kabul etmesi
  - Lafzatullah biçimlerini (ﷲ, ٱللَّه, الله) aynı saymak

## 4. Ek araştırma: Waraqa (K73'teki ilk aday)
Kaynak: https://github.com/ieasybooks/waraqa (Apache-2.0), Rust uyarlaması https://github.com/ieasybooks/waraqa-rs. Rakamlar yazarların kendi ölçümleri.
- **Ne:** Yalnız basılı Arapça (modern ve klasik/turâs) için satır okuyucu. 11,8 M parametre, ONNX, girdi yüksekliği 64 px. Tek seferde tahmin eder (CTC), metin üretmez. Bu yüzden döngüye girmez, uydurmaz. Hareke, ﷺ ve ﴾﴿ korunur.
- **Boyut:** 24,3 MB (FP16) ya da 14,4 MB (INT8). Sayfa için ayrıca PP-OCRv5 satır bulucu gerekir (DBNet, 4,8 MB, Apache-2.0).
- **Hız (masaüstü CPU):** Satır başına ≈ 80 ms tek çekirdek, sayfa başına 1–3 sn. Telefonda ölçülmedi; tahminim sayfa başına birkaç saniye.
- **Klasik kitap (Al-Ghayah, 50 sayfa) harf hatası:** Waraqa %1,07 · Nuqta 0.8B %0,63 · Tesseract %6,90.
- **Basılı KITAB setleri:** Waraqa %2,22 · Nuqta 0.8B %3,03 · Tesseract %16,74.
- **Zayıf olduğu yerler:** Eski/antika baskı, el yazması, tablolar. Bunlarda Nuqta belirgin iyi (%17,8'e karşı %39,9).
- Android'den söz edilmiyor. ONNX Runtime Android ile çalışır; Me'haz'da 1.9.0–2.0.0 arasında kullanılmıştı.

**Sonuç: üç motor, her biri en iyi olduğu yerde.**
- **Tesseract:** Türkçe.
- **Waraqa:** Arapça varsayılan. Hızlı, uydurmaz, bütün kitap için uygun.
- **Nuqta 0.8B:** Arapça "hassas" mod. Zor ve eski baskı ile Waraqa'nın emin olmadığı sayfalar için; bir de kullanıcı istediğinde.

PaddleOCR yalnız satır bulucu olarak alınır, okuyucu olarak alınmaz.

## 5. Nihai plan — 3.0.0 (tek sürüm, tek APK)
Kullanıcı onayı (20.12.2026): Nuqta kabul. Model dosyaları APK'ya girmez, kullanıcı indirip ekler. Kalan her şey tek seferde.

İş tek sürümde ama bölüm bölüm yapılır. Her bölüm CI'da derlenir ve test edilir. Sonda denetçi incelemesi ve imzalı APK.

### Bölüm 1 — OCR motorları
1. **Tesseract (Türkçe):** Kalır. `tur` için "best" verisi alınır, APK sınırı izin verirse.
2. **Waraqa (Arapça, varsayılan):**
   - ONNX Runtime (sabit sürüm) + PP-OCRv5 satır bulucu + Waraqa INT8 satır okuyucu + BiDi sıralama, Kotlin'de.
   - Model dosyaları (≈ 19 MB): APK 50 MB sınırını aşmazsa APK'ya girer, aşarsa kullanıcı ekler.
3. **Nuqta 0.8B (Arapça, hassas):**
   - llama.cpp + mtmd: sabit commit, ince JNI, arm64, CPU; Adreno GPU denenir.
   - Kullanıcı GGUF ve görüntü dosyasını (≈ 765 MB) ekler.
   - Şerit şerit okuma, döngü koruması, açgözlü çözüm.
4. **Motor seçimi** satır ve sayfa bazında:
   - Türkçe → Tesseract.
   - Arapça → Waraqa.
   - Güveni düşük satır ya da sayfa → Nuqta (varsa).
   - Karma sayfada satır dili ayrı ayrı belirlenir.
   - Okuyucuda "Bu sayfayı hassas oku".
5. **Ayarlar › Kütüphane › OCR ekranı:**
   - Motorların durumu.
   - Model ekle: dosya seç, özet doğrulaması.
   - "Örnek sayfa dene": iki motor yan yana; süre ve sonuç gösterilir.
   - Hız / Hassasiyet tercihi.
   - Model yoksa açık uyarı. Bozuk Arapça asla sessizce yazılmaz.
6. **Arka planda çalışma:**
   - Ön plan hizmeti ve bildirim.
   - Kaldığı yerden sürer; **duraklat / sürdür**.
   - Isınma ya da düşük pil durumunda yavaşlar.

### Bölüm 2 — Metinli PDF'te doğru Arapça
1. Her yazı tipi için kalite kapısı. Örnek sayfalarda metin katmanı OCR ile karşılaştırılır; uyuyorsa metin katmanı kullanılır.
2. Uymuyorsa **yazı tipi öğrenme:**
   - OCR'lanan örnek sayfalardan glif → harf tablosu çıkarılır. Lafzatullah, lam-elif ve harekeler dahil.
   - Tablo ayrılmış sayfalarda sınanır.
   - Tutarsa bütün kitap tabloyla çözülür. Tutmayan sayfa tam OCR'a gider.
3. Sınanmamış metin "OCR – kontrol edilmedi" sayılır.
4. Daha önce eklenmiş bozuk kitaplar, aynı dosya yeniden seçilince yerinde yenilenir. Yer imleri, vurgular ve notlar kalır.

### Bölüm 3 — Arapça arama (Araştır ve okuyucu)
1. Arapça kitaplar aramaya döner (K69'daki süzgeç kalkar).
2. Arama seçeneklerinde **Dil:** Hepsi · Türkçe · Arapça.
3. Tam ifade ve Tüm kelimeler Arapçada da çalışır:
   - Hareke, tatvil, elif, yâ ve tâ marbûta farkı yok sayılır.
   - ﷲ / ٱللَّه / الله aynı sayılır.
   - Normalizasyon sürümü artar; dizin arka planda yeniden kurulur, öncesinde yedek alınır.
4. Sonuç pasajı ve boyama sağdan sola düzgün gösterilir.
5. Okuyucuda "Kitapta ara" Arapçayı kabul eder.
6. OCR'lı sayfalar etiketli görünür.

### Bölüm 4 — İçindekiler
1. Başlıklar şu sırayla aranır:
   - PDF'in yer imleri
   - OCR'ın bulduğu başlıklar
   - basılı fihrist sayfası (başlık … sayfa; basılı sayfa etiketiyle eşleşir)
   - büyük/kalın satırlar
   - "Bab, Fasıl, كتاب, باب, فصل, مسألة" ile başlayan satırlar
2. Okuyucuda seçimle **"Başlık olarak ekle"**. İçindekiler'de düzenle ve sil. Kişisel veri sayılır, yedeğe girer.
3. Şema v12: geçiş + test + öncesinde yedek.

### Bölüm 5 — Yeni biçimler (Paket C)
1. **EPUB:** Şâmile'den çevrilmiş EPUB'lar dahil; varsa sayfa işaretleri korunur.
2. **DOCX.**
3. **OpenITI mARkdown:** `PageV01P005` işaretleri basılı cilt/sayfa olur.
4. **Fotoğraf ve galeri:** Çoklu seçilen görüntüler sayfa sırasıyla bir kitap olur.
5. **Kamera:** Telefonun kendi kamera uygulaması kullanılır, CAMERA izni istenmez. Çekilen sayfalar mevcut kitaba eklenebilir.
6. **Parolalı PDF:** Parola sorulur, saklanmaz.

### Bölüm 6 — Kalan küçük eksikler
1. "Kaynakla kopyala" ve Defterim kayıtlarında "OCR – kontrol edilmedi" etiketi.
2. Döndürülmüş ya da kaydırılmış sayfada satır kırpması.
3. Okunamayan satırın tamamı yerine yalnız okunamayan kısmının OCR'ı.
4. Yedekten dönen kitabın özgün PDF'i: aynı dosya yeniden seçilince bağlanır; yoksa "özgün dosya yok" notu çıkar.
5. Kitap bilgisinde dil elle seçilebilir (Türkçe · Arapça · Karma).

### Bölüm 7 — Kapanış
- Lisanslar `docs/09_KAYNAKLAR.md`'ye ve uygulama içi lisans ekranına yazılır: ONNX Runtime (MIT), Waraqa (Apache-2.0), PP-OCRv5 (Apache-2.0), llama.cpp (MIT), Nuqta (Apache-2.0).
- Belgeler güncellenir: PLAN (Aşama 11), K76, URUN, REHBER, STATUS.
- Denetçi incelemesi, imzalı APK, telefonda tek kontrol listesi.

### Alınmayanlar
- PaddleOCR'ın okuyucusu: Waraqa ve Nuqta daha iyi; yalnız satır bulucusu alınır.
- İnternetten OCR ya da model indirme: INTERNET izni yok.
- Mim, Vird, Sor ve sohbet: K70 geçerli.
- `docs/VIZYON.md` maddeleri.
- GPL lisanslı Android tarayıcı kodu (mhatem5351/waraqa): kopyalanmaz.
- Kullanıcının 21.12.2026'da sorduğu araçlar:
  - **EasyOCR** (CRAFT + CRNN): Arapça okuyucusu Waraqa'dan zayıf, CRAFT satır bulucusu PP-OCRv5'ten ağır ve yavaş. Waraqa'nın yapamadığı bir şeyi yapmıyor.
  - **Surya**: kodu GPL-3.0, model ağırlıkları kısıtlı lisanslı; PyTorch ve yüksek bellek ister. Telefona gömülemez.
  - **Qari-OCR / Ain**: Nuqta gibi Qwen2-VL tabanlı görüntü-dil modelleri (2B–7B). Nuqta 0.8B aynı yolu daha küçük boyutla veriyor. Qari'nin 2B GGUF'u ileride "hassas okuma" için ikinci model olabilir; telefonda hız ölçülmeden önerilmez.
  - **Kraken**: tarihî yazma ve Osmanlıca için akademik sistem; Python/PyTorch, Android'e taşınması ayrı ve büyük bir iş. Matbu Arapçada Waraqa yeterli; el yazması ileride ayrı kararla.

### Riskler (açıkça)
- Waraqa ve Nuqta'nın telefondaki hızı ölçülmedi. Ölçüm "Örnek sayfa dene" ekranında yapılır.
- Bazı PDF'lerde yazı tipi öğrenme tutmayabilir; o sayfalar OCR ile gelir.
- Bu sürüm büyük. CI derler ve test eder, ama asıl doğrulama telefonda kullanıcının kitaplarıyla yapılır.

### Telefonda ölçüt
1. Metinli Arapça PDF'te lafzatullah ve harekeler doğru; rastgele 5 sayfada harf hatası %1'in altında.
2. Taranmış ya da fotoğraf Arapça sayfa okunur; "Örnek sayfa dene" ile sayfa başına süre görülür.
3. Arapça hadis metni yazınca ilgili sayfa Araştır'da ve okuyucuda bulunur; Türkçe arama eskisi gibi.
4. İçindekiler Arapça kitapta görünür.
5. EPUB, DOCX ve fotoğraf eklenir.

## Kaynaklar
- Waraqa: https://github.com/ieasybooks/waraqa · https://github.com/ieasybooks/waraqa-rs
- Nuqta OCR: https://github.com/SalahAlHaismawi/nuqta-ocr · https://salahalhaismawi.github.io/nuqta-ocr/ · https://huggingface.co/SalahALHaismawi/Nuqta-Arabic-OCR-0.8B · https://arxiv.org/pdf/2612.03484
- KITAB-Bench: https://github.com/mbzuai-oryx/KITAB-Bench · https://arxiv.org/pdf/2502.14949
- QARI-OCR: https://huggingface.co/papers/2506.02295
- Baseer: https://arxiv.org/pdf/2509.18174
- PP-OCRv5 çok dilli: https://github.com/PaddlePaddle/PaddleOCR/blob/main/docs/version3.x/algorithm/PP-OCRv5/PP-OCRv5_multi_languages.en.md · sorun #18349: https://github.com/PaddlePaddle/PaddleOCR/issues/18349
- OpenITI Kraken baskı modeli: https://zenodo.org/records/7050296 · https://arxiv.org/pdf/2402.10943
- Arapça PDF onarım araçları: https://github.com/misraj-ai/qalam · https://github.com/bio-colab/arafix
- Arapça el yazması OCR karşılaştırması (Tesseract): https://arxiv.org/pdf/2608.22366
- llama.cpp OpenCL (Adreno): https://www.qualcomm.com/developer/blog/2024/11/introducing-new-opn-cl-gpu-backend-llama-cpp-for-qualcomm-adreno-gpu
- SQLite FTS5: https://sqlite.org/fts5.html
- OpenITI mARkdown: https://openiti.github.io/2021IslamicateWorldCourse/openiti-markdown.html
