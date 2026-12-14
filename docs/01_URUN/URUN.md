# Ürün

## Kimlik
- **Me'haz** (مأخذ, "kaynak"). `tr.mehaz.app`, mehaz.tr. Yalnız kişisel kullanım; mağaza yayını yok.
- İnternetsiz, reklamsız, hesapsız. Kitap, not, sohbet, hafıza ve model telefonda kalır.
- Üç parça, tek uygulama:
  - **Kütüphane ve okuyucu** — kitapları içe aktar, oku, işaretle.
  - **Mim** (ميم) — kaynaklı ilmî araştırma asistanı.
  - **Hıfz ve Vird** — hafızlık düzeni ve sesli, hafızalı eşlikçi.
- Donanım: asgari 12 GB RAM (referans Xiaomi 14). Sabit bellek bütçesi yoktur; daha güçlü cihazda daha büyük model kod değişmeden çalışır.

## Mim ile Vird'in ayrımı
Aynı altyapıyı (model yükleyici, arama, kanıt kapısı) paylaşırlar; görevleri, ekranları ve kişilikleri ayrıdır.

| | Mim | Vird |
|---|---|---|
| Yer | Araştır sekmesi (+ panelinde Mim modu) | Hıfz sekmesi, uygulama kısayolu, bildirim |
| İş | İlmî araştırma, kitapla sohbet | Ezber planı, tekrar, hatırlatma, motivasyon, sohbet |
| Ton | Ölçülü, kaynak odaklı | Sıcak, kısa, cesaretlendirici, suçlamayan |
| Kişisel hafıza | Yok (yalnız araştırma geçmişi) | Var (OpenAmika yaklaşımı, kullanıcı denetiminde) |
| Ses | Yok | Bas-konuş dinleme, sesli cevap |
| Dinî soru | Kendisi cevaplar (kaynaklı) | Soruyu Mim Tahkik'e gönderir, kaynak kartıyla sesli okur |

