# Boru hattı teknikleri: Türkçe sorudan Türkçe + klasik Arapça fıkıh metnine çapraz dil arama

> **Kaynak erişimi uyarısı:** Bu oturumda arxiv.org, huggingface.co ve trec.nist.gov sayfaları açılamadı (ağ izin listesinde değiller). Aşağıdaki bulgular arama motoru özetlerinden alındı; makalelerin tabloları doğrudan okunamadı. Bu yüzden bazı kesin sayılar eksik ve "Boşluklar" bölümünde belirtildi. Tam sayılar için bu üç alan adına izin verilmesi gerekir.
> "Görüş" diye işaretlenen her şey kanıtlanmış değil, araştırmacının yorumudur.

## 1. Hibrit arama: BM25 + yoğun vektör birleştirme (RRF mi ağırlıklı toplam mı; dil başına mı)

### Özet
Hibrit (anahtar kelime + yoğun vektör) birleştirme çok dilli ölçütlerde tutarlı kazanç verir. Etiketli veri yoksa RRF (k=60) güvenli, sıfır ayar gerektiren bir varsayılandır. Az sayıda etiketli örnekle ayarlanmış dışbükey birleşim (normalize skorların ağırlıklı toplamı, convex combination) RRF'yi geçer.

### Kaynaklı bulgular
- BGE-M3 makalesi tek modelde yoğun (dense), seyrek (sparse) ve çok vektörlü aramayı birleştiriyor. MIRACL ve MKQA gibi çok dilli ve çapraz dilli ölçütlerde en iyi sonuçları raporluyor. — [BGE-M3, arXiv 2402.03216](https://arxiv.org/abs/2402.03216)
- BGE-M3'ün MIRACL hibrit skoru `s_dense + 0.3 * s_sparse` biçiminde bir ağırlıklı toplam. Seyrek skor önceden 100² ile çarpıldığı için Pyserini'deki eşdeğer alfa değeri 0.3 değil 3e-5. — [bge-m3_miracl_2cr yeniden üretim veri kümesi (HF)](https://huggingface.co/datasets/hanhainebula/bge-m3_miracl_2cr)
- BGE-M3 ekibi Temmuz 2024'te MIRACL sonuçlarını düzeltti. Genel skor yükseldi, ancak deney sonucu değişmedi. Sayı alıntılanacaksa v2 veya sonraki arXiv sürümü kullanılmalı. — [BGE-M3 model kartı kopyası (HF)](https://huggingface.co/jpbalarini/bge-m3)
- Bruch, Gai ve Ingber (SIGIR/TOIS 2023) şunları buldu:
  - RRF parametrelerine duyarlıdır.
  - Dışbükey birleşimin öğrenilmesi normalizasyon seçimine büyük ölçüde duyarsızdır.
  - Dışbükey birleşim hem alan içi hem alan dışı veride RRF'yi geçer.
  - Ayarlanmış (tuned) bir RRF, alan dışı veriye kötü genellenir.
  - Dışbükey birleşimin tek parametresi az örnekle ayarlanabilir ve yorumlanması kolaydır.
  - Varsayılan sabitle kullanılan RRF ise alan dışı veride özellikle etkilidir, yani sıfır-atış (zero-shot) için sağlam bir seçimdir.
  — [An Analysis of Fusion Functions for Hybrid Retrieval, arXiv 2210.11934](https://arxiv.org/abs/2210.11934); [Pinecone özeti](https://www.pinecone.io/research/an-analysis-of-fusion-functions-for-hybrid-retrieval/md/)
- Bu çalışmanın karşı çıktığı önceki çalışma (Chen ve ark. 2022), RRF'nin parametresiz olduğu ve sıfır-atış kullanılabildiği için daha uygun olduğunu savunuyordu. — [arXiv 2210.11934](https://arxiv.org/abs/2210.11934)
- NeuCLIR 2023 çok dilli (MLIR) görevinde sistemler üç dilin koleksiyonunu aramak ve tek, birleşik bir sıralı liste üretmek zorundaydı. Yani dilleri birleştirme sorunu resmî bir görev olarak tanımlandı. — [TREC 2023 NeuCLIR Overview, arXiv 2404.08071](https://arxiv.org/abs/2404.08071)
- Aynı ekibin Çok Dilli Translate-Distill (MTD) çalışması, birden fazla belge dili için eğitilen ColBERT-X modellerinin Multilingual Translate-Train ile eğitilenleri geçtiğini raporluyor. — [Distillation for Multilingual IR, arXiv 2405.00977](https://arxiv.org/abs/2405.00977)
- NeuCLIRBench'in yeniden sıralama tabanı (reranking baseline) üç yöntemin birleşimidir: tek vektörlü çift kodlayıcı, çok vektörlü çift kodlayıcı ve öğrenilmiş seyrek arama. — [NeuCLIRBench, arXiv 2511.14758](https://arxiv.org/abs/2511.14758)

### Çıkarımlar
- **Görüş:** Me'haz'da etiketli soru–sayfa çifti yok. Bu nedenle ilk adım için RRF (k=60) doğru seçim. 30–50 soruluk küçük bir altın küme hazırlanınca dışbükey birleşime geçilebilir (Bruch ve ark.'ın "az örnekle ayarlanır" bulgusu buna uyuyor).
- **Görüş:** Dil başına ayrı aday listesi + kota yaklaşımının doğrudan kanıtı bulunamadı (bkz. Boşluklar). Yine de iki sebeple makul:
  - Türkçe BM25, Türkçe soruyla doğrudan sözcük eşleşmesi bulur. Arapça BM25 ise yalnız çeviri veya genişletme sonrası eşleşir. Ham skorlar karşılaştırılamaz.
  - Çok dilli gömme (embedding) modelleri bilinen bir eğilim taşır: aynı dildeki metni yüksek puanlar (dil yanlılığı).
  Pratik öneri: Türkçe ve Arapça için ayrı ayrı BM25 + yoğun RRF hesapla, sonra iki listeyi sırayla serpiştir (interleave) ya da her dile en az N yer ayıran kotayla birleştir. Depodaki 1.23.1 görevinde zaten bir "dil kotası" var. Bu yaklaşım o kararla uyumlu.
- Arapça yoğun skorlar için ayrı eşik kullanmak da aynı gerekçeyle desteklenir (görüş).

### Boşluklar
- MIRACL tablolarındaki kesin sayılar alınamadı (arxiv erişimi kapalı): BM25, BGE-M3 dense, sparse, dense+sparse ve "All" ortalamaları ile Arapça (ar) sütunu.
- NeuCLIR MLIR görevinde dil başına birleştirmenin (kota veya serpiştirme), tek havuz birleştirmeyle sayısal karşılaştırması bulunamadı.
- Vespa, Weaviate ve Elastic blog yazılarındaki ölçülmüş hibrit kazançlara bu turda bakılamadı.

## 2. Sorgu çevirisi (translate-test) mi, saf çapraz dilli yoğun arama mı

### Özet
NeuCLIR ve öncesindeki kanıtlar aynı yönü gösteriyor: çeviri (sorgu ya da belge çevirisi) sıfır-atış dilden bağımsız yoğun temsillerden daha güçlü. En iyi sonuçlar ise çeviriyle eğitilmiş/damıtılmış çapraz dilli modeller, birleştirme (fusion) ve büyük yeniden sıralayıcılarla elde ediliyor.
Me'haz için çıkarım: Türkçe soruyu Arapçaya çevirip (ya da Arapça terimlerle genişletip) Arapça BM25 + yoğun arama yapmak, yalnız çapraz dilli gömmeye güvenmekten daha sağlam görünüyor.

### Kaynaklı bulgular
- 2022 NeuCLIR verisiyle yazılan bir tabanlar makalesi şunu buldu:
  - Sorgu çevirisi ve belge çevirisi sinir ağı çağına iyi uyum sağlıyor.
  - Dilden bağımsız temsiller, sorgu ya da belge çevirisi kadar etkili görünmüyor.
  — [Simple Yet Effective Neural Ranking and Reranking Baselines for CLIR, arXiv 2304.01019](https://arxiv.org/abs/2304.01019)
- NeuCLIR 2023'te 6 takım ve koordinatörler toplam 220 koşu (run) gönderdi. Yeniden sıralama koşularının giriş listesi, belge çevirisi kullanan BM25 çıktısıydı. — [TREC 2023 NeuCLIR Overview](https://arxiv.org/abs/2404.08071)
- 2022 NeuCLIR'de Translate-Train ile eğitilen ColBERT-X modelleri, uçtan uca en etkili yoğun arama modelleriydi. En etkili gönderim ise mT5-XXL (13 milyar parametre) tabanlı MonoT5 yeniden sıralayıcısıydı. — [HLTCOE at TREC 2023 NeuCLIR, arXiv 2404.08118](https://arxiv.org/abs/2404.08118)
- HLTCOE'nin 2024 gönderimleri şunları birleştirdi: PLAID (ColBERT), mT5 yeniden sıralayıcı, GPT-4 yeniden sıralayıcı, skor birleştirme ve belge çevirisi. 2023'ün en etkili uçtan uca yoğun modelleri Translate-Distill modelleriydi. NeuCLIR'in birincil ölçütü nDCG@20. — [HLTCOE at TREC 2024 NeuCLIR, arXiv 2510.00143](https://arxiv.org/abs/2510.00143)
- Translate-Distill'in iki temel bulgusu:
  - Çapraz dilli bir çift kodlayıcı (dual-encoder), çapraz kodlayıcı (cross-encoder) öğretmenlerden damıtılınca çok güçleniyor.
  - Çok dilli ön eğitimli kodlayıcıların sıfır-atış kullanımı "suboptimal" kalıyor.
  Yazarlar sorgu anında makine çevirisinin hesaplama açısından pahalı olduğunu da not ediyor. — [Translate-Distill, arXiv 2401.04810](https://arxiv.org/abs/2401.04810)
- XOR-TyDi'de DR.DECR (damıtmayla güçlendirilmiş çok dilli yoğun arayıcı), ince ayarlı ColBERT tabanını Recall@5k-token'da 25,4 puan (alan içi) ve 14,9 puan (sıfır-atış) geçti. Bu, makine çevirisi (MT) tabanlı çözüme göre kaybın büyük kısmını geri kazanıyor. Yani MT tabanlı yol orada hâlâ güçlü bir referans. — [arXiv 2112.08185](https://arxiv.org/abs/2112.08185)
- Sadeghi ve Lin (SIGIR-AP 2026), çevrilip sonra LLM ile genişletilen sorgularla BM25 aramasını inceliyor. Yöntem NeuCLIR 2023–2024'te, denenen 14 LLM omurgasının hepsinde yalnız çeviriyle yapılan aramayı geçiyor. — [Sadeghi & Lin, SIGIR-AP 2026](https://cs.uwaterloo.ca/%7Ejimmylin/publications/Sadeghi_Lin_SIGIR-AP2026a.pdf)
- Çok dilli LLM'lerle CLIR üzerine 2025 tarihli bir derleme, çapraz dilli gömmeler ve çok dilli LLM'lerin yeni bir paradigma getirdiğini söylüyor. Bunu, çeviriyle desteklenen klasik tek dilli arama yaklaşımıyla karşılaştırıyor. — [Bridging Language Gaps, arXiv 2510.00908](https://arxiv.org/abs/2510.00908)

### Çıkarımlar
- Me'haz'da belge çevirisi (Arapça kitapların tamamını Türkçeye çevirmek) cihazda pratik değil. Sorgu tarafında çeviri veya genişletme ise ucuz: tek bir kısa üretim, birkaç saniye. Bu nedenle **sorgu tarafı çeviri/genişletme + Arapça BM25 + yoğun arama** en uygun yol (görüş).
- NeuCLIR'de sorgular haber konularıdır, belgeler ise Farsça/Rusça/Çince haberlerdir. Klasik fıkıh Arapçası, haber Arapçasından belirgin biçimde farklıdır (görüş). Hazır çeviri modelleri (TranslateGemma dahil) "mesh", "farz", "veli" gibi terimleri fıkıh terminolojisine değil gündelik dile çevirebilir. Bu, alan sözlüğünü (Bölüm 4) değerli kılar.
- **Görüş:** TranslateGemma 4B ile tam cümle çevirisi, Gemma E4B ile terim listesi üretimine göre daha az uydurma (halüsinasyon) içerebilir. Ancak soru kalıbını ("Şafii mezhebine göre ... nasıl kıyılır") da Arapçaya taşır, ki bu BM25 için gürültüdür. En iyisi çeviri çıktısını da Bölüm 6'daki soru-sözcüğü temizliğinden ve sözlük doğrulamasından geçirmek.

### Boşluklar
- NeuCLIR 2022–2024'te sorgu çevirisi ile belge çevirisi ve saf çok dilli yoğun aramanın nDCG@20 sayısal karşılaştırması alınamadı (overview PDF'leri açılamadı).
- CLIRMatrix'te Türkçe→Arapça yönü için sonuç aranmadı (arama bütçesi yetmedi).
- Türkçe→klasik Arapça çevirinin arama kalitesine etkisi hakkında hiçbir yayın bulunamadı.

## 3. LLM ile sorgu genişletme (Arapça fıkıh terimleri, HyDE, query2doc, çoklu sorgu)

### Özet
LLM ile sorgu genişletme BM25'e İngilizcede %3–15 kazanç verir ve özellikle zor sorularda işe yarar. Çapraz dilli genişletme, tabanı en zayıf dillerde en büyük kazancı sağlar. Maliyet LLM çağrısının gecikmesidir.
Cihazdaki küçük bir LLM için uzun bir hipotetik pasaj (HyDE/query2doc) yerine kısa, JSON biçimli bir terim listesi üretip bu terimleri dizin sözlüğüne karşı doğrulamak daha uygun görünüyor (görüş).

### Kaynaklı bulgular
- query2doc (Wang, Yang, Wei, EMNLP 2023):
  - LLM'e sahte bir belge yazdırıp sorguya ekleyerek, ince ayar yapmadan BM25'i ad-hoc arama veri kümelerinde %3–15 iyileştiriyor.
  - Kazanç en çok TREC DL'nin zor sorgularında görülüyor.
  - Yoğun arayıcılara da yardım ediyor.
  — [query2doc, ACL Anthology 2023.emnlp-main.585](https://aclanthology.org/2023.emnlp-main.585); [Microsoft Research sayfası](https://www.microsoft.com/en-us/research/publication/query2doc-query-expansion-with-large-language-models/)
- query2doc'un maliyeti: Bir takip analizine göre LLM çağrısı 2000 ms'nin üstünde sürüyor ve genişletilmiş sorguyla dizin araması 16 ms'den 177 ms'ye çıkıyor. Bu bilgi arama motoru özetinden alındı, birincil tablo görülmedi. — [query2doc arXiv 2303.07678](https://arxiv.org/abs/2303.07678)
- HyDE (Gao ve ark., ACL 2023):
  - Talimat izleyen bir LLM hipotetik bir belge yazar, denetimsiz bir kodlayıcı (Contriever) bu belgeyi gömer ve gerçek belgeler o gömmeyle aranır.
  - TREC DL19'da nDCG@10 44,5'ten (Contriever) 61,3'e çıkıyor. Bu sayı ikincil bir özetten.
  - İngilizce dışı denemeler Mr.TyDi'nin Svahili, Korece, Japonca ve Bengalce alt kümelerinde mContriever ile yapıldı. **Arapça ve Türkçe denenmedi.**
  — [HyDE, ACL 2023.acl-long.99](https://aclanthology.org/2023.acl-long.99); [ikincil özet](https://finisky.github.io/en/hyde-paper-summary/)
- Çok dilli LLM'lerle çapraz dilli sorgu genişletme (Kasım 2025):
  - Çapraz dilli genişletme, en zayıf tabana sahip dillerde en büyük iyileşmeyi sağlıyor.
  - Hangi istem (prompt) tekniğinin etkili olacağını büyük ölçüde sorgu uzunluğu belirliyor.
  — [Generative Query Expansion with Multilingual LLMs for CLIR, arXiv 2511.19325](https://arxiv.org/abs/2511.19325)
- "Query Expansion by Prompting LLMs" (Jagerman ve ark. 2023) da bu alandaki temel çalışmalardan biri olarak çıktı. İçeriği bu turda okunamadı. — [arXiv 2305.03653](https://arxiv.org/abs/2305.03653)

### Çıkarımlar (çoğu görüş)
- **Hata türleri:**
  - HyDE ve query2doc uzun, akıcı metin üretir. Küçük bir modelde bu metin yanlış hüküm veya yanlış mezhep görüşü içerebilir.
  - Arama tarafında bu hatanın zararı sınırlıdır, çünkü yalnız aramayı yönlendirir. Ancak yanlış terimler yanlış bölümleri öne çıkarır (konu kayması, topic drift).
  - Proje kuralı gereği üretilen metin hiçbir zaman kaynak olarak gösterilmemeli. Hipotetik pasaj yalnız gömme için kullanılıp atılmalı.
- **Kısıtlı çıktı biçimi (görüş):** Modelden en fazla 8 Arapça terimlik bir JSON listesi istenmeli. Örnek: `{"ar":["الوضوء","فروض الوضوء","أركان الوضوء"]}`. Kısa çıktı süreyi azaltır, çözümlemesi (parse) kolaydır ve doğrulanabilir.
- **Sözlükle doğrulama (görüş):** Her terim aynı normalizasyondan geçirilmeli: hareke ve tatvil silme, elif/ye/te-merbuta birleştirme. Sonra FTS5 dizininde gerçekten geçip geçmediğine bakılmalı. Bunun için `fts5vocab` sanal tablosu kullanılabilir; bu tablo terim ve belge sayısını verir. Şu terimler atılmalı:
  - Dizinde hiç geçmeyen terimler.
  - Çok sık geçen terimler (örneğin belgelerin %20'sinden fazlasında geçenler).
  Çok sözcüklü terimler FTS5 içinde ifade (phrase) sorgusuyla, yakınlık için `NEAR` ile denenmeli.
  Bu, uydurma terimleri büyük ölçüde zararsız hâle getirir. Doğrulama ilkesi, Sadeghi & Lin'in "LLM'le genişlet, sonra BM25" yaklaşımına uyuyor, ancak doğrulama adımının kendisi için yayımlanmış bir ölçüm bulunamadı.
- **HyDE'nin cihaz maliyeti (görüş):**
  - Gemma E4B ile 60–100 Arapça sözcük üretmek birkaç saniye sürer.
  - Elde edilen tek gömme, EmbeddingGemma ile Arapça pasajlara karşı aynı dilde (Arapça–Arapça) eşleşme sağlar. Bu çapraz dil yanlılığını azaltabilir.
  - Önerilen sıra: önce terim genişletme. HyDE ise ikinci tur olarak eklenmeli: yalnız ilk turda Arapça aday zayıf kalırsa çalışsın.
- Çoklu sorgu (multi-query) her ek sorgu için arama maliyetini artırır. RRF ile birleştirilebilir.

### Boşluklar
- HyDE ve query2doc'un Arapça hedefli çapraz dilli aramadaki kazancı için sayı bulunamadı.
- Küçük (≤4B) cihaz içi modellerle sorgu genişletme kalitesi için yayımlanmış ölçüm bulunamadı.
- arXiv 2511.19325'in ayrıntılı sayıları ve hangi dilleri içerdiği okunamadı.

## 4. İki dilli alan sözlüğü / sözlük tabanlı sorgu çevirisi

### Özet
Sözlük tabanlı CLIR iyi bir kapsama stratejisiyle diğer yöntemlerle başa baş çıkabilir. Paralel metinden çıkarılan, alana duyarlı çeviri olasılıkları makine çevirisini geçebilmiştir.
Temel riskler: belirsizlik (doğru karşılığı seçmek), sözlükte olmayan terimler (OOV) ve çok sözcüklü ifadeler. Hizalama hataları da otomatik çıkarılan sözlüklere hata sokar.

### Kaynaklı bulgular
- Nie (1998): Paralel metinlerden kurulan olasılıksal bir çeviri modeli, küçük bir iki dilli sözlükle desteklenince CLIR görevinde makine çevirisi sistemlerini geçti. Paralel metinden gelen çeviriler, eğitim külliyatının alanına duyarlıdır. — [Nie, VLC 1998](https://aclanthology.org/www.mt-archive.info/VLC-1998-Nie.pdf)
- Bir tez bölümüne göre, yeterli çeviri kapsamını sağlayan stratejilerle sözlük tabanlı CLIR diğer CLIR yöntemleri kadar iyi çalışabilir. 1970'lerde elle hazırlanmış iki dilli bir eşanlamlılar sözlüğü (thesaurus), tek dilli aramaya yakın başarı göstermişti. — [Cambridge UCAM-CL-TR-616](https://www.cl.cam.ac.uk/techreports/UCAM-CL-TR-616.pdf)
- Saralegi (Baskça–İngilizce) sözlük tabanlı sorgu çevirisinin ana sorunlarını sıralıyor: doğru karşılığı seçmek, sözlükte olmayan terimler ve çok sözcüklü ifadelerin çevirisi. — [LREC 2010 Saralegi](https://aclanthology.org/www.mt-archive.info/LREC-2010-Saralegi.pdf)
- Alana özel sözlükler bile teknik terimleri tam kapsamaz. — [Zhou ve ark. 2012](https://www.cl.uni-heidelberg.de/courses/ws13/clir/ZhouETAL12.pdf)
- Otomatik çıkarılan sözlükler, paralel metnin yanlış hizalanmasından ve çıkarım belirsizliklerinden kaynaklanan hatalar içerebilir. — [ABD patenti US8775154B2](https://patents.google.com/patent/US8775154)

### Çıkarımlar (görüş)
- Fıkıh terminolojisi kapalı ve tekrarlı bir kümedir: abdest/الوضوء, gusül/الغسل, mesh/المسح على الخفين, nikâh/النكاح, veli/الولي, şahit/الشهود, farz/فرض, rükün/ركن, şart/شرط, sünnet/سنة, müddet/مدة. Birkaç yüz kayıtlık elle düzeltilmiş bir çekirdek sözlük, sık sorulan konuların büyük kısmını kapsar. Bu sözlük LLM'den önce, deterministik olarak (her seferinde aynı sonucu veren bir kuralla) uygulanır. Sözlükte bulunamayan terimler için LLM genişletmesi devreye girer.
- **Ucuz kurulum:** Minhâc gibi bir metnin Türkçe tercümesi ile Arapça metni bölüm/mesele başlığı düzeyinde hizalanabilir (başlıklar zaten paralel). Ardından:
  - Her Türkçe başlık terimi için Arapça başlıklarda birlikte geçen sözcüklere bakılır (eş-geçiş ve PMI, yani iki sözcüğün beklenenden ne kadar sık birlikte geçtiğini ölçen bir istatistik).
  - Ya da EmbeddingGemma ile Türkçe ve Arapça başlıklar arasında en yakın komşu eşlemesi yapılır.
  Sonuç adaylar elle onaylanır. Patentteki hizalama hatası uyarısı nedeniyle insan onayı önemli.
- Depodaki "6.7c Kök ve lügat" görevi bir Arapça kök ve lügat altyapısı kurmuş olabilir. Bu, sözlük kayıtlarını köke bağlayarak Arapça çekim varyantlarını (الوضوء/وضوء/توضأ) yakalamakta yardımcı olabilir.
- Sözlük de LLM çıktısı gibi dizin sözlüğüne karşı doğrulanmalı.

### Boşluklar
- Hukuk veya din gibi alana özel CLIR'de, elle hazırlanmış terim sözlüğünün güncel sinir ağı yöntemlerine karşı ölçülmüş katkısı bulunamadı.
- Türkçe–Arapça fıkıh sözlüğü veya paralel külliyat çalışması bulunamadı.

## 5. Çapraz kodlayıcı yeniden sıralayıcılar ve LLM ile yeniden sıralama

### Özet
Çok dilli ölçütlerde bge-reranker-v2-m3 güçlü bir referanstır; bulunan tablolarda Qwen3-Reranker-0.6B ve jina-reranker-v2'nin önünde görünüyor. jina-reranker-v2-base-multilingual'ın lisansı **ticari olmayan kullanımla sınırlı (CC-BY-NC-4.0)**; bu, kütüphanenin dağıtımı için engel olabilir.
NeuCLIR'de en iyi koşular hep büyük yeniden sıralayıcılarla (mT5-XXL MonoT5, GPT-4) elde edildi. Yeniden sıralama, CLIR'de en büyük tek kazanç adımlarından biridir.

### Kaynaklı bulgular
- MIRACL nDCG@10, Querit-Reranker makalesindeki dil başına tablo:
  - bge-reranker-v2-m3 görülen dil sütunlarında Qwen3-Reranker-0.6B'nin önünde (örnek değerler: 67,64 / 75,51 / 77,36'ya karşı 59,59 / 65,80 / 66,88).
  - Qwen3-Reranker-0.6B'nin ortalaması 72,11.
  - Sütunların hangi dillere ait olduğu özetten okunamadı.
  — [Querit-Reranker, arXiv 2606.19037](https://arxiv.org/abs/2606.19037)
- Jina'nın kendi v3 duyurusundaki MIRACL değerleri: jina-reranker-v3 (0,6B) 66,83; jina-reranker-v2 63,65; Qwen3-Reranker-0.6B 57,70. Bu tabloda bge-reranker-v2-m3 yok. Kurulum, Querit tablosundan farklı. — [Jina reranker v3 duyurusu](https://jina.ai/news/jina-reranker-v3-0-6b-listwise-reranker-for-sota-multilingual-retrieval/)
- LAMAR makalesinde ilk 20 aday üzerinde nDCG@10: bge-reranker-v2-m3 75,23; jina-reranker-v2-base-multi 66,50; Qwen3-Reranker-0.6B 64,89. Bu tablo XQuAD üzerinde, MIRACL değil. Makalenin dil başına tablolarında ar sütunu ve gte-multilingual-reranker-base satırı var. — [LAMAR, arXiv 2607.22042](https://arxiv.org/abs/2607.22042)
- jina-reranker-v2-base-multilingual: 278M parametre, çapraz kodlayıcı, 24 dilde eğitilmiş ve 100'den fazla dili destekliyor. Lisansı **CC-BY-NC-4.0**. — [Jina model sayfası](https://jina.ai/models/jina-reranker-v2-base-multilingual/)
- bge-reranker-v2-m3 model kartı modeli "hafif, güçlü çok dilli yetenekli" diye tanımlıyor. Lisans bu turda doğrulanamadı. — [HF model kartı](https://huggingface.co/BAAI/bge-reranker-v2-m3)
- NeuCLIR 2022'nin en etkili gönderimi 13 milyar parametreli mT5-XXL tabanlı bir MonoT5 yeniden sıralayıcısıydı. 2024'te GPT-4 ile yeniden sıralama da kullanıldı. — [HLTCOE 2023](https://arxiv.org/abs/2404.08118); [HLTCOE 2024](https://arxiv.org/abs/2510.00143)
- LLM'lerle çapraz dilli yeniden sıralama değerlendirmesi (Eylül 2025): sorgu çevirisi, belge çevirisi ve orijinal dil yollarını taban olarak karşılaştırıyor. Sonuç sayıları okunamadı. — [arXiv 2509.14749](https://arxiv.org/abs/2509.14749)
- Afrika dilleri için LLM'lerle sıfır-atış çapraz dilli yeniden sıralama çalışması, çeviri kalitesinin yeniden sıralama kalitesiyle ilişkisini inceliyor. — [arXiv 2312.16159](https://arxiv.org/abs/2312.16159)

### Çıkarımlar (görüş)
- **Cihaz bütçesi:**
  - 568M'lik bge-reranker-v2-m3, INT8'e nicemlenmiş (quantized) hâliyle yaklaşık 600 MB tutar.
  - 20–30 aday × 512 token hesabı orta sınıf bir telefonda birkaç saniye sürebilir. Bu tahmin ölçülmedi.
  - Gemma E4B ile noktasal (pointwise) "evet/hayır" yeniden sıralama aday başına ayrı bir üretim gerektirir; 20 aday için onlarca saniye. Sadece "evet" token olasılığını okuyan tek-adımlı (prefill-only) skorlama daha ucuzdur. LiteRT-LM bu olasılıkları (logprob) dışa veriyorsa denenebilir, ancak bu doğrulanmadı.
- **Öneri:** Önce ek model gerektirmeyen adımlar uygulanmalı: hibrit + sözlük + terim genişletme + başlık ağırlığı. Yeniden sıralayıcı, altın küme ölçümü kazancı gösterirse eklenmeli. Seçilecekse lisansı uygun olanlar tercih edilmeli; aday olarak bge-reranker-v2-m3 öne çıkıyor, ama lisansı model kartında doğrulanmalı. Jina v2 lisans nedeniyle elenmeli.
- Klasik fıkıh Arapçası bu ölçütlerin hiçbirinde temsil edilmiyor (MIRACL Arapçası Vikipedi'dir). Bu nedenle ölçüt sıralaması Me'haz'a birebir taşınmayabilir.

### Boşluklar
- bge-reranker-v2-m3, gte-multilingual-reranker-base, mxbai-rerank-base-v2 ve Qwen3-Reranker-0.6B'nin lisansları HF erişimi kapalı olduğu için doğrulanamadı.
- Arapça için çapraz dilli yeniden sıralama sayıları (sorgu bir dilde, belge Arapça) bulunamadı.
- Cihaz üstü gecikme ölçümleri bulunamadı.

## 6. Başlık ağırlığı (BM25F), alan ağırlıkları ve soru sözcüklerinin işlenmesi

### Özet
Bu konuda bu turda doğrudan kaynak toplanamadı. Arapça tarafında güçlü kanıt şu: hafif gövdeleme (light stemming) ve normalizasyon, kök bulan morfolojik gövdelemeden daha iyi sonuç veriyor.

### Kaynaklı bulgular
- Larkey ve ark. (TREC-2001 Arapça):
  - En iyi hafif gövdeleyici, kök bulmaya çalışan morfolojik gövdeleyiciden çapraz dilli aramada daha etkiliydi.
  - Sonradan yapılan iki küçük normalizasyon değişikliği (إ/أ → ا dönüşümü ve tatvilin silinmesi) sonuçları belirgin biçimde iyileştirdi.
  — [Improving Stemming for Arabic IR (UMass CIIR)](https://ciir-publications.cs.umass.edu/pub/web/getpdf.php?id=249)
- Arapça arama metinlerinde harekeleri silmek standarttır. — [Magdy, Arabic IR](https://homepages.inf.ed.ac.uk/wmagdy/PDF/ArabicIR.pdf)
- Klasik Arapça şiir araması üzerine 2026 tarihli bir çalışma:
  - Yoğun kodlayıcılarda hafif normalizasyon (hareke ve tatvil silme) daha iyi Recall@5 verdi.
  - BM25 için ise tam normalizasyon kullanıldı.
  — [arXiv 2610.31821](https://arxiv.org/abs/2610.31821)

### Çıkarımlar (görüş, kanıtla desteklenmedi)
- **Alan ağırlığı:** SQLite FTS5'in `bm25()` fonksiyonu sütun başına ağırlık alır, örneğin `bm25(fts, 5.0, 1.0)` başlık sütununa 5 kat ağırlık verir. Bu, BM25F'nin (alan ağırlıklı BM25) basit bir yaklaşığıdır.
  - Fıkıh kitaplarında "باب المسح على الخفين" gibi başlıklar konuyu çok iyi tanımlar. Başlık ve bölüm adı ayrı bir sütunda indekslenip 3–5 kat ağırlık verilmesi önerilir.
  - Ayrıca bir sayfanın "sahip olduğu bölüm başlığı" o sayfaya da kalıtılmalı, yani alt sayfalar üst başlığı taşımalı.
- **Türkçe soru sözcükleri:** "nedir, nelerdir, kaçtır, kaç, ne kadar, nasıl, midir, mıdır, göre, hakkında" ile "mezhebine göre" kalıbındaki "göre" BM25 ve genişletme isteminden çıkarılmalı. "müddet, hüküm, şart, farz, vacip, sünnet, mekruh, caiz" gibi içerik sözcükleri korunmalı.
  - Soru sözcüğü atılsa bile türü saklanmalı: "kaç / ne kadar" → sayı veya süre cevabı beklenir; "nasıl" → yöntem. Bu bilgi Bölüm 7'deki cevap cümlesi seçiminde kullanılır.
  - Mezhep adı ("Şafii") bir filtre veya tercih olarak ayrılmalı: Şafii kitaplarını öne çıkarsın, ama sorgu terimi olarak değil.
- **Türkçe gövdeleme:** FTS5'in yerleşik `unicode61` ayırıcısı Türkçe ekleri ayıramaz. "abdestin" ile "abdest" eşleşmez. Çözüm yolları:
  - Önek (prefix) sorgusu (`abdest*`).
  - Basit bir Türkçe ek kesici.
  - Ya da aramayı tamamen yoğun gömmeye bırakmak.

### Boşluklar
- Fıkıh veya hukuk metinlerinde BM25F başlık ağırlığının ölçülmüş katkısı aranamadı (bütçe).
- Türkçe soru sözcüğü stopword listesinin arama etkisi için bir kaynak bulunamadı.

## 7. Cevap cümlesi seçimi (doğru sayfa bulununca cevabı içeren cümleyi seçmek)

### Özet
Bu konuya bu turda arama bütçesi ayrılamadı; aşağıdakilerin hepsi görüştür ve kaynakla doğrulanmamıştır.

### Kaynaklı bulgular
- (Bu turda bu konu için kaynak toplanamadı.)

### Çıkarımlar (görüş)
- **Cümle düzeyinde ikinci aşama:** Bulunan sayfa cümlelere bölünür (Arapçada nokta azdır; "و", "فـ", "فصل", "مسألة" sınırları ve noktalama birlikte kullanılabilir). Her cümle ya soru gömmesiyle ya da genişletilmiş Arapça terim gömmesiyle EmbeddingGemma üzerinden skorlanır. Bu, bir tür MaxSim'dir: sayfanın skoru en iyi cümlesinin skorudur.
- **Cevap türü sezgisi:** "kaç / ne kadar / müddet" sorularında sayı veya süre içeren cümlelere ek puan verilir. Arapçada bunlar şöyle görünür: ثلاثة أيام ولياليهن, يوم وليلة, أربع, سبع, ساعة; Türkçede "üç gün", "bir gün bir gece". Sayı sözcükleri listesiyle küçük bir kural kümesi yeterli olabilir.
- **Terim örtüşmesi:** Doğrulanmış Arapça terimlerin (Bölüm 3) cümlede geçmesi ek puan getirir. Bu, gömme skoruyla RRF veya ağırlıklı toplamla birleştirilebilir.
- **Kurala uyum:** Seçilen cümle her zaman kitaptan birebir gösterilir. LLM yalnız hangi cümlenin seçileceğine yardım edebilir, cümleyi üretemez. Depodaki 1.23.1 görevinde zaten bir "kart cümlesi" özelliği var; bu öneriler onun iyileştirmesi olur.

### Boşluklar
- Cevap cümlesi seçimi (answer sentence selection; WikiQA, ASNQ gibi veri kümeleri), çok dilli veya Arapça sürümleri ve sayısal cevap türü sezgileri için kaynak toplanamadı. Bir sonraki araştırma turunda bakılması önerilir.

---
### Genel öncelik önerisi (görüş, yukarıdaki kanıtlardan türetildi)
1. **Ucuz ve kesin adımlar:** Arapça normalizasyon + hafif gövdeleme; başlık sütunu ağırlığı; Türkçe soru sözcüğü temizliği; elle onaylanmış Türkçe→Arapça fıkıh sözlüğü.
2. **Dil başına hibrit:** Türkçe ve Arapça için ayrı ayrı BM25 + EmbeddingGemma, RRF k=60; ardından dil kotası veya serpiştirme.
3. **LLM ile kısa JSON terim genişletmesi**, `fts5vocab` ile doğrulanarak (gerekirse TranslateGemma çevirisi de aynı süzgeçten geçirilerek).
4. **İsteğe bağlı ikinci tur:** HyDE (Arapça hipotetik pasajın gömmesi), yalnız Arapça adaylar zayıfsa.
5. **Yeniden sıralayıcı:** yalnız ölçülürse ve lisansı uygunsa (bge-reranker-v2-m3 adayı; Jina v2 NC lisansı nedeniyle dışarıda).
6. **Cümle düzeyinde seçim** + cevap türü sezgisi.
Her adımın etkisi 30–50 soruluk bir altın kümeyle (Recall@20, nDCG@10) ölçülmeden "çalışıyor" denmemeli.
