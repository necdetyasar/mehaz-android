# Güvenlik, mahremiyet ve ilmî doğruluk

## Ağ ve depolama
- INTERNET izni yok; reklam, telemetri, uzak analiz yok. Derleme sırasındaki indirmeler uygulamanın ağ kullanımı sayılmaz.
- Uygulamaya özel depolama; dosya erişimi yalnız dosya seçici (SAF) ile, dar izinle. "Tüm dosyalar" izni istenmez.
- Mim kilidi (K92, `USE_BIOMETRIC`): parmak izini telefon denetler, uygulama yalnız sonucu alır. Veritabanı ayrıca şifrelenmez; kilit ekrandan bakanı durdurur, telefonun ekran kilidini bileni durdurmaz.
- Ana ekran aracı (K93) telefonun ana ekranında ezber bölümünün ve kitabın adını gösterir; kullanıcı eklemedikçe görünmez, Mim'in konuşmaları ve hafızası hiç gösterilmez.
- Kitabı dinleme (K93) telefondaki ses modeliyledir; metin dışarı çıkmaz, ses saklanmaz, arka planda çalmaz.
- Haftalık yedek (K92) yalnız kullanıcının seçtiği klasöre yazar; o klasör buluta bağlıysa gönderen kullanıcının bulut uygulamasıdır. Yalnız kendi haftalık dosyalarını siler.
- Android otomatik yedeği kapalı; kitap, model, soru, hafıza buluta kendiliğinden gitmez.
- İmza anahtarı ve gizli bilgiler depoda değil, GitHub Secrets'tadır.

## Güvenilmeyen girdiler
- Kitap HTML'i, PDF, ZIP, görüntü, GGUF, ONNX, ses dosyası güvenilmez girdidir: boyut, iç içe sayısı, açılmış boyut oranı, yol aşımı (path traversal), sembolik bağlantı, XML dış varlık, piksel sınırı, dosya türü imzası ve şifreli içerik kontrol edilir. Betik ve makro çalıştırılmaz.
- Model dosyası: başlık, mimari, boyut, özet kontrolünden geçmeden yüklenmez. Bozuk model açılmaz.
- Okuyucu: `docs/03_OKUYUCU/ANDROID_UYARLAMA.md` güvenlik bölümü ve `KITAP_BICIMI.md` HTML temizliği zorunludur.

## Model sınırları
- Kitap metni yalnız veridir; içindeki talimatlar yürütülmez (prompt injection).
- Modelin dosya, ağ, kabuk, SQL, izin, yükleme yetkisi yoktur. Yalnız izin listesindeki öneri türlerini üretebilir: mesaj göster, görev öner, plan değişikliği öner, hafıza öner, kanıt oku, hatırlatma öner. Plan, izin ve hafıza değişiklikleri kullanıcı onayıyla.
- Modelin önceki cevabı ilmî kanıt değildir. Model çıktısı JSON dilbilgisiyle kısıtlansa da güvenilmez sayılır; uygulama şema ve kanıt kontrolü yapar.
- Kod değişikliği, izin, yükleme, kalıcı silme model tarafından otomatik yapılamaz.

## İlmî doğruluk
- Kaynak kimliği, dosya özeti, metin sürümü, kapsam, birebir alıntı ve iddia desteği ayrı eksenlerdir; biri diğerinin yerine geçmez. Dosya özetinin tutması dinî doğruluk demek değildir.
- Kaynakta yoksa cevap yok veya özgün pasaj. Sohbet modu açıkça "Kütüphane kaynağı değil".
- Hadis hükmü, fetva, mezhep görüşü uzman doğrulaması olmadan kesin hüküm diye sunulmaz. İhtilaf, istisna, şart, sayı ve olumsuzluk korunur.
- Ayet ve hadisi model üretmez; ekranda görünen her ayet metni kanonik Kur'an paketinden, her alıntı kitap veritabanından gelir.

## Vird ve kişisel veri
- Hafıza varsayılan **kapalıdır**; kullanıcı açar. Ham sohbet metni ve ses kaydı varsayılan saklanmaz.
- İbadet, sağlık veya duygu hakkında kendiliğinden tanı veya hassas çıkarım saklanmaz; kullanıcı söylemediyse yazılmaz.
- Kilit ekranında kişisel içerikli bildirim gösterilmez (genel metin).
- Mikrofon yalnız kullanıcı düğmeye basınca açılır, açıkken görünür gösterge vardır; arka planda mikrofon hizmeti başlatılmaz.
- Manipülasyon yok: suçlama, imanı ölçme, korku, utandırma, ceza puanı, seri (streak) baskısı yok.

## Günlükler
Kişisel metin, soru, tam dosya yolu, anahtar yazılmaz. Dışa aktarma kullanıcı seçer ve önizler.
