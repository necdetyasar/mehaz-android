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

Büyük kütüphanede (K97) eşleşenler dizinden akarak sayılır, bellekte yalnız kitap başına sayı durur; 40'tan çok eserde bulununca pasajlar eser ekrana gelince yüklenir.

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

## 6. Anlam dizini (3.1.0, K81)
- Kod: `core/database/anlam` (`Parcalayici`, `AnlamDizini`). Şema v6 + v14. Türetilmiş veridir, yedeğe girmez.
- Parça: 80 kelimelik pencere, 70 kelime adım (3.7.0, K94; önce 40/30); başlık parçaya eklenir; hareke modele verilmez. Her parçanın dili (`tr` / `ar`) harflerinden belirlenir.
- Vektörler int8 olarak `library.db` içinde. Her vektörün bit izi `sem_sketch` tablosundadır (şema v19): önce bütün izler puanlanır, en iyi adaylar (en az 1.000, en çok 5.000) tam vektörle ölçülür. İz, vektörle aynı işlemde yazılır.
- **Kuşak = model dosyasının SHA-256'sı + boyut + kural sürümleri.** Modellerin dizinleri yan yana durur; yeni model taranırken eskisi aramada kalır, geri dönünce yeniden tarama gerekmez. Model kaldırılınca dizini silinir.
- Tarama kitap kitap, kaldığı yerden sürer; bildirimde görünür. Isı yüksekse, pil %15 ve altındaysa ya da pil tasarrufu açıksa (şarjda değilken) ve yer azsa bekler. Kullanıcı taranacak kitapları seçebilir, durdurup sürdürebilir.

## 7. Sor (3.1.0, K81)
```
v = vektör(soru);  sonuç hemen gösterilir
Dil modeli varsa: ar = çevir(soru) → denetle (Arapça harf, tek satır, kısa) → v = v + vektör(ar) → yeniden sırala
tr = en yakın 10 sayfa (Türkçe parçalar);  ar = en yakın 10 sayfa (Arapça parçalar)
gösterim: tr1, ar1, tr2, ar2 … → üst dal → alt dal → eser; en ilgili olan önce; "Daha fazla göster" her dilde 10 daha (en çok 100)
```
- İki dilin puanları birbiriyle kıyaslanmaz, yalnız sıraları birleştirilir.
- Kapsam ve süzgeç Bul ile ortaktır; Dil süzgeci parçanın diline de uygulanır.
- Metin, sayfa, bölüm veritabanından gelir; model cevap yazmaz. Arapça soru "modelin çevirisi" diye gösterilir.
- Dokununca okuyucu o sayfada açılır, bulunan parça boyanır.
- Taranmamış kitap varsa sayısı yazılır. Anlam araması bütün yerleri bulmayı garanti etmez; "yapay zekâ buldu, yanılabilir" yazılır.
- Sözlük yoktur.
### Eleyici ve bölüm seçimi (3.7.0, K94; 4.0.0, K98)
Eleyici modeli varken yukarıdaki sıra ve aşağıdaki "İlgisizleri ayırma" kullanılmaz:
```
v        = vektör(soru) + vektör(çeviri)
konu     = Dil modeli sorunun konusunun kitaplardaki adını yazar (Türkçe, Arapça); ekranda gösterilmez
başlıklar = kitapların İçindekiler başlıklarından soru, çeviri ve konunun her birine en yakın 20'si
bölümler = Dil modeli bu numaralı listeden en çok 4 numara seçer (listede olmayan numara atılır)
v2       = v + vektör(bölümler) + vektör(konu)
adaylar  = anlam(v) ∪ anlam(v2) ∪ kelime kökü (page_word, bm25) ∪ başlığında kelime geçenler
puan     = en büyük Eleyici(soru | çeviri | ilk iki bölüm başlığı, parça)
sıra     = 1/(10+anlam sırası) + 1/(10+Eleyici sırası)
göster   = hiçbir puan ≥ esik değilse "bulunamadı"; yoksa puan ≥ altEsik olanlar, onar onar
```
- Türkçe sonuç hemen gelir; çeviri ve bölüm seçimi bitince sıra yenilenir. İlk aramada yer yoksa "bulunamadı" denmez, son söz beklenir.
- Dil modeli yoksa bölüm seçilmez, çeviri olmaz; arama sürer. Anlam taraması bitmemiş kitap kelimeyle aranır.
- Bir iki kelimelik yazıda kelime kapısı sürer. Yalın kelimede ("kelbir") geçmesi yeter; soruysa ("Ofsayt nedir?") esik de aranır.
- Başlık vektörleri `sem_head` tablosundadır; tarama her kitabın başlıklarını sayfalarından önce yazar.
- Kod: `SorServisi`, `SorAramasi`, `EleyiciKurali`, `KelimeArama`, `AnlamDizini.basliklar`, `Istemler.KONU`, `Istemler.BOLUM`. Sınırlar `tarifler.json`'da. Ölçüm: `docs/07_KALITE/SOR_SINAVI.md`.

### İlgisizleri ayırma, Eleyici yokken (3.2.0, K82)
Anlam araması her zaman en yakın yerleri verir; kitaplarda konu yoksa onlar da ilgisizdir.
```
sondalar.json: konu dışı 36 soru (Türkçe + Arapça) → her modelin dizininde en yakın yerlerinin uzaklığı → sınırlar
yer gösterilir: uzaklık ≤ sıkı sınır  ya da  (sorunun kelimesi yerde geçiyor ve uzaklık ≤ gevşek sınır)
```
- Sınır her model, soru dili ve kitap dili için ayrı; bir iki kelimelik yazının sıkı sınırı ayrıdır. `files/model/sinir/<model>.json`; tarama bitince ölçülür, taranan sayfa %20 değişince yenilenir. Yedeğe girmez.
- Elenen yer varsa listenin altında **Az ilgililer**; hiç yer kalmadıysa **Yine de göster**.
- Kusursuz değildir: ilgisiz bir kelime birkaç yer verebilir, zayıf Türkçe-Arapça modelde ve Dil modeli yokken doğru bir Arapça yer elenebilir.
