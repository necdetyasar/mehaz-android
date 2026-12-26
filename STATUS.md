# Durum

- Tarih: 26 Aralık 2026
- Sürüm: **4.1.2 (123)** (K103: kopmayan bağlantı, Sor boş kalmaz, telefondaki yedek çeviri modeli, Mana). APK: `9516649`, CI 52009471831 başarılı, SHA-256 `9a9beedcb0a3a2aec5c4a697cabc5867054ff407c4fe59117596aad98bbaade6`. Telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
- Önceki: **4.1.1 (122)** (K102: sağlayıcılar arası kendiliğinden geçiş). APK: `ccf09ac`, CI 51996427474 başarılı, SHA-256 `c411c34570cca56e621fe2ce6e08fb44bb69c3a51db7ff3ad2b80dc3f904a5e8`. Telefonda kuruldu, iki anahtar çalıştı; Sor'da "İnternet yok" ve boş ekran görüldü. Bağımsız denetçi çalıştırılmadı.
- Önceki: **4.1.0 (121)** (K101: kaynaklı cevap, satır altı kırık mana, telefonda dil modeli yok). APK: `adb76a0`, CI 51960584448 başarılı, SHA-256 `b92ed178d50ed8d30e498d324620a785818e37826c56ac6a480c6292856f960a`. Telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
- Önceki sürüm: 4.0.1 (120) (K100). APK: `fa1ddcf`, CI 51928979608 başarılı, SHA-256 `d512ef320f63aac629a7571ab678e6a61da97cef834d22182868efc35da4a144`. Telefonda kuruldu. Daha eskileri git geçmişindedir (`git show fa1ddcf:STATUS.md`).
- Dal: yalnız `main` (K77).
- **Sıradaki:** 4.1.2 telefon denemesi.
- Cihaz: Xiaomi 14, Android 16, 12 GB RAM

## Açık kalanlar
- **4.1.2 telefonda denenmedi.** En belirsizi telefondaki model: 5,1 GB dosyanın 12 GB bellekte açılıp açılmayacağı ve hızı bilinmiyor; açılmazsa kendini Pasif yapar.
- **"İnternet yok" yazısının sebebi kanıtlanmadı:** en olası sebep kopmuş eski bağlantının yeniden kullanılması; düzeltme buna göre yapıldı, telefonda doğrulanmalı.
- **Sor kusursuz değildir** (`docs/07_KALITE/SOR_SINAVI.md`): alıntı gerçektir ama yapay zekâ onu yanlış anlayabilir; sınavda böyle cümleler görüldü.
- **Ücretsiz hak:** Sor'da bir soru yaklaşık 40 sayfa gönderir; dakikada birkaç sorudan fazlasında sağlayıcı bekletir. Hazırlık günde en çok 4.000 sayfadır; milyonlarca sayfalık kütüphanede tamamlanmaz, Sor hazırlanmamış kitapta daha az isabetlidir.
- **Tercüme** uzman denetiminden geçmedi. Ücretsiz haklar sağlayıcının elindedir, azalabilir; yoğunlukta sıradaki modele geçilir.
- **Büyük kütüphane** sunucuda 8 milyon uydurma sayfayla ölçüldü; telefonda ölçülmedi.
- Şamile dosyaları sunucuda 47 gerçek kitapla denendi, biri "eksik ya da bozuk" çıktı (`2839`; örnek dosya yarım inmiş olabilir). Sayfa numarası düzensiz birkaç ciltte sayfa yerine sıra numarası kullanılır.
- Fotoğraf kitabında OCR önbelleği yok: Sürdür fotoğrafları baştan okur.
- İki sütunlu Arapça sayfada harekeli hata %5,9 (harfler %0,1). Metinli PDF'te kaydırılmış harekelerin bir kısmı komşu harfte, noktalı dolgu satırı metne ekleniyor.
- OCR hızı ve bellek telefonda ölçülmedi.
- **OpenRouter ücretsiz modelleri** çoğu zaman yoğundur; yedektir, Gemini'nin yerini tutmaz. Hazırlık yalnız Gemini'yle yapılır.

## Kullanıcıdan beklenenler
- 4.1.2'yi kurup denemek. İsteğe bağlı: telefon modelini indirip eklemek.

