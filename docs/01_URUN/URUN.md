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
| Dinî soru | Kendisi cevaplar (kaynaklı) | Soruyu Mim › Sor'a gönderir, kaynak kartıyla sesli okur |

## Gezinme
Alt çubuk, sırasıyla: **Araştır · Kütüphane · Defterim · Ayarlar** (K60, 1.19.0). Ana Sayfa yoktur; uygulama Araştır ile açılır.
- K59: Araştır, Mim'in sohbet ekranıdır. + menüsü iki bölümdür: **Me'haz** › Bul; **Mim** › Sor · Sohbet · Vird. Eski Müzakere sekmesi Araştır oldu; eski kelime araması Bul kipine taşındı.
- K60: alt çubuk düz, etiketsiz, yalnız simge; seçili sekmenin simgesinin arkasında yumuşak hap. Simgeler Me'haz'ındır. Klavye açıkken gizlenir. Okuyucu tam ekrandır.
- K60: bütün ayarlar Ayarlar sekmesindedir (Görünüm · Kütüphane · Mim · Vird · Yedek ve geri yükleme · Gizlilik · Sistem · Hakkında). Araştır çekmecesindeki ⚙ ve Kütüphane ⚙ kalktı. Ayarlar'ın kökünde geri sekme değiştirmez; iki kez kaydırınca çıkılır.
- K60 geri kuralı: her ayar sayfası ve alt sayfasında sol üstte yuvarlak içinde ok; ok ve kenardan geri kaydırma bir önceki sayfaya döner. Araştır kökünde iki kez geri kaydırınca uygulamadan çıkılır ("Çıkmak için bir kez daha kaydır").
- K60: Bul geçmiş tutmaz, sohbet açmaz; sonuçlar ekranda kalır (okuyucudan dönünce de), yeni aramada ya da sekme değişince gider.
- Derin bağlantılar kimlik bazlıdır; silinmiş veya bozuk hedefte açıklayıcı hata gösterilir, yanlış sayfaya gidilmez.

Rotalar: `arastir`, `kutuphane`, `defterim`, `ayarlar`. Eski `mim` Araştır'a, eski `menu` Ayarlar'a düşer.

## Adlandırma
Arayüzde bu adlar kullanılır. Kısa, anlaşılır; uygun yerde dinî/ilmî terim.

