# Ekranlar (4.3.1)
Referans genişlik 360dp; 320dp ve büyük yazı tipiyle denenir; 600/840dp uyarlanır. Kenar 16dp, öğe arası 12dp, dokunma hedefi en az 48dp. Adlar: `URUN.md`.

## Araştır
Uygulama bu ekranla açılır. Kutunun altında iki kip: **Bul · Sor** (K96, K101).
- Bul ve Sor aynı ekrandır, yalnız kutudaki yazı değişir ("Kelime veya ifade" / "Sorunu yaz").
- Bul çok eserde bulduysa pasajlar eser ekrana gelince yüklenir; uzun aramada o ana kadar bulunan sayfa sayısı yazar (K97).
- Ana ekran: logo, "Me'haz", hemen altında **(مأخذ)** ve ortada arama kutusu. Kutuya dokununca klavye açılır, alt çubuk gizlenir. Kutuda **+** (Arama seçenekleri) ve **↑** (ara); yazı varken ✕ siler. Klavyedeki Ara tuşu da arar.
- **Arama seçenekleri:** Eşleşme (*Tam ifade* · *Tüm kelimeler*), Dil (*Hepsi · Türkçe · Arapça · Kürtçe*), Kapsam (tüm kütüphane, bir ana dal veya bir alt dal), Müellif, Eser. Okuyucudan "Kitapta ara" ile gelinirse yalnız o kitap. Panel kapanınca klavye önceden açıksa yeniden açılır.
- **Sonuçlar:** kutu daralıp en üste geçer, solunda yuvarlak geri oku; alt çubuk gizlenir, geri ile ana ekrana dönülür. Sonuçlar ana ilim dalı → kitap kartı düzenindedir (K101); kitap başına 3 yer, altta "Devamı (N)". Kur'an-ı Kerim ve meal en üsttedir. Arapça pasaj sağdan soladır. Dizin eksikse "kısmî sonuç"; süzgeç yüzünden sonuç yoksa sebep ve "Süzgeci kaldır".
- Pasaja dokununca okuyucu tam yerde, boyalı açılır; geri dönünce sonuçlar ve kaydırma yerindedir. Kaydet simgesi pasajı Defterim › Pasajlar'a ekler ya da kaldırır (K34).

- **Sor** (K101, K103): kitap kartları; cevabın her cümlesi dayandığı yerin içinde, kitabın parçasının üstünde yazar. Dokununca o yer boyalı açılır. Yapay zekâya ulaşılamazsa sebebi ve bulunan yerler.
- Kutu boşken üç örnek soru: üç ayrı ilim dalından, yalnız kitabı olan dallardan, her açılışta yeniden seçilir; dokununca Sor'a sorulur (K104).
- **Eski sorular** (K104): Sor'a yazarken kutunun altında benzeyen eski sorular çıkar; dokununca kayıtlı cevap açılır, ✕ siler, **Hepsini sil** onay ister. Aynı soru yeniden sorulunca kayıtlı cevap hemen, internetsiz gelir. Üstünde cevabın tarihi ve sonradan eklenen kitap sayısı, altında **Devam sorusu**, **Paylaş** ve **Yenile**.
- **Devam sorusu** (K106): kutu boşalır, "Devam sorunu yaz" yazar; yazılan soru öncekiyle birlikte anlaşılır ve kitaplarda baştan aranır. Yazmadan kutudan çıkılınca vazgeçilir.
- Aynı eserin Arapçası ve Türkçesi peş peşe iki karttır, önce Arapçası (K104).
- **N yeri kaydet** (K93): ekrana gelmiş ve henüz kayıtlı olmayan yerleri Pasajlar'a alır; yerine "N yer kaydedildi · Geri al" gelir.

## Kütüphane
- Başlık (24sp), ara, filtre (içinde Sırala) ve yeşil yuvarlak **+** (K86). **+** yerinde küçük menü açar: Dosya · Klasör · Fotoğraf · Kamera · Hugging Face · Şamile; açıkken × olur, arkası kararır. Eklenen kitap en üstte tek satırdır (ad, sayfa, çubuk, pil ısısı); dokununca ayrıntı ve Duraklat/İptal. Bitince satır kaybolur; eklenemezse sebebi satırda durur. Filtre (K39): tek seçimli ilim dalı listesi — Tüm dallar, bir ana dal veya › ile bir alt dal; "Dal ara…" kutusu; seçince panel kapanır. İlk sırada "Kaldığın yerden devam et" kartı (kapak, sayfa, yüzde çubuğu).
- İlim dalına göre yatay raflar, her rafın başında ad ve "Tümünü gör". 360dp'de üç eşit kapak; büyük yazıda iki; tablette ızgara.
- Kapağa dokunmak okuyucuyu açar (son konum veya ilk sayfa; çok ciltte cilt seçimi). Uzun basma: eser ayrıntısı, bilgi düzenleme, **Kaldır**.
- Eser ayrıntısı: ad, müellif, baskı, cilt listesi, ilim dalı, hazırlık durumu. Teknik kimlikler yalnız açılır bölümde.
- Çok ciltli eser rafta tek kapaktır; dokununca ciltleri açılır (K97). **Kaldır** kitabı kaldırır, rafların altındaki **Kaldırılanlar**'dan Geri yükle.
- **Hugging Face** (K106, K107): kullanıcının kitap deposu; ana klasörler, içinde alt klasörler ve kitaplar; ara, **Hepsini indir**. Bağlı değilse tek düğme: "Bağlan".
- **Eksik kitaplar** (K106): rafların üstünde, yalnız varsa. Kaynağı bilinen tek dokunuşla iner; ötekinin dosyası istenir.
- Boş kütüphanede ortada "Henüz kitap yok" ve tek düğme: "Kitap ekle" (aynı menü).

