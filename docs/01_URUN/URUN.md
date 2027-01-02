# Ürün

## Kimlik
- **Me'haz** (مأخذ, "kaynak"). `tr.mehaz.app`, mehaz.tr. Yalnız kişisel kullanım; mağaza yayını yok.
- Kaynak ve araştırma kütüphanesi. Reklamsız, hesapsız. Kitap ve not telefonda durur; internete yalnız kitap ve model indirmek ile yapay zekâ için bağlanır; notlar hiç gitmez.
- İki kip (Bul · Sor) ve okuyucuda Tercüme (K101).
- Donanım: asgari 12 GB RAM. Kod tek bir telefona göre yazılmaz.

## Kipler (K96, K101)
| | Bul | Sor | Tercüme (okuyucuda) |
|---|---|---|---|
| İş | Yazılan kelimeyi arar | Soruyu kitaplardan cevaplar | Arapça sayfanın kırık manasını yazar |
| Model | Yok | İnternette, kullanıcının kendi anahtarıyla | Aynı |
| Yazdığı | Yok | Her cümlesi kaynaklı kısa cevap ve yerler | Kırık mana; kaynak değildir |
| İnternet | Yok | Var | Var; telefon modeliyle yok |

## Gezinme
Alt çubuk, sırasıyla: **Araştır · Kütüphane · Defterim · Ayarlar**. Uygulama Araştır ile açılır; ilk açılış ekranı yoktur (K71). Okuyucu tam ekrandır.
- Araştır kökünde iki kez geri kaydırınca uygulamadan çıkılır.
- Ayarlar'da her alt sayfada sol üstte yuvarlak geri oku; ok ve kenardan kaydırma bir önceki sayfaya döner.
- Bul'da arama geçmişi tutulmaz. Sor'da soru ve cevabı saklanır (K104).
- Silinmiş veya bozuk hedefte açıklayıcı hata gösterilir, yanlış sayfaya gidilmez.

Rotalar: `arastir`, `kutuphane`, `defterim`, `ayarlar`.

## Adlandırma
Arayüzde bu adlar kullanılır. Kısa, anlaşılır; uygun yerde dinî/ilmî terim.

