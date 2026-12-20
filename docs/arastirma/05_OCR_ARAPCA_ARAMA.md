# Araştırma 05 — Arapça OCR, bozuk Arapça PDF, Arapça arama ve son sürüm planı

Tarih: 20.12.2026 · Durum: **öneri, kullanıcı onayı bekliyor** (onaylanınca PLAN.md ve KARARLAR'a K76 olarak işlenir).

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

## 4. Son sürüm planı (önerilen: 3.0.0, tek APK)
Kullanıcı isteği: kalan her şey tek seferde planlanır ve tek nihai APK üretilir. Öneri tek sürüm, ama içeride sırayla doğrulanan bölümler halinde:

**A. Arapça OCR motoru (Nuqta)**
- llama.cpp + mtmd yeniden eklenir: sabit commit, ince JNI, yalnız arm64; CPU, Adreno GPU (OpenCL) denenir.
- Ayarlar › Kütüphane › **OCR modeli**: kullanıcı GGUF ve görüntü dosyasını telefondan seçer (indirme yok). Özet doğrulanır, "Örnek sayfa dene" ile hız ve sonuç gösterilir.
- Model yoksa Arapça taranmış sayfa için açık uyarı verilir: "Arapça OCR modeli ekleyin". Bozuk Arapça metin yazılmaz.
- Türkçe Tesseract'ta kalır; `tur` için "best" verisi alınır (boyut izin verirse).
- Şerit şerit okuma, döngü koruması, Tesseract ile çakışma denetimi, güven puanı, ön plan hizmeti, kaldığı yerden devam.

**B. Metinli Arapça PDF: yazı tipi öğrenme** (3.2). Eski 9 yollu kod çözücü ilk deneme olarak kalır. Öğrenilen tablo kitapla saklanır; yeniden eklemede yerinde yenileme ile yer imleri ve notlar korunur.

**C. Arapça arama**
- Araştır ve okuyucuda Arapça arama (3.4).
- Dil seçeneği.
- Arapça pasaj düzgün sağdan sola.

**D. İçindekiler**
- Sırayla: yer imleri → OCR/model başlıkları → basılı fihrist sayfasının okunması (başlık … sayfa no; basılı sayfa etiketiyle eşleşir) → büyük/kalın satır.
- Okuyucuda seçimle "Başlık olarak ekle" ve İçindekiler'de düzenle/sil. Kişisel veri sayılır, yedeğe girer.

**E. Paket C'nin kalanları**
- EPUB, DOCX, OpenITI mARkdown (sayfa işaretli) ekleme
- Fotoğraf / galeri / kamera ile sayfa ekleme (sistem kamerası; izin istenmez)
- Parolalı PDF
- Eklemeyi duraklat/sürdür

**F. Açık küçük işler**
- Kopyalanan metinde ve Defterim'de OCR etiketi
- Döndürülmüş sayfada kırpma
- Yedekten dönen kitabın özgün PDF'i
- Kitap dilini elle seçme
- Satırın tamamı yerine yalnız okunamayan kısmın OCR'ı

**G. Kapanış**
- Belgeler (PLAN, URUN, REHBER, KAYNAKLAR, lisans ekranı)
- Denetçi incelemesi
- İmzalı APK
- Telefonda tek kontrol listesi

Ölçüt (telefonda, kullanıcının kitaplarıyla):
- Lafzatullah ve harekeler doğru.
- Metinli Arapça PDF'te rastgele 5 sayfada harf hatası %1'in altında.
- Taranmış Arapça sayfada okunur metin, Tesseract'tan belirgin iyi.
- Arapça hadis metni yazınca ilgili sayfa ilk sonuçlarda.

## 5. Kullanıcı kararı gereken konular
1. Nuqta (dil modeli tabanlı OCR) K70'e rağmen kabul mü? Yalnız okur, sohbet etmez, çıktısı "kontrol edilmedi" etiketli.
2. Model dosyası (≈ 765 MB) APK'da değil. Kullanıcı bilgisayardan ya da telefondan indirip uygulamaya seçer. Uygun mu?
3. Tek sürüm mü, yoksa önce kısa bir "Nuqta telefonda hız ve kalite denemesi" APK'sı, sonra son sürüm mü? Öneri: ikincisi, çünkü hız ölçülmeden tek seferde bitirme riski yüksek.

## Kaynaklar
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