## Okuyucu
- **Tercüme** düğmesi (K101): kırık mana sayfadaki ibarelerin altında; Arapça olduğu gibi kalır.
- Kapakta İçindekiler kapalı gelir; ana başlığa dokununca altı açılır (K97).
`docs/03_OKUYUCU/OKUYUCU.md`, `docs/03_OKUYUCU/ANDROID_UYARLAMA.md` ve `referans/okuyucu/`. Tam ekran.

## Defterim
Alt çubukta kendi sekmesi.
- **Etiket** (K93): kaydın altında; pencerede var olan etiketler ve yeni ad. Satırda #etiket olarak görünür, süzgeçte ve aramada kullanılır.
- **Defterim:** tek sırada eşit bölüm seçici Notlar · Vurgular · Yer İmleri · Pasajlar; adlar kalın (K104). Arama bütün bölümlerde birden, sonuç bölüm başlıkları altında (K92); sıra *Esere göre* (küçük kapak, eser adı, kayıt sayısı başlığı altında) veya *En yeni*. Süzgeç (Görev 4.4, satır düzeni K39): Eser (aramalı, çoklu) · Tarih (Tüm zamanlar · Bugün · Son 7 gün · Son 30 gün · Son 1 yıl · Aralık seç…) · Renk (yalnız Vurgular ve Notlar) satırları; dokunulan satırın altında liste açılır; arama ve sıralamayla birlikte; "N / M kayıt"; süzgeç veya arama varken "Tümünü sil" gizli; "Bu bölüm" dışa aktarması süzülmüş kayıtları alır. Kartlar: **Not** — üstte soluk, tırnaklı ilgili cümle, altında not; **Vurgu** — solda vurgu renginde şerit, metin; **Yer imi** — bölüm adı; **Pasaj** — Araştır'dan kaydedilen alıntı, eşleşen kısım boyalı (K34). Altta cilt/sayfa ve tarih. Dokununca tam yere döner (vurgu/nota kaydırılır, pasaj boyalı açılır; geri Defterim'e döner). Kaynak metin veya sayfa değiştiyse kayıt korunur, "konum belirsiz" uyarısı. Dışa aktarma: *Bu bölüm* veya *Tüm Defterim*; Word (sonunda kaynakça), metin, Markdown (K34, K106). Süzgeç, dışa aktarma ve silme sağ üstteki tek menüdedir.

## Ayarlar
Kök (K107) tek kartta beş satır: **Görünüm · Yapay zekâ · Kitaplar · Veriler · Hakkında**. Satırda ad ve sağda o anki değer; ilgi isteyen bir şey varsa (sorun, pil kısıtı) üstte kırmızı satır. Yeni ayar bu beşinden birine girer. Alt sayfalarda sol üstte yuvarlak geri oku; ok ve kenardan kaydırma bir önceki sayfaya döner. Seçimler satırın hizasında açılan menüyle.
- **Görünüm:** Renk modu (Açık · Koyu · Sepya · Sistem), Yazı tipi, Yazı boyutu, Cam efekti, Hareketi azalt. Okuma ayarları okuyucunun içindedir.
- **Yapay zekâ** (K106, K107): anahtarı girilmiş her sağlayıcı bir satır, sağında aç-kapa, kullanılanda **Etkin**; satıra dokununca anahtar, modeller, Dene, sıra, günlük sınır. Ötekiler **Sağlayıcı ekle**'de. Altta **Telefon modeli**: eklenmiş modeller ve **Model bul** (yalnız bu telefonda çalışacak, Türkçe ve Arapça bilen çeviri modelleri; aynı model bir kez). En altta **Sor** iyileştirmesi.
- **Kitaplar:** **Hugging Face** (depo adı, anahtar, **Anahtar oluştur**), **Yazı tanıma** (yerleşik OCR ve isteğe bağlı Nuqta), kelime dizini, **Yalnız Wi-Fi**. Dizin bildirimine dokununca bu sayfa, iyileştirme bildirimine dokununca Yapay zekâ açılır.
- **Veriler:** **Yedekleme** (Kişisel / Tam, **Haftalık yedek** (K92); geri yüklemede önce deneme gösterimi), kaplanan alan ve dağılımı, Orijinaller, Temizlik. Yıkıcı işlemden önce etki özeti ve ayrı onay.
- **Hakkında:** sürüm, **Bakım** (K93: sorun yoksa yalnız durum; veritabanı, kayıtlar ve cihaz **Ayrıntı**'da), Gizlilik, Lisanslar.

## Klavye (her ekranda, 1.6.6)
- Yazı kutusuna basınca klavye açılır. Kutunun dışına dokununca ya da ekranda parmağı aşağı kaydırınca klavye gizlenir; yukarı veya yana kaydırma gizlemez. Okuyucu ve sistem pencereleri (tarih seçici) bu kuralın dışındadır.
