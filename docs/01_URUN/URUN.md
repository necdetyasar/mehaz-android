# Ürün

## Kimlik
- **Me'haz** (مأخذ, "kaynak"). `tr.mehaz.app`, mehaz.tr. Yalnız kişisel kullanım; mağaza yayını yok.
- İnternetsiz, reklamsız, hesapsız. Kitap, not, sohbet, hafıza ve model telefonda kalır.
- 3.0.0: **Kütüphane ve okuyucu**, kelime araması, Defterim, OCR'lı kitap ekleme.
- 3.1.0 (K81): **Mim** (ميم) — Sor: kitaplarda anlamca arama. 
- 3.2.0 (K82): okuyucuda **Mana** (3.7.0, K94: yalnız kırık mana). 
- 3.3.0 (K84): sohbet ve hafıza; 3.3.1'de adı **Mim** oldu (K86).
- 3.3.1 (K86): yeni düzen; her işin tek yeri var, modeller Aktif/Pasif, pil ısısı. 
- 3.3.2 (K87): Mim'in tek karakteri ve kendi odası, ezber defteri, hatırlatma, ısı kuralı. 3.4.0 (K90): Dinleme ve Ses, eski sözleri hatırlama, Arapça dersi. 3.5.0 (K92): pil tasarrufu, haftalık yedek, Mim kilidi, İngilizce dersi, Tekrar, ezber dinleme. 3.6.0 (K93): kitabı dinleme, etiket, toplu kaydetme, konuşma adı, ana ekran aracı.
- Donanım: asgari 12 GB RAM (referans Xiaomi 14). Sabit bellek bütçesi yoktur; daha güçlü cihazda daha büyük model kod değişmeden çalışır.

