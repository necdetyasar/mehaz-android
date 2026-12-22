# Ürün

## Kimlik
- **Me'haz** (مأخذ, "kaynak"). `tr.mehaz.app`, mehaz.tr. Yalnız kişisel kullanım; mağaza yayını yok.
- İnternetsiz, reklamsız, hesapsız. Kitap, not, sohbet, hafıza ve model telefonda kalır.
- 3.0.0: **Kütüphane ve okuyucu**, kelime araması, Defterim, OCR'lı kitap ekleme.
- 3.1.0 (K81): **Mim** (ميم) — Sor: kitaplarda anlamca arama. 
- 3.2.0 (K82): okuyucuda **Mana** (kırık ve toplu mana). 
- 3.3.0 (K84): **Konuş** ve hafıza. Sırada ezber defteri ve hatırlatma (3.3.1), Ses (3.4.0).
- Donanım: asgari 12 GB RAM (referans Xiaomi 14). Sabit bellek bütçesi yoktur; daha güçlü cihazda daha büyük model kod değişmeden çalışır.

## Mim'in kipleri (K81)
| | Bul | Sor | Konuş (3.3.0) |
|---|---|---|---|
| İş | Yazılan kelimeyi arar | Soruya anlamca yakın yerleri bulur | Arkadaşlık, hafıza; 3.3.1'de ezber takibi ve hatırlatma |
| Model | Yok | Anlam; isteğe bağlı Dil | Dil, sonra ses |
| Yazdığı | Yok | Cevap yazmaz, yer gösterir | Sohbet; "Söyledikleri kaynak değildir" |
| Kişisel hafıza | Yok | Yok (yalnız ilgili / ilgisiz işaretleri, telefonda) | Var; görülür, düzeltilir, silinir |
| Dinî soru | — | Kitaptaki yerleri gösterir | Sor'a yollar |

## Gezinme
Alt çubuk, sırasıyla: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır ile açılır; ilk açılış ekranı yoktur (K71). Okuyucu tam ekrandır.
- Araştır kökünde iki kez geri kaydırınca uygulamadan çıkılır.
- Ayarlar'da her alt sayfada sol üstte yuvarlak geri oku; ok ve kenardan kaydırma bir önceki sayfaya döner.
- Arama geçmişi tutulmaz.
- Silinmiş veya bozuk hedefte açıklayıcı hata gösterilir, yanlış sayfaya gidilmez.

Rotalar: `arastir`, `kutuphane`, `defterim`, `ayarlar`.

## Adlandırma
Arayüzde bu adlar kullanılır. Mim'in ekran adları: `docs/05_ARAMA_MIM/EKRANLAR_MIM_VIRD.md`. Kısa, anlaşılır; uygun yerde dinî/ilmî terim.

