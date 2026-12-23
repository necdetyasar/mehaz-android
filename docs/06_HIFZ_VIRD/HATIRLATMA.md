# Hatırlatma motoru
> **K87 (3.3.2):** kurulan bölüm `HatirlatmaPlani` ve `Hatirlatma`: tek alarm zinciri, günde en çok 3 saat, sessiz saat, ertele 30 dakika, Tamamlandı o günü susturur. Aşağıdaki görev durumları ve usul denemesi yapılmadı.
Varsayılan değerler `politika.json`, test senaryoları `senaryolar.json`. Hatırlatma varsayılan **kapalıdır**; kullanıcı Hıfz ayarlarından açar, bildirim izni o anda istenir.

## Görev durumu
`PLANLANDI → VADESİ_GELDİ → TEKLİF_EDİLDİ → BAŞLADI → TAMAMLANDI`; `TEKLİF_EDİLDİ → ERTELENDİ → VADESİ_GELDİ`; `ATLANDI`, `İPTAL` son durumlar. `BİLİNMİYOR`: gözlem yok; geç kalmak "başarısız" demek değildir (kullanıcı uygulama dışında çalışmış olabilir).
Alarm kimliği = görev + plan sürümü + deneme. Yeniden planlama eski alarmı iptal eder; alarm geldiğinde veritabanından sürüm ve durum kontrol edilir; eskiyse hiçbir şey yapılmaz.

## Politika (deterministik)
```
handle(olay):
  anlık görüntüyü atomik oku
  tekrar / eski / son durum → HİÇBİR ŞEY
  duraklatılmış / sessiz saat / kapalı / aktif oturum → BASTIR veya YENİDEN PLANLA
  günlük sınır / bekleme süresi → BASTIR veya sonraki izinli zaman
  strateji seç (davranış motoru; veri azsa güvenli varsayılan)
  mesaj: hazır metin/ses (alarm anında model çalışmaz)
  ses izinli + kullanıcı istiyor + ses odağı alındı → kısa ses
  değilse bildirim (izin varsa) değilse uygulama içi kutu
  gerçek teslim sonucunu kaydet; yalancı başarı yok
```
- Başlangıç değerleri: sessiz saat 22:00–07:00, günde en çok 3 proaktif hatırlatma, görev başına en çok 2, aralarında en az 30 dk; gecikmiş göreve 15 dk sonra ikinci teklif (sınır ve bekleme yeniden hesaplanarak). Çalışma başlayınca bekleyen hatırlatma iptal.
- Kullanıcı: sessiz saatleri değiştirir, bugün durdurur, tamamen kapatır, ertele (10/30 dk), tamamlandı işaretler.
- Sessiz saat sınırında saat dilimi ve yaz saati testi; sessiz saatte biriken uyarılar sonra toplu gönderilmez.
- Kilit ekranında genel metin. Sessiz saat istisnası yalnız kullanıcı özellikle açarsa. Rahatsız Etmeyin'i aşma, zorla tam ekran, pil optimizasyonu muafiyeti varsayılan değil.

## Android
- Bildirim kanalları; Android 13+ bildirim izni. İzin yoksa uygulama içi kutu; "bildirimler çalışıyor" iddia edilmez.
- Kesin zaman gerekiyorsa `AlarmManager` exact alarm, yalnız `canScheduleExactAlarms()` true ise; aksi hâlde inexact ve arayüzde gecikme açıklaması. `USE_EXACT_ALARM` varsayılan değil. WorkManager saat kesinliği vermez; bakım, muhasebe ve mutabakat için.
- Alıcı (receiver) kısa iş yapar: doğrula, bildirim veya izinli kısa ses (Media3, medya oynatma ön plan hizmeti tipi, görünür bildirim, ses bitince dur). Arka plandan başlatma kısıtları ve tip izinleri; hata yakalanır, bildirime düşülür. Mikrofon ön plan hizmeti arka plandan hiç başlatılmaz.
- Yeniden başlatma, saat/saat dilimi değişimi, izin değişimi sonrası yeniden planla. Zorla durdurma sonrası Android alarm garantisi vermez; uygulama açılınca mutabakat.
- PendingIntent değişmez (immutable); alıcılar dışa kapalı (gerekli sistem yayınları hariç).
- **Xiaomi:** pil tasarrufu ve otomatik başlatma kısıtları hatırlatmayı geciktirebilir. Görev 5.5a önce bunu ölçer; gerekiyorsa kullanıcıya hangi ayarı açacağını adım adım gösteren bir yardım ekranı eklenir (zorla aşma yok).

## Ölçüm
Teslim kaydı: planlanan zaman, deneme zamanı, kanal, sonuç, politika sebebi. "Bildirim gönderildi" ≠ "kullanıcı duydu". Hatırlatmadan sonra 30 dk içinde başlayan çalışma ilişki gösterir, nedensellik değil. Model kapalıyken bütün motor çalışır.
