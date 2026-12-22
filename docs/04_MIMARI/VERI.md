# Veri

## Veritabanları
| Dosya | İçerik | Şema |
|---|---|---|
| `library.db` | Kitaplar, sayfalar, içindekiler, arama dizini, konum, işaretler, ayarlar; v2.0'da anlam dizini ve MİM sohbetleri | `semalar/v1-reader.sql` (v1), `semalar/v2-kitap-bilgisi.sql` (ilim dalı, cilt; Görev 2.3), … `semalar/v12-kullanici-basligi.sql` (v12, 3.0.0) |
| `hifz.db` (3.0.0'da yok; Vird taslağı) | Kur'an metni, ezber birimleri, tekrar kartları ve kayıtları, plan, oturum, hatırlatma, olaylar, Vird hafızası | `semalar/hifz.sql` |

İkisi de aynı paketli SQLite ile açılır. Veritabanları arası yabancı anahtar yoktur; bağlar uygulama katmanında doğrulanır. Dini kaynak metni ile kişisel hafıza aynı tabloda tutulmaz.

## Genel kurallar
- Zaman UTC epoch milisaniye; plan günleri ayrıca yerel tarih + saat dilimi.
- Kimlikler kararlı metin (UUID). Metin konumları UTF-16 ofset. Bilinmeyen alan `NULL`; sahte değer yok.
- Sorgular parametrelidir; FTS sözdizimi kaçırılır. Metin birleştirerek SQL yazılmaz.
- WAL kipi, işlemler kısa. Özgün kitap metni normalizasyonla asla üzerine yazılmaz; arama metni ayrı tutulur.
- İndeksler türetilmiş veridir, her zaman yeniden üretilebilir; yalnız doğru kuşak (generation) etkindir.
- `semalar/` altındaki JSON şemaları sözleşme taslaklarıdır; ilk kullanıldıkları görevde örnek veri ve doğrulayıcı testle sabitlenir.

## Kitap depolama (v1)
Kitap uygulamanın özel alanına kopyalanır; dış dosyaya bağlı kalınmaz. `allowBackup="false"` ve veri aktarım kuralları kitap ve notu buluta göndermez. Uygulama kaldırılırsa veri silinir; yedek özelliği bu yüzden v1.0'dadır.

## Kişisel veri ve silme
- Notlar, vurgular, yer imleri kitap silinse de korunur (yabancı anahtar yok, "kaynak silindi" işareti).
- Silme sırası: arşiv → çöp → kalıcı silme. Kalıcı silmeden önce etki listesi (bağlı notlar, kaynak bağlantıları) ve ayrı onay.
- Vird hafızasında silme: kayıt + kanıt bağı + türetilmiş özet/vektör birlikte silinir; aynı olaydan yeniden üretilmesini engelleyen içeriksiz iz (tombstone) kalır.
- Dış dosyayı silmek ayrı, açık izin ister. Temizlik kişisel veri silmez.

## Yedek
- Kapsam: yalnız katalog ve kişisel veri / tam kütüphane. Sürümlü ZIP: manifest (şema, uygulama sürümü, dosya özetleri, güvenli göreli yollar), veritabanı anlık görüntüleri, kitaplar, kişisel veri, ayarlar, Hıfz verisi. Model ağırlıkları varsayılan olarak dahil değil (yalnız kayıtları).
- Hedef kullanıcının seçtiği klasör. Önce geçici dosyaya yaz, doğrula, sonra tamamla; yarım yedek "başarılı" görünmez. Boş alan önceden kontrol edilir.
- Geri yükleme: manifest ve özetleri doğrula → deneme gösterimi (kapsam, çakışma, gereken alan) → mevcut veriyi önce yedekle → işlem içinde değiştir. Sessiz üzerine yazma yok.
- Uygulama (Görev 4.2, K35): kapsamlar "Kişisel veri ve katalog" ve "Tam kütüphane"; biçim sürümü 1, `manifest.json` içinde dosya adları, boyut ve SHA-256, şema sürümü ve sayılar. Eski şemalı yedek geri yüklemeden önce geçici kopyada yükseltilir; daha yeni şemalı yedek reddedilir. Tam = değiştir, Kişisel = birleştir (yedek kazanır, silme yok).
- Mim sohbet geçmişi (Görev 6.5, şema v7 `chat_thread` + `chat_message`) kişisel veridir: iki kapsamda da yedeğe girer. Tam = cihazdaki sohbetler yedektekiyle değişir; Kişisel = cihazdaki mesajlar hiç silinmez; ad, kip ve sabitleme yedektekinden gelir, yedekte olup cihazda olmayan mesajlar sohbetin sonuna eklenir, yeni sohbetler eklenir (Tam'da sonradan yazılan mesajların gideceği deneme gösteriminde kırmızı uyarıyla söylenir). Anlam dizini (v6) hiçbir yedeğe girmez.
- Düzeltilen ve kontrol edilen sayfalar (3.0.3, şema v13 `page_edit`) kişisel veridir: iki kapsamda da yedeğe girer; kitap yeniden eklenince sayfaya geri uygulanır.
- Orijinal dosyalar (3.0.3, K80; `files/ozgun/`) ve ekleme sırası (`files/sirada/`) yedeğe girmez; veritabanında tutulmaz.
- Şifreli yedek yalnız gerçekten uygulanıp test edildiğinde sunulur.
- Testler: tam geri yükleme, yanlış özet, eski sürüm, yarıda kesilen yedek, izin yok, az depolama.

## Temizlik
- Yalnız uygulamanın kendi önbellek klasörleri: işlenmemiş geçici dosyalar, eski OCR görüntüleri, eski dizin kuşakları, süresi dolmuş günlükler.
- Her kategori gerçek bayt ile; onay kutuları; korunan veri özeti; sonuçta gerçekten kazanılan alan.
- Açık, kiralı, paylaşılan, kök dışı veya bağlantılı (symlink) dosya hariç; silmeden hemen önce sahiplik yeniden doğrulanır.
- "RAM hızlandırma" gibi iddialar yok.

## Sistem kaydı ve tanılama
- Hata kodu kayıt defteri; her kod için sade Türkçe açıklama ve uygun güvenli işlemler. Örnek: `MODEL_BELLEK_YETERSIZ`, `MODEL_OZET_UYUSMAZ`, `DIZIN_BOZUK`, `IS_KIRASI_ESKI`, `DEPOLAMA_AZ`, `IZIN_GERI_ALINDI`, `VT_BUTUNLUK_HATASI`, `ALARM_IZNI_YOK`, `YEREL_COKME`.
- Güvenli işlemler (izin listesi): başarısız birimi yeniden dene, dizini yeniden kur (yeni kuşak, doğrula, geçiş), güvenli model profili, önbellek temizliği, kaynak yeniden doğrulama, eski işi kurtarma, alarmları yeniden kur.
- Akış: sınıflandır → olgular + öneri → önizleme → kullanıcı onayı → işlem → son koşul doğrulama → başarı veya geri alma. Veritabanı bütünlük hatasında yazma durur, okunabilir veri yedeklenir; tablo silerek "onarma" yok.
- Uygulama (Görev 4.3, K37): `core/database/sistem` — `HataKodlari` (kod defteri), `SistemKaydi` (izinli kod/sayı/iz dışında yazmaz), `Tanilama` (kurallar), `Temizlik`, `Depolama` (dbstat). Çökme, uygulama nesnesinde yakalanır; mesaj değil yalnız sınıf ve kod yeri yazılır.
- MİM (model hazırsa) yalnız açıklama ve öneri üretir; çalıştırma yetkisi yoktur. Kural tabanlı tanılama modelsiz de çalışır.
- Kayıtlar 14 gün veya 10 MiB (hangisi önce); kişisel metin, soru, tam dosya yolu, anahtar yazılmaz.
