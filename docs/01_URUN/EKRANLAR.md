# Ekranlar
Ölçüler başlangıç değeridir; kullanıcı telefonda onaylar. Referans genişlik 360dp; 320dp ve büyük yazı tipiyle denenir; 600/840dp uyarlanır. Kenar 16dp, öğe arası 12dp, dokunma hedefi en az 48dp. Hangi öğenin hangi sürümde görüneceği: `URUN.md` (Görünürlük).

## Araştır
Kitap araması (K42: MİM artık ayrı sekmede; Araştır + paneli yalnız arama seçeneklerini taşır). Uygulama her açılışta **Lafız** ile başlar.

### Kutu ve arama
- Sade zemin. Ekranın üst-orta bölümünde logo (52–64dp) ve altında büyük "Me'haz" (34sp). Altında yazı yok. Klavye açılınca yukarı kayar.
- **Arama kutusu** (sohbet kutusu biçimi, K25; tablette en çok 560dp, köşe 28dp): üstte metin (en çok 4 satır), altında solda **+**, yanında seçim hapı (ör. "Lafız · Tam ifade", filtre varsa dal özeti), sağda yuvarlak **↑ Ara** (boşken soluk). Klavyedeki Ara tuşu da arar. Türkçe ve Arapça klavye, sağdan sola giriş.
- **+** ve hap aynı cam paneli açar (K39): açılır satırlar; her satır başlık + seçili değer + ›, dokununca aynı panelde liste açılır (‹ ile geri). **Arama:** Arama türü (Lafız; Hibrit ve Nakil soluk "v2.0'da", Nakil altında "Yalnız doğrulanmış özgün pasajlar"), Eşleşme (*Tam ifade* · *Tüm kelimeler*), **Kapsam** (tek seçim: Tüm kütüphane, bir ana dal veya › ile bir alt dal; "Dal ara…" kutusu; okuyucudaki "Kitapta ara" ile gelinmişse üstte "Yalnız şu kitapta: … [Kaldır]"). **Süzgeç** (Görev 4.4): Müellif ve Eser (aramalı, çoklu seçim, sayılı, "Tümü", "Tamam"), Dil (Tümü · Arapça · Türkçe), Kaynak kalitesi (soluk "v3.0'da"); başlık içinde "veya", başlıklar arası "ve"; özeti hapta. **Daha sonra:** İlmî araçlar (Kur'an'da kök araması · Tefsir karşılaştırma · Hadis ve tahric; soluk "sonra"). **Geçmiş** anahtarı. Altta "Tümünü sıfırla". Soluk seçenek açılır ama seçilemez; "Bu seçenek v2.0 ile gelecek." yazar. Süzgeç yüzünden sonuç yoksa sebep ve "Süzgeci kaldır".
- Mikrofon yalnız sesli arama gerçekten çalışınca eklenir.
- Seçim hapı arama türünü ve eşleşmeyi her zaman gösterir (ör. "Lafız · Tam ifade").
- Geçmiş ve öneriler yereldir, kapatılabilir, silinebilir.
- **Sonuçlar:** alt çubuk gizlenir (geri veya ✕ ile başlangıca dönülünce gelir). Logo küçülür, arama üstte sabit, altında + ve seçim özeti. Sonuçlar **ana dal → alt dal** düzenindedir (K25): ana dal adı kartın dışında başlık; her alt dal ayrı kart (kartın başında alt dal adı ve sonuç sayısı), içinde en fazla 3 pasaj (2–4 satır, eşleşen kısım boyalı; eser adı, cilt, sayfa), altta "Devamı (N)". Sıra taksonominin sırasıdır (Kur'an-ı Kerim önce); sonucu olmayan dal görünmez. Kitap birincil alt dalında bir kez görünür; alt dalı olmayan kitap ana dalın "Genel" kartındadır. Eşleşme türü görünür (lafız / anlam). Dizin eksikse "kısmî sonuç" uyarısı. Boş sonuçta neden ve yapılacak iş.
- Pasaja dokununca okuyucu tam yerde, boyalı açılır; geri dönünce sonuçlar ve kaydırma yerinde.
- Her pasajın sağında kaydet simgesi: pasajı Defterim › Pasajlar'a kaydeder; doluysa kayıtlıdır, dokununca kaldırılır (K34).

## MİM (K42, Görev T.1 önizleme; işlev v2.0, Nida v2.5)
Tasarım tuvali: https://claude.ai/artifact/Jwv9ydihiLBWdG5Ldxc6Tt. Çalışmayan her parça "Önizleme · vX", örnek veri "Örnek" etiketlidir; örnek veri kaydedilmez.
- **Tek ekran (T.1 revizyonu, kullanıcı referansı):** MİM ve Nida aynı sohbet ekranını kullanır. Sol üstte beyaz yuvarlak menü düğmesi (iki çizgi); sohbetteyken bu düğme geri oka döner ve o da geri kaydırma da menüyü (çekmece) açar; menüdeyken bir geri daha boş ekrana döner. Sağ üstte yalnız sürüm etiketi. Boşken ortada MİM harfi logosu (temanın ana rengiyle boyanır, Nida kipinde Nida rengi) ve altında yalnız "Mim'e sor" (Nida kipinde "Nida ile konuş"). Altta hap biçimli yazma alanı: solda **+**, ortada metin, sağda **mikrofon** (yalnız Nida kipinde etkin; başka kipte soluk, dokununca "+ › Nida ile konuş seçilince açılır") ve koyu yuvarlak **↑ gönder** (beklerken Durdur kare).
- **+ menüsü:** Kaynaklı soru (Tahkik) · Kitap üzerine (Mütalaa) · Serbest sohbet (Sohbet) · Nida ile konuş; seçilen işaretli, o kip etkin olur.
- **Sohbet:** kullanıcı mesajı sağda yuvarlak balon; cevap düz metin, üstünde küçük "MİM · Tahkik · N kaynaktan", altında açılır kaynak kartları ve simgeler (Kopyala · Defterim'e kaydet · Sesli oku); en altta "MİM bir yapay zekâdır ve hata yapabilir. Alıntıyı kaynağından doğrula." Sohbet başlayınca yazma alanı iki satır olur: üstte metin, altta + · etkin kip hapı · mikrofon · gönder.
- **Alt çubuk MİM'de gizlidir** (1.5.2); MİM'den çıkmak için iki kez geri kaydırılır ("Çıkmak için bir kez daha kaydır"). Gönderince ve boş yere dokununca klavye kapanır, yazma alanına dokununca açılır.
- **Çekmece (sol üst; sola kaydırınca da kapanır):** büyük "Mim" başlığı; satırlar **Mim** (Mim ayarları) · **Nida** (Nida: ezber defteri, hatırlatmalar, hafızam, ses ayarları) · **Modeller**; altında **Geçmiş** (Tümü · MİM · Nida süzgeci, sohbet başlıkları; Nida sohbetlerinde nokta; uzun basınca onaylı silme) ve "Yeni sohbet". Mim · Nida · Modeller sayfasından geri ok veya geri kaydırma çekmeceye döner.
- **Ezber defteri** (v2.5): Bugün (Yeni ders · Yakın tekrar · Eski tekrar, "Yaptım"), Ezberlerim (Sure | Cüz; Ezberde · Tekrarda · Yeni), "+ Ezber ekle". Ezber Mushaf'tan yapılır; uygulamada Kur'an metni yoktur.
- **Hatırlatmalar** (v2.5): saat, ad, günler, aç/kapat; kurallar (sessiz saatler, kaçırırsam, Nida sesli hatırlatsın); bildirim örneği.
- **Hafızam** (v2.5): Tercihlerin · Hedeflerin ve sözlerin · İşe yarayanlar; her kaydın kökeni ve Sil.
- **MİM:** Açılış kipi, Katı mod, Performans profili (Otomatik · Hafif · Dengeli · Güçlü). **Modeller:** Dil modeli · Anlamla arama · Türkçe dinleme · Nida'nın sesi; her biri açılır: açıklama, Dosyadan ekle · Test et · Sil. **Nida:** tanıtım, "Nida ile konuş", Ezber defteri · Hatırlatmalar · Hafızam, Sesli cevap · Konuşma hızı · Sohbetleri sakla.

## Kütüphane
- Başlık (24sp), ara, filtre, sırala, **⚙ Kütüphane ayarları** (K42; beyaz yuvarlak düğme içinde dişli çark). Filtre (K39): tek seçimli ilim dalı listesi — Tüm dallar, bir ana dal veya › ile bir alt dal; "Dal ara…" kutusu; seçince panel kapanır. İlk sırada "Kaldığın yerden devam et" kartı (kapak, sayfa, yüzde çubuğu).
- İlim dalına göre yatay raflar, her rafın başında ad ve "Tümünü gör". 360dp'de üç eşit kapak; büyük yazıda iki; tablette ızgara.
- Kapağa dokunmak okuyucuyu açar (son konum veya ilk sayfa; çok ciltte cilt seçimi). Uzun basma: eser ayrıntısı, bilgi düzenleme, arşiv. **Arşiv** (Görev 4.5): "Arşivle" kitabı raflardan ve aramadan kaldırır; "“X” arşive kaldırıldı · Geri al" bildirimi. Rafların altında "Arşiv (N)" (yalnız arşiv boş değilse): küçük kapaklı liste, dokununca okunur, "Geri al" rafa döndürür. Kitap, sayfaları, arama dizini, konum ve kişisel kayıtlar silinmez.
- Eser ayrıntısı: ad, müellif, baskı, cilt listesi, ilim dalı, hazırlık durumu. Teknik kimlikler yalnız açılır bölümde.
- Boş kütüphanede tek düğme: "Kitap ekle" → Kütüphane ayarları.
- **Kütüphane ayarları (⚙, K42):** Kitap Ekle (Kütüphane.html seç) · PDF veya TXT ekle (v3.0) · Taranmış PDF (OCR) (v3.5) · İşlem Merkezi (önizleme v3.0: süren işler, kontrol bekleyen OCR sayfaları) · Kitaplar (Arşiv, kitap sil) · Depolama. Yedek Menü'dedir.

## Okuyucu
`docs/03_OKUYUCU/OKUYUCU.md` ve `referans/okuyucu/` ile birebir. Tam ekran.

## Menü
Sırasıyla: **Defterim · Görünüm · Yedek ve geri yükleme · Sistem · Hakkında** (K42; K26'nın Yönetim'i dağıldı: kitap işleri Kütüphane ⚙, modeller MİM ⚙). Alt çubuktan Menü'ye her girişte ana liste açılır; alt sayfada kalınmaz.
- En üstte **Defterim kartı**: simge, ad, kısa alt yazı; altında 2×2 kutucuk (Notlar · Vurgular · Yer İmleri · Pasajlar), her birinde gerçek kayıt sayısı; kutucuk doğrudan o bölümü açar.
- Altında ayrı kutulu gruplar (Android 16 ayar düzeni: kutular arası 2dp, grubun dış köşeleri yuvarlak): Görünüm · Yedek ve geri yükleme · Sistem; ayrıca Hakkında. Her satır: simge, ad, kısa alt yazı, ok. Sistem satırında yalnız gerçek sorun varsa rozet.
- **Defterim:** tek sırada eşit bölüm seçici Notlar · Vurgular · Yer İmleri · Pasajlar (Araştırmalar v2.0). Bölüm içinde ara; sıra *Esere göre* (küçük kapak, eser adı, kayıt sayısı başlığı altında) veya *En yeni*. Süzgeç (Görev 4.4, satır düzeni K39): Eser (aramalı, çoklu) · Tarih (Tüm zamanlar · Bugün · Son 7 gün · Son 30 gün · Son 1 yıl · Aralık seç…) · Renk (yalnız Vurgular ve Notlar) satırları; dokunulan satırın altında liste açılır; arama ve sıralamayla birlikte; "N / M kayıt"; süzgeç veya arama varken "Tümünü sil" gizli; "Bu bölüm" dışa aktarması süzülmüş kayıtları alır. Kartlar: **Not** — üstte soluk, tırnaklı ilgili cümle, altında not; **Vurgu** — solda vurgu renginde şerit, metin; **Yer imi** — bölüm adı; **Pasaj** — Araştır'dan kaydedilen alıntı, eşleşen kısım boyalı (K34). Altta cilt/sayfa ve tarih. Dokununca tam yere döner (vurgu/nota kaydırılır, pasaj boyalı açılır; geri Defterim'e döner). Kaynak metin veya sayfa değiştiyse kayıt korunur, "konum belirsiz" uyarısı. Dışa aktarma: *Bu bölüm* veya *Tüm Defterim*; metin / Markdown (K34).
- **Görünüm:** uygulama teması (açık, koyu, sepya, sistem), yazı ölçeği, cam efekti, hareket azaltma. Okuyucu ayarları burada değil, okuyucunun içinde.
- **Yedek ve geri yükleme:** kapsam seçimi, "Yedek al", "Geri yükle" (deneme gösterimiyle). Yıkıcı işlemden önce etki özeti ve ayrı onay.
- **Sistem:** sağlık özeti, gerçek uyarı sayısı; bölümler: Cihaz, Hatalar, İşlem kayıtları, Veritabanı sağlığı, Performans, Temizlik. v1.0 (K37): Sağlık · Cihaz · Veritabanı · Temizlik · Kayıtlar (hata ve işlemler tek listede); Performans sonra. Sorun kartı: sebep, kanıt, önerilen güvenli işlem → önizleme → onay → sonuç. Kayıtlar 14 gün veya 10 MiB ile sınırlı; kişisel metin içermez; gizlilikli dışa aktarma.
- **Hakkında:** sürüm, lisanslar (tüm bağımlılıklar, yazı tipleri, modeller), gizlilik.
