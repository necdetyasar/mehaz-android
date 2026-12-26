# Durum

- Tarih: 26 Aralık 2026
- Sürüm: **4.0.1 (120)** (K100: tek APK; yardımcı uygulama kalktı, internet yalnız kitap indirme ve tercüme için). APK: `fa1ddcf`, CI 51928979608 başarılı, SHA-256 `d512ef320f63aac629a7571ab678e6a61da97cef834d22182868efc35da4a144`. Telefonda denenmedi. Bağımsız denetçi çalıştırılmadı.
- Ara sürüm: 4.0.0 (119) (K96–K99), iki APK: `adb46e9`, CI 51924767753. Yerine 4.0.1 geçti.
- Önceki sürüm: 3.8.0 (118) (K95). APK: `f9d5568`, CI 51846430752 başarılı, SHA-256 `75f0edd18522f22e57419a0dc216ad49e8dbaef377e9c6cabcad380fb040888c`. Telefonda kuruldu. Daha eskileri git geçmişindedir (`git show f9d5568:STATUS.md`).
- Dal: yalnız `main` (K77).
- **Sıradaki:** 4.0.1 telefon denemesi. Kullanıcı eski uygulamayı silip sıfırdan kuracak, eski veri taşınmayacak.
- Cihaz: Xiaomi 14, Android 16, 12 GB RAM

## Açık kalanlar
- **4.0.1 telefonda denenmedi:** kitap indirme, tercüme, Sor'un süresi (çeviri, bölüm seçimi ve Eleyici art arda çalışır), ısınma ve grafik çipi bilinmiyor.
- **Sor kusursuz değildir** (`docs/07_KALITE/SOR_SINAVI.md`): günlük dille sorulan her dört beş sorudan birinde doğru yer ilk sıralarda çıkmaz; konu dışı bir soru sınırı geçebilir.
- **Tercüme** uzman denetiminden geçmedi. Ücretsiz haklar sağlayıcının elindedir, azalabilir; yoğunlukta sıradaki modele geçilir.
- **Büyük kütüphane** sunucuda 8 milyon uydurma sayfayla ölçüldü; telefonda ölçülmedi. Anlam taraması büyük kütüphanede günler sürebilir; Bul taramasız çalışır.
- **Hazır anlam dizini** (taramadan kurtaran) yapılmadı: dağıtılan hazır dizin yok.
- Şamile dosyaları sunucuda 47 gerçek kitapla denendi, biri "eksik ya da bozuk" çıktı (`2839`; örnek dosya yarım inmiş olabilir). Sayfa numarası düzensiz birkaç ciltte sayfa yerine sıra numarası kullanılır.
- Dil modelinin grafik çipindeki hızı ve yazısının düzgünlüğü (Adreno 750'de bozuk yazı bildirilmiş) bilinmiyor; bozuksa işlemciye döner.
- Fotoğraf kitabında OCR önbelleği yok: Sürdür fotoğrafları baştan okur.
- İki sütunlu Arapça sayfada harekeli hata %5,9 (harfler %0,1). Metinli PDF'te kaydırılmış harekelerin bir kısmı komşu harfte, noktalı dolgu satırı metne ekleniyor.
- OCR hızı ve bellek telefonda ölçülmedi.

## Kullanıcıdan beklenenler
- 4.0.1'i kurup denemek (tek APK), üç modeli eklemek, tercüme anahtarını uygulamaya girmek.

## Görev günlüğü
(Her görev sonunda: tarih · görev · yapılan · test sonucu · açık kalan · telefonda onay durumu. 3.8.0'dan önceki günlük git geçmişindedir: `git show f9d5568:STATUS.md`.)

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
