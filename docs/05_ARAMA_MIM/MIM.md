# MİM (ميم) — kaynaklı araştırma asistanı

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

### Sor'un uygulanan akışı (Görev 6.6, 1.20.0, K61)
1. **Soru çözümü:** dil modeli tek çağrıda yalnız JSON verir: `{"tr":[…],"ar":[…]}` (her dilde en çok 4 terim, terim 1–3 kelime; edatlar atıldıktan sonra en çok 3 anlamlı kelime alınır). Kod doğrular: Arapça terim yalnız Arapça harf, Türkçe terim yalnız Latin harf ve boşluk; rakam, işaret, bağlantı, kod reddedilir; durak kelimeler atılır; Türkçe kelime köke, Arapça kelime "ال" takısız biçime iner (arama alt dizeyle eşleşir). Model yoksa ya da çıktı bozuksa Türkçe anahtar kelimelerle (6.5c) devam edilir ve cevapta söylenir. Terimler "Aranan: …" satırında görünür; kaynak değildir.
2. **Getirme:** her terim ayrı Tüm kelimeler sorgusu (kelimeler kapıda 480 harflik pencerede birlikte: yakınlık), Türkçe ve Arapça sorgular sırayla; anlam modeli etkinse ilk Türkçe sorguya sorunun, ilk Arapça sorguya Arapça terimlerin vektörü. Hepsi kanıt kapısından (K50) geçer. Adaylar sorgular ve eserler arasında sırayla, sayfa tekrarı atılarak, en çok 12. Her adayın paragrafı veritabanındaki sayfa metninden birebir alınır (kitap sürümü denetlenir), en çok 1100 harf. 6.6a'nın kelime puanlı sıralaması kalktı. Dizini bitmemiş kitap varsa "kısmî" denir.
3. **Eleme:** model adayların (her biri en çok 360 harf) hangilerinin soruyu cevaplamaya yaradığını `{"ilgili":[…]}` ile söyler; kod numaraları 1..n içinde doğrular. İlgililer aday sırasıyla 1..k numara alır (en çok 6) ve modele gider; ötekiler numarasız "Diğer bulunan pasajlar"da kapalı durur. Eleme cevabı okunamazsa ilk 6 aday kullanılır ve söylenir; hiçbiri ilgili değilse "Kütüphanedeki hazır kaynaklarda yeterli destek bulunamadı."
4. **Cevap:** numaralı pasajlar bölüm başlığı ve paragrafıyla (toplam 4200 harf bütçesi pasaj sayısına bölünür, alıntının çevresinden kelime sınırında kırpılır) "yalnız veri" olarak gider; cevap Türkçe, [n] atıflı. Kart yalnız cevapta anılan pasajlar. Katı modda model cevap yazmaz (çözüm ve eleme yine modelle yapılır, ikisi de yalnız sorgu ve numara üretir); ilgili pasajlar kart olur.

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
