# Ekranlar
Ölçüler başlangıç değeridir; kullanıcı telefonda onaylar. Referans genişlik 360dp; 320dp ve büyük yazı tipiyle denenir; 600/840dp uyarlanır. Kenar 16dp, öğe arası 12dp, dokunma hedefi en az 48dp. Hangi öğenin hangi sürümde görüneceği: `URUN.md` (Görünürlük).

## Ara
- Sade zemin. Ekranın üst-orta bölümünde logo (52–64dp) ve altında büyük "Me'haz" (34sp). Altında yazı yok. Klavye açılınca yukarı kayar.
- Geniş arama çubuğu (en az 56dp; tablette en çok 560dp): büyüteç, metin, temizle/ara. Türkçe ve Arapça klavye, sağdan sola giriş.
- Altında eşit hücreler: **Lafız · Hibrit · Nakil** (biri seçili, kare onay işaretli) ve **Filtre** (etkin filtre sayısıyla). Büyük yazıda 2×2. Varsayılan: model hazırsa Hibrit, değilse Lafız.
- Lafız seçiliyken altta küçük seçim: *Tam ifade* · *Tüm kelimeler*.
- Nakil'in altında tek satır açıklama: "Yalnız doğrulanmış özgün pasajlar."
- Sağ altta MİM kısayolu (v2.0): sorguyu isteğe bağlı taşıyarak alt panelde MİM açar; aynı sohbet altyapısı.
- Geçmiş ve öneriler yereldir, kapatılabilir, silinebilir.
- **Sonuçlar:** logo küçülür, arama üstte sabit, filtre özeti. Eser başına bir kart: küçük kapak (~42×63dp), eser adı, müellif, eşleşme sayısı; üç pasaj satırı (2–4 satır, eşleşen kısım boyalı, sayfa/cilt); "Diğer N eşleşme". Eserler sayfalı yüklenir. Eşleşme türü görünür (lafız / anlam). Dizin eksikse "kısmî sonuç" uyarısı. Boş sonuçta neden ve yapılacak iş.
- Pasaja dokununca okuyucu tam yerde, boyalı açılır; geri dönünce sonuçlar ve kaydırma yerinde.

## Araştır (MİM)
- Başlık: MİM simgesi, yeni sohbet, geçmiş.
- Mod seçimi: **Tahkik · Mütalaa · Sohbet**; altında kapsam özeti (tüm kütüphane / seçili kitaplar).
- Boş durumda üç modun birer cümlelik açıklaması.
- Mesajlar sade; uzun metin seçilebilir. Cevabın altında numaralı kaynak kartları (eser, müellif, baskı, cilt, sayfa, özgün alıntı, kalite etiketi) — dokununca okuyucu açılır.
- Üretim sırasında metin "taslak" olarak görünür, doğrulama bitince kesinleşir. Durdur, kopyala, Defterim'e kaydet, yeniden dene.
- Sohbet modunda cevap "Kütüphane kaynağı değil" etiketlidir; varsa kütüphane pasajları ayrı bölümde.
- Model yoksa: açık sebep, kaynak pasajları ve Model Merkezi kısayolu.

## Hıfz
Üst bölümler: **Bugün · Ezber · Gelişim · Hafızam** (Hafızam v2.5). Sağ üstte Nida düğmesi (v2.5).
- **Bugün:** tek ana düğme "2 dakikayla başla"; günün görevleri (Yeni Ders, Yakın Tekrar, Eski Tekrar) ve tahmini süreleri; bekleyen tekrar; Nida'nın kısa sözü (açıksa); ertele / bugün durdur.
- **Ezber:** ayet blokları (Amiri Quran), sure/cüz/sayfa geçişi; bak/gizle, ilk kelime ipucu; tilavet oynatıcı: ayet tekrar sayısı (1/3/5/7/10), A–B aralık döngüsü, ayet arası duraklama, hız; bölüm bitince değerlendirme düğmeleri **Tekrar · Zor · İyi · Kolay** ve *Yarım kaldı*; geri al.
- **Gelişim:** 7/30 gün, ezber haritası (cüz/sure), zayıf bölgeler, tekrar geçmişi. Veri azsa "Henüz yeterli veri yok".
- **Hafızam:** Nida'nın hatırladıkları; her kaydın kaynağı, tarihi, türü; düzelt ve sil; "Bunu neden hatırlıyorsun?".
- **Nida:** sohbet ekranı; bas-konuş mikrofon, metin kutusu, sesi kes; dinî cevaplarda kaynak kartı. Kayıt sırasında açık gösterge.
- Hıfz ayarları (Menü › Görünüm değil, Hıfz içinde dişli): günlük süre, hoca düzeni, sessiz saatler, hatırlatma sayısı, Nida sesi, hafıza açık/kapalı.

