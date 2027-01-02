# Okuyucu şartnamesi (birebir)
**Tek doğru kaynak çalışan koddur:** `referans/okuyucu/` (`reader.js`, `reader.css`, `demo.html`, `ekran/`). Bu belge onu özetler; çelişkide kod geçerlidir. Android’e uyarlarken yapılacak zorunlu değişiklikler `ANDROID_UYARLAMA.md` içindedir; onların dışında görünüm ve davranış değiştirilmez, özellik eklenmez veya çıkarılmaz.

## Yerleşim
- Üst yüzen cam çubuk (kenardan 10px, üstten 8px, köşe 22px): geri · başlık + bölüm adı · kitapta ara · içindekiler · yer imi · aA. Düğmeler 42px.
- Alt yüzen cam çubuk: önceki · sayfa kaydırıcısı · “sayfa / son” (dokununca sayfaya git) · sonraki.
- Metin: ortalı, en fazla 40rem (Arapça 44rem); sayfa sonunda önceki/sonraki düğmeleri ve “— n —”.
- Paneller alttan açılır (köşe 28px, en fazla %70 yükseklik; içindekiler tam boy). 760px üstünde panel 560px genişliktedir.

## Okuma ayarları (sıra, aralık, varsayılan)
| Ayar | Değerler | Varsayılan |
|---|---|---|
| Canlı önizleme | Türkçe cümle + Arapça besmele | – |
| Tema | Otomatik, Kâğıt, Sepya, Gece, Siyah | Otomatik |
| Türkçe yazı boyutu | 14–30 px | 18 |
| Arapça yazı boyutu | 20–48 px | 28 |
| Satır aralığı | 1.30–2.40, adım 0.05 (Arapçada +0.4) | 1.75 |
| Yazı kalınlığı | 300–600, adım 25 | 400 |
| Kenar boşluğu | Dar 14 / Orta 24 / Geniş 38 px | Orta |
| Hizalama | İki yana / Sola-Sağa | Sola-Sağa |
| Kaydırarak sayfa geç | aç/kapat | açık |
| Kaydırma yönünü ters çevir | aç/kapat | kapalı |
| Kopyalarken kaynak ekle | aç/kapat | açık |
| Ekran açık kalsın | aç/kapat | kapalı |
| Tüm verileri sıfırla | yer imi, vurgu, not, ayar; onay ister | – |

Tema renkleri `reader.css` içindeki `[data-theme=…]` değerleridir. Okuyucu kendi mavi vurgu rengini korur; uygulamanın yeşil-altın teması okuyucuya uygulanmaz.

## Davranışlar
- Kitap kapağı (K28): kayıtlı yeri olmayan kitap kapakla açılır; kapakta "Kaldığın yerden devam et", "Baştan oku" ve İçindekiler (1–2. düzey) vardır.
- Geri tuşu (K28): panel açıksa kapatır; İçindekiler'den atlandıysa veya ilk sayfadaysa kapağa döner; diğer sayfalarda önceki sayfaya gider; kapakta 2 saniye içinde ikinci geri okuyucudan çıkar. Üstteki ← hemen çıkar.
- Paneller (K29): geri, dışına dokunma, tutamaçtan/başlıktan aşağı kaydırma veya sol üstteki ✕ ile kapanır.
- Okuma ayarları (K30): "Okuma ayarlarını varsayılanlara döndür" yalnız ayarları döndürür.
- Boş yere dokunmak çubukları gizler/gösterir. Metin seçiliyken veya vurguya dokunurken gizlemez.
- Kaydırma: 12px sonra yön kilitlenir (yatay: |x| > 1.5|y|). 70px üstü veya hızlı 35px sayfa çevirir. Sayfa parmağı yarı hızda izler. Çıkış 130ms, giriş 190ms, 46px kayma; ilk/son sayfada küçük esneme. Hareket azaltma açıksa animasyon yok.
- Arapça kitapta alt çubuk, kaydırıcı, oklar ve kaydırma yönü sağdan soladır.
- Kaydırıcı sürüklenirken yalnız numara değişir, bırakınca sayfa açılır.
- Son okunan sayfa her açılışta kaydedilir.
- Yer imi sayfa başınadır; ekle/kaldır bildirimi çıkar.
- Seçim çubuğu: sarı, yeşil, pembe, not, başlık, kopyala, paylaş; Arapça seçimde Mana (K103). Vurgu tek paragraf içindedir. Not, sarı vurgu oluşturup not panelini açar.
- Vurguya dokununca: çöp kutusu, üç renk, not; nottan alıntı, renk, not, Sil, Kaydet penceresi.
- Bir yer tek vurgu taşır (K108): aynı renk birleşir, başka renk eskisini keser, not kaybolmaz. Sil o yerin bütün boyasını kaldırır. Renkli yer seçilince çubuğun başında çöp kutusu çıkar ve yalnız seçilen yerin boyasını kaldırır.
- Kaynaklı kopya: `— Kitap adı, s. N`; yazı arşivlerinde sayfa yerine yazı başlığı. Sistem kopyalamasında da eklenir.
- İçindekiler: bulunulan başlık vurgulu ve görünür; üst başlıkları açık (Türkçe kitaplarda 1. düzey hep açık); başlıklarda arama en çok 250 sonuç.
- Dipnot numarasına dokununca dipnot paneli; “İlgili yazılar” bağlantıları o yazıyı açar.
- Kitapta ara: arama ekranı yalnız o kitapla açılır. Sonuçtan gelince eşleşmeler boyanır, altta “k / n” ve yukarı/aşağı çıkar; sayfa çevirince boyama kalkar.

## Okuyucunun dışındaki referans davranışlar (yerel Compose ekranlarına taşınır)
- Kütüphane: “Kaldığın yerden devam et” kartı; her kitapta sayfa sayısı, son sayfa ve yüzde çubuğu.
- Arama (uygulamada Araştır sekmesinin **Lafız** türü): “Tam ifade” / “Tüm kelimeler (sırasız)”, kitap kapsamı seçimi, ilk dizin hazırlığında ilerleme, kitaba göre gruplu sonuç ve geçiş sayısı. İlk gösterim eser başına üç sonuçtur, sonra 20’şer (`docs/05_ARAMA_SOR/ARAMA.md`).
- İşaretler: Yer imleri / Vurgular sekmeleri, nota gitme ve silme (uygulamada Defterim).
