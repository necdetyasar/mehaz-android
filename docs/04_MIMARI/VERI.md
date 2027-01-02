# Veri

## Veritabanı
| Dosya | İçerik | Şema |
|---|---|---|
| `library.db` | Kitaplar, sayfalar, içindekiler, arama dizini, konum, işaretler, ayarlar, tercümeler, Sor hazırlığı | `semalar/v1-reader.sql` (v1), `semalar/v2-kitap-bilgisi.sql` (ilim dalı, cilt; Görev 2.3), … `semalar/v23-kurtce-bekleyenler.sql` (v23, 4.3.0) |


## Genel kurallar
- Zaman UTC epoch milisaniye.
- Kimlikler kararlı metin (UUID). Metin konumları UTF-16 ofset. Bilinmeyen alan `NULL`; sahte değer yok.
- Sorgular parametrelidir; FTS sözdizimi kaçırılır. Metin birleştirerek SQL yazılmaz.
- WAL kipi, işlemler kısa. Özgün kitap metni normalizasyonla asla üzerine yazılmaz; arama metni ayrı tutulur.
- İndeksler türetilmiş veridir, her zaman yeniden üretilebilir; yalnız doğru kuşak (generation) etkindir.

## Kitap depolama (v1)
Kitap uygulamanın özel alanına kopyalanır; dış dosyaya bağlı kalınmaz. `allowBackup="false"` ve veri aktarım kuralları kitap ve notu buluta göndermez. Uygulama kaldırılırsa veri silinir; yedek özelliği bu yüzden v1.0'dadır.

## Kişisel veri ve silme
- Notlar, vurgular, yer imleri kitap silinse de korunur (yabancı anahtar yok, "kaynak silindi" işareti).
- **Kaldır** kitabın metnini kaldırır, notları ve özgün dosyayı bırakır; geri yüklenir. Kalıcı silmeden önce etki listesi (bağlı notlar, kaynak bağlantıları) ve ayrı onay.
- Dış dosyayı silmek ayrı, açık izin ister. Temizlik kişisel veri silmez.

## Büyük kütüphane (v20, K97)
- `page_fts` metnin kopyasını tutmaz; `book_stat` kitap sayılarını saklar, sayfa değişince silinip yeniden yazılır.
- Kural: hiçbir sorgu eşleşen bütün satırları belleğe almaz; izler ve dizin baştan sona akarak okunur, bellekte yalnız en iyi adaylar durur.
- Sunucuda 8 milyon uydurma sayfayla ölçüldü: raf 37 ms, Bul'da sık kelime 1,9 sn. Telefonda ölçülmedi.

## Yedek
- Kapsam: yalnız katalog ve kişisel veri / tam kütüphane. Sürümlü ZIP: manifest (şema, uygulama sürümü, dosya özetleri, güvenli göreli yollar), veritabanı anlık görüntüleri, kitaplar, kişisel veri, ayarlar. Model ağırlıkları varsayılan olarak dahil değil (yalnız kayıtları).
- Hedef kullanıcının seçtiği klasör. Önce geçici dosyaya yaz, doğrula, sonra tamamla; yarım yedek "başarılı" görünmez. Boş alan önceden kontrol edilir.
- Geri yükleme: manifest ve özetleri doğrula → deneme gösterimi (kapsam, çakışma, gereken alan) → mevcut veriyi önce yedekle → işlem içinde değiştir. Sessiz üzerine yazma yok.
- Uygulama (Görev 4.2, K35): kapsamlar "Kişisel veri ve katalog" ve "Tam kütüphane"; biçim sürümü 1, `manifest.json` içinde dosya adları, boyut ve SHA-256, şema sürümü ve sayılar. Eski şemalı yedek geri yüklemeden önce geçici kopyada yükseltilir; daha yeni şemalı yedek reddedilir. Tam = değiştir, Kişisel = birleştir (silme yok; aynı kaydın yenisi kalır, K106).
- Telefonda olmayan kitabın bilgisi, içindekileri ve kaldığı yer `book_wait`, `toc_wait` tablolarında bekler; kitap eklenince üstüne yazılır. Kütüphane'de **Eksik kitaplar** bunları gösterir (K106).
- Eski sorular (`asked`, K104) iki kapsamda da girer; birleştirmede cevaplı olan cevapsızı, yenisi eskisini geçer.
- Yedeğe girmeyenler: arama dizinleri, API anahtarı, model dosyaları. Tercümeler (`page_tr`) ve hazırlık soruları (`page_ask`) iki kapsamda da girer.
- Düzeltilen ve kontrol edilen sayfalar (3.0.3, şema v13 `page_edit`) kişisel veridir: iki kapsamda da yedeğe girer; kitap yeniden eklenince sayfaya geri uygulanır.
- Orijinal dosyalar (K80, K106; `files/ozgun/`) tam yedeğe girer, kişisel yedeğe girmez. Yedek akarak yazılır ve okunur: boyut sınırı ve telefonda ikinci kopya yoktur. Ekleme sırası (`files/sirada/`) hiç girmez.
- Yapay zekâ ayarları (sıra, sınır, seçilen modeller) ve **Yalnız Wi-Fi** girer; anahtarlar girmez.
- Yedek dosyası şifresizdir; onu ele geçiren okuyabilir.
- Testler: tam geri yükleme, yanlış özet, eski sürüm, yarıda kesilen yedek, izin yok, az depolama.

## Temizlik
- Yalnız uygulamanın kendi önbellek klasörleri: işlenmemiş geçici dosyalar, eski OCR görüntüleri, eski dizin kuşakları, süresi dolmuş günlükler.
- Her kategori gerçek bayt ile; onay kutuları; korunan veri özeti; sonuçta gerçekten kazanılan alan.
- Açık, kiralı, paylaşılan, kök dışı veya bağlantılı (symlink) dosya hariç; silmeden hemen önce sahiplik yeniden doğrulanır.
- "RAM hızlandırma" gibi iddialar yok.

## Sistem kaydı ve tanılama
- Hata kodu kayıt defteri; her kod için sade Türkçe açıklama ve uygun güvenli işlemler. Örnek: `MODEL_BELLEK_YETERSIZ`, `MODEL_OZET_UYUSMAZ`, `DIZIN_BOZUK`, `IS_KIRASI_ESKI`, `DEPOLAMA_AZ`, `IZIN_GERI_ALINDI`, `VT_BUTUNLUK_HATASI`, `YEREL_COKME`.
- Güvenli işlemler (izin listesi): başarısız birimi yeniden dene, dizini yeniden kur (yeni kuşak, doğrula, geçiş), güvenli model profili, önbellek temizliği, kaynak yeniden doğrulama, eski işi kurtarma.
- Akış: sınıflandır → olgular + öneri → önizleme → kullanıcı onayı → işlem → son koşul doğrulama → başarı veya geri alma. Veritabanı bütünlük hatasında yazma durur, okunabilir veri yedeklenir; tablo silerek "onarma" yok.
- Uygulama (Görev 4.3, K37): `core/database/sistem` — `HataKodlari` (kod defteri), `SistemKaydi` (izinli kod/sayı/iz dışında yazmaz), `Tanilama` (kurallar), `Temizlik`, `Depolama` (dbstat). Çökme, uygulama nesnesinde yakalanır; mesaj değil yalnız sınıf ve kod yeri yazılır.
- Tanılama kural tabanlıdır, model kullanmaz.
- Kayıtlar 14 gün veya 10 MiB (hangisi önce); kişisel metin, soru, tam dosya yolu, anahtar yazılmaz.
