# Durum

- Tarih: 26 Aralık 2026
- Sürüm: **4.2.1 (125)** (K105: alt çubuk örneğin ölçüsünde, gerçek kalın yazı). APK: `721ade6`, CI 52134655239 başarılı, SHA-256 `ca3c6b5fc35509b8e2e87160405b3148eff3deec41899dbbbef8d9b48989b301`. Alt çubuk sunucuda çizilip örnekle karşılaştırıldı; telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
- Önceki: **4.2.0 (124)** (K104: eski sorular, aynı eserin iki dili, cevabı paylaşma, güvenlik taraması, temizlik). APK: `0be70cf`, CI 52020056625 başarılı, SHA-256 `bcb46238a8bd06518c25c5e1ac9bbee8b6038124372da36afb40b229d9bd4785`. Telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
- Önceki: **4.1.2 (123)** (K103). APK: `9516649`, CI 52009471831 başarılı, SHA-256 `9a9beedcb0a3a2aec5c4a697cabc5867054ff407c4fe59117596aad98bbaade6`.
- Daha eskileri git geçmişindedir (`git show 9516649:STATUS.md`).
- Dal: yalnız `main` (K77).
- **Sıradaki:** 4.2.1 telefon denemesi.
- Cihaz: Xiaomi 14, Android 16, 12 GB RAM

## Açık kalanlar
- **4.2.0 telefonda denenmedi.** Aynı eser eşlemesi ad ve müelliften tahmindir; yanlış eş çıkabilir, kitap bilgilerinden düzeltilir.
- **Artık güvenlik riskleri** `docs/04_MIMARI/GUVENLIK.md` "Bilinen artık riskler" bölümündedir.
- **Telefon modeli denenmedi:** en belirsizi telefondaki model: 5,1 GB dosyanın 12 GB bellekte açılıp açılmayacağı ve hızı bilinmiyor; açılmazsa kendini Pasif yapar.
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
- 4.2.0'ı kurup denemek. Depo GitHub'da açıktır; gizliye almak kullanıcıya aittir. İsteğe bağlı: telefon modelini indirip eklemek.

## Görev günlüğü
(Her görev sonunda: tarih · görev · yapılan · test sonucu · açık kalan · telefonda onay durumu. 4.1.2'den önceki günlük git geçmişindedir: `git show 9516649:STATUS.md`.)

### 26.12.2026 · 4.2.0 (K104) · Eski sorular, güvenlik, temizlik
- Kullanıcı: "Planı ve soruları onaylıyorum, cevabı paylaşmayı da ekle, başla".
- Yapılan: şema v22 (`asked`, `book.same_work`); `SorGecmisi`, `AyniEser`, `SorPaylasimi`, `OrnekSorular`; ana ekranda (مأخذ), alt çubukta yazı. Güvenlik: kapanmayan etiketlerle takılan dosya kapatıldı (`BozukDosyaTest` buldu), yabancı yedeğin arama dizini okunmaz, GitHub eylemleri SHA'ya sabit. Kullanılmayan kod, sözlük dosyaları (1,6 MB), eski araştırma notları, artık işe yaramayan iki betik silindi; belgeler güncellendi.
- Test: sunucuda 512 test, 0 hata, 4 atlandı; lint ve assembleDebug geçti. Okuyucu denemesi (`araclar/birebir`) tarayıcıda geçti.
- Açık: ekranlar telefonda görülmedi. Bağımsız denetçi çalıştırılmadı.

### 26.12.2026 · 4.1.2 (K103) · Kopmayan bağlantı, yedek çeviri modeli, Mana
- Kullanıcı: "Evet, planı onaylıyorum, başla".
- Yapılan: istekler yeni bağlantıyla gider, koparsa yinelenir, ulaşılamayan sağlayıcıdan ötekine geçilir; Sor yapay zekâsız kalınca bulunan yerleri gösterir (4.1.1'deki boş ekranın sebebi bizim hatamızdı: yerler yanlış alana yazılıyordu); cevap cümleleri kendi kaynağının içinde; Bul'da dal başlığı hep görünür; seçilen yere Mana; telefondaki model (`TelefonModeli`, `ceviri.h`); Hazırlık → İyileştirme.
- Test: sunucuda 494 test, 0 hata, 4 atlandı; lint ve assembleDebug geçti. Okuyucu denemesi (`araclar/birebir`, 41 madde) tarayıcıda geçti. Model, uygulamanın llama.cpp sürümüyle sunucuda çalıştırıldı; aramaya faydası 33 soruda ölçüldü.
- Açık: telefonda denenmedi; modelin telefondaki hızı ve belleği ölçülmedi. Bağımsız denetçi çalıştırılmadı.
