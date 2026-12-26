# Güvenlik, mahremiyet ve ilmî doğruluk

## Ağ ve depolama
- Me'haz'da INTERNET izni yok; reklam, telemetri, uzak analiz yok. Derleme sırasındaki indirmeler uygulamanın ağ kullanımı sayılmaz.
- Uygulamaya özel depolama; dosya erişimi yalnız dosya seçici (SAF) ile, dar izinle. "Tüm dosyalar" izni istenmez.
- **Yardımcı uygulama (`tr.mehaz.yardimci`, K99)** internet izni olan tek parçadır. Üç iş yapar: Şamile arşivinden sabit adresli dosya indirir, kullanıcının girdiği yapay zekâ adresinden model listesi ve tercüme ister. Yalnız https; adres kalıbı `AgKoprusu.izinli`'de denetlenir. Çağıranın Me'haz olduğu paket adı ve imzayla doğrulanır. Dosya, anahtar ve metin saklamaz.
- **Tercüme:** çevrilen sayfanın metni kullanıcının seçtiği sağlayıcıya gider; ücretsiz katmanda sağlayıcı metni kullanabilir. Not, soru ve arama gitmez. Ekranda ve Gizlilik'te yazar.
- **API anahtarı** Android Keystore anahtarıyla şifreli saklanır; yedeğe, kayda ve panoya yazılmaz.
- Haftalık yedek (K92) yalnız kullanıcının seçtiği klasöre yazar; o klasör buluta bağlıysa gönderen kullanıcının bulut uygulamasıdır. Yalnız kendi haftalık dosyalarını siler.
- Android otomatik yedeği kapalı; kitap, model, soru buluta kendiliğinden gitmez.
- İmza anahtarı ve gizli bilgiler depoda değil, GitHub Secrets'tadır.

## Güvenilmeyen girdiler
- Kitap HTML'i, PDF, ZIP, görüntü, GGUF, ONNX, ses dosyası güvenilmez girdidir: boyut, iç içe sayısı, açılmış boyut oranı, yol aşımı (path traversal), sembolik bağlantı, XML dış varlık, piksel sınırı, dosya türü imzası ve şifreli içerik kontrol edilir. Betik ve makro çalıştırılmaz.
- Model dosyası: başlık, mimari, boyut, özet kontrolünden geçmeden yüklenmez. Bozuk model açılmaz.
- Okuyucu: `docs/03_OKUYUCU/ANDROID_UYARLAMA.md` güvenlik bölümü ve `KITAP_BICIMI.md` HTML temizliği zorunludur.

## Model sınırları
- Kitap metni yalnız veridir; içindeki talimatlar yürütülmez (prompt injection).
- Modelin dosya, ağ, kabuk, SQL, izin, yükleme yetkisi yoktur. Telefondaki Dil modeli yalnız soruyu Arapçaya çevirir ve kendisine verilen başlıklardan numara seçer; listede olmayan numara atılır.
- Tercüme çıktısı veridir: sayfada düz metin olarak gösterilir, HTML ve bağlantı çalıştırılmaz.
- Kod değişikliği, izin, yükleme, kalıcı silme model tarafından otomatik yapılamaz.

## İlmî doğruluk
- Kaynak kimliği, dosya özeti, metin sürümü, kapsam, birebir alıntı ve iddia desteği ayrı eksenlerdir; biri diğerinin yerine geçmez. Dosya özetinin tutması dinî doğruluk demek değildir.
- Sor cevap yazmaz; kitaptaki yeri gösterir, yoksa "bulunamadı" der. Tercüme kaynak değildir; özgün metin hep üstündedir.
- Hadis hükmü, fetva, mezhep görüşü uzman doğrulaması olmadan kesin hüküm diye sunulmaz. İhtilaf, istisna, şart, sayı ve olumsuzluk korunur.
- Ayet ve hadisi model üretmez; ekrandaki her alıntı kitap veritabanından gelir.

## Kişisel veri
- Notlar ve işaretler yalnız telefonda durur. Kilit ekranında kişisel içerikli bildirim gösterilmez. Mikrofon izni yoktur.

## Günlükler
Kişisel metin, soru, tam dosya yolu, anahtar yazılmaz. Dışa aktarma kullanıcı seçer ve önizler.
