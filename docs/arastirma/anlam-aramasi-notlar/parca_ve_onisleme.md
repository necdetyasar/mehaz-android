# Parça (passage/chunk) tasarımı ve metin ön işleme — Türkçe ve klasik Arapça fıkıh kitapları için anlam araması

> Yöntem notu: Bu oturumda arxiv.org, jina.ai, core.ac.uk, ciir-publications.cs.umass.edu ve snowflake.com sayfaları **açılamadı** (ağ izni yok). Bu kaynaklardaki bilgiler arama motoru özetlerinden alınmıştır; tam tablolar doğrudan okunmadı. Sayılar bu sınırla birlikte okunmalı. Yalnız Anthropic blog yazısı tam okundu.

## 1. Bağlamsal parça başlığı (kitap adı + bölüm yolu ekleme)

### Takeaway
Anthropic'in ölçümüne göre parçaya bağlam eklemek, top‑20 getirmede başarısızlığı belirgin düşürüyor; ama oradaki bağlam LLM ile üretilmiş. LLM'siz ucuz sürüm (yalnız "Kitab al‑Tahara > Bab al‑Wudu" gibi başlık yolu) için akademik sayı az. Bir 2026 çalışmasına göre bölüm başlıkları "orta düzeyde" katkı veriyor. Telefonda en mantıklı yol: başlık yolunu hem gömme metnine hem BM25 metnine eklemek.