| Yer | Ad | Anlamı |
|---|---|---|
| Alt çubuk (K60) | **Araştır · Kütüphane · Defterim · Ayarlar** | Yalnız simge |
| + menüsü (K60) | **Me'haz: Bul · Mim: Sor · Sohbet · Vird** | Mim bölümünde tek mim logosu; ayrı asistan logosu yok |
| Bul (K59) | **Lafız** (*Tam ifade* · *Tüm kelimeler*) · **Hibrit** | Model yazmaz. Hibrit = Lafız + anlam; anlam modeli gerekir |
| Mim kipi (K59, K66) | **Sor** | Kütüphaneden kanıtla, yalnız özgün pasaj kartları (eski Tahkik ve Mütalaa); model yazmaz. Kanıt kapısı hep açık |
| Sor istek türü (K66, 6.9) | **Tahric · Görüş karşılaştırma · Konu taraması · Istılah** | Yazarak (ör. "Tahric: …", "… görüşleri", "Konu taraması: …", "… nedir"); model yok. Etikette görünür: "Sor · Tahric · N kaynaktan" |
| Ayarlar (K67, K68) | **Arama ölçümü** · *Sor'un arama yöntemi*: Eski sıralama · Yeni sıralama · Yeni + sözlük · Yeni + sözlük · geniş aday · Yeni + sözlük · anlam ağırlıklı · Yeni + sözlük · çeşitli · Yeni + sözlük · Arapça yazım · *Ölçüm geçmişi* | Sor'un isabetini kullanıcının sorularıyla ölçer; sözlük kaynak değildir, kullanılan Arapça terimler "Aranan" satırında görünür; Sor kartında kesik alıntı "⚠" ile söylenir |
| Mim kipi | **Sohbet** | Model bilgisi; "Kütüphane kaynağı değil" etiketli |
| Mim kipi (K60) | **Vird** | Sesli eşlikçi (v2.5) |
| Bul ve Sor (K59) | **Kapsam ve süzgeç** | Tek seçim: tüm kütüphane, bir ana dal veya bir alt dal; Müellif · Eser · Dil süzgeci. Bul ve Sor ortak kullanır |
| Defterim | **Notlar · Vurgular · Yer İmleri · Pasajlar** | Alt çubukta kendi sekmesi (K60) |
| Vird (K42) | **Ezber defteri · Hatırlatmalar · Hafızam** | Ezber Mushaf'tan yapılır; defter yalnız takip eder |
| Tekrar türü | **Yeni Ders · Yakın Tekrar · Eski Tekrar** | Ezber defterinde; Sabak · Sabki · Manzil karşılığı |
| Kalite etiketi | **OCR – kontrol edilmedi** | Taranmış ve okunup onaylanmamış metin |
| Araştır süzgeci (K76) | **Dil: Hepsi · Türkçe · Arapça** | Kitabın diline göre; "Karma" kitap Türkçe ve Arapça'da da çıkar |
| Kitap bilgisi (K76, 11.6) | **Dil: Türkçe · Arapça · Karma** | Bilgileri düzenle; Karma soldan sağa okunur |
| Okuyucu (K76) | **Başlık olarak ekle** (seçim çubuğu) · İçindekiler **Düzenle / Bitti** · **Gizlenen başlıkları geri getir** | Kullanıcı başlığı yedeğe girer |
| Ayarlar › Kütüphane › OCR (K76) | **Hassas okuma (Nuqta 0.8B)** · *Kapalı · Emin olunmayan sayfalarda · Bütün Arapça sayfalarda* · **Örnek sayfa dene** | Nuqta dosyalarını kullanıcı ekler; Waraqa Arapça varsayılan, Tesseract Türkçe |
| İçe aktarma (K76) | **Fotoğraflardan · Kamerayla çek · Duraklat · Sürdür** | Kamera sistem uygulamasıyla, izin istemez |
| Kaynak etiketi | **Kütüphane kaynağı değil** | Model bilgisi |
| Kaynak etiketi (K57, K59, K66) | **Sor · N kaynaktan · Kaynak bulunamadı** | Kütüphaneden kanıtlı kartlar; hepsi veritabanından |
| Kaynak kartı (K57, K63, K66) | **Aç · Kaynakla kopyala · Defterim'e kaydet · Mana** (bağ varsa **Metni aç · Şerhini aç**) | Kartın şeffaf hap düğmeleri. Aç: okuyucuda alıntı boyalı, oraya kayar. Mana yalnız Arapça alıntıda ("Mim tercümesi · kaynak değil"); Mana satırındaki kelimeye dokununca **Lügat**. Bul sonuçlarında da Aç · Kaynakla kopyala |
| Okuyucu seçim çubuğu (K66) | **Mana** | Yalnız Arapça seçimde (en çok 600 harf); sonuç alttan açılan panelde |
| Kitap bilgisi (K66) | **Baskı · Şerh ettiği kitap** | Kütüphane › kitap › Düzenle; elle girilir, otomatik eşleştirme yok |
| Model Merkezi (K66) | **Mana modeli · Mana için kullan · Mana modelini kaldır** | İsteğe bağlı; seçilmezse Mana dil modelini kullanır |
| Çekmece başlığı (K66) | **Me'haz** | Yeni sohbet yalnız sağ alttaki yuvarlak düğmede |
| Mim ayarı (K57, K64, K66) | **Açılış kipi** | Ayarlar › Mim ve Vird |
| Kaynak etiketi | **Mim hakkında** | Kimlik, amaç, gizlilik ve selam sorularına kodun verdiği sabit cevap; model yazmaz |
| Ayarlar (K64) | **Kurulum · Mim ve Vird · Görünüm · Yedek ve gizlilik · Sistem · Hakkında** | Tek yer; her şey bir kez |
| Ayarlar (K69, K70) | **Kitaplar · Görünüm · Yedek ve gizlilik · Sistem · Hakkında** | Mim ve Vird, Arama ölçümü, Modeller kaldırıldı (K70) |
| Ayarlar (K71) | **Görünüm · Kütüphane · Veriler · Hakkında** | Tek kart; Veriler › Yedekleme ve geri yükleme · Temizlik · Sistem bakımı; Hakkında › Açık kaynak lisansları · Teknik bilgiler · Gizlilik |
| Ayarlar › Kütüphane (K71) | **Kitap ekle · Arşiv · İçe aktarma (PDF, TXT, MD ve kütüphane dosyası) · Arama dizini** | İçe aktarma K73 ile çalışıyor; kitap eklerken "Kitap ekleniyor" sayfası |
| Ayarlar › Kütüphane › İçe aktarma (K73) | **Dosya seç** → ✓ adım listesi (Dosya kopyalandı · Tür · Sayfalar okundu · Yazı tipleri (K74: düzgün · eski Arapça yazı tipi çözüldü · bazı yazılar okunamadı) · OCR (K75: OCR gerekmedi · OCR · x/y · yaklaşık N dk kaldı · OCR tamamlandı · OCR yapılamadı) · Paragraflar ve başlıklar · Kaynak bilgileri · Kütüphaneye eklendi · Arama dizini) → **Kaynak bilgileri** (Eser · Müellif · İlim dalı "otomatik" · Kaynak) · **Kitabı aç · Bilgileri düzenle · Başka kitap ekle**; aynı PDF yeniden seçilirse **Kitap yenilendi** (K74, yer imi ve notlar korunur) | PDF, TXT, MD, Me'haz kütüphanesi; K75'ten beri taranmış PDF de (telefonda OCR). **3.0.0 (K76):** EPUB, DOCX, OpenITI, **Fotoğraflardan · Kamerayla çek** (sistem kamerası; *Bir sayfa daha çek · Kitap olarak ekle · Vazgeç*), parolalı PDF (parola kutusu · **Aç**; saklanmaz), OCR sırasında **Duraklat / Sürdür**; aynı PDF kütüphanedeyse **Özgün dosya bağlandı** |
| Okuyucu, OCR'lı sayfa (K75) | Sayfa üstünde **OCR – kontrol edilmedi · güven %N** (3.0.0: özgün PDF yoksa *Özgün dosya yok · PDF yeniden eklenince bağlanır*; kopyalanan metin ve Defterim kaydı da etiketi taşır) (onaylanınca **OCR · kontrol edildi**) · **Özgün sayfa · Kontrol et** (onaylıysa **Düzelt**); öbür PDF sayfalarında altta **Özgün sayfa** | Özgün sayfa ekranı: üstte PDF sayfası (iki parmakla büyür), altta metin; **Özgün sayfayla karşılaştırdım · kontrol edildi** · **Kaydet** |
| Ayarlar › Görünüm (K72) | **Renk modu · Yazı tipi (Varsayılan · Sistem) · Yazı boyutu · Cam efekti · Hareketi azalt** | Seçimler açılır menüyle |
| Ayarlar › Kurulum (K64) | **1 · Modeller** (Model ekle; dil modeli, anlam modeli; ⋯: Etkinleştir · Test et · Özeti doğrula · Ayrıntı · Sil) · **2 · Kitaplar** (Kitap ekle · Arşiv · PDF, TXT ve taranmış PDF) · **3 · Dizinler** (Kelime dizini · Anlam dizini · Başlat · Durdur · Sürdür · Önce dizinlenecek kitaplar) | Dizin kendiliğinden başlamaz |
| Ayarlar › Kitaplar (K69) | **Kitap ekle · Arşiv · Arama dizini** (durum ve ilerleme) | Kelime dizini kitap eklenince kendiliğinden hazırlanır; Modeller gizli |
| Ayarlar › Mim ve Vird (K64) | **Mim** (Açılış kipi · Dil modeli) · **Cevap ve bellek** (Performans profili · Modeli bellekte tut) · **Vird** (Ezber defteri · Hatırlatmalar · Hafızam · ses önizlemeleri) | Model yok |
| Ayarlar › Sistem (K64) | **Sağlık · Telefon · Veritabanı · Depolama · Temizlik · Kayıtlar · Araçlar › Model denemesi** | Telefon bilgisi yalnız burada |

