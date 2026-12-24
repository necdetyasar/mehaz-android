# MİM (ميم)

> **3.1.0 (K81) — bugün geçerli olan bu bölümdür.**
> - Tek modül, üç kip: **Bul** (kelime araması, modelsiz) · **Sor** (anlam araması) · **Konuş** (3.3.0, önizleme).
> - **Sor cevap yazmaz**, kitaplardaki yerleri gösterir; akışı `ARAMA.md` 7, modelleri `MODELLER.md`.
> - Dil modeli soruyu çevirir ve mana yazar; değişmez sistem metni `MimIstemleri`'ndedir, çıktısı kod tarafından denetlenir.
> - **Mana (3.2.0, K82):** okuyucuda seçilen Arapça, 30 kelimelik parçalara bölünür. Her parça için model "ibare | mana" satırlarını yazar (3.7.0, K94: toplu mana ve yakın yerler kalktı; cümlenin çevirisi ekrana gelmeyen ilk satırdadır; durunca bitmiş satırdan sürer). `KirikMana.hizala` satırları kitabın metnine harf harf oturtur: Arapça kitaptan gelir, modelin harf yanlışı ve eklediği atılır, atladığı kelime "mana verilmedi" diye görünür, kelimelerin %70'i oturmuyorsa satırlar kullanılmaz. Arapçadaki olumsuzluk manada görünmüyorsa uyarılır (kaba denetim); "لا … إلا" kalıbı varsa toplu mananın altında kırık manayla karşılaştırılması istenir, çünkü model hükmü en çok burada ters çevirir. Ayetler ayrıca tanınmaz.
> - Sözlük kullanılmaz. Dinî soruya Konuş cevap vermez, Sor'a yollar.
>
> Aşağısı 1.5.0–1.25.0 arasındaki ilk Mim'in kaydıdır; Mana ve Konuş hazırlanırken kaynak olarak okunur. Çelişkide K81 geçerlidir.

## Amaç (K59, 14.12.2026)
Türkçe soruyla Türkçe **ve Arapça** kaynaklarda bulmak, Türkçe cevaplamak, Arapça metni anlamayı sağlamak (tercüme, kırık mana). Kelime bulmak Bul kipinin işidir, model gerekmez. Tahkik ve Mütalaa **Sor** kipinde birleşti; aralarındaki fark yalnız Kapsam'dır (tüm kütüphane / dal ↔ seçili kitaplar). Aşağıdaki "Modlar" bu birleşimle okunur. Sor'da model sorudan Arapça ve Türkçe arama terimleri üretir; bu terimler yalnız sorgudur, kaynak sayılmaz.

## Modlar
Üç mod aynı sohbet altyapısını kullanır, politikaları ayrıdır. (K59: Tahkik + Mütalaa = Sor.)
- **Tahkik:** tüm kütüphane (veya filtre). Esaslı her iddia doğrulamadan geçer; modele dayalı dinî hüküm yok. Derin araştırmada alt sorgularla birden çok kaynak karşılaştırılır, kapsam açıkça yazılır. "Katı" seçeneği açıkken model hiç metin üretmez, yalnız pasajlar gösterilir.
- **Mütalaa:** seçili kitap, birkaç kitap veya seçili pasaj. Anlam açıklama ve karşılaştırma bu kapsamda. Başka kaynak ancak kullanıcı kapsamı genişletirse ve etiketli. Model açıklaması alıntıdan ayrıdır; belirsizlik açık yazılır.
- **Sohbet:** model bilgisi serbest, cevap **"Kütüphane kaynağı değil"** etiketli. Uygunsa kütüphane araması ayrı bölümde. Uydurma kaynak ve "internetten baktım" iddiası yok. Dinî hüküm sorularında Tahkik önerilir.

Kütüphanenin tamamı modele yüklenmez; dizin üzerinden aranır, ilgili pasajlar bağlamla birlikte verilir.

