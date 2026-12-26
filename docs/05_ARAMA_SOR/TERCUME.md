# Tercüme (4.1.0, K99, K101)

## İş
Arapça kitabı okurken **Tercüme** düğmesine basılır; sayfanın bütün ibarelerinin altına kırık manası yazılır.
- Arapça sayfa olduğu gibi kalır, bir daha yazılmaz; yalnız satır arası açılır. Mana metne girmez (CSS ile gösterilir): vurgu, seçim, kopya ve paylaşım yalnız kitabın yazısını görür.
- Modelin yazdığı Arapça gösterilmez; ibareler kitabın kelimeleriyle harf harf eşlenir (`KirikMana`). Atlanan ibarenin altında çizgi görünür.
- Arapça kelime olmayan paragraf (çizgi, sayı) gönderilmez.
- Açık sayfa bitince sonraki sayfa hazırlanır. Sonuç `page_tr` tablosunda saklanır; internetsiz açılır, yedeğe girer. Sayfanın metni değişirse eski tercüme gösterilmez.
- Tercüme aranmaz, Sor'da kullanılmaz, kaynak sayılmaz.

## Bağlantı (Tercüme, Sor ve hazırlık ortak)
```
okuyucu → TercumeServisi ┐
Araştır → SorServisi     ├→ YapayZeka → Ag.kt → https sağlayıcı
arka plan → Hazirlayici  ┘
```
- Sağlayıcı tarifleri `assets/model/saglayicilar.json`'da; hepsi OpenAI uyumlu `/chat/completions` ucudur. `isler` işe özel modelleri verir. Listede olmayan sağlayıcı **Başka** ile, adresi yazılarak eklenir. Kodda model adı geçmez.
- Anahtar Ayarlar › Yapay zekâ'da girilir, telefonda şifreli durur, yalnız o sağlayıcının adresine gönderilir; birden çok sağlayıcının anahtarı girilebilir.
- Modeller sırayla denenir: yoğunluk, zaman aşımı ya da günlük hak bitmesinde sıradakine geçilir. Seçili sağlayıcının modelleri bitince anahtarı girilmiş öteki sağlayıcı denenir (K102); hazırlık yalnız `isler`'inde `hazirlik` olan sağlayıcıda çalışır.
- OpenRouter: hazır liste yalnız `:free` modellerdir. Günlük hak bütün ücretsiz modellerin ortağıdır, biri bitince hepsi dinlenir.
- OpenRouter sırası 26.12.2026'da üç gerçek paragraf ve üç Sor sorusuyla seçildi (küçük örnek). Tercümede Gemma 4 31B ve Particle 1 en düzgün Türkçeyi yazdı; Intellect 4 doğru ama daha takırtılı, buna karşılık en çok cevap veren odur ve Sor'da üç soruda da geçerli cevap verdi. Ücretsiz modeller çoğu denemede "yoğun" döndü; bu ret günlük haktan düşmez. GLM 5.3 ve Gemma 4 26B hiç cevap vermedi, sona kondu.

## Bilinenler
- Uzman denetimi yapılmadı. 3.5 Flash bazen metinde olmayanı ekledi, sona konuldu.
- Ücretsiz hak sağlayıcıya göre değişir ve haber vermeden azalabilir; ücretsiz katmanda gönderilen metin sağlayıcının ürünlerini geliştirmesinde kullanılabilir.
- Telefonda çalışan küçük modellerin Arapça tercümesi güvenilir çıkmadı, sunulmaz.