## Kütüphane
- Başlık (24sp), ara, filtre, sırala. İlk sırada "Kaldığın yerden devam et" kartı (kapak, sayfa, yüzde çubuğu).
- İlim dalına göre yatay raflar, her rafın başında ad ve "Tümünü gör". 360dp'de üç eşit kapak; büyük yazıda iki; tablette ızgara.
- Kapağa dokunmak okuyucuyu açar (son konum veya ilk sayfa; çok ciltte cilt seçimi). Uzun basma: eser ayrıntısı, bilgi düzenleme, arşiv.
- Eser ayrıntısı: ad, müellif, baskı, cilt listesi, ilim dalı, hazırlık durumu. Teknik kimlikler yalnız açılır bölümde.
- Boş kütüphanede tek düğme: "Kitap ekle" → Yönetim.
- Yedek, OCR, model gibi teknik araçlar burada yoktur.

## Okuyucu
`docs/03_OKUYUCU/OKUYUCU.md` ve `referans/okuyucu/` ile birebir. Tam ekran.

## Menü
Tam ekran liste, sırasıyla: **Defterim · Görünüm · Yönetim · Sistem · Hakkında**. Her satır: simge, ad, kısa alt yazı, ok. Sistem satırında yalnız gerçek sorun varsa rozet.
- **Defterim:** sekmeler Notlar · Vurgular · Yer İmleri · Kayıtlı Pasajlar · Araştırmalar (v2.0). Ara, filtrele (eser, tarih, renk). Dokununca tam yere döner. Kaynak metin değiştiyse not korunur, "konum belirsiz" uyarısı. Dışa aktarma: metin / Markdown.
- **Görünüm:** uygulama teması (açık, koyu, sepya, sistem), yazı ölçeği, cam efekti, hareket azaltma. Okuyucu ayarları burada değil, okuyucunun içinde.
- **Yönetim:** gruplar: Model Merkezi (v2.0) · Kitap Ekle · İşlem Merkezi (v3.0) · Kaynak Kalitesi (v3.0) · Depolama ve Yedek. Yıkıcı işlemden önce etki özeti ve ayrı onay. Durum düğmenin yanında: başarıda yeşil tik + yazı, hatada satır içi sebep.
  - Model Merkezi: cihaz özeti (RAM toplam/boş, işlemci, disk, pil/ısı), rol kartları (Dil modeli, Anlam, Dinleme, Konuşma, OCR, Tilavet tanıma), içe aktar, test et, etkinleştir, sil. Özet (SHA) ve teknik bilgi kapalı bölümde.
  - İşlem Merkezi: kitap başına gerçek adımlar, ilerleme, duraklat/sürdür/iptal/yeniden dene.
- **Sistem:** sağlık özeti, gerçek uyarı sayısı; bölümler: Cihaz, Hatalar, İşlem kayıtları, Veritabanı sağlığı, Performans, Temizlik. Sorun kartı: sebep, kanıt, önerilen güvenli işlem → önizleme → onay → sonuç. Kayıtlar 14 gün veya 10 MiB ile sınırlı; kişisel metin içermez; gizlilikli dışa aktarma.
- **Hakkında:** sürüm, lisanslar (tüm bağımlılıklar, yazı tipleri, Tanzil bildirimi, modeller), gizlilik.
