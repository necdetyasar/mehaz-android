# Ekranlar (3.6.0)
Referans genişlik 360dp; 320dp ve büyük yazı tipiyle denenir; 600/840dp uyarlanır. Kenar 16dp, öğe arası 12dp, dokunma hedefi en az 48dp. Adlar: `URUN.md`. Gelecek Mim ve Vird ekranları: `docs/05_ARAMA_SOR/EKRANLAR_MIM_VIRD.md`.

## Araştır
Kitaplarda kelime araması (K69, K70, K76). Uygulama bu ekranla açılır.
- Sağ üstte **Mim** düğmesi (yeşil daire, ince altın halka, mim harfi); sonuçlar açıkken yoktur (K86). Bul ve Sor aynı ekrandır, yalnız kutudaki yazı değişir ("Kelime veya ifade" / "Sorunu yaz").
- Ana ekran: logo, "Me'haz" ve ortada arama kutusu. Kutuya dokununca klavye açılır, alt çubuk gizlenir. Kutuda **+** (Arama seçenekleri) ve **↑** (ara); yazı varken ✕ siler. Klavyedeki Ara tuşu da arar.
- **Arama seçenekleri:** Eşleşme (*Tam ifade* · *Tüm kelimeler*), Dil (*Hepsi · Türkçe · Arapça*), Kapsam (tüm kütüphane, bir ana dal veya bir alt dal), Müellif, Eser. Okuyucudan "Kitapta ara" ile gelinirse yalnız o kitap. Panel kapanınca klavye önceden açıksa yeniden açılır.
- **Sonuçlar:** kutu daralıp en üste geçer, solunda yuvarlak geri oku; alt çubuk gizlenir, geri ile ana ekrana dönülür. Sonuçlar ana dal → alt dal düzenindedir (K25); alt dal başına en çok 3 pasaj, altta "Devamı (N)". Tek grup varken dal başlıkları gizlidir. Arapça pasaj sağdan soladır. Dizin eksikse "kısmî sonuç"; süzgeç yüzünden sonuç yoksa sebep ve "Süzgeci kaldır".
- Pasaja dokununca okuyucu tam yerde, boyalı açılır; geri dönünce sonuçlar ve kaydırma yerindedir. Kaydet simgesi pasajı Defterim › Pasajlar'a ekler ya da kaldırır (K34).

- Kutu boşken üç örnek (K92); dokununca aranır.
- **N yeri kaydet** (K93): ekrana gelmiş ve henüz kayıtlı olmayan yerleri Pasajlar'a alır; yerine "N yer kaydedildi · Geri al" gelir.
- **Mikrofon** (K90): Mim'in, Araştır'ın ve dersin kutusunda. Basınca dolar ve sesle büyür; söylenen kutuya yazılır, yeniden basınca biter.

## Dersler (K90, K92)
Mim › + içinden. Kaldığı yerden açılır; sağ üstte ders listesi: **Tekrar** (vakti gelmiş yanlış varsa), Kitabımdan, Arapça, İngilizce. İngilizcede hareke düğmesi yoktur. Anlatım, örnek kartları (Dinle), soru, cevap kutusu; kutunun üstünde hareke düğmeleri ve Bilmiyorum. Kitaptan derste sayfa kartı (Sayfayı aç) ve OCR etiketi.

## Kütüphane
- Başlık (24sp), ara, filtre (içinde Sırala) ve yeşil yuvarlak **+** (K86). **+** yerinde küçük menü açar: Dosya · Fotoğraf · Kamera; açıkken × olur, arkası kararır. Eklenen kitap en üstte tek satırdır (ad, sayfa, çubuk, pil ısısı); dokununca ayrıntı ve Duraklat/İptal. Bitince satır kaybolur; eklenemezse sebebi satırda durur. Filtre (K39): tek seçimli ilim dalı listesi — Tüm dallar, bir ana dal veya › ile bir alt dal; "Dal ara…" kutusu; seçince panel kapanır. İlk sırada "Kaldığın yerden devam et" kartı (kapak, sayfa, yüzde çubuğu).
- İlim dalına göre yatay raflar, her rafın başında ad ve "Tümünü gör". 360dp'de üç eşit kapak; büyük yazıda iki; tablette ızgara.
- Kapağa dokunmak okuyucuyu açar (son konum veya ilk sayfa; çok ciltte cilt seçimi). Uzun basma: eser ayrıntısı, bilgi düzenleme, arşiv. **Arşiv** (Görev 4.5): "Arşivle" kitabı raflardan ve aramadan kaldırır; "“X” arşive kaldırıldı · Geri al" bildirimi. Rafların altında **Arşiv** satırı (yalnız arşiv boş değilse): küçük kapaklı liste, dokununca okunur, "Geri al" rafa döndürür. Kitap, sayfaları, arama dizini, konum ve kişisel kayıtlar silinmez.
- Eser ayrıntısı: ad, müellif, baskı, cilt listesi, ilim dalı, hazırlık durumu. Teknik kimlikler yalnız açılır bölümde.
- Boş kütüphanede ortada "Henüz kitap yok" ve tek düğme: "Kitap ekle" (aynı menü).

