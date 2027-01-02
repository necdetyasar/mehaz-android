# Durum

- Tarih: 2 Ocak 2027
- Sürüm: **4.3.2 (128)** (K108: vurgu silme, bir anda kapanan klavye, sade ilk ekran, 60dp alt çubuk). APK: `c6f8c80`, CI 53322198798 başarılı, SHA-256 `d4ba9e2180aa556d25131c7c0dba24fc8371bfbd90496c9052644396e44fa330`. Telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
- Önceki: **4.3.1 (127)** (K107). APK: `718c3ee`, CI 53307329581 başarılı, SHA-256 `61d2aab113de0eaf6f3db0d3341d2a752173db7ca82bfe795a895d5f43abf3e7`. Kullanıcı kurdu, geri bildirimi K108'dir.
- Önceki: **4.3.0 (126)** (K106). APK: `4da17fe`, CI 53300743187 başarılı, SHA-256 `4f825874a931b8c6a6480e6a820a4a92c16e555bf0315e9f9ae6e0bff554b586`. Kullanıcı kurdu, geri bildirimi K107'dir. GitHub Releases'taki taslağı yayımlanmayacak.
- Önceki: **4.2.1 (125)** (K105). APK: `721ade6`, CI 52134655239 başarılı, SHA-256 `ca3c6b5fc35509b8e2e87160405b3148eff3deec41899dbbbef8d9b48989b301`.
- Daha eskileri git geçmişindedir (`git show 721ade6:STATUS.md`).
- Dal: yalnız `main` (K77).
- **Sıradaki:** 4.3.2 telefon denemesi. Yeni iş açılmadı.
- Cihaz: Xiaomi 14, Android 16, 12 GB RAM

## Açık kalanlar
- **4.3.2 telefonda denenmedi.** Ekranlar sunucuda çizilip görüldü; bulanık cam orada görünmez. Klavyenin kapanışı gerçek klavye istediği için sunucuda hiç denenemedi; Android 16 ve Compose kaynak koduna göre yazıldı, izlemenin kalktığı geçici denemeyle görüldü; olmazsa telefonun kendi kapatması çalışır.
- **Sağlayıcılar:** Claude, ChatGPT, DeepSeek ve Grok gerçek anahtarla denenmedi; istek biçimleri belgelerinden yazıldı. Fiyat ve model desenleri `assets/model/saglayicilar.json`'dadır, sağlayıcı değiştirirse güncellenir.
- **Devam sorusu** gerçek sağlayıcıyla denenmedi; birleştiremezse iki soruyu birlikte arar.
- **Telefon modeli telefonda denenmedi:** 5,1 GB'lık önerilen modelin 12 GB bellekte hızı bilinmiyor. Uygunluk denetimi tahmindir; asıl sınama inince yapılan deneme cümlesidir. Model bul listesi 02.01.2027'de canlı denendi: 21 model, hepsi ölçüye göre sığıyor; "Türkçe ve Arapça" bilgisi yükleyenin etiketidir.
- **Kitap deposu** uygulamanın koduyla sunucudan denendi: gerçek depodaki 29 kitap listelendi, indi, boyu tuttu, sayfalarına ayrıldı. Telefonda anahtar girildi, yazma yetkili olduğu için reddedildi; **Read** türünde anahtarla bağlanma ve telefondan indirme denenmedi.
- **Künyesi eksik kitaplar:** depodaki 12 kitabın müellifi belli değil; kullanıcı dosya adından ya da **Düzenle**'den tamamlar.
- **Aynı eser** eşlemesi ad ve müelliften tahmindir; kitap bilgilerinden düzeltilir.
- **Artık güvenlik riskleri** `docs/04_MIMARI/GUVENLIK.md` "Bilinen artık riskler" bölümündedir.
- **Sor kusursuz değildir** (`docs/07_KALITE/SOR_SINAVI.md`): alıntı gerçektir ama yapay zekâ onu yanlış anlayabilir.
- **Ücretsiz hak:** Sor'da bir soru yaklaşık 40 sayfa gönderir; dakikada birkaç sorudan fazlasında sağlayıcı bekletir. Ücretsiz iyileştirme günde en çok 4.000 sayfadır; milyonlarca sayfalık kütüphanede tamamlanmaz.
- **Tercüme** uzman denetiminden geçmedi.
- **Büyük kütüphane** sunucuda 8 milyon uydurma sayfayla ölçüldü; telefonda ölçülmedi.
- Şamile dosyaları sunucuda 47 gerçek kitapla denendi, biri "eksik ya da bozuk" çıktı (`2839`; örnek dosya yarım inmiş olabilir). Sayfa numarası düzensiz birkaç ciltte sayfa yerine sıra numarası kullanılır.
- Fotoğraf kitabında OCR önbelleği yok: Sürdür fotoğrafları baştan okur.
- İki sütunlu Arapça sayfada harekeli hata %5,9 (harfler %0,1). Metinli PDF'te kaydırılmış harekelerin bir kısmı komşu harfte, noktalı dolgu satırı metne ekleniyor.
- OCR hızı ve bellek telefonda ölçülmedi.