### Cited Findings
- Anthropic "Contextual Retrieval" (Eylül 2024): ölçüt 1 − recall@20. Temel başarısızlık oranı %5,7. Yalnız bağlamsal gömme ile %3,7 (−%35). Bağlamsal gömme ve bağlamsal BM25 birlikte %2,9 (−%49). Üstüne yeniden sıralama (rerank) eklenince %1,9 (−%67) — [Anthropic](https://www.anthropic.com/engineering/contextual-retrieval)
- Aynı yazı: eklenen bağlam genelde 50–100 token. Parçalar "en fazla birkaç yüz token"; maliyet örneğinde 800 token kullanılmış. Yeniden sıralamada önce 150 aday alınıp 20'ye indiriliyor. Modele 20 parça vermek, 5 veya 10 vermekten iyi çıkmış — [Anthropic](https://www.anthropic.com/engineering/contextual-retrieval)
- Aynı yazı: parçalara genel belge özeti eklemek "çok sınırlı kazanç" vermiş. BM25, gömmenin kaçırdığı tam eşleşmeleri (kimlik, kod) yakalıyor; iki sonuç rank fusion ile birleştiriliyor. Yazı başlık eklemeyi ayrıca ölçmüyor — [Anthropic](https://www.anthropic.com/engineering/contextual-retrieval)
- "Utilizing Metadata for Better RAG" (arXiv 2601.11863, Ocak 2026): metadata'yı metin olarak öne/sona eklemek ile çift kodlayıcı karşılaştırılmış. Şirket ve yıl alanları güçlü ayırt edici çıkmış; **bölüm başlıklarının katkısı daha mütevazı**. Kazancın nedeni: aynı belgedeki parçalar birbirine yaklaşıyor, belgeler arası karışma azalıyor. Dezavantaj: öne ekleme yapılırsa metadata her değiştiğinde bütün dizinin yeniden gömülmesi gerekiyor — [arXiv 2601.11863](https://arxiv.org/html/2601.11863) (yalnız arama özeti okundu)
- Uygulayıcı yazısı (sayı yok): başlıklardan bölüp her parçaya başlık yolu "breadcrumb" ekleme, LLM gerektirmiyor. Hibrit aramada önemli, çünkü başlık parça metninde yoksa BM25 tarafı bölüm adını hiç görmüyor — [DEV Community](https://dev.to/kartikeyraj/free-contextual-chunk-headers-heading-aware-chunking-for-hybrid-retrieval-560)
- Snowflake'in finans RAG yazısının arama özeti: her parçaya belge düzeyinde metadata eklemek isabeti artırmış; parça başına ağır LLM özetleri o kadar etkili olmamış (sayfa açılamadı) — [Snowflake](https://www.snowflake.com/en/blog/engineering/impact-retrieval-chunking-finance-rag/)

### Inferences
- Me'haz'da LLM ile parça başına bağlam üretmek telefonda pahalı. Ama fıkıh kitaplarının kitab/bab/fasl yapısı zaten "bağlam"ın en değerli kısmını taşıyor: "Abdest" kelimesi geçmeyen bir cümle, "Kitâbü't‑Tahâre > Abdestin Farzları" yolu sayesinde bulunabilir. Bu ucuz varyant akla yatkın, ama kazancının Anthropic'in %35'i kadar olacağına dair kanıt yok.
- Önerilen biçim: gömülecek metin = `«Kitap adı» › «Kitab» › «Bab» › «Fasl»\n«parça metni»`. Kullanıcıya gösterilen ve vurgulanan metin yalnız parçanın kendisi olmalı; başlık ayrı satırda künye gibi gösterilir.
- BM25 için başlık yolunu ayrı bir alana koyup (bkz. §4) düşük ağırlıkla saymak, metne gömmekten daha esnek. Ağırlık sonradan değiştirilebilir, yeniden dizinleme gerekmez.
- Başlık yolu değişirse (ör. OCR başlığı düzeltildi) gömme yeniden hesaplanmalı. Dizin sürümüne "başlık biçimi sürümü" yazılmalı.

### Gaps
- Bağlamsız ve yalnız başlık yolu eklenmiş parça arasında Arapça/Türkçe dini metinlerde ölçüm bulunamadı.
- Anthropic yazısı başlık/başlık yolu eklemeyi ayrı bir koşul olarak ölçmüyor.

## 2. Parça boyutu, küçükten büyüğe (parent‑child), geç parçalama, çok katmanlı dizin

### Takeaway
Kısa, olgu tipindeki sorularda küçük birimler (önerme/cümle, ~64–128 token) daha iyi getiriyor; uzun cevaplarda 512–1024 token. Yapıya (başlığa) saygı gösteren parçalama, sabit boyutlu pencereleri genelde geçiyor. Fıkıh sorusu çoğu zaman "hüküm cümlesi"ni arar. Bu yüzden şu kurgu öneriliyor: cümle/küçük paragraf düzeyinde bul, paragrafı/sayfayı göster.

### Cited Findings
- Dense X Retrieval (Chen vd., EMNLP 2024): önerme (proposition) düzeyinde dizinleme, 100 kelimelik pasaja göre Recall@20'yi denetimsiz yoğun getiricilerde ortalama +10,1, denetimli getiricilerde +2,2 puan artırmış. En büyük fark yaklaşık 100–200 kelimelik bütçede görülmüş. Bu bütçe ≈10 önerme, ≈5 cümle ya da ≈2 pasaja denk — [arXiv 2312.06648](https://arxiv.org/abs/2312.06648) (arama özeti)
- "Rethinking Chunk Size for Long‑Document Retrieval" (arXiv 2505.21700, 2025): kısa, olgu tipindeki cevaplarda 64–128 token en iyi; uzun cevaplarda 512–1024 token daha iyi — [arXiv 2505.21700](https://arxiv.org/html/2505.21700v2) (arama özeti)
- 36 parçalama stratejisinin karşılaştırması (arXiv 2603.06976): 6 alan, 5 gömme modeli. Yapıdan beslenen ve uyarlanabilir parçalama, sabit boyutlu temel çizgiyi çoğu zaman geçiyor ve daha sağlam; ama hesap maliyeti daha yüksek — [arXiv 2603.06976](https://arxiv.org/html/2603.06976) (arama özeti)
- "Beyond Chunk‑Then‑Embed" (arXiv 2602.16974): basit, yapıya dayalı yöntemler korpus içi getirmede LLM yönlendirmeli yöntemleri geçiyor. Parça boyutu, belge içi etkinlikle orta düzeyde, korpus içi etkinlikle zayıf ilişkili — [arXiv 2602.16974](https://arxiv.org/html/2602.16974v1) (arama özeti)
- Geç parçalama (Late Chunking, Günther vd., Jina, arXiv 2409.04701): önce bütün belge transformer'dan geçiriliyor, sonra token gömmeleri parça parça havuzlanıyor (pooling). Ek eğitim istemiyor. BeIR'de nDCG@10'da ortalama ~%2,7–3,6 göreli kazanç bildirilmiş (üçüncü taraf özeti). Kazanç çok küçük parçalarda en büyük; belge uzadıkça artıyor. SciFact örneği (256 token parça): geleneksel 64,20, geç parçalama 66,10, hiç bölmeden 63,89 — [arXiv 2409.04701](https://arxiv.org/html/2409.04701v3), [GitHub jina-ai/late-chunking](https://github.com/jina-ai/late-chunking) (arama özeti)
- Cümle penceresi yöntemi (LlamaIndex): tek cümle dizinleniyor ve bulunuyor; modele gitmeden önce çevresindeki pencereyle değiştiriliyor (varsayılan her yana 5 cümle, demoda 3) — [LlamaIndex demo](https://developers.llamaindex.ai/python/examples/node_postprocessor/metadatareplacementdemo/)
- Ebeveyn‑belge yöntemi: küçük çocuk parçalar dizinleniyor, eşleşen parçanın bağlı olduğu bölüm döndürülüyor — [futureagi glossary](https://futureagi.com/glossary/parent-document-retriever/). Cümle penceresi ile ebeveyn‑belge yöntemini isabet oranı/MRR ile doğrudan karşılaştıran güvenilir bir ölçüm **bulunamadı**. "Ebeveyn‑çocuk her zaman daha iyi" iddiası kaynaksız bir uygulayıcı sayfasında geçiyor — [genai4a11](https://genai4a11.github.io/concepts/parent-child-chunking.html)

### Inferences
- Önerilen üç katman (hepsi aynı SQLite içinde; kimlikler sayfaya bağlı):
  1. **Cümle** (veya ~1–3 cümlelik "hüküm birimi", en fazla ~128 token). Gömme ve BM25 burada. Sağladığı şey: "doğru cümle".
  2. **Paragraf/fasl parçası** (~200–400 token, başlık sınırında kesilir, aşmaz). Ayrı gömme. Uzun ve açıklama isteyen sorularda işe yarar; cümle sonuçlarıyla RRF'de birleştirilir.
  3. **Sayfa/bölüm** gösterim içindir, dizinlenmez. Sonuçta paragraf gösterilir, cümle vurgulanır, "Kitapta aç" ile sayfaya gidilir.
- Sabit pencere ve örtüşme (overlap) yerine yapısal sınır öneriliyor: başlık > paragraf > cümle. Çok uzun paragraflar cümle sınırında ~300 token'a bölünür ve önceki cümleden 1 cümlelik örtüşme bırakılır.
- Geç parçalama telefonda uygulanabilir. Modelden token düzeyinde çıktı alınıp ortalama havuzlama kodla yapılırsa olur; ama yalnız uzun bağlamlı (≥2k token) gömme modelinde anlamlı. Kazanç küçük (~%3) ve cihazda bellek/süre maliyeti büyük. Önce başlık yolu ekleme denenmeli, geç parçalama "belki sonra" kalmalı.
- Önerme üretmek LLM ister, telefonda dizinleme sırasında pahalı. Cümle, önermeye en yakın ucuz yaklaşımdır.

### Gaps
- Arapça/Türkçe metin için parça boyutu ölçümü bulunamadı. Bütün sayılar İngilizce verilerden geliyor.
- Cümle + paragraf çok katmanlı dizininin tek katmana üstünlüğünü gösteren sayısal kanıt bulunamadı.

## 3. Bulunan parçanın içinden cümle seçme ve bağlamdan koparmama

### Takeaway
Bu konuda doğrudan akademik ölçüm bulunamadı. Öneriler mühendislik çıkarımıdır: cevap cümlesini bul, 1 önceki cümleyi ekle, "karşı görüş" işaretlerini kontrol et.

### Cited Findings
- Cümle penceresi yöntemi: bulunan cümle, çevresindeki cümlelerle genişletilerek gösteriliyor/kullanılıyor (varsayılan ±5, demoda ±3) — [LlamaIndex](https://developers.llamaindex.ai/python/examples/node_postprocessor/metadatareplacementdemo/)
- Dense X: küçük birimler, aynı kelime bütçesinde soruyla ilgili daha çok içerik taşıyor — [arXiv 2312.06648](https://arxiv.org/abs/2312.06648)

### Inferences
- Gösterim kuralı: vurgulanan = en yüksek puanlı cümle. Bağlam = önceki 1 cümle; cümle bir zamirle ya da "bu", "o", "bunun" gibi bir bağlaçla başlıyorsa önceki 2 cümle. Sonraki cümle ise yalnız aynı paragraftaysa ve cümle "şöyledir:", "ki" gibi bir ifadeyle bitiyorsa eklenir.
- Karşı görüş / alıntı tuzağı için basit kural tabanlı uyarı önerilir; kod ile yapılabilir, model gerekmez. Arapça işaretler: `قيل`, `وقال بعضهم`, `خلافا لـ`, `وعند الشافعي`, `والصحيح`, `والأصح`, `فإن قيل… قلنا`. Türkçe işaretler: "denildi ki", "bazılarına göre", "…'ye göre ise", "doğrusu", "itiraz edilirse". Cümle bir "قيل/fe‑in kîle" bloğunun içindeyse karta "Karşı görüş / itiraz bağlamı" etiketi konur ve cevap cümlesi ("قلنا") de gösterilir.
- Mezhep atfı: paragrafta `عند أبي حنيفة`, `وقالا` gibi kişi atfı varsa, gösterilen cümle o atıfla birlikte verilir.
- Bu kurallar küçük bir test kümesiyle (uydurma örneklerle) birim testine bağlanmalı.

### Gaps
- Bağlamdan kopuk alıntı riskini ölçen IR/QA çalışması bulunamadı.
- Klasik Arapça "fe‑in kîle / kulnâ" (فإن قيل/قلنا) yapısının otomatik tespiti için yayın bulunamadı.

## 4. Başlık alanı ağırlıklandırma (BM25F) ve başlığın ayrı gömülmesi

### Takeaway
BM25F, alanlara ayrı ağırlık vermenin standart yoludur; SQLite FTS5'te `bm25(tablo, w1, w2, …)` ile alan ağırlığı verilebilir. Başlıkların katkısı ölçülmüş ama mütevazı. Başlığa düşük‑orta ağırlık ve ayrı bir "başlık gömmesi" ucuz ve geri alınabilir bir yöntem.

### Cited Findings
- Bölüm başlıkları metadata olarak eklendiğinde "daha mütevazı" kazanç sağlıyor (şirket/yıl alanlarına göre) — [arXiv 2601.11863](https://arxiv.org/html/2601.11863)
- BM25F: Robertson, Zaragoza, Taylor, "Simple BM25 extension to multiple weighted fields", CIKM 2004. Önerisi: alan terim frekanslarını ağırlıklarla birleştirip doygunluğu (saturation) tek seferde uygulamak; ayrı BM25 puanlarını toplamamak — [ACM DOI 10.1145/1031171.1031181](https://doi.org/10.1145/1031171.1031181) (bu oturumda açılmadı; bilinen kaynak)
- SQLite FTS5 `bm25()` işlevi sütun başına ağırlık alır — [SQLite FTS5 belgesi](https://www.sqlite.org/fts5.html) (bu oturumda açılmadı)

### Inferences
- FTS5 tablosu `(govde, baslik_yolu, matn)` sütunlarıyla kurulur; başlangıç ağırlıkları örneğin `bm25(fts, 1.0, 2.0, 1.5)`. FTS5'in sütun ağırlığı gerçek BM25F değil, sütun puanlarının ağırlıklı toplamıdır; telefon için yeterli yaklaşıklık. Ağırlıklar küçük bir doğrulama kümesiyle ayarlanmalı.
- Başlık gömmesi: her benzersiz başlık yolu bir kez gömülür (kitap başına yüzlerce; ucuz). Sorgu–başlık benzerliği, parça puanına küçük bir ek (ör. 0,1–0,2 katsayı) olarak ya da RRF'de ayrı bir liste olarak eklenir. Böylece "abdestin farzları" sorusu doğru bab'ın bütün parçalarını yukarı çeker.
- Başlık çok baskın olursa bab içindeki alakasız cümleler de yükselir. Bu yüzden başlık sinyali tek başına sonuç getirmemeli, yalnız sıralamaya katkı vermeli.

### Gaps
- Arapça/Türkçe kitaplarda başlık alanı ağırlığı için ölçülmüş değer bulunamadı.

## 5. Arapça ön işleme (hareke, tatvil, elif/hemze/ye/te marbûta, kök/gövde)

### Takeaway
Arapça IR'de kanıtlar, kök bulmaya karşı **hafif gövdelemeyi** (light stemming; Larkey light10) destekliyor. Standart normalizasyon: harekeleri ve tatvili sil, elif biçimlerini birleştir, ى→ي, ة→ه. BM25 için tam normalizasyon uygun; yoğun gömmede yalnız hafif normalizasyon (hareke + tatvil) daha iyi sonuç vermiş (klasik şiir üzerinde tek çalışma).

### Cited Findings
- Larkey, Ballesteros, Connell (SIGIR 2002): hafif gövdeleme = küçük bir ön ek/son ek kümesini kesmek; iç ekler, kalıp ve kök ile uğraşmamak. En iyi hafif gövdeleyici, kök bulan morfolojik çözümleyiciden daha etkili çıkmış (TREC‑2001) — [UMass PDF](https://ciir-publications.cs.umass.edu/pub/web/getpdf.php?id=249), [DBLP](https://dblp.org/rec/conf/sigir/LarkeyBC02.html) (arama özeti)
- light10: belirlilik takılarını ve 10 son eki kesiyor; Lemur araç takımına girmiş ve yaygınlaşmış — [UMass](https://maroo.cs.umass.edu/pub/web/getpdf.php?id=254) (arama özeti; Scribd kopyası ikincil)
- Larkey/Connell normalizasyonu: hareke ve noktalama silme; إ/أ/آ → ا (konumdan bağımsız); tatvil (ـ) silme — [UMass PDF](https://ciir-publications.cs.umass.edu/pub/web/getpdf.php?id=249) (arama özeti)
- Aljlayl & Frieder: hafif gövdeleme, kök tabanlı yaklaşımı isabette anlamlı biçimde geçiyor — [Georgetown PDF](https://ir.cs.georgetown.edu/downloads/p340-aljlayl.pdf) (arama özeti)
- Farasa (Abdelali, Darwish, Durrani, Mubarak, NAACL 2016 demo): bölütleyici (segmenter); IR görevinde diğer bölütleyicileri (Stanford, MADAMIRA) geçmiş ve bir mertebeden fazla hızlı. Saf Java, bağımlılıksız, açık kaynak — [ACL N16‑3003](https://aclanthology.org/N16-3003/), [ACL L16‑1170](https://aclanthology.org/L16-1170/) (özet)
- Klasik Arapça şiir getirme (arXiv 2610.31821, 2026): yoğun kodlayıcılar için hafif normalizasyon (hareke + tatvil silme) Recall@5'te daha iyi. BM25 ve sözcük örtüşmesi için tam normalizasyon (yazım varyantlarını birleştirme) uygun — [arXiv 2610.31821](https://arxiv.org/pdf/2610.31821) (arama özeti)
- Darwish & Magdy, *Arabic Information Retrieval* (2014 monografi): genel başvuru — [PDF](https://homepages.inf.ed.ac.uk/wmagdy/PDF/ArabicIR.pdf)

### Inferences
- **BM25 alanı için Kotlin hattı** (bütünü basit kod):
  1. NFC normalizasyonu.
  2. Harekeleri sil (U+064B–U+0652, U+0670 hançere elif, U+0653–U+065F, Kur'an işaretleri U+06D6–U+06ED).
  3. Tatvili (U+0640) sil.
  4. أ إ آ ٱ → ا; ى → ي; ة → ه; ؤ → و; ئ → ي (son ikisi tartışmalı, isteğe bağlı).
  5. Durak kelimeleri at.
  6. light10 tarzı hafif gövdeleme. Ön ekler: وال، بال، كال، فال، لل، ال، و (kelime ≥4 harfse). Son ekler: ها، ان، ات، ون، ين، يه، ية، ه، ة، ي (kalan ≥2 harf). Kesin liste UMass makalesinden doğrulanmalı.
  Gövdesiz (yalnız normalize) biçim de ayrı bir sütunda tutulup tam eşleşmeye ek puan verilebilir.
- **Gömme için**: yalnız hareke ve tatvil sil; elif/ye/te marbûta birleştirme ve gövdeleme yapma. Model eğitim verisi çoğunlukla harekesiz. Gösterimde ise **asıl harekeli metin** kullanılır; vurgulama için karakter konum eşlemesi (offset map) tutulur.
- Kök tabanlı arama (ISRI/Khoja tarzı) BM25'in ana yolu olmamalı; kanıtlar hafif gövdelemenin daha iyi olduğunu söylüyor. Kök yalnız "kök ve lügat" gibi keşif özelliklerinde ayrı bir alanda kullanılabilir.
- Farasa Java'da ama yük olarak büyük. Lisansı ve boyutu kontrol edilmeden önerilmez; light10 kodu ~50 satır.

### Gaps
- Klasik/fıkıh Arapçası (tamamen harekeli şerh metni) üzerinde gövdeleyici karşılaştırması bulunamadı. Larkey'in verisi modern haber metni (TREC‑2001).
- ISRI, Tashaphyne, Snowball Arabic ve CAMeL Tools için IR ölçümü bu oturumda bulunamadı.
- light10'un tam ek listesi doğrudan doğrulanamadı (PDF açılamadı).

## 6. Türkçe ön işleme (Snowball, Zemberek, ilk 5 harf kesme)

### Takeaway
Can vd.'ne göre (JASIST 2008) basit kelime kesme (ilk n harf; SIGIR 2006 sürümünde 5 harf etkili), derlem istatistikli kesme ve lemmatizer tabanlı gövdeleme benzer etkinlik veriyor. Hiç gövdelememe daha kötü. Telefonda ilk 5 harf kesme en ucuz ve kanıtlı yol.

### Cited Findings
- Can, Kocberber, Balcik, Kaynak, Öcalan, Vursavas, "Information retrieval on Turkish texts", JASIST 59(3):407–421, 2008. 408.305 belge, 72 sorgu. Basit kesme, derlem istatistikli kesme ve lemmatizer tabanlı gövdeleyici benzer etkinlik vermiş — [Bilkent deposu](https://repository.bilkent.edu.tr/items/5be10741-6b40-44ba-b324-9e7951d54c03), [RePEc](https://ideas.repec.org/a/bla/jamist/v59y2008i3p407-421.html)
- SIGIR 2006 öncül sürümü: 5 harf ön ek kesme etkili bir getirme ortamı sağlıyor. Aynı çalışma, lemmatizer tabanlı gövdeleyicinin çeşitli eşleştirme işlevlerinde anlamlı biçimde daha iyi olduğunu da söylüyor — [CORE PDF](https://core.ac.uk/download/52933598.pdf) (arama özeti; iki sürüm arasında vurgu farkı var: JASIST "benzer", SIGIR "lemmatizer anlamlı daha iyi")
- Lemur araç takımıyla Türkçe deneyler: Zemberek (lemmatizer) en iyi; gövdeleme tüm modellerde %20'ye varan iyileşme sağlıyor — [arXiv 1405.1740](https://arxiv.org/pdf/1405.1740) (arama özeti)
- Snowball Türkçe gövdeleyicisi yalnız isim ve isim‑fiil eklerini kesiyor, çünkü IR için isim gövdeleri önemli — [Snowball](https://snowballstem.org/algorithms/turkish/stemmer.html)
- 3/4/5 harf kesme ile Snowball ve Zemberek'i karşılaştıran Türkçe çalışma var; sayılar özetle görünmedi — [DergiPark](https://dergipark.org.tr/en/download/article-file/35587)

### Inferences
- BM25 için iki alan önerilir: (a) küçük harfe çevrilmiş tam kelime, (b) ilk 5 harf ("F5").
  - Küçük harfe çevirmede **Türkçe yerel ayar** kullanılmalı: I→ı, İ→i (`lowercase(Locale("tr"))`).
  - Apostrofla ayrılmış özel isim ekleri kesilir: "Ebû Hanîfe'ye" → "ebû hanîfe".
  - Şapkalar (â, î, û) için iki biçim düşünülebilir: şapkalı ve şapkasız. Dizinde şapkasız tutulur, gösterimde orijinal kalır.
  - Transkripsiyon harfleri (ḥ, ṣ, ʿ vb.) temel harfe indirilir.
- Zemberek Java'da (Kotlin'den kullanılabilir) ama sözlük ve model boyutu büyük. Kanıtlar F5'in yakın sonuç verdiğini söylediğinden ilk sürüm için F5 + Snowball Türkçe (Snowball'ın Java portu mevcut) yeterli. Zemberek ancak ölçümle kazanç görülürse eklenmeli.
- Gömme için Türkçe metne kesme/gövdeleme uygulanmaz; yalnız boşluk/Unicode normalizasyonu yapılır.
- Numaralı başlıklar ("4. Abdestin Farzları"): numara başlık yolundan ayrılır ve ayrı alanda saklanır. Başlık metni hem başlık alanına hem gömme önekine girer.

### Gaps
- F5'in MAP sayıları doğrudan okunamadı (PDF erişimi yok).
- Dini/Osmanlıca kökenli kelime yoğun çeviri metinlerinde F5'in davranışı ölçülmemiş. Örneğin "teyemmüm" ve "teyakkun" ilk 5 harfte ("teyem" / "teyak") ayrışıyor, ama "mesh" gibi kısa kelimeler kesilmiyor.

## 7. Şerh içinde parantezli matn

### Takeaway
Doğrudan yayın bulunamadı. Öneri, BM25F/alan mantığından çıkarılmıştır: matn'ı işaretle, ayrı alanda dizinle, gösterimde ayırt et.

### Cited Findings
- Alan bazlı ağırlıklandırma (BM25F) çok alanlı belgeler için standart yöntem — [Robertson vd. CIKM 2004](https://doi.org/10.1145/1031171.1031181)
- Metadata/alan bilgisini metne eklemek parçaları belge içinde birbirine yaklaştırıyor — [arXiv 2601.11863](https://arxiv.org/html/2601.11863)

### Inferences
- Dizinleme sırasında `( … )` içindeki metin, ancak harekeli ve uzunsa (ör. ≥3 kelime) ve parantez dengeliyse matn adayı sayılır. İşaretlenmiş biçim: `<matn>…</matn>` aralıkları (karakter konumu).
- BM25'te ayrı `matn` sütunu kullanılır; aynı metin gövdede de kalır.
- Gömme: şerh parçası bütün hâliyle gömülür. Ayrıca matn cümleleri kendi kimliğiyle ayrı birim olarak gömülür; bağlantı: matn birimi → içinde geçtiği şerh parçaları.
- Gösterimde matn kalın/farklı renkle verilir ve "Metin (matn)" / "Şerh" etiketi taşır. Kullanıcı "metinde ne diyor" diye sorarsa matn alanı öne çıkarılır.
- Uyarı: parantez her zaman matn değildir (ayet işareti, kısa açıklama da olabilir). Kitap biçiminde (docs/03_OKUYUCU) matn için açık bir işaret varsa o kullanılmalı; sezgisel ayrım "kontrol edilmedi" sayılmalı.

### Gaps
- Klasik Arapça şerh/matn ayrımı için otomatik yöntem veya değerlendirme bulunamadı.