## Okuyucu
- **Dinle** (K93): alt çubukta kulaklık. Ekranda görünen ilk paragraftan başlar; okunan paragraf işaretli, sayfa kendiliğinden döner. Üstünde küçük düğmeler: önceki paragraf, durdur, sonraki paragraf, kapat. Uygulamadan çıkınca durur, dönünce aynı cümleden sürer.
`docs/03_OKUYUCU/OKUYUCU.md`, `docs/03_OKUYUCU/ANDROID_UYARLAMA.md` ve `referans/okuyucu/`. Tam ekran.

## Defterim
Alt çubukta kendi sekmesi.
- **Ezber defteri** (K87): en üstte giriş satırı. *Bugün*: özet ve çubuk, Yeni ders · Yakın tekrar · Eski tekrar; satıra dokununca "nasıl geçti" (Sağlam · İyi · Zayıf · Yarım kaldı, her birinde kaç gün sonra geleceği; takıldığım yer). Sağ üstte *Ezberim* (bütün bölümler; dokununca düzelt, tekrar ettim, sil) ve bölümün sayfasında **Ezberimi dinle** (K92; sonuçta atlanan kırmızı, farklı altı çizili), Bugün'ün altında son yedi günün özeti, *Düzenim* (hoca günleri, hatırlatma ve sıradaki bildirimin vakti ya da gelmeme sebebi, saatler, bildirim sesi, sessiz saat).
- **Etiket** (K93): kaydın altında; pencerede var olan etiketler ve yeni ad. Satırda #etiket olarak görünür, süzgeçte ve aramada kullanılır.
- **Defterim:** tek sırada eşit bölüm seçici Notlar · Vurgular · Yer İmleri · Pasajlar (Araştırmalar v2.0). Arama bütün bölümlerde birden, sonuç bölüm başlıkları altında (K92); sıra *Esere göre* (küçük kapak, eser adı, kayıt sayısı başlığı altında) veya *En yeni*. Süzgeç (Görev 4.4, satır düzeni K39): Eser (aramalı, çoklu) · Tarih (Tüm zamanlar · Bugün · Son 7 gün · Son 30 gün · Son 1 yıl · Aralık seç…) · Renk (yalnız Vurgular ve Notlar) satırları; dokunulan satırın altında liste açılır; arama ve sıralamayla birlikte; "N / M kayıt"; süzgeç veya arama varken "Tümünü sil" gizli; "Bu bölüm" dışa aktarması süzülmüş kayıtları alır. Kartlar: **Not** — üstte soluk, tırnaklı ilgili cümle, altında not; **Vurgu** — solda vurgu renginde şerit, metin; **Yer imi** — bölüm adı; **Pasaj** — Araştır'dan kaydedilen alıntı, eşleşen kısım boyalı (K34). Altta cilt/sayfa ve tarih. Dokununca tam yere döner (vurgu/nota kaydırılır, pasaj boyalı açılır; geri Defterim'e döner). Kaynak metin veya sayfa değiştiyse kayıt korunur, "konum belirsiz" uyarısı. Dışa aktarma: *Bu bölüm* veya *Tüm Defterim*; metin / Markdown (K34).

## Ayarlar
Kök (K86) dört grup: **Görünüm, Bildirimler** · **Modeller, Arama** · **Yedekleme, Depolama, Bakım** · **Hakkında**. Satırda ad ve sağda o anki değer. Alt sayfalarda sol üstte yuvarlak geri oku; ok ve kenardan kaydırma bir önceki sayfaya döner. Seçimler satırın hizasında açılan menüyle.
- **Mim kilidi** (K92): kökte anahtar; açıkken Mim ve Hafızam parmak iziyle açılır.
- **Görünüm:** Renk modu (Açık · Koyu · Sepya · Sistem), Yazı tipi, Yazı boyutu, Cam efekti, Hareketi azalt. Okuma ayarları okuyucunun içindedir.
- **Bildirimler:** izinler, Söz bildirimi (K90). Ezber hatırlatmasının saatleri Defterim › Ezber defteri › Düzenim'dedir.
- **Modeller:** Anlam, Dil, Dinleme, Ders dinleme, Ezber dinleme, Ses, Okuma; **Pil tasarrufu** ve **Okuma hızı** (K92); her modelde Aktif/Pasif anahtarı, satıra dokununca menü (Ayar dosyası, Kaldır); "Ekle" indirilecek dosyanın adresini gösterir. İki Anlam ya da Dil modeli varken Karşılaştır.
- **Arama:** kelime dizini, kitap taraması, taranacak kitaplar, ilgili/ilgisiz işaretleri.
- **Yedekleme:** Kişisel / Tam, Hafızam da, **Haftalık yedek** (K92); geri yüklemede önce deneme gösterimi.
- **Depolama:** toplam ve dağılım; Orijinaller, Temizlik. **Bakım** (K93): sorun yoksa yalnız durum; veritabanı, kayıtlar ve cihaz **Ayrıntı**'da. Yıkıcı işlemden önce etki özeti ve ayrı onay.
- **Hakkında:** sürüm, Gizlilik, Lisanslar.

## Klavye (her ekranda, 1.6.6)
- Yazı kutusuna basınca klavye açılır. Kutunun dışına dokununca ya da ekranda parmağı aşağı kaydırınca klavye gizlenir; yukarı veya yana kaydırma gizlemez. Okuyucu ve sistem pencereleri (tarih seçici) bu kuralın dışındadır.