## Kullanıcıdan beklenenler
- v4.3.0 taslağını silmek; 4.3.2 beğenilince Actions › **Yayın** ile taslağını hazırlatıp **Publish release** demek. Yapay zekâ oturumu sürüm oluşturamaz, değiştiremez, yayımlayamaz.
- 4.3.2'yi kurup denemek; Hugging Face'te **Read** türünde anahtar oluşturup girmek; kitap yüklemesi bitince yükleme anahtarını silmek.
- İmza anahtarını iki ayrı yerde saklamak; **Yedekleme**'de otomatik yedek klasörünü seçmek.
- Google geliştirici kaydı (`imza/README.md`): sitenin verdiği kod parçası.
- Deponun gizliye alınması kullanıcıya aittir.

## Görev günlüğü
(Her görev sonunda: tarih · görev · yapılan · test sonucu · açık kalan · telefonda onay durumu. Önceki günlük git geçmişindedir: `git show 721ade6:STATUS.md`.)

### 02.01.2027 · 4.3.2 (K108) · 4.3.1 denemesinden düzeltmeler
- Kullanıcı: yedi ekran görüntüsüyle beş istek.
- Yapılan: vurgu silme, klavye, Araştır'ın ilk ekranı, alt çubuk (`PLAN.md` 12.6, `docs/08_KARARLAR.md` K108). Örnek sorular koduyla ve testiyle kaldırıldı. Şema, yedek biçimi ve izinler değişmedi.
- Test: sunucuda 550 test, 0 hata, 4 atlandı; lint ve assembleDebug geçti. Vurgu hatası tarayıcıda önce yinelendi, sonra düzeldiği görüldü; okuyucu denemesine altı madde eklendi, hepsi geçti. Araştır ve Defterim iki temada çizilip görüldü.
- Açık: telefonda denenmedi; klavye kapanışı yalnız telefonda görülebilir. Bağımsız denetçi çalıştırılmadı.

### 02.01.2027 · 4.3.1 (K107) · 4.3.0 denemesinden düzeltmeler
- Kullanıcı: "Evet, planı onaylıyorum, başla" (resimleri gördü).
- Yapılan: yedi madde (`PLAN.md` 12.5, `docs/08_KARARLAR.md` K107). Şema, yedek biçimi ve izinler değişmedi.
- Test: sunucuda 553 test, 0 hata, 4 atlandı; lint ve assembleDebug geçti; okuyucu denemesi tarayıcıda geçti. Ayarlar sayfaları üç temada, Kütüphane, Defterim ve Araştır kaydırılmış hâlde çizilip görüldü.
- Açık: telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.

### 02.01.2027 · 4.3.0 (K106) · Son sürüm
- Kullanıcı: "Planı ve tasarımı onaylıyorum, başla".
- Yapılan: sekiz adım (`PLAN.md` 12.4, `docs/08_KARARLAR.md` K106). Son adımda kullanılmayan kod, `docs/VIZYON.md` ve eski lisans satırları silindi; `DEVIR.md` yazıldı; güvenlik taraması yapıldı (depoda ve geçmişinde anahtar yok, dışa açık iki giriş, okuyucuda ağ kapalı).
- Test: sunucuda 553 test, 0 hata, 4 atlandı (gerçek anahtar ya da dosya isteyenler); lint ve assembleDebug geçti. Okuyucu denemesi (`araclar/birebir`, 41 madde) tarayıcıda geçti.
- Açık: telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
