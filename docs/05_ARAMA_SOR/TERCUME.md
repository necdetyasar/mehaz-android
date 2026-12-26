# Tercüme (4.0.0, K99)

## İş
Arapça kitabın açık sayfası Türkçeye çevrilir. Araştır › Tercüme'den kitap seçilir ya da okurken **Türkçe** düğmesine basılır.
- **Akıcı:** paragrafın altında düzgün Türkçesi.
- **Kırık mana:** ibare ibare; Arapça kitabınkidir, harf harf eşlenir (`KirikMana`). Eşlenmeyen ibare gösterilmez, atlanan yer görünür kalır.
- Açık sayfa bitince sonraki sayfa hazırlanır. Sonuç `page_tr` tablosunda saklanır; internetsiz açılır, yedeğe girer. Sayfanın metni değişirse eski tercüme gösterilmez.
- Her yerde **Yapay zekâ tercümesi** etiketi; kopyalanan metin de taşır. Tercüme aranmaz, Sor'da kullanılmaz, kaynak sayılmaz.

## Bağlantı
```
okuyucu → TercumeServisi → Yardimci (Binder) → tr.mehaz.yardimci › AgHizmeti → https sağlayıcı
```
- Me'haz'da ağ izni yoktur. Sağlayıcı tarifleri `assets/model/saglayicilar.json`'da; hepsi OpenAI uyumlu `/chat/completions` ucudur. Listede olmayan sağlayıcı **Başka** ile, adresi yazılarak eklenir. Kodda model adı geçmez.
- Anahtar Ayarlar › Tercüme'de girilir, telefonda şifreli durur, her istekte yardımcıya verilir; yardımcı saklamaz.
- Modeller sırayla denenir: yoğunluk, zaman aşımı ya da günlük hak bitmesinde sıradakine geçilir.

## Bilinenler
- Sunucudaki denemede en iyi sonuç Gemini 3.7 Flash'taydı (sayfa yaklaşık 10 sn); 3.5 Flash bazen metinde olmayanı ekledi, sona konuldu. Uzman denetimi yapılmadı.
- Ücretsiz hak sağlayıcıya göre değişir ve haber vermeden azalabilir; ücretsiz katmanda gönderilen metin sağlayıcının ürünlerini geliştirmesinde kullanılabilir.
- Telefonda çalışan küçük modellerin Arapça tercümesi güvenilir çıkmadı, sunulmaz.
