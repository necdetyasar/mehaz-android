# Okuyucunun Android’e uyarlanması
## Karar
Okuyucu, uygulama içine gömülü HTML/CSS/JS’in **WebView** içinde çalışmasıdır. Diğer ekranlar Jetpack Compose’dur. Sebep: birebir aynılık; metin seçimi, vurgu, RTL, heceleme ve zengin içerik Compose ile yeniden yazılırsa aynı olmaz.

## Güvenlik (zorunlu)
- Dosyalar APK içinden `WebViewAssetLoader` (`https://appassets.androidplatform.net/`) ile sunulur. INTERNET izni yok; `blockNetworkLoads` açık; dosya ve içerik erişimi kapalı.
- Köprü `WebViewCompat.addWebMessageListener`, yalnız bu köken. `addJavascriptInterface` kullanılmaz. Her mesaj doğrulanır.
- CSP: `default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; font-src 'self'; img-src data:; connect-src 'none'`.
- Klavye: WebView `onCreateInputConnection`'da `IME_FLAG_NO_PERSONALIZED_LEARNING` ekler (kitap içi aramada yazılan klavyenin sözlüğüne girmez; K53).
- Başka adrese gezinme engellenir. Kitap HTML’i `KITAP_BICIMI.md` temizliğinden geçer.

## Referans koddan değişecekler (yalnız bunlar)
1. Kütüphane, arama, işaretler ekranları ve alt sekmeler çıkarılır; okuyucu, paneller, seçim çubuğu ve bildirim kalır.
2. Sayfa ve içindekiler verisi köprüden gelir (sayfa başına istek; komşu sayfalar önbellekte).
3. `localStorage` kalkar; ayar, konum, yer imi, vurgu ve not veritabanındadır.
4. Geri ve “kitapta ara” düğmeleri uygulamaya mesaj yollar. `history/popstate` kalkar. Android geri tuşu okuyucuya `navBack` olarak iletilir, okuyucu `ack` ile alındığını bildirir ve kararı kendisi verir (K28: panel → önceki sayfa / kitap kapağı → kapakta ikinci basışta çık). Okuyucu cevap vermezse üçüncü basışta uygulama yine kapatır. (Referansta panel kapatılınca geçmişte fazladan kayıt kalıyor.) Kitap kapağı (K28), panel tutamacı + solda ✕ + aşağı kaydırma (K29) ve "varsayılanlara döndür" (K30) Me'haz eklemeleridir; JS kısmı uyarlama betiğinde "K28–K30" başlığı altında, CSS kısmı `reader.css` sonunda "Me'haz K28/K29" yorumlarıyla elle eklidir.
5. “Ekran açık kalsın”: `FLAG_KEEP_SCREEN_ON`, yalnız okuyucu açıkken.
6. Kopyalama uygulama panosuyla; sıfırlama onayı uygulama penceresiyle (WebView’de `confirm()` ayarlanmazsa çalışmaz).
7. **Dokunma hatası:** referansta seçim çubuğu `touchstart` olayını engellediği için dokunmatik taklidinde düğmeler tepki vermiyor. Çözüm (taklitte doğrulandı, telefonda da sınanmalı):
   `selbar.addEventListener('touchend',e=>{e.preventDefault();e.target.closest('button')?.click()},{passive:false});`