| Yer | Ad | Anlamı |
|---|---|---|
| Alt çubuk (K60, K70) | **Araştır · Kütüphane · Defterim · Ayarlar** | Simge ve altında adı (K104) |
| Araştır kipleri (K96, K101) | **Bul · Sor** | Bul: kelime araması, yapay zekâ yok. Sor: kitaplardan kaynaklı cevap; altında **Yapay zekâ yazdı, yanılabilir**; yoksa **bulunamadı · Yakın yerleri göster** |
| Sor'un cevabında (K104, K106) | **Cevap tarihi · Devam sorusu · Paylaş · Yenile** | Devam sorusu öncekini hatırlar; Yenile soruyu yeniden sorar; paylaşılan yazıda kitap adı ve sayfa vardır |
| Araştır, kutunun altında (K104) | Eski sorular · **Hepsini sil** | Dokununca kayıtlı cevap açılır; ✕ tek soruyu siler |
| Kitap bilgisi (K104) | **Arapçası · Türkçesi** | Aynı eserin öteki dildeki kitabı; uygulama önerir, kullanıcı düzeltir |
| Okuyucu, altta (K101) | **Tercüme** | Kırık mana Arapçanın altında; telefonda saklanır |
| Ayarlar › Yapay zekâ (K99, K106, K107) | Yalnız anahtarı girilmiş sağlayıcılar: satır ve düğme, kullanılanın yanında **Etkin**; gerisi **Sağlayıcı ekle**'de, listede olmayan **Diğer**. İçinde **Anahtar · Anahtar al · Modeller · Dene · Sıra · Günlük sınır · İyileştirme**. Altta **Telefon modeli**, **Sor: İyileştirme** (Durdur · Devam) | Anahtar telefonda şifreli durur; **Sırada** yedeği, **Doldu** hakkın bittiğini gösterir |
| Telefon modeli (K103, K106, K107) | **Telefon modeli · Model bul · Önerilen · Türkçe ve Arapça bilen · Dosyadan ekle · Duraklat · Sürdür · Kaldır**; yalnız telefonda çalışacak olanlar, **Yavaş olabilir · Yer yetmiyor** | Sağlayıcılara ulaşılamayınca çeviri yapar; okuyucuda **Telefon çeviriyor… · Telefondaki model çevirdi** |
| Seçimde kırık mana (K103) | **Mana** | Arapça seçimde, seçim çubuğunun sonunda |
| Hugging Face (K106, K107) | Ayarlar › Kitaplar'da **Depo · Kitaplar · Anahtar · Anahtar oluştur**; kitap listesi Kütüphane › **+** içinde aynı adla | Kullanıcının özel kitap deposu; yalnız okunur. "Kitap deposu" ve "Kitaplarım" adları kullanılmaz |
| Kütüphane, üstte (K106) | **Eksik kitaplar**: **Hepsini indir · Listeyi temizle** | Yedekten dönen ama dosyası olmayan kitaplar; boşsa görünmez |
| Simgeye uzun basınca (K106) | **Bul · Sor · Son kitap** | Başka uygulamada yazı seçince **Me'haz'da ara** |
| Kütüphane › + (K97) | **Dosya · Klasör · Fotoğraf · Kamera · Hugging Face · Şamile**; Şamile'de **İndir · Geri yükle · Hepsini indir** | Kitap uygulamanın içinde iner, tarayıcı açılmaz |
| Kitap (K97) | **Kaldır** → **Geri yükle** | Kitabın metni kalkar, notlar ve özgün dosya kalır |
| Ayarlar › Kitaplar › Yazı tanıma (K101, K107) | **Tesseract · Waraqa** (Yerleşik) · **Nuqta** (Aktif / Pasif, **Değiştir · Kaldır**, **Nuqta hızı**) | Taranmış sayfayı yazıya çevirenler |
| Araştır › Bul (K69) | **Tam ifade · Tüm kelimeler** | Eşleşme |
| Okuyucu, altta (K95) | **İkinci kitap**; alttakinde **Üstteki bahse git** | Metin üstte, şerhi altta |
| Defterim kaydı (K93) | **Etiket** | Süzgeçte **Etiket** satırı |
| Araştır sonuçları (K93) | **N yeri kaydet** → **Geri al** | Pasajlar'a gider |
| Defterim | **Notlar · Vurgular · Yer İmleri · Pasajlar** | Alt çubukta kendi sekmesi (K60) |
| Kalite etiketi | **OCR – kontrol edilmedi** | Taranmış ve okunup onaylanmamış metin |
| Araştır süzgeci (K76) | **Dil: Hepsi · Türkçe · Arapça · Kürtçe** | Kitabın diline göre; "Karma" kitap Türkçe ve Arapça'da da çıkar |
| Kitap bilgisi (K76, 11.6) | **Dil: Türkçe · Arapça · Kürtçe · Karma** | Bilgileri düzenle; Karma soldan sağa okunur |
| Okuyucu (K76) | **Başlık olarak ekle** (seçim çubuğu) · İçindekiler **Düzenle / Bitti** · **Gizlenen başlıkları geri getir** | Kullanıcı başlığı yedeğe girer |
| Kütüphane › + (K86) | Ekleme ayrıntısında **Duraklat · Sürdür · İptal** | Kamera sistem uygulamasıyla, izin istemez |
| Kitap bilgisi (K66) | **Baskı · Şerh ettiği kitap** | Kütüphane › kitap › Düzenle; elle girilir, otomatik eşleştirme yok |
| Ayarlar (K107) | **Görünüm · Yapay zekâ · Kitaplar · Veriler · Hakkında** | Satırın sağında o anki değer; sorun varsa en üstte kırmızı **Bakım** ya da **Pil kısıtı** satırı |
| Ayarlar › Kitaplar (K107) | **Hugging Face · Yazı tanıma · Kelime dizini**; **İndirme: Yalnız Wi-Fi** | |
| Ayarlar › Veriler (K86, K107) | **Yedekleme**; **Alan: Kitaplar · Orijinaller · Nuqta · Diğer**, **Orijinaller** (dal, eser, boyut, **Kitabı silinmiş**), **Temizlik** | Orijinal silinince kitabın metni, notlar ve arama kalır; aynı dosya yeniden eklenince bağlanır |
| Ayarlar › Hakkında (K107) | **Bakım · Gizlilik · Lisanslar** | |
| Bakım › Kayıtlar (K80, K86) | **Göster: Yalnız hatalar · Bütün kayıtlar**; satıra dokununca ayrıntı · **Kopyala** · Dosyaya kaydet · Kayıtları temizle | Kitap adı, not, arama, dosya yolu yazılmaz |
| Kitap bilgileri (K80) | **180/200 sayfa kontrol edildi · Sıradaki kontrol edilmemiş sayfa · En şüpheli sayfadan başla · Özgün dosyayı aç · Metin dosyası olarak kaydet** | Kitabı sil penceresinde işaretsiz **Orijinal dosyasını da sil** |
| Defterim (K80) | **30 gündür yedek almadın** kartı (Yedek al · Sonra) | "Sonra" 7 gün erteler; Yedekleme'de son yedek tarihi |
| Ekleme ayrıntısı (K73, K86) | ✓ adım listesi (Dosya kopyalandı · Tür · Sayfalar okundu · Yazı tipleri · OCR · Paragraflar · Kaynak bilgileri · Kütüphaneye eklendi · Orijinal dosya) · **Sırada · N** · **Bitenler** · **Kitabı aç · Bilgileri düzenle · Başka kitap ekle** | PDF (parolalı da), taranmış PDF, fotoğraf, EPUB, DOCX, TXT, MD, OpenITI, Me'haz kütüphanesi; başka uygulamadan Paylaş / Birlikte aç; uygulama kapansa da **Duraklatıldı · Sürdür** |
| Okuyucu, OCR'lı sayfa (K75) | Sayfa üstünde **OCR – kontrol edilmedi · güven %N** (3.0.0: özgün PDF yoksa *Özgün dosya yok · aynı dosya yeniden eklenince bağlanır*; kopyalanan metin ve Defterim kaydı da etiketi taşır) (onaylanınca **OCR · kontrol edildi**) · **Özgün sayfa · Kontrol et** (onaylıysa **Düzelt**); öbür PDF sayfalarında altta **Özgün sayfa** | Özgün sayfa ekranı: üstte PDF sayfası ya da fotoğraf (iki parmakla büyür; parolalı PDF'te parola sorulur), altta metin; **Özgün sayfayla karşılaştırdım · kontrol edildi** · **Atla · Kaydet · Kaydet, sıradaki** · sıra **Sırayla / Şüpheli önce** · **Nuqta ile oku** (Şimdiki metin · Nuqta'nın okuduğu · Bunu kullan). Seçim çubuğunda **Kaynağıyla paylaş** (K80) |
| Ayarlar › Görünüm (K72) | **Renk modu · Yazı tipi (Varsayılan · Sistem) · Yazı boyutu · Cam efekti · Hareketi azalt** | Seçimler açılır menüyle |

## Görünürlük
Henüz çalışmayan ekran ve düğme yalnız **"Önizleme · vX"** etiketiyle görünür; dokununca "Bu özellik vX'te gelir" der, hiçbir düğme sessiz kalmaz. Örnek veri **"Örnek"** etiketlidir, kaydedilmez, yedeğe girmez. Sahte istatistik ve uydurma kaynak hiç gösterilmez (K42).

## Tek yer kuralı (K86)
- Bir iş yalnız bir ekranda bulunur. Günlük iş kendi sekmesinde, onun ayarı Ayarlar'dadır. Kitap ekleme ve Kaldırılanlar Kütüphane'de.
- Bir yeri yazıyla tarif etmek ("Ayarlar › X") yerine oraya götüren düğme konur.
- Yeni ayar var olan gruplardan birine girer; Ayarlar'ın kökü büyütülmez.

## Akışlar
- **Araştır → kaynak:** sorgu → kitap başına üç yer → pasaja dokun → okuyucu doğru sayfada, eşleşme boyalı → geri dönünce sonuçlar ve kaydırma yerinde.
- **Kitap ekle → oku:** Kütüphane › **+** → Dosya, Klasör, Fotoğraf, Kamera ya da Şamile → üstte tek satırda ilerleme (dokununca ayrıntı) → rafta kapak → dokun → son konum; kayıtlı konum yoksa kitap kapağı (K28).
- **Sor → kaynak:** soru → cevabın cümleleri kendi kitap kartında → yere dokun → okuyucu o sayfada, alıntı boyalı.
- **Tercüme:** okurken **Tercüme** düğmesi → ibarelerin altına kırık mana gelir, sonraki sayfa hazırlanır → saklanan tercüme internetsiz açılır.
- **Okuma ve Defterim:** metne uzun bas → vurgu, not, kopyala (kaynaklı) → Defterim'de nota dokun → tam yere dön.
- **Silme, yedek, sistem:** her yıkıcı işlemde önce etkisi gösterilir, ayrı onay alınır. Yedekten geri yüklemede önce deneme gösterimi.

## Kapsam dışı
Masaüstü, iOS, web; bulut sohbeti; hesap/senkron zorunluluğu; model ağırlığının APK'ya gömülmesi; yapay zekânın kendiliğinden kod/izin/APK değiştirmesi; dinî güvenilirlik için sahte puan; uzman doğrulaması olmadan kesin hadis hükmü veya fetva; Mim ve parçaları (K96); namaz vakti hesabı; mikrofon.