## Akış
1. **Soru çözümleme:** dil, niyet, mod, önceki mesaja gönderme, kapsam. Önceki cevap kanıt değildir. Belirsizse kapsam sorulur.
2. **Getirme:** Hibrit arama + bağlam komşuları + başlık yolu; Mütalaa'da seçili kapsam. Her SourceRef kullanılmadan önce geçerlilik kontrolünden geçer. Tekrar ayıklama, kalite kapısı. Belirteç bütçesi: sistem, soru, çıktı ayrıldıktan sonra kalan kanıta.
3. **Üretim:** güvenilir sistem talimatı; belge metni sınırlanmış ve "yalnız veri" işaretli; uygulamanın verdiği kanıt kimlikleri. Çıktı yapılandırılmış taslak (iddia + kanıt kimliği + alıntı). Akış ekranda "taslak" olarak görünür. İptal ve zaman aşımı; model hatasında kaynak kartlarına düşülür.
4. **Doğrulama:** şema; kimlikler izinli kümede mi; dosya ve sürüm güncel mi; alıntı özgün metinle birebir eşleşiyor mu; iddia olumsuzluk, istisna, şart, sayı, hüküm, müellif/mezhep nispeti, karşı görüş ve ihtilafı koruyor mu. Desteksiz veya çelişkili iddia yayınlanmaz; yerine özgün pasaj.
5. **Yayın:** desteklenen cevap + numaralı kaynaklar (eser, müellif, baskı, cilt, sayfa, özgün alıntı, kalite etiketi, bağlantı). Kanıt yoksa: "Kütüphanedeki hazır kaynaklarda yeterli destek bulunamadı" ve uygun pasajlar. Kitap sürümü değişirse eski atıf "güncel değil" olur, sessizce değiştirilmez.

### Sor'un uygulanan akışı (1.22.0, K63 — aşağıdaki 1.20.0 akışının yerine)
1. **Getirme (model yok):** sorunun anlamlı kelimeleri (`Tahkik.cozumle`) Tüm kelimeler sorgularıyla, anlam modeli etkinse sorunun vektörüyle birlikte aranır (ilk denemeye vektör eklenir). Kanıt kapısı (K50) aynı. Anlam dizini harekesizdir (`Parcalayici.SURUM` 2). Adaylar en çok 18.
2. **Sıralama:** `Tahkik.sirala` RRF (k=10): kelime isabeti sırası + anlam benzerliği sırası + konudaki pasajda süre/miktar ipucu. Başlık pasajları atılır; Türkçe en çok 2, Arapça en çok 2, toplam 3. Kitabın dili (`book.lang`) Türkçe ise içindeki Arapça alıntı Türkçe sayılır.
3. **Bağlam:** her pasaj sayfa çevresiyle (`KanitBaglami.cevre`, en çok 1100 harf) modele gider.
4. **Cevap:** model yalnız cevap yazar; kaynaklar ve sayfalar veritabanından. Katı modda yazmaz. Not satırında aday sayısı, en yüksek anlam benzerliği, aşama süreleri ve motor (GPU/CPU).
5. **Motor:** `.gguf` llama.cpp (CPU); `.litertlm` LiteRT-LM — önce GPU, açılmazsa CPU.