8. Sayfa veya kitap değişince seçim çubuğu kapanır.
9. Android’in kendi metin seçim menüsü bastırılır; seçim tutamakları çalışmaya devam eder.
10. `env(safe-area-inset-*)` değerine güvenilmez; üst/alt boşluk uygulamadan `--sa-t`, `--sa-b` olarak verilir.
11. `textZoom=100`; yazı boyutu okuyucu ayarından gelir.
12. `DecompressionStream` kullanılmaz; açma işlemi Kotlin tarafındadır.
13. Sistem çubuklarının rengi okuyucu temasına uyar.
14. Araştır'dan açılış (Görev 3.2, K31): açılış mesajındaki `open.q` (uygulamada denetlenmiş normalize terimler) ile eşleşmeler boyanır, "k / n" görünür; geri önce bulunan sayfaya, o sayfada uygulamaya döner. Boyama düzenli ifadesi uygulamanın normalizasyonu kadar geniştir (aksanlı Latin harfleri, bütün birleşik işaretler, Arap/Farsça rakamlar). "Kitapta ara" Araştır'ı o kitapla açar (bekleyen kayıt önce gönderilir). 0 numaralı sayfa da açılabilir. Hepsi `araclar/okuyucu_uyarla.py` içinde.
15. Defterim'den açılış (Görev 4.1, K34): `open.df` ile sayfa açılır; geri o sayfada Defterim'e döner (başka sayfaya geçildiyse önce o sayfaya). `open.hl` (uygulamada denetlenmiş vurgu kimliği) varsa sayfa vurguya kaydırılır ve vurgu kısa süre çerçevelenir (hareket azaltmada çerçevesiz); vurgu sayfada yoksa "Vurgu bu sayfada bulunamadı (konum belirsiz)." bildirilir. Pasaj, kaydedildiği arama terimleriyle 14. maddedeki gibi boyalı açılır. Hepsi `araclar/okuyucu_uyarla.py` içinde.
16. Kapak ve kitapta ara (1.7.0, K45): kapak Kütüphane kapağıyla aynı dildedir (ilim dalı renginde cilt, altın çift çerçeve ve süs); eser adı, Arapça adı, müellif, cilt ve sayfa sayısı kapağın içindedir, altta tekrar yazılmaz. Renk ve cilt açılış mesajında `cover` ({bg:"#RRGGBB", vol}) ile gelir. Altında düz, gölgesiz iki düğme: "Kaldığın yerden devam et" (kapak renginde dolu) ve "Baştan oku" (çerçeveli); kayıtlı yer yoksa tek düğme "Okumaya başla". **Kitapta ara** artık Araştır'a gitmez: okuyucunun içinde tam boy panel (arama kutusu, Tam ifade · Tüm kelimeler); okuyucu `{t:'find',bk,q,kip,after}` gönderir, uygulama aramayı kendi dizininde yalnız bu kitapta yapar ve 30'ar sonuç döner (sayfa no, bölüm, kesit, eşleşme aralıkları; "Devamı"). Sonuca dokununca sayfa eşleşmeleri boyalı açılır (k / n); geri sonuç listesine döner. Kesit ve sayfa numarası veritabanındaki kitap metninden gelir. JS `araclar/okuyucu_uyarla.py` "1.7.0" bölümünde, CSS `reader.css` sonunda "Me'haz 1.7.0" yorumlarıyla.
17. Seçimde Mana (1.24.0, K66): seçim Arapça harf taşıyorsa seçim çubuğunun sonunda yazılı **Mana** düğmesi görünür. Basınca okuyucu `{t:'mana',bk,n,text}` gönderir (en çok 600 harf; fazlası okuyucuda uyarılır); uygulama mesajı denetler (kimlik, tamsayı sayfa, 1–600 harf, Arapça harf) ve sonucu okuyucunun üstünde, alttan açılan uygulama panelinde gösterir ("Mim tercümesi · kaynak değil"; kaydedilmez; geri tuşu paneli kapatır). JS `araclar/okuyucu_uyarla.py` "M17" bölümünde, CSS `reader.css` içinde "Me'haz 1.24.0" yorumuyla. **K70 ile kaldırıldı** (uyarlama betiğinden de çıkarıldı, 2.6.0). 3.2.0'da madde 22 ile yeniden yapıldı.
18. OCR'lı sayfa ve özgün sayfa (2.6.0, K75): sayfa verisinin üçüncü öğesi `{"o":1|2,"g":güven}` ise sayfanın üstünde "OCR – kontrol edilmedi · güven %N" (onaylıysa "OCR · kontrol edildi") şeridi; `features.orig` doğruysa **Özgün sayfa**, her zaman **Kontrol et / Düzelt** düğmesi (`{t:'orig'|'fix',bk,n}`). Öbür sayfalarda `features.orig` varsa sayfa numarasının yanında **Özgün sayfa**. Uygulama düzeltmeden sonra `{t:'reload'}` yollar, okuyucu önbelleği boşaltıp sayfayı yeniden ister. Değerler sıkı denetlenir (`ex.o===1|2`, `ex.g` sayı). CSS: `reader.css` sonundaki "Paket B" bölümü. `araclar/okuyucu_uyarla.py` referanstan birebir aynı `reader.js`'i üretir (M18).
19. İçindekiler'de kullanıcı başlığı (3.0.0, K76): seçim çubuğunda **Başlık olarak ekle** (`{t:'toc',op:'add',bk,n,title}`). İçindekiler panelinde **Düzenle**: kullanıcı başlığı yeniden adlandırılır (`op:'ren',k`) ya da silinir (`op:'del',k`), otomatik başlık gizlenir (`op:'hide',n,title`), **Gizlenen başlıkları geri getir** (`op:'unhide'`). Uygulama yanıtında güncel `toc` döner; kullanıcı başlığının 4. öğesi `"u:<kimlik>"`. İçindekiler boşsa panel ipucuyla açılır (eskiden "içindekiler yok" bildirimi). CSS: `reader.css` sonundaki "3.0.0 İçindekiler" bölümü. `araclar/okuyucu_uyarla.py` M19.
20. OCR notu kopyada ve özgün dosya yok notu (3.0.0, K76, 11.6): kontrol edilmemiş OCR sayfasından kopyalanan metnin sonuna "OCR – kontrol edilmedi" eklenir (kaynakla kopyalamada kaynak satırının sonunda, değilse ayrı satırda; sayfa kontrol edilince eklenmez). PDF kitabının özgün dosyası cihazda yoksa (`features.origNone`) OCR şeridinde "Özgün dosya yok · aynı dosya yeniden eklenince bağlanır" yazar (3.0.3: fotoğraf kitabı da).
21. Kaynağıyla paylaş (3.0.3, K80): seçim çubuğunun sonunda paylaş düğmesi. Okuyucu `{t:'share',text}` gönderir (seçilen metin, yeni satırda kaynak; OCR notu dahil; kopyalamadaki "kaynak ekle" ayarına bakmaz); uygulama boyutu denetler ve Android'in paylaşma penceresini açar.
22. Seçimde Mana (3.2.0, K82): seçim Arapça harf taşıyorsa seçim çubuğunun başında yazılı **Mana** düğmesi görünür (dar ekranda öbür düğmeler hafif daralır). Okuyucu `{t:'mana',bk,n,text}` gönderir (en çok 400 Arapça harf, fazlasında okuyucu uyarır); uygulama kimlik, sayfa, uzunluk (4000 karakter) ve Arapça harfi denetler, kartı okuyucunun üstünde alttan açar. Geri tuşu önce kartı kapatır. JS `araclar/okuyucu_uyarla.py` "M22", CSS `reader.css` "3.2.0 (M22)".
23. Renk ve boya (3.2.1, K83): `{t:'theme',dark,name}` tema adını da taşır, Mana kartı okuyucunun rengini alır. Paneldeki asıl düğme ve seçili hap kitabın kapak rengindedir ("Okumaya başla" gibi düz). Sor'dan açılan yerin beşer kelimelik eşleşmeleri tek boya olur. Üst sistem çubuğunun arkası sayfa rengindedir. JS "M23", CSS "3.2.1 (K83, M23)".