## Görev günlüğü
(Her görev sonunda: tarih · görev · yapılan · test sonucu · açık kalan · telefonda onay durumu. 3.8.0'dan önceki günlük git geçmişindedir: `git show f9d5568:STATUS.md`.)

### 26.12.2026 · 4.1.2 (K103) · Kopmayan bağlantı, yedek çeviri modeli, Mana
- Kullanıcı: "Evet, planı onaylıyorum, başla".
- Yapılan: istekler yeni bağlantıyla gider, koparsa yinelenir, ulaşılamayan sağlayıcıdan ötekine geçilir; Sor yapay zekâsız kalınca bulunan yerleri gösterir (4.1.1'deki boş ekranın sebebi bizim hatamızdı: yerler yanlış alana yazılıyordu); cevap cümleleri kendi kaynağının içinde; Bul'da dal başlığı hep görünür; seçilen yere Mana; telefondaki model (`TelefonModeli`, `ceviri.h`); Hazırlık → İyileştirme.
- Test: sunucuda 494 test, 0 hata, 4 atlandı; lint ve assembleDebug geçti. Okuyucu denemesi (`araclar/birebir`, 41 madde) tarayıcıda geçti. Model, uygulamanın llama.cpp sürümüyle sunucuda çalıştırıldı; aramaya faydası 33 soruda ölçüldü.
- Açık: telefonda denenmedi; modelin telefondaki hızı ve belleği ölçülmedi. Bağımsız denetçi çalıştırılmadı.

### 26.12.2026 · 4.1.1 (K102) · Kendiliğinden geçiş
- Yapılan: seçili sağlayıcı bitince anahtarı girilmiş ötekine geçiş; OpenRouter hazır ücretsiz modelleri; Dene gerçek cevap ister; cevap yazmadan bağlantıyı açık tutan sunucu 90 saniyede kesilir. Model sırası gerçek anahtarla denenerek seçildi (`docs/05_ARAMA_SOR/TERCUME.md`).
- Test: sunucuda 486 test, 0 hata, 4 atlandı; lint ve assembleDebug geçti. OpenRouter istekleri sunucudan betikle denendi; uygulamanın kendisi telefonda denenmedi.

### 26.12.2026 · 4.1.0 (K101) · Kaynaklı cevap
- Kullanıcı: "Bu planı onaylıyorum"; soru gidebilir, notlar gitmez, cevap yalnız kitaplıktan.
- Yapılan: `app/yz` (ortak yapay zekâ yolu), `app/sor` (`SorServisi`, `SorIstemi`, `Hazirlayici`), `core/database/arama` (`SorArama`, `Hazirlik`, `Alinti`), şema v21; kitap kartlı sonuçlar; satır altı kırık mana; Araştır'daki Tercüme kipi, telefondaki Dil, Anlam ve Eleyici modelleri, LiteRT-LM ve sqlite-vec kalktı; arama bildirimi Ayarlar › Arama'yı açar.
- Test: sunucuda birim testleri (479 test, 0 hata, 4 atlandı) ve lint (0 hata) geçti. Sor sınavı: 260 soruda doğru sayfa ilk 30'da 251; cevap sınavının son turu 48 soruda kaldı (günlük hak bitti), ondan sonra yönergeye eklenen iki kural ölçülmedi (`docs/07_KALITE/SOR_SINAVI.md`). Kırık mana üç gerçek paragrafta denendi. Okuyucudaki tercüme sunucuda tarayıcıyla denendi.
- Açık: telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.

### 26.12.2026 · 4.0.1 (K100) · Tek APK
- Kullanıcı: "Evet, tek APK yap".
- Yapılan: `:yardimci` ve `:core:ag` silindi; ağ işi `app/.../ag/Ag.kt`'de; INTERNET izni Me'haz'da; `AgTest` ve `araclar/izin_denetle.sh`; WebView kullanım bilgisi kapalı.
- Test: sunucuda birim testleri (506 test, 0 hata, 3 atlandı) ve lint geçti. `Ag.kt` ile sunucudan iki gerçek Şamile kitabı indi, Gemini'den cevap alındı.
- Açık: telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.

### 26.12.2026 · 4.0.0 (K96–K99) · Üç kip, yeni Sor, Tercüme, yardımcı uygulama
- Kullanıcı: "Planı onaylıyorum başla"; hepsi bir arada, tek APK teslimi.
- Yapılan: Mim ve parçaları koddan, şemadan (v20), izinlerden ve kitaplıklardan silindi; `:core:ag`, `:yardimci`; `TercumeServisi`, `KirikMana`; `SorAramasi` ve `EleyiciKurali` yeniden; Şamile doğrudan indirme, Kaldır / Geri yükle, klasör, tek kapak, İçindekiler temizliği.
- Test: sunucuda bütün modüllerin birim testleri (502 test, 0 hata, 3 atlandı) ve lint (0 hata) geçti, iki APK derlendi. Sor sınavı: günlük dille 36 soruda doğru yer ilk 10'da 29 (`docs/07_KALITE/SOR_SINAVI.md`). `:yardimci` için ayrı test yok.
- Açık: telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
