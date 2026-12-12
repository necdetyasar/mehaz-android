# Arama

## 1. Normalizasyon
Kesin kural `veri/normalize_reference.py`, örnekler `veri/normalization-tests.json`. Kotlin karşılığı bütün örnekleri aynı sonuçla geçer.
- Türkçe: ş/s, ı/i, ğ/g, ç/c, ö/o, ü/u farkı yok sayılır; I/İ doğru küçültülür.
- Arapça: hareke, elif biçimleri, yâ, tâ marbûta farkı yok sayılır; tatvil silinir.
- Kesme işaretleri silinir. Özgün metin değişmez; arama metni ayrı sütundadır.

## 2. Lafız dizini (v1)
- Normalize sayfa metni FTS5 **trigram** tablosunda (`semalar/v1-reader.sql`, `page_fts`).
- Eşleşme alt dizidir: üç harf ve üzeri FTS5 trigram, iki harf `LIKE`. Sorgu en az iki harf.
- Aramaya girmeyen bloklar ve sayfalar `docs/03_OKUYUCU/KITAP_BICIMI.md` tablosundadır.

## 3. Dizinleme
- Dizin türetilmiş veridir; kitabın etkin metin sürümünden yeniden üretilebilir.
- Artımlı: ekleme, güncelleme, silme aynı iş anahtarıyla (idempotent). Kesilirse kaldığı yerden sürer.
- Kısmî dizinde "kısmî sonuç" ve hazır/toplam sayısı gösterilir; "dizin hazır" yalnız gerçekten hazırken.
- Bozuk kuşak güvenle yeniden kurulur, kaynak metin etkilenmez.

## 4. Lafız modu
- **Tam ifade:** normalize sorgu bir bütün olarak geçmeli.
- **Tüm kelimeler:** sorgudaki her kelime aynı sayfada, sırası önemsiz.
- Kapsam: tüm kitaplar / seçili kitaplar / bu kitap. Filtre: ilim dalı, müellif, eser, dil.

## 5. Sonuç düzeni
```
sorgu → normalize → kapsam + filtre → dizin anlık görüntüsü
eşleşmeler → aynı eser/sayfa/aralık tekrarları ayıklanır
ana dal → alt dal grupla (eserin birincil alt dalı; taksonomi sırası; K25)
her alt dal: en iyi 3 farklı pasaj; "Devamı (N)" 20'şer
alt dallar ve devamı sayfalı (imleç); tüm sonuç belleğe alınmaz
```
- Sayılar kesin hesaplandıysa kesin; değilse "en az" veya "kısmî".
- Pasaj: eser adı, müellif, gerekirse cilt, gerçek sayfa etiketi, 2–4 satır kesit, eşleşme boyalı.
- Dokununca okuyucu tam sayfada, eşleşmeler boyalı açılır; altta "k / n" ve yukarı/aşağı (okuyucu davranışı).
- Test: aynı kelime çok sayfada, alt dal başına üç, aynı bulgu iki kez görünmez, sayfa bağlantıları doğru, tekrar yok, işlenmemiş kitap yüzünden "sonuç yok" denmez.

## 6. Anlam dizini (v2.0)
- Model: **EmbeddingGemma** (308M, ONNX Runtime). Belge ve sorgu için modelin kendi ön ekleri; boyut 768 (gerekirse Matryoshka ile 256/512, ölçerek).
- Parçalama: başlık ve paragraf sınırlarına saygılı, 256–512 belirteç, ~48 belirteç örtüşme; dipnot ve başlık bağı kopmaz.
- Vektörler `library.db` içinde **sqlite-vec** tablosunda (aynı paketli SQLite derlemesi). Telefon ölçeğinde tam tarama yeterlidir; ölçek büyürse ölçüm sonrası karar.
- Her vektör: parça kimliği, metin özeti, model özeti, boyut, normalizasyon sürümü. Model değişirse ayrı kuşak kurulur, hazır olunca atomik geçiş.
- Model yoksa: Lafız çalışır; ekranda "Anlam araması için model gerekli" bilgisi. Küçük kavram sözlüğü yalnız sınırlı yedektir, "anlam araması" diye sunulmaz.
- Aynı model Vird hafızasında da kullanılır (`docs/06_HIFZ_VIRD/HAFIZA.md`); ikinci bir anlam modeli yüklenmez.

## 7. Hibrit ve Nakil
**Hibrit** (model hazırsa seçilebilir; açılış kipi her zaman Lafız, K27):
```
lafız = FTS sıralı(sorgu, normalize, ifadeler)
anlam = vektör sıralı(embed(sorgu))   # model hazırsa
birleşik = RRF(lafız, anlam; k=60 başlangıç)
[isteğe bağlı] yeniden sıralayıcı ilk 30–100 adayda, ölçüldükten sonra
geçerlilik: konum/sürüm/kalite → tekrar ayıkla → eser başına grupla → ilk 3
```
- Ham BM25 ve kosinüs puanları ayarsız toplanmaz; RRF güvenli başlangıçtır. Puan, kaynağın güvenilirliği değil, yalnız ilgidir.
- Eşleşme türü görünür: lafız / anlam. Anlam araması bütün eşleşmeleri bulmayı garanti etmez; ekranda belirtilir.
- Türkçe–Arapça çapraz arama: anlam modeliyle sınırlı destek; "tam anlamsal" diye sunulmaz.

**Nakil:** yalnız kanıt kapısından geçmiş özgün pasajlar (`MIM.md` Kanıt kapısı). Model metin üretmez. Kontrol edilmemiş OCR pasajı etiketli ve özgün sayfa görüntüsüyle gösterilir, "doğrulanmış" sayılmaz. İlgisiz veya kanıt olmayan sonuç gösterilmez.