## Gezinme
Alt çubuk, sırasıyla: **Araştır · Müzakere · Kütüphane · Menü** (K42, K54, K55: sekme adı Müzakere; içinde Mim · Vird · Ayn). Ana Sayfa yoktur; uygulama Araştır ile açılır.
- K42: Araştır yalnız kelime aramasıdır; Mim ayrı sekmedir, Vird onun içindedir. (K27'nin "tek sekme" kısmı geçersiz.)
- v1.0'da Hıfz sekmesi yoktu (üç sekme). K38: Görev 5.1 revizyonunda (0.17.1) açıldı; sekmede yalnız çalışan bölümler görünür.
- Telefon: yüzen hap biçimli alt çubuk, eşit hücreler, seçili sekmede kayan kapsül, simge + etiket. Tablette yan ray, aynı sıra.
- Okuyucu tam ekrandır, alt çubuk gizlenir. Her sekmenin geri yığını ayrı korunur.
- Derin bağlantılar kimlik bazlıdır; silinmiş veya bozuk hedefte açıklayıcı hata gösterilir, yanlış sayfaya gidilmez.

Rotalar (mantıksal): `ara`, `ara/sonuc/{sorguId}`, `arastir`, `arastir/sohbet/{id}`, `hifz` (bugun, ezber, gelisim, hafizam), `hifz/vird`, `kutuphane`, `kutuphane/dal/{id}`, `kutuphane/eser/{id}`, `okuyucu/{belgeId}/{konum?}`, `menu`, `menu/defterim`, `menu/gorunum`, `menu/yonetim`, `menu/sistem`, `menu/hakkinda`.

## Adlandırma
Arayüzde bu adlar kullanılır. Kısa, anlaşılır; uygun yerde dinî/ilmî terim.

| Yer | Ad | Anlamı |
|---|---|---|
| Arama türü | **Lafız** | Kelimesi kelimesine arama. Altında: *Tam ifade* · *Tüm kelimeler* |
| Arama türü | **Hibrit** | Lafız + anlam araması |
| Arama türü | **Nakil** | Yalnız kanıt kapısından geçmiş özgün pasajlar; yorum yok |
| Araştır | **Kapsam** | Tek seçim: tüm kütüphane, bir ana dal veya bir alt dal (K32, K39). Arama kutusundaki + ile açılır. Yanında Müellif · Eser · Dil süzgeci (Görev 4.4) |
| Defterim | **Notlar · Vurgular · Yer İmleri · Pasajlar** | Araştırmalar v2.0'da eklenir |
| Mim modu | **Tahkik** | Tüm kütüphanede araştırma; kaynak ve sayfasıyla cevap |
| Mim modu | **Mütalaa** | Tek kitap veya seçili kitaplarla sohbet |
| Mim modu | **Sohbet** | Model bilgisi; "Kütüphane kaynağı değil" etiketli |
| Sekme (K55) | **Müzakere** | Giriş: "Me'haz" ve altında "(Müzakere)" |
| Asistanlar (K54) | **Mim · Vird · Ayn** | + menüsünde; Mim'in kipleri Tahkik · Mütalaa · Sohbet. Ayn: genel bilgi, kütüphane kaynağı değil |
| Vird (K42) | **Ezber defteri · Hatırlatmalar · Hafızam** | Ezber Mushaf'tan yapılır; defter yalnız takip eder |
| Tekrar türü | **Yeni Ders · Yakın Tekrar · Eski Tekrar** | Ezber defterinde; Sabak · Sabki · Manzil karşılığı |
| Kalite etiketi | **OCR – kontrol edilmedi** | Taranmış ve okunup onaylanmamış metin |
| Kaynak etiketi | **Kütüphane kaynağı değil** | Model bilgisi |
| Kaynak etiketi (K57) | **Tahkik · N kaynaktan · Mütalaa · N kaynaktan · Kaynak bulunamadı** | Kütüphaneden kanıtlı cevap; kartlar veritabanından. Model yazdıysa sonuna "· Mim'in özeti, doğrulanmadı" eklenir |
| Kaynak kartı (K57) | **Kitapta aç · Künyeyle kopyala** | Kartın düğmeleri |
| Araştır (K57) | **Mim'e sor** | Aranan ifadeyi Mim › Tahkik'e taşır |
| Mim ayarı (K57) | **Açılış kipi · Katı mod** | Katı mod: model yazmaz, yalnız özgün pasajlar |
| Kaynak etiketi | **Mim hakkında · Ayn hakkında** | Kimlik, amaç, gizlilik ve selam sorularına kodun verdiği sabit cevap; model yazmaz (1.14.2, K54) |
| Menü | **Defterim · Görünüm · Yedek ve geri yükleme · Sistem · Hakkında** | K42 |
| Kütüphane ⚙ | **Kitap Ekle · PDF veya TXT ekle · Taranmış PDF (OCR) · İşlem Merkezi · Arşiv · Depolama** | K42 |
| Müzakere ⚙ Ayarlar | **Mim ve Vird · Ayn · Arama · Model denemesi · Gizlilik** | K54, K55; çekmecenin sol altında. Performans ve bellekte tutma asistanın kendi sayfasında |

Araştır ekranında büyük logonun altında yalnız "Me'haz" yazar; slogan veya açıklama yoktur.

## Görünürlük
**K42 (geçerli kural):** Bütün ekranlar nihai tasarımıyla görünür. Henüz çalışmayan bölüm **"Önizleme · vX"** etiketi taşır; düğmesine basınca "Bu özellik vX'te gelir" der, hiçbir düğme sessiz kalmaz. Örnek sohbet ve örnek veri **"Örnek"** etiketlidir, kaydedilmez, yedeğe girmez. Sahte istatistik gerçekmiş gibi gösterilmez; uydurma kaynak hiç gösterilmez (yer tutucu). İstisna (K53): Mim cevabının altındaki "Defterim'e kaydet" ve "Sesli oku" düğmeleri çalışana kadar gizlidir. Aşağıdaki sürüm listesi K42'den önceki durumdur, sürüm etiketleri için geçerlidir.
- **v1.0** — Araştır: Lafız (Tam ifade / Tüm kelimeler), kitap kapsamı, Filtre; + panelinde yalnız Lafız (Mim modları görünmez). Menü: Defterim, Görünüm, Yönetim (Kitap Ekle — yalnız Kütüphane.html, Depolama ve Yedek), Sistem, Hakkında.
- **v1.5** — Hıfz sekmesi (Bugün, Ezber, Gelişim). Hafızam ve Vird görünmez.
- **v2.0** — + panelinde Hibrit, Nakil ve Mim modları (Tahkik · Mütalaa · Sohbet), Model Merkezi.
- **v2.5** — Vird, Hafızam, sesli düğmeler.
- **v3.0** — Kitap Ekle'de TXT/PDF, İşlem Merkezi, Kaynak Kalitesi.

## Akışlar
- **İlk açılış:** kısa ve atlanabilir: tema seçimi, Kütüphane.html içe aktarma. Hesap yok, izin istenmez (bildirim izni ancak Vird hatırlatması açılırken ya da Mim › Modeller'de anlam dizini hazırlanırken, düğmeyle istenir; K49).
- **Araştır → kaynak:** sorgu → arama türü → eser başına üç pasaj → pasaja dokun → okuyucu doğru sayfada, eşleşme boyalı → geri dönünce sonuçlar ve kaydırma yerinde.
- **Kitap ekle → oku:** Kütüphane › ⚙ › Kitap Ekle → dosya → önizleme ve bilgi düzeltme → içe aktarma → rafta kapak → dokun → son konum; kayıtlı konum yoksa kitap kapağı (K28).
- **Mim:** Mim sekmesi → kip (Tahkik · Mütalaa · Sohbet) → kapsam → soru → gerçek ilerleme, durdurulabilir → kaynak kartlı cevap → sayfaya git veya Defterim'e kaydet. Model yoksa kaynak pasajları ve Mim ⚙ › Modeller kısayolu.
- **Ezber günü (v2.5):** Vird hatırlatır → kullanıcı Mushaf'tan çalışır → Ezber defterinde "Yaptım" → Vird kısa bir söz söyler.
- **Okuma ve Defterim:** metne uzun bas → vurgu, not, kopyala (kaynaklı), Mim'e sor (v2.0) → Defterim'de nota dokun → tam yere dön.
- **Silme, yedek, sistem:** her yıkıcı işlemde önce etkisi gösterilir, ayrı onay alınır. Yedekten geri yüklemede önce deneme gösterimi.

## Kapsam dışı
Masaüstü, iOS, web; bulut sohbeti; hesap/senkron zorunluluğu; model ağırlığının APK'ya gömülmesi; yapay zekânın kendiliğinden kod/izin/APK değiştirmesi; dinî güvenilirlik için sahte puan; uzman doğrulaması olmadan kesin hadis hükmü veya fetva; namaz vakti hesabı; sürekli mikrofon dinleme.
