# Okuyucunun Android’e uyarlanması
## Karar
Okuyucu, uygulama içine gömülü HTML/CSS/JS’in **WebView** içinde çalışmasıdır. Diğer ekranlar Jetpack Compose’dur. Sebep: birebir aynılık; metin seçimi, vurgu, RTL, heceleme ve zengin içerik Compose ile yeniden yazılırsa aynı olmaz.

## Güvenlik (zorunlu)
- Dosyalar APK içinden `WebViewAssetLoader` (`https://appassets.androidplatform.net/`) ile sunulur. INTERNET izni yok; `blockNetworkLoads` açık; dosya ve içerik erişimi kapalı.
- Köprü `WebViewCompat.addWebMessageListener`, yalnız bu köken. `addJavascriptInterface` kullanılmaz. Her mesaj doğrulanır.
- CSP: `default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; font-src 'self'; img-src data:; connect-src 'none'`.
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

## Yazı tipleri
`referans/okuyucu/fonts/` dosyaları referanstan çıkarılmış **alt kümelerdir** (ör. Google Sans Flex’te ḥ ṣ ʿ harfleri yok). Uygulamaya aynı ailelerin tam resmî dosyaları OFL lisans metniyle eklenir; indirilemiyorsa alt kümeler geçici kullanılır ve STATUS.md’ye yazılır. Arapça kitaplar Amiri Quran, zengin içerikteki Arapça Amiri kullanır (referanstaki gibi).

## Telefonda sınanacaklar
Cam bulanıklığı, seçim ve vurgu, Arapça sayfa, 5.285 sayfalık kitapta içindekiler ve kaydırıcı, döndürme, uygulama kapanıp açılınca konum.