Kalkan adlar (K59, K60, K63, K64, K66): Katı mod (Sor hep modelsiz), Kitapta aç (yerine Aç), Künyeyle kopyala (yerine Kaynakla kopyala), Tam mana, "Sor · Mim kaynaklarda doğrudan cevap bulamadı", çekmecedeki "Yeni sohbet" satırı, Ayarlar › Kütüphane, Ayarlar › Mim, Ayarlar › Vird, Gizlilik (Yedek ve gizlilik'e girdi), Kipler ve cevap, Diğer modeller, "Dosyadan ekle" (yerine Model ekle), Tercüme, Kırık mana (adı Mana oldu), Açıkla, İ'rab, Tercüme modeli, Müzakere, Menü, Tahkik, Mütalaa, Nakil (arayüzde), Ayn, "Mim'e sor" düğmesi (eski Araştır sonuçlarında; boş ekran yazısı olarak duruyor), arama geçmişi.

Araştır'ın boş ekranında Bul kipinde Me'haz logosu ve "Me'haz"; Sor, Sohbet ve Vird kiplerinde mim logosu ve sırasıyla "Mim'e sor", "Mim'e yaz", "Vird ile konuş" yazar (K59, K60, K61). Yazma kutusunda yazı varken sağda ✕ yazılanı siler.

## Görünürlük
**K42 (geçerli kural):** Bütün ekranlar nihai tasarımıyla görünür. Henüz çalışmayan bölüm **"Önizleme · vX"** etiketi taşır; düğmesine basınca "Bu özellik vX'te gelir" der, hiçbir düğme sessiz kalmaz. Örnek sohbet ve örnek veri **"Örnek"** etiketlidir, kaydedilmez, yedeğe girmez. Sahte istatistik gerçekmiş gibi gösterilmez; uydurma kaynak hiç gösterilmez (yer tutucu). İstisna (K53): Mim cevabının altındaki "Defterim'e kaydet" ve "Sesli oku" düğmeleri çalışana kadar gizlidir. Aşağıdaki sürüm listesi K42'den önceki durumdur, sürüm etiketleri için geçerlidir.
- **v1.0** — Araştır: Lafız (Tam ifade / Tüm kelimeler), kitap kapsamı, Filtre; + panelinde yalnız Lafız (Mim modları görünmez). Menü: Defterim, Görünüm, Yönetim (Kitap Ekle — yalnız Kütüphane.html, Depolama ve Yedek), Sistem, Hakkında.
- **v1.5** — Hıfz sekmesi (Bugün, Ezber, Gelişim). Hafızam ve Vird görünmez.
- **v2.0** — + panelinde Hibrit, Nakil ve Mim modları (Tahkik · Mütalaa · Sohbet), Model Merkezi.
- **v2.5** — Vird, Hafızam, sesli düğmeler.
- **v3.0** — Kitap Ekle'de TXT/PDF, İşlem Merkezi, Kaynak Kalitesi.

## Akışlar
- **İlk açılış:** kısa ve atlanabilir: tema seçimi, Kütüphane.html içe aktarma. Hesap yok, izin istenmez (bildirim izni ancak Vird hatırlatması açılırken ya da Kurulum › Dizinler'de dizin hazırlanırken, düğmeyle istenir; K49).
- **Araştır → kaynak:** sorgu → arama türü → eser başına üç pasaj → pasaja dokun → okuyucu doğru sayfada, eşleşme boyalı → geri dönünce sonuçlar ve kaydırma yerinde.
- **Kitap ekle → oku:** Ayarlar › Kitaplar › Kitap ekle → dosya → önizleme ve bilgi düzeltme → içe aktarma → rafta kapak → dokun → son konum; kayıtlı konum yoksa kitap kapağı (K28).
- **Mim:** Araştır › + › Sor → Kapsam ve süzgeç → soru → gerçek ilerleme, durdurulabilir → kaynak kartlı cevap → sayfaya git veya Defterim'e kaydet. Model yoksa kaynak pasajları ve "Modeller ›" kısayolu (Ayarlar › Mim).
- **Ezber günü (v2.5):** Vird hatırlatır → kullanıcı Mushaf'tan çalışır → Ezber defterinde "Yaptım" → Vird kısa bir söz söyler.
- **Okuma ve Defterim:** metne uzun bas → vurgu, not, kopyala (kaynaklı), Mim'e soru (v2.0) → Defterim'de nota dokun → tam yere dön.
- **Silme, yedek, sistem:** her yıkıcı işlemde önce etkisi gösterilir, ayrı onay alınır. Yedekten geri yüklemede önce deneme gösterimi.

## Kapsam dışı
Masaüstü, iOS, web; bulut sohbeti; hesap/senkron zorunluluğu; model ağırlığının APK'ya gömülmesi; yapay zekânın kendiliğinden kod/izin/APK değiştirmesi; dinî güvenilirlik için sahte puan; uzman doğrulaması olmadan kesin hadis hükmü veya fetva; namaz vakti hesabı; sürekli mikrofon dinleme.
