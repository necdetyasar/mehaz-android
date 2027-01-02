# Tercüme ve yapay zekâ bağlantısı (4.3.1, K99, K101, K103, K106, K107)

## İş
Arapça kitabı okurken **Tercüme** düğmesine basılır; sayfanın bütün ibarelerinin altına kırık manası yazılır.
- Arapça sayfa olduğu gibi kalır, bir daha yazılmaz; yalnız satır arası açılır. Mana metne girmez (CSS ile gösterilir): vurgu, seçim, kopya ve paylaşım yalnız kitabın yazısını görür.
- Modelin yazdığı Arapça gösterilmez; ibareler kitabın kelimeleriyle harf harf eşlenir (`KirikMana`). Atlanan ibarenin altında çizgi görünür.
- Arapça kelime olmayan paragraf (çizgi, sayı) gönderilmez.
- Açık sayfa bitince sonraki sayfa hazırlanır. Sonuç `page_tr` tablosunda saklanır; internetsiz açılır, yedeğe girer. Sayfanın metni değişirse eski tercüme gösterilmez.
- **Mana** (K103): yalnız seçilen yer, tam kelimelere genişletilip gönderilir; geçtiği paragraf bağlam olarak gider. `page_tr`'ye yazılmaz, kitap açık kaldıkça durur.
- Tercüme aranmaz, Sor'da kullanılmaz, kaynak sayılmaz.

## Bağlantı (Tercüme, Sor ve hazırlık ortak)
```
okuyucu → TercumeServisi ┐
Araştır → SorServisi     ├→ YapayZeka → Ag.kt → https sağlayıcı
arka plan → Hazirlayici  ┘
```
- Sağlayıcı tarifleri `assets/model/saglayicilar.json`'da: Gemini, Claude, ChatGPT, DeepSeek, Grok, OpenRouter, **Diğer**. Çoğu OpenAI uyumlu `/chat/completions` ucudur; `bicim: claude` olan kendi `/messages` ucunu kullanır. Kodda model adı geçmez.
- **Model seçimi (K106):** `isler` her iş için desen verir (`*` sürüm yerine geçer, `+` en yeni, `-` bir önceki). Uygulama sağlayıcının model listesini günde bir okur, desene uyanı kendisi seçer; yeni sürüm çıkınca uygulamayı değiştirmek gerekmez. Kullanıcı **Modeller**'den kendi sırasını seçerse o kullanılır.
- **Açma-kapama, sıra, sınır (K106):** kapalı sağlayıcı kullanılmaz. Ücretlide günlük sınır vardır (ilk değer 1 dolar); dolunca sıradakine geçilir. Kullanım, sağlayıcının bildirdiği belirteç sayısından ve tarifteki fiyattan hesaplanır; kesin fatura sağlayıcının sitesindedir.
- Anahtar Ayarlar › Yapay zekâ'da girilir, telefonda şifreli durur, yalnız o sağlayıcının adresine gönderilir; birden çok sağlayıcının anahtarı girilebilir.
- Modeller sırayla denenir: yoğunluk, zaman aşımı ya da günlük hak bitmesinde sıradakine geçilir. Öndeki sağlayıcının modelleri bitince sıradaki anahtarlı sağlayıcı denenir (K102); hazırlık yalnız `isler`'inde `hazirlik` olan sağlayıcıda çalışır.
- Her istek yeni bağlantı açar (`Connection: close`); kopan istek 0,4 ve 1,5 saniye sonra yeniden gönderilir. Ulaşılamayan sağlayıcının öteki modelleri denenmez, öteki sağlayıcı denenir (K103).
- OpenRouter: hazır liste yalnız `:free` modellerdir. Günlük hak bütün ücretsiz modellerin ortağıdır, biri bitince hepsi dinlenir.
- OpenRouter sırası 26.12.2026'da üç gerçek paragraf ve üç Sor sorusuyla seçildi (küçük örnek). Tercümede Gemma 4 31B ve Particle 1 en düzgün Türkçeyi yazdı; Intellect 4 doğru ama daha takırtılı, buna karşılık en çok cevap veren odur ve Sor'da üç soruda da geçerli cevap verdi. Ücretsiz modeller çoğu denemede "yoğun" döndü; bu ret günlük haktan düşmez. GLM 5.3 ve Gemma 4 26B hiç cevap vermedi, sona kondu.

## Bilinenler
- Uzman denetimi yapılmadı. 3.5 Flash bazen metinde olmayanı ekledi, sona konuldu.
- Claude, ChatGPT, DeepSeek ve Grok gerçek anahtarla denenmedi; istek biçimleri belgelerinden yazıldı, uydurma cevaplarla test edildi.
- Ücretsiz hak sağlayıcıya göre değişir ve haber vermeden azalabilir; ücretsiz katmanda gönderilen metin sağlayıcının ürünlerini geliştirmesinde kullanılabilir.
- Telefondaki model sağlayıcılardan zayıftır; yalnız onlara ulaşılamayınca kullanılır.

## Telefondaki model (K103)
- **Bulma ve indirme (K106):** Ayarlar › Yapay zekâ › **Model bul** Hugging Face'te arar; arama boşken Türkçe ve Arapça etiketli çeviri modellerini listeler (K107). `ModelArama` inmeden bakar: motorun tanımadığı ya da belleğin %80'ini aşan model listeye girmez, aynı ad bir kez görünür (en çok inen), denetimi kaldırılmış türevler yalnız adıyla aranınca çıkar. Dil bilgisi yükleyenin beyanıdır. İndirme duraklar ve sürer; ilk 8, 32, 128 MB'ta açılıp açılmadığı denenir; bitince SHA-256 denetlenir ve bir cümle çevirtilir. **Dosyadan ekle** elle indirilmiş dosyayı alır.
- `assets/model/telefon.json` yalnız önerilen modeli (parça parça özetiyle; bozuk dosyanın yalnız bozuk parçası yeniden iner), istemi ve deneme cümlesini taşır. Sohbet şablonunu modelin kendi dosyasından jinja motoru işler. Birden çok model durabilir, biri seçilidir.
- Sağlayıcılara ulaşılamayınca okuyucu sayfanın paragraflarını sırayla ister (`yb`), biten hemen altına yazılır; sayfa değişince durur. Metin **toplu manadır**, `page_tr`'de `akici` görünüşüyle saklanır; aynı sayfa açılınca önce yine sağlayıcı denenir.
- Kırık mana verdirilmez: denemede ibareleri birleştirdi.
- Model üç dakika boş kalınca ya da uygulama arka plana geçince bellekten çıkar. Android açılışta uygulamayı kapatırsa sonraki açılış az bellek isteyen yolla yapılır; o da kapanırsa model Pasif olur.
- 26.12.2026 denemesi (sunucu, uygulamanın llama.cpp sürümü, küçük örnek): 7B Q4_K_M Kudûrî ve Riyâzü's-Sâlihîn paragraflarını düzgün çevirdi, cenazedeki "velî"yi "vasiyet sahibi" yazdı. 1.8B hükmü ters çevirdi, elendi. **Telefondaki hızı ve belleğe sığması ölçülmedi.**
