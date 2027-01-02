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
ana dal → her eser ayrı kart (taksonomi sırası; Kur'an-ı Kerim'de mushaf ve meal önce; aynı eserin Arapçası ve Türkçesi peş peşe; K101, K104)
her eser: ilk 3 pasaj; "Devamı (N)" 20'şer
devamı sayfalı (imleç); tüm sonuç belleğe alınmaz
```
- Sayılar kesin hesaplandıysa kesin; değilse "en az" veya "kısmî".
- Pasaj: eser adı, müellif, gerekirse cilt, gerçek sayfa etiketi, 2–4 satır kesit, eşleşme boyalı.
- Dokununca okuyucu tam sayfada, eşleşmeler boyalı açılır; altta "k / n" ve yukarı/aşağı (okuyucu davranışı).
- Test: aynı kelime çok sayfada, kitap başına üç, aynı bulgu iki kez görünmez, sayfa bağlantıları doğru, tekrar yok, işlenmemiş kitap yüzünden "sonuç yok" denmez.

## 6. Sor (4.1.0, K101)
```
soru → yapay zekâ: arama ifadeleri (2 açık soru, 4 Türkçe, 5 Arapça ifade); boşsa "bulunamadı"
telefon: her ifade için bm25, üç dizinde → sıralar birleştirilir → en iyi 40 sayfa
yapay zekâ: 40 sayfa (en çok 3.000 harf) → cevap veren sayfalar + 1–5 cümle, her cümlede 4–12 kelimelik aynen alıntı
kod: alıntı sayfada aranır (hareke, noktalama, büyük harf sayılmaz; baştaki "و/ف" ve tek harflik OCR farkı hoş görülür); bulunmayan cümle atılır; hiçbiri bulunmazsa bir kez yeniden sorulur
```
- Dizinler: `page_word` (sayfanın kökleri), `ask_page` ve `ask_one` (hazırlık soruları). Hazırlanmamış kitap geride kalmaz: listenin bir bölümü yalnız sayfa metninden dolar. Aynı metin başka kitapta da varsa bir kez alınır.
- Metin, kitap adı, sayfa ve alıntı veritabanından gösterilir; model yalnız numara, cümle ve alıntı yazar. Yanlış numara verdiyse alıntının geçtiği sayfa kullanılır.
- Alıntının bulunması cümlenin doğru anlaşıldığını ispatlamaz; ekranda "Yapay zekâ yazdı, yanılabilir" yazar.
- Cevap yoksa "bulunamadı" ve **Yakın yerleri göster**. Anahtar, internet ya da hak yoksa sorunun kendi kelimeleri aranır ve sebep yazılır.
- **Eski sorular (K104):** cevap, cümleleri ve yerleriyle `asked` tablosuna yazılır (`SorGecmisi`). Anahtar normalize soru + kapsamdır; yalnız birebir aynı soru kayıttan açılır, benzeyen soru aynı sayılmaz, yalnız kutunun altında gösterilir. Açılırken yerler kitaptan yeniden okunur; silinen kitabın yeri düşer. **Yenile** başarısız olursa eski cevap kalır.
- **Aynı eser (K104):** `AyniEser` Arapça ve Türkçe kitabı ad ve müelliften eşler; kullanıcının seçtiği her zaman önce gelir. 8.749 kitaplık listede denendi: bilinen 160 eşten 115'ini buldu, 73 yanlış eş önerdi; yanlış kitap bilgilerinden düzeltilir.
- **Devam sorusu (K106):** yeni soru önceki soruyla birlikte yapay zekâya gider, tek başına anlaşılır bir soruya çevrilir ve baştan aranır; önceki cevap gönderilmez. Çevrilemezse iki soru birlikte aranır. Kaynak kuralı değişmez.
- Seçili kitaplarda Sor, sayfa aralığıyla arar (K106); büyük kütüphanede az kitap seçilince bütün dizin taranmaz.
- Kapsam ve süzgeç Bul ile ortaktır. Sözlük yoktur.
- Kod: `app/sor/SorServisi`, `SorIstemi`; `core/database/arama/SorArama`, `Kelimeler`. Ölçüm: `docs/07_KALITE/SOR_SINAVI.md`.

## 7. Hazırlık (4.1.0, K101)
- Kitap eklendiği anda aranır. Arka planda yapay zekâ her sayfanın cevapladığı sekiz soruyu günlük dille yazar (`page_ask`); arama onlara da bakar. Sorular hiçbir yerde gösterilmez, kaynak sayılmaz.
- Yalnız tarifinde `hazirlik` modeli olan sağlayıcıda çalışır; ücretli sağlayıcıda **İyileştirme** ayrıca açılmalıdır (K106). İstekte en çok 8 sayfa, günde en çok 4.000 sayfa. Hak bitince ertesi gün, bağlantı yoksa uygulama açılınca sürer; pil tasarrufunda bekler. **Durdur · Devam** Ayarlar › Arama'dadır.
- Sayfa değişirse soruları silinir, yeniden hazırlanır. Yedeğe girer; dizinleri girmez.