### Sor'un uygulanan akışı (Görev 6.6, 1.20.0, K61)
1. **Soru çözümü:** dil modeli tek çağrıda yalnız JSON verir: `{"tr":[…],"ar":[…]}` (her dilde en çok 3 terim, terim 1–3 kelime; edatlar atıldıktan sonra en çok 3 anlamlı kelime alınır). Kod doğrular: Arapça terim yalnız Arapça harf, Türkçe terim yalnız Latin harf ve boşluk; rakam, işaret, bağlantı, kod reddedilir; durak kelimeler atılır; Türkçe kelime köke, Arapça kelime "ال" takısız biçime iner (arama alt dizeyle eşleşir). Model yoksa ya da çıktı bozuksa Türkçe anahtar kelimelerle (6.5c) devam edilir ve cevapta söylenir. Terimler "Aranan: …" satırında görünür; kaynak değildir.
2. **Getirme:** her terim ayrı Tüm kelimeler sorgusu (kelimeler kapıda 480 harflik pencerede birlikte: yakınlık), Türkçe ve Arapça sorgular sırayla; anlam modeli etkinse ilk Türkçe sorguya sorunun, ilk Arapça sorguya Arapça terimlerin vektörü. Hepsi kanıt kapısından (K50) geçer. Adaylar sorgular ve eserler arasında sırayla, sayfa tekrarı atılarak, en çok 18. Her adayın paragrafı veritabanındaki sayfa metninden birebir alınır (kitap sürümü denetlenir), en çok 1100 harf. 6.6a'nın kelime puanlı sıralaması kalktı. Dizini bitmemiş kitap varsa "kısmî" denir.
3. **Sıralama (K62, 1.21.0; 1.20.0'daki model elemesinin yerine):** `Tahkik.sirala` kodda: dil başına terim isabeti ve süre/miktar ipucu, %75 eşiği, Türkçe en çok 3, Arapça en çok 2, toplam 4. Seçilmeyenler numarasız "Diğer bulunan pasajlar". Kartlar model yazmadan önce görünür.
4. **Cevap:** numaralı pasajlar bölüm başlığı ve paragrafıyla (toplam 2400 harf bütçesi, en çok 400 belirteçlik ve 6 cümlelik cevap pasaj sayısına bölünür, alıntının çevresinden kelime sınırında kırpılır) "yalnız veri" olarak gider; cevap Türkçe, [n] atıflı. Kart yalnız cevapta anılan pasajlar. Katı modda model cevap yazmaz (soru çözümü yine modelle yapılır, yalnız sorgu üretir); ilgili pasajlar kart olur.

## Kanıt kapısı
```
admit(ref, kapsam):
  kimlik eksik / uyuşmaz / kapsam dışı → ret
  dosya bozuk, erişilemez veya sürüm değişmiş → ret
  OCR şüpheli/başarısız → ret
  OCR kontrol edilmemiş → yalnız "OCR – kontrol edilmedi" etiketi + özgün sayfa görüntüsüyle
  ilgisiz pasaj veya talimat benzeri içerik (komut olarak) → ret
  → değişmez kanıt + özgün alıntı
publish(iddia):
  şema; atıflar kabul kümesinde; alıntı birebir; kaynak ilişkisi
  destekli → yayınla | aksi → çıkar veya özgün pasajı göster, sınırlamayı açıkla
```
Ayrı durum eksenleri: dosya bütünlüğü · konum/bibliyografya · metin katmanı (dijital / insan kontrollü / kontrol edilmemiş OCR / şüpheli) · iddia desteği · ilmî değerlendirme. Otomatik kontrol hiçbir zaman sahih/fetva garantisi değildir.

## Sohbet ekranı ve kayıt
Mesajlar, kapsam hapı, mod seçimi, geçmiş (yeniden adlandır, sil), takip sorusu, durdur, yeniden dene, kopyala, Defterim'e kaydet, kaynakça ile Markdown dışa aktarma. Sohbet geçmişi yereldir, silinebilir. Araştırma kaydı: soru, model, kapsam, seçilen kanıt sürümleri.

## Vird'den gelen sorular
Vird dinî bir soruyu Tahkik'e iletir; MİM aynı kurallarla cevaplar. Vird cevabı ve kaynak kartını gösterir, isterse cevap metnini sesli okur. Ayet metni sesli okunmaz; ayet için kaynak kartı ve varsa insan tilaveti.

## Kalite ölçümü
Gerçek Türkçe ve Arapça klasik kaynaklardan soru seti; uzman etiketi gerektiren yerler ayrıca işaretli. Ölç: kaynak bulma (recall@5), yanlış kabul, gereksiz ret, gecikme, iptal, bellek, prompt injection, yanlış sayfa, kaynaksız soru, değişmiş dosya, çapraz dil. Daha güzel cevap için kapı gevşetilmez; "sıfır hata" garantisi verilmez.