## Mim'in kipleri (K81)
| | Bul | Sor | Mim (3.3.0; eski adı Konuş) |
|---|---|---|---|
| İş | Yazılan kelimeyi arar | Soruya anlamca yakın yerleri bulur | Arkadaşlık, hafıza, ezber takibi |
| Model | Yok | Anlam, Eleyici; isteğe bağlı Dil | Dil, sonra ses |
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
| Araştır, + paneli (K81, K86) | **Bul · Sor · Mim** | Bul: kelime araması, yapay zekâ yok. Sor: anlam araması; ekranı Bul ile aynı. Mim: sohbet, sağ üstte kendi düğmesi de var |
| Mim (K84, K87) | **Konuşmalar**, **Hafızam**; **Sesli konuşma**, **Dinle**, **Kopyala**, **Deftere işle**; **Yeniden yazdır**, **Mesajı düzelt** (K92); + içinde **Dersler** (K90, K92: **Tekrar · Kitabımdan · Arapça · İngilizce**, **Bilmiyorum**) | Tek karakter, ton seçimi yok. Yalnız Mim'in ekranında |
| Hafızam (K84, K87) | **Beni tanı · Bana iyi gelen · Hedeflerim · Verdiğim sözler · Sevdiklerim · Zorlandıklarım** | Kullanıcının kendi sözleri; söz ve hedef sormadan yazılır (**Geri al**), öbürleri sorulur. Bana iyi gelen: denenen yolların sayımı |
| Defterim › Ezber defteri (K87) | **Yeni ders · Yakın tekrar · Eski tekrar**; **Sağlam · İyi · Zayıf · Yarım kaldı**; **Ezberim · Düzenim**; **Ezberimi dinle** (K92) | Ezber mushaftan yapılır, defter takip eder; dinleme yalnız kelimeye bakar |
| Ezber bildirimi (K87) | **Ertele · Tamamlandı** | Kapalı başlar; Düzenim'den açılır |
| Araştır › Bul (K69) | **Tam ifade · Tüm kelimeler** | Eşleşme |
| Okuyucu, Arapça seçim (K82) | **Mana** (kırık mana; K94) · **Durdur / Devam** | "Yapay zekâ yazdı, yanılabilir" |
| Okuyucu, altta (K93) | **Dinle**; açıkken *Önceki paragraf · Durdur / Sürdür · Sonraki paragraf · Dinlemeyi kapat* | Yalnız simge; Türkçe okunur, Arapça atlanır |
| Okuyucu, altta (K95) | **İkinci kitap**; alttakinde **Üstteki bahse git** | Metin üstte, şerhi altta |
| Kütüphane › + (K95) | **Şamile**; **İndir · İnen dosyayı ekle**; sıra **İlgi · Ad · Vefat yılı · Boy** | Liste uygulamada, kitabı tarayıcı indirir |
| Mim'in iş kartı (K95) | **Kur · Vazgeç**; kurulunca **Kuruldu · Geri al** | Düğmeye basılmadan iş yapılmaz |
| Ayarlar › Bildirimler (K95) | **Hatırlatmalar** | Mim'e kurdurulanlar; çöp kutusu siler |
| Dil modelinin menüsü (K95) | **Hız testi** | Saniyede kelime |
| Ezber, bölüm (K95) | **Benzeyen ayetler** | Boyalı kelimeler farktır |
| Defterim kaydı (K93) | **Etiket** | Süzgeçte **Etiket** satırı |
| Araştır sonuçları (K93) | **N yeri kaydet** → **Geri al** | Pasajlar'a gider |
| Mim › Konuşmalar (K93) | **Konuşmanın adı** | Kalem simgesi |
| Ayarlar › Görünüm (K93) | **Ana ekran aracı** · **Ekle** | Bugünün ezberi, kaldığın kitap |
| Defterim | **Notlar · Vurgular · Yer İmleri · Pasajlar** | Alt çubukta kendi sekmesi (K60) |
| Kalite etiketi | **OCR – kontrol edilmedi** | Taranmış ve okunup onaylanmamış metin |
| Araştır süzgeci (K76) | **Dil: Hepsi · Türkçe · Arapça** | Kitabın diline göre; "Karma" kitap Türkçe ve Arapça'da da çıkar |
| Kitap bilgisi (K76, 11.6) | **Dil: Türkçe · Arapça · Karma** | Bilgileri düzenle; Karma soldan sağa okunur |
| Okuyucu (K76) | **Başlık olarak ekle** (seçim çubuğu) · İçindekiler **Düzenle / Bitti** · **Gizlenen başlıkları geri getir** | Kullanıcı başlığı yedeğe girer |
| Ayarlar › Modeller (K86) | **Anlam · Eleyici (K94) · Dil · Dinleme · Ders dinleme · Ezber dinleme · Ses · Okuma**, **Pil tasarrufu**, **Okuma hızı** (K92), **Karşılaştır**; model satırında **Aktif / Pasif** anahtarı, **Ekle · Ayar dosyası · Kaldır** | Pasif model çalışmaz, bellekten çıkar, dosyası kalır. Okuma: Tesseract ve Waraqa yerleşik, Nuqta isteğe bağlı |
| Kütüphane › + (K86) | **Dosya · Fotoğraf · Kamera**; ayrıntıda **Duraklat · Sürdür · İptal** | Kamera sistem uygulamasıyla, izin istemez |
| Kitap bilgisi (K66) | **Baskı · Şerh ettiği kitap** | Kütüphane › kitap › Düzenle; elle girilir, otomatik eşleştirme yok |
| Ayarlar (K86) | **Görünüm · Bildirimler** / **Modeller · Arama** / **Yedekleme · Depolama · Bakım** / **Hakkında** | Satırın sağında o anki değer; Hakkında › Gizlilik · Lisanslar |
| Ayarlar › Arama (K86) | Bul: **Kelime dizini** · Sor: **Kitap taraması** (Durdur · Devam), **Taranacaklar**, **İşaretler** | |
| Ayarlar › Depolama (K86) | **Modeller · Kitaplar · Orijinaller · Diğer**; **Orijinaller** (dal, eser, boyut, **Kitabı silinmiş**), **Temizlik** | Orijinal silinince kitabın metni, notlar ve arama kalır; aynı dosya yeniden eklenince bağlanır |
| Ayarlar › Bakım › Kayıtlar (K80, K86) | **Göster: Yalnız hatalar · Bütün kayıtlar**; satıra dokununca ayrıntı · **Kopyala** · Dosyaya kaydet · Kayıtları temizle | Kitap adı, not, arama, dosya yolu yazılmaz |
| Kitap bilgileri (K80) | **180/200 sayfa kontrol edildi · Sıradaki kontrol edilmemiş sayfa · En şüpheli sayfadan başla · Özgün dosyayı aç · Metin dosyası olarak kaydet** | Kitabı sil penceresinde işaretsiz **Orijinal dosyasını da sil** |
| Defterim (K80) | **30 gündür yedek almadın** kartı (Yedek al · Sonra) | "Sonra" 7 gün erteler; Yedekleme'de son yedek tarihi |
| Ekleme ayrıntısı (K73, K86) | ✓ adım listesi (Dosya kopyalandı · Tür · Sayfalar okundu · Yazı tipleri · OCR · Paragraflar · Kaynak bilgileri · Kütüphaneye eklendi · Orijinal dosya) · **Sırada · N** · **Bitenler** · **Kitabı aç · Bilgileri düzenle · Başka kitap ekle** | PDF (parolalı da), taranmış PDF, fotoğraf, EPUB, DOCX, TXT, MD, OpenITI, Me'haz kütüphanesi; başka uygulamadan Paylaş / Birlikte aç; uygulama kapansa da **Duraklatıldı · Sürdür** |
| Okuyucu, OCR'lı sayfa (K75) | Sayfa üstünde **OCR – kontrol edilmedi · güven %N** (3.0.0: özgün PDF yoksa *Özgün dosya yok · aynı dosya yeniden eklenince bağlanır*; kopyalanan metin ve Defterim kaydı da etiketi taşır) (onaylanınca **OCR · kontrol edildi**) · **Özgün sayfa · Kontrol et** (onaylıysa **Düzelt**); öbür PDF sayfalarında altta **Özgün sayfa** | Özgün sayfa ekranı: üstte PDF sayfası ya da fotoğraf (iki parmakla büyür; parolalı PDF'te parola sorulur), altta metin; **Özgün sayfayla karşılaştırdım · kontrol edildi** · **Atla · Kaydet · Kaydet, sıradaki** · sıra **Sırayla / Şüpheli önce** · **Nuqta ile oku** (Şimdiki metin · Nuqta'nın okuduğu · Bunu kullan). Seçim çubuğunda **Kaynağıyla paylaş** (K80) |
| Ayarlar › Görünüm (K72) | **Renk modu · Yazı tipi (Varsayılan · Sistem) · Yazı boyutu · Cam efekti · Hareketi azalt** | Seçimler açılır menüyle |

## Görünürlük
Henüz çalışmayan ekran ve düğme yalnız **"Önizleme · vX"** etiketiyle görünür; dokununca "Bu özellik vX'te gelir" der, hiçbir düğme sessiz kalmaz. Örnek veri **"Örnek"** etiketlidir, kaydedilmez, yedeğe girmez. Sahte istatistik ve uydurma kaynak hiç gösterilmez (K42). 3.0.0'da önizleme ekranı yoktur; kural Mim ve Vird eklenirken geçerlidir.

## Tek yer kuralı (K86)
- Bir iş yalnız bir ekranda bulunur. Günlük iş kendi sekmesinde, onun ayarı Ayarlar'dadır. Kitap ekleme ve Arşiv Kütüphane'de; konuşmalar ve Hafızam Mim'in kendi ekranında.
- Bir yeri yazıyla tarif etmek ("Ayarlar › X") yerine oraya götüren düğme konur.
- Yeni ayar var olan gruplardan birine girer; Ayarlar'ın kökü büyütülmez.

## Akışlar
- **Araştır → kaynak:** sorgu → alt dal başına üç pasaj → pasaja dokun → okuyucu doğru sayfada, eşleşme boyalı → geri dönünce sonuçlar ve kaydırma yerinde.
- **Kitap ekle → oku:** Kütüphane › **+** → Dosya, Fotoğraf ya da Kamera → üstte tek satırda ilerleme (dokununca ayrıntı) → rafta kapak → dokun → son konum; kayıtlı konum yoksa kitap kapağı (K28).
- **Okuma ve Defterim:** metne uzun bas → vurgu, not, kopyala (kaynaklı) → Defterim'de nota dokun → tam yere dön.
- **Silme, yedek, sistem:** her yıkıcı işlemde önce etkisi gösterilir, ayrı onay alınır. Yedekten geri yüklemede önce deneme gösterimi.

## Kapsam dışı
Masaüstü, iOS, web; bulut sohbeti; hesap/senkron zorunluluğu; model ağırlığının APK'ya gömülmesi; yapay zekânın kendiliğinden kod/izin/APK değiştirmesi; dinî güvenilirlik için sahte puan; uzman doğrulaması olmadan kesin hadis hükmü veya fetva; namaz vakti hesabı; sürekli mikrofon dinleme.
