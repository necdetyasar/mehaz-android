# Güvenlik, mahremiyet ve ilmî doğruluk

## Ağ ve depolama
- İnternet yalnız iki iş içindir (K100, K101): kitap indirme ve yapay zekâ; reklam, telemetri, uzak analiz yok. Derleme sırasındaki indirmeler uygulamanın ağ kullanımı sayılmaz.
- Uygulamaya özel depolama; dosya erişimi yalnız dosya seçici (SAF) ile, dar izinle. "Tüm dosyalar" izni istenmez.
- **`Ag.kt`** ağa çıkan tek dosyadır: Şamile arşivinden sabit adresli dosya indirir, kullanıcının girdiği yapay zekâ adresinden model listesi ve cevap ister. Yalnız https; adres `Ag.izinli`'de denetlenir, anahtarlı istek yönlendirme izlemez. Bu sınırı telefon değil kod sağlar: `AgTest` başka yerde ağ kodu, CI listede olmayan izin bulursa durur. Kitaplıkların kendi ağ kodu (llama.cpp'nin indiricisi) çağrılmaz.
- **Yapay zekâ:** kitap sayfaları (tercüme, hazırlık, Sor'un bulduğu yerler) ve Sor'a yazılan soru kullanıcının anahtarını girdiği sağlayıcılara gider; ücretsiz katmanda sağlayıcı metni kullanabilir. Not, vurgu, yer imi ve Defterim gitmez; `YzGizlilikTest` istek yazan dosyaların bu kayıtlara dokunmadığını denetler. Ayarlar › Yapay zekâ'da ve Gizlilik'te yazar.
- **API anahtarı** Android Keystore anahtarıyla şifreli saklanır; yedeğe, kayda ve panoya yazılmaz.
- Haftalık yedek (K92) yalnız kullanıcının seçtiği klasöre yazar; o klasör buluta bağlıysa gönderen kullanıcının bulut uygulamasıdır. Yalnız kendi haftalık dosyalarını siler.
- Android otomatik yedeği kapalı; kitap ve notlar buluta kendiliğinden yedeklenmez.
- İmza anahtarı ve gizli bilgiler depoda değil, GitHub Secrets'tadır.

## Güvenilmeyen girdiler
- Kitap HTML'i, PDF, ZIP, görüntü, GGUF, ONNX, ses dosyası güvenilmez girdidir: boyut, iç içe sayısı, açılmış boyut oranı, yol aşımı (path traversal), sembolik bağlantı, XML dış varlık, piksel sınırı, dosya türü imzası ve şifreli içerik kontrol edilir. Betik ve makro çalıştırılmaz.
- Model dosyası: başlık, mimari, boyut, özet kontrolünden geçmeden yüklenmez. Bozuk model açılmaz.
- Okuyucu: `docs/03_OKUYUCU/ANDROID_UYARLAMA.md` güvenlik bölümü ve `KITAP_BICIMI.md` HTML temizliği zorunludur.

- Bozuk dosya (K104): kapanmayan etiketlerle takılma, açılınca devleşen ZIP ve yarım kaçış kodu sınırlanır; `BozukDosyaTest` her derlemede yüzlerce bozulmuş EPUB, DOCX, MD, Şamile ve HTML dener.
- Yabancı yedek (K104): içinde görünüm (view) olan yedek reddedilir, hazır arama dizini okunmaz (baştan kurulur), veritabanı `trusted_schema=OFF` ile açılır.
- GitHub derlemesi (K104): eylemler SHA'ya sabitlidir, dal dışı istek derlenmez, imza dosyası her durumda silinir.

## Bilinen artık riskler (26.12.2026)
- PDF ve görüntü, uygulamanın içindeki yerel kitaplıklarla (pdfium, Tesseract, ONNX Runtime) okunur; ileride bulunacak bir açık kötü niyetli bir dosyayla kullanılabilir. Güvenilen dosya eklenir.
- SQLite'ın FTS5 bölümünde Aralık 2026'da bildirilen iki açığın yayımlanmış düzeltmesi yoktu; uygulama dışarıdan gelen dizini okumadığı ve `NEAR` kullanmadığı için bilinen yoldan ulaşılmıyor. Düzeltilmiş sürüm çıkınca yükseltilir.
- Yedek dosyası şifresizdir.
- Yapay zekâ sağlayıcısı kendisine giden sayfa ve soruyu görür.

## Model sınırları
- Kitap metni yalnız veridir; içindeki talimatlar yürütülmez (prompt injection).
- Modelin dosya, ağ, kabuk, SQL, izin, yükleme yetkisi yoktur. Cevabı yalnız veridir: arama ifadesi, sayfa numarası, cümle ve alıntı; verilmeyen numara ve sayfada bulunmayan alıntı atılır.
- Tercüme çıktısı veridir: sayfada düz metin olarak gösterilir, HTML ve bağlantı çalıştırılmaz.
- Kod değişikliği, izin, yükleme, kalıcı silme model tarafından otomatik yapılamaz.

## İlmî doğruluk
- Kaynak kimliği, dosya özeti, metin sürümü, kapsam, birebir alıntı ve iddia desteği ayrı eksenlerdir; biri diğerinin yerine geçmez. Dosya özetinin tutması dinî doğruluk demek değildir.
- Sor yalnız kitaplıktaki sayfalara dayanır; her cümle alıntısıyla gelir, alıntı kitapta bulunamazsa cümle gösterilmez, cevap yoksa "bulunamadı" der. Cevap ve tercüme kaynak değildir; kaynak açılan sayfadır.
- Hadis hükmü, fetva, mezhep görüşü uzman doğrulaması olmadan kesin hüküm diye sunulmaz. İhtilaf, istisna, şart, sayı ve olumsuzluk korunur.
- Ayet ve hadisi model üretmez; ekrandaki her alıntı kitap veritabanından gelir.

## Kişisel veri
- Notlar ve işaretler yalnız telefonda durur. Kilit ekranında kişisel içerikli bildirim gösterilmez. Mikrofon izni yoktur.

## Günlükler
Kişisel metin, soru, tam dosya yolu, anahtar yazılmaz. Dışa aktarma kullanıcı seçer ve önizler.