## Yazı tipleri
`referans/okuyucu/fonts/` dosyaları referanstan çıkarılmış **alt kümelerdir** (ör. Google Sans Flex’te ḥ ṣ ʿ harfleri yok). Uygulamaya aynı ailelerin tam resmî dosyaları OFL lisans metniyle eklenir; indirilemiyorsa alt kümeler geçici kullanılır ve STATUS.md’ye yazılır. Arapça kitaplar Amiri Quran, zengin içerikteki Arapça Amiri kullanır (referanstaki gibi).

## Telefonda sınanacaklar
Cam bulanıklığı, seçim ve vurgu, Arapça sayfa, 5.285 sayfalık kitapta içindekiler ve kaydırıcı, döndürme, uygulama kapanıp açılınca konum.

## Sesli okuma köprüsü (3.6.0, K93)
- Okuyucu → uygulama: `{t:'say', bk, s, first, last, parts:[[sayfa sırası, paragraf, metin, atlanacak cümle]]}` ve `{t:'hush'}`. Metni ekrandaki parçalardan okuyucu verir (`expand()` HTML bloklarını böldüğü için paragraf sırasını yalnız o bilir); dipnot numaraları çıkarılır.
- Uygulama → okuyucu: `{t:'say', s, pi, b, c, k}` cümle hoparlörden çıkmaya başlayınca; `{…, none:true}` gelen sayfada okunacak Türkçe yok; `{…, end:true|false}` kitap bitti ya da kesildi. `s` eski okumadır → yok sayılır.
- Neyin okunacağına `KitapMetni` karar verir (Arapça atlanır, kısaltma açılır). Okunan sayfa başlayınca sıradaki sayfa gönderilir.
- `features.listen` yoksa ya da kitap Arapçaysa düğme görünmez.