| Yer | Ad | Anlamı |
|---|---|---|
| Alt çubuk (K60, K70) | **Araştır · Kütüphane · Defterim · Ayarlar** | Yalnız simge |
| Araştır, + paneli (K81) | **Bul · Sor · Konuş** | Bul: kelime araması, yapay zekâ yok. Sor: anlam araması. Konuş: sohbet |
| Konuş (K84) | **Yumuşak · Dengeli · Sert**, **Konuşmalar**, **Hafızam** | Ton; kayıtlı konuşmalar; Mim'in kullanıcı hakkında bildikleri |
| Hafızam (K84) | **Hedeflerim · Verdiğim sözler · Sevdiklerim · Zorlandıklarım · Beni tanı** | Yalnız kullanıcının onayladığı kendi sözleri |
| Araştır › Bul (K69) | **Tam ifade · Tüm kelimeler** | Eşleşme |
| Okuyucu, Arapça seçim (K82) | **Mana** → **Kırık mana · Toplu mana · Kitaplarındaki yakın yerler** | Modelin yazdığı kaynak değildir |
| Defterim | **Notlar · Vurgular · Yer İmleri · Pasajlar** | Alt çubukta kendi sekmesi (K60) |
| Kalite etiketi | **OCR – kontrol edilmedi** | Taranmış ve okunup onaylanmamış metin |
| Araştır süzgeci (K76) | **Dil: Hepsi · Türkçe · Arapça** | Kitabın diline göre; "Karma" kitap Türkçe ve Arapça'da da çıkar |
| Kitap bilgisi (K76, 11.6) | **Dil: Türkçe · Arapça · Karma** | Bilgileri düzenle; Karma soldan sağa okunur |
| Okuyucu (K76) | **Başlık olarak ekle** (seçim çubuğu) · İçindekiler **Düzenle / Bitti** · **Gizlenen başlıkları geri getir** | Kullanıcı başlığı yedeğe girer |
| Ayarlar › Kütüphane › OCR (K76, K79, K80) | **Kitap eklerken** (Türkçe Tesseract · Arapça Waraqa; ayar yok) · en altta **Zor sayfalar için: Nuqta (isteğe bağlı)** (Dosya ekle · Kaldır · Görüntü boyu) | Örnek sayfa denemesi kalktı; Nuqta yalnız "Kontrol et" ekranında **Nuqta ile yeniden oku** ile çalışır |
| İçe aktarma (K76) | **Fotoğraflardan · Kamerayla çek · Duraklat · Sürdür** | Kamera sistem uygulamasıyla, izin istemez |
| Kitap bilgisi (K66) | **Baskı · Şerh ettiği kitap** | Kütüphane › kitap › Düzenle; elle girilir, otomatik eşleştirme yok |
| Ayarlar (K71) | **Görünüm · Kütüphane · Mim · Veriler · Hakkında** | Tek kart; Veriler › Yedekleme ve geri yükleme · Temizlik · Sistem bakımı; Hakkında › Açık kaynak lisansları · Teknik bilgiler · Gizlilik |
| Ayarlar › Kütüphane (K71, K80) | **Kitap ekle · Arşiv · İçe aktarma · Orijinal dosyalar · OCR · Arama dizini** | Kitap ekle birden çok dosya alır; duraklatılmış iş varsa düğmede **Duraklatıldı · Sürdür** |
| Ayarlar › Kütüphane › Orijinal dosyalar (K80) | Ana dal, alt dal, eser, boyut, "N sayfa kontrol edilmedi"; **Kitabı silinmiş** bölümü · seçilenleri sil | Silinince kitabın metni, notlar ve arama kalır; aynı dosya yeniden eklenince bağlanır |
| Ayarlar › Veriler › Hatalar ve kayıtlar (K80) | **Göster: Yalnız hatalar · Bütün kayıtlar**; satıra dokununca ayrıntı · **Kopyala** · dosyaya kaydet · Kayıtları temizle | Sistem bakımındaki "Tanılama" yerine; kitap adı, not, arama, dosya yolu yazılmaz |
| Kitap bilgileri (K80) | **180/200 sayfa kontrol edildi · Sıradaki kontrol edilmemiş sayfa · En şüpheli sayfadan başla · Özgün dosyayı aç · Metin dosyası olarak kaydet** | Kitabı sil penceresinde işaretsiz **Orijinal dosyasını da sil** |
| Defterim (K80) | **30 gündür yedek almadın** kartı (Yedek al · Sonra) | "Sonra" 7 gün erteler; Yedekleme'de son yedek tarihi |
| Ayarlar › Kütüphane › İçe aktarma (K73) | **Dosya seç** → ✓ adım listesi (Dosya kopyalandı · Tür · Sayfalar okundu · Yazı tipleri (K74: düzgün · eski Arapça yazı tipi çözüldü · bazı yazılar okunamadı) · OCR (K75: OCR gerekmedi · OCR · x/y · yaklaşık N dk kaldı · OCR tamamlandı · OCR yapılamadı) · Paragraflar ve başlıklar · Kaynak bilgileri · Kütüphaneye eklendi · Arama dizini) → **Kaynak bilgileri** (Eser · Müellif · İlim dalı "otomatik" · Kaynak) · **Kitabı aç · Bilgileri düzenle · Başka kitap ekle**; aynı PDF yeniden seçilirse **Kitap yenilendi** (K74, yer imi ve notlar korunur) | PDF, TXT, MD, Me'haz kütüphanesi; K75'ten beri taranmış PDF de (telefonda OCR). **3.0.0 (K76):** EPUB, DOCX, OpenITI, **Fotoğraflardan · Kamerayla çek** (sistem kamerası; *Bir sayfa daha çek · Kitap olarak ekle · Vazgeç*), parolalı PDF (parola kutusu · **Aç**; saklanmaz), OCR sırasında **Duraklat / Sürdür**; aynı dosya kütüphanedeyse **Orijinal dosya bağlandı**. **3.0.3 (K80):** birden çok dosya (**Sırada · N**, **Bitenler**), **Sıraya dosya ekle**, başka uygulamadan Paylaş / Birlikte aç, her türde **Orijinal dosya saklandı**, bitince bildirim, uygulama kapansa da **Duraklatıldı · Sürdür** |
| Okuyucu, OCR'lı sayfa (K75) | Sayfa üstünde **OCR – kontrol edilmedi · güven %N** (3.0.0: özgün PDF yoksa *Özgün dosya yok · aynı dosya yeniden eklenince bağlanır*; kopyalanan metin ve Defterim kaydı da etiketi taşır) (onaylanınca **OCR · kontrol edildi**) · **Özgün sayfa · Kontrol et** (onaylıysa **Düzelt**); öbür PDF sayfalarında altta **Özgün sayfa** | Özgün sayfa ekranı: üstte PDF sayfası ya da fotoğraf (iki parmakla büyür; parolalı PDF'te parola sorulur), altta metin; **Özgün sayfayla karşılaştırdım · kontrol edildi** · **Atla · Kaydet · Kaydet, sıradaki** · sıra **Sırayla / Şüpheli önce** · **Nuqta ile yeniden oku** (Şimdiki metin · Nuqta'nın okuduğu · Bunu kullan). Seçim çubuğunda **Kaynağıyla paylaş** (K80) |
| Ayarlar › Görünüm (K72) | **Renk modu · Yazı tipi (Varsayılan · Sistem) · Yazı boyutu · Cam efekti · Hareketi azalt** | Seçimler açılır menüyle |

## Görünürlük
Henüz çalışmayan ekran ve düğme yalnız **"Önizleme · vX"** etiketiyle görünür; dokununca "Bu özellik vX'te gelir" der, hiçbir düğme sessiz kalmaz. Örnek veri **"Örnek"** etiketlidir, kaydedilmez, yedeğe girmez. Sahte istatistik ve uydurma kaynak hiç gösterilmez (K42). 3.0.0'da önizleme ekranı yoktur; kural Mim ve Vird eklenirken geçerlidir.

## Akışlar
- **Araştır → kaynak:** sorgu → alt dal başına üç pasaj → pasaja dokun → okuyucu doğru sayfada, eşleşme boyalı → geri dönünce sonuçlar ve kaydırma yerinde.
- **Kitap ekle → oku:** Ayarlar › Kütüphane › İçe aktarma → dosya → adım listesi → bilgi düzeltme → rafta kapak → dokun → son konum; kayıtlı konum yoksa kitap kapağı (K28).
- **Okuma ve Defterim:** metne uzun bas → vurgu, not, kopyala (kaynaklı) → Defterim'de nota dokun → tam yere dön.
- **Silme, yedek, sistem:** her yıkıcı işlemde önce etkisi gösterilir, ayrı onay alınır. Yedekten geri yüklemede önce deneme gösterimi.

## Kapsam dışı
Masaüstü, iOS, web; bulut sohbeti; hesap/senkron zorunluluğu; model ağırlığının APK'ya gömülmesi; yapay zekânın kendiliğinden kod/izin/APK değiştirmesi; dinî güvenilirlik için sahte puan; uzman doğrulaması olmadan kesin hadis hükmü veya fetva; namaz vakti hesabı; sürekli mikrofon dinleme.
