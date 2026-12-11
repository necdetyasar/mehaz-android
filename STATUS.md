# Durum

- Tarih: 10 Aralık 2026
- Paket: MEHAZ_NIHAI_PAKET_v3 (Me'haz + Hıfz/Nida birleşik plan)
- Kod: Görev 3.1 — arama normalizasyonu ve lafız dizini (arka planda); önceki: `:app` + `:core:designsystem` + `:core:database`; okuyucu (WebView) `library.db`'deki gerçek kitapları açar; Kütüphane rafları gerçek kitaplarla; kitap bilgisi düzenleme. Araştır hâlâ "Örnek" etiketli veriyle; Defterim 0.9.1'den beri gerçek yer imi, vurgu ve notları gösterir.
- Sıradaki: **Görev 3.2** (yeni sohbette `/gorev 3.2`).
- Son onaylanan görev: 3.1 (11.12.2026, telefonda: dizin hazır 10.644 sayfa; 3 sayfa kitapta aranamaz işaretli olduğu için sayılmaz. Dizinleme sırasında kapatıp açma ve kitap okuma telefonda denenmedi; kaldığı yerden sürme birim testle doğrulandı)
- Cihaz: Xiaomi 14, Android 16, 12 GB RAM (minSdk 35 uyumlu; 10.12.2026 teyit)

## Kullanıcıdan beklenenler (ilgili görev gelince)
- İmza anahtarı için GitHub Secrets kurulumu (Görev 0.2'de adım adım anlatılır).
- `Kütüphane.html` (Görev 2.2'de telefonda içe aktarılır, depoya konmaz).
- Kur'an metni (Tanzil) ve tilavet sesleri (Görev 5.1–5.2).
- Hocanın hafızlık düzeni: günlük süre, mevcut ezber, yöntem (Görev 5.3).

## Görev günlüğü
(Her görev sonunda: tarih · görev · yapılan · test sonucu · açık kalan · telefonda onay durumu)

### 10.12.2026 · Görev 0.1 · Boş uygulama ve otomatik APK
- Yapılan: Gradle 8.14.3 wrapper, Kotlin DSL ve version catalog; AGP 8.13.0, Kotlin 2.2.21, Compose BOM 2025.09.00 (sürümler sabit, lisanslar `docs/09_KAYNAKLAR.md`). Yalnız `:app`; `tr.mehaz.app`, minSdk 35, compile/target 36, ABI arm64-v8a + x86_64. Ekranda "Me'haz" ve "Sürüm 0.1.0 (1)". `allowBackup="false"`, bulut yedeği/aktarım kapalı. INTERNET izni manifestte `tools:node="remove"` ile engelli.
- CI (`.github/workflows/android.yml`): her gönderimde derleme, birim test, lint; APK'da ve birleştirilmiş manifestte INTERNET izni varsa başarısız; debug APK + SHA-256 `mehaz-debug-apk` adıyla indirilebilir.
- Bu ortamda derleme: **çalışmıyor.** Bulut oturumunda Android SDK yok, `dl.google.com` ve `maven.google.com` ağ kuralıyla kapalı (AGP indirilemedi: `could not resolve plugin artifact 'com.android.application...'`). Derleme ve APK'nın tek kaynağı GitHub Actions.
- Test: GitHub Actions çalışması 48635928843 başarılı (commit e517749): `assembleDebug`, `testDebugUnitTest` (AppInfoTest, 2 test), `lintDebug` (hata yok) ve INTERNET kontrolü (APK izinlerinde yok) geçti. APK SHA-256: `72041e76ce071f880f30a53dcb25fd16991646cd7fbfaeb2cce4d5f16b2dc66b`. Telefonda henüz denenmedi. Not: `actions/setup-java@v4` için "eski sürüm" uyarısı var, işi etkilemiyor.
- Açık kalan: uygulama simgesi ve tema Görev 1.1'de (şimdilik varsayılan simge). İmza Görev 0.2'de; debug APK'nın imzası her derlemede değişebilir, bu yüzden 0.2'ye kadar güncelleme yerine kaldırıp yeniden kurmak gerekebilir.
- Telefonda onay: **onaylandı** 10.12.2026 (Xiaomi 14; "Me'haz" ve "Sürüm 0.1.0 (1)" göründü)

### 10.12.2026 · Görev 0.2 · Sabit imza
- Yapılan: `app/build.gradle.kts` release imzasını ortam değişkenlerinden alır (anahtar depoda yok). CI, `MEHAZ_KEYSTORE_BASE64` ve `MEHAZ_KEYSTORE_PASSWORD` secret'ları varsa imzalı release APK üretir, `apksigner` ile doğrular, INTERNET iznini kontrol eder, SHA-256 ve sertifika parmak izini özete yazar (`mehaz-release-apk`). Secret yoksa uyarı verir, debug yine üretilir. Elle çalışan "İmza anahtarı oluştur (tek sefer)" işi eklendi; anahtar varsa çalışmaz. Sürüm 0.2.0 (2).
- Kullanıcı adımları: `docs/07_KALITE/DERLEME.md` > İmza > Kurulum.
- Test: Actions 48638405215 (commit d5b8f2c) başarılı: derleme, birim test, lint, INTERNET kontrolü geçti. Release adımları secret henüz olmadığı için atlandı (beklenen); imzalı derleme ve `apksigner` doğrulaması anahtar eklenince ilk kez çalışacak.
- Açık kalan: kullanıcı anahtarı oluşturunca parmak izi `imza/sertifika-sha256.txt` dosyasına yazılacak (CI o andan sonra başka anahtarı reddeder). "Run workflow" düğmesi yalnız main dalındaki iş dosyaları için görünür; bu yüzden değişikliklerin main'e alınması gerekiyor.
- Erteleme kararı aynı gün geri alındı (kullanıcı: "şimdi yapalım").
- Anahtar bulut oturumunda oluşturuldu (GitHub, oturumun Secrets'a yazmasına izin vermiyor; bu yüzden anahtar oluşturma işi kullanılmadı). Anahtar dosyası, şifre ve base64 metni yalnız kullanıcıya iletildi; depoya girmedi. Parmak izi `imza/sertifika-sha256.txt` dosyasında.
- Kullanıcı iki secret'ı ekledi ve yedekledi (10.12.2026). Oturumdaki anahtar, şifre ve base64 kopyaları silindi.
- İmzalı derleme: Actions 48642539749 (commit 640cdcd) başarılı. Release APK imzalı; `apksigner` doğrulaması ve parmak izi karşılaştırması (`imza/sertifika-sha256.txt`) geçti, INTERNET izni yok. app-release.apk SHA-256: `8245ea88f1c70465e85482efbbb9482a3739d635107d2a2c5589907d3541761b`. Telefonda kuruldu.
- Telefonda onay: **onaylandı** 10.12.2026 (imzalı 0.2.0 kuruldu ve açıldı). Üzerine kurulum denemesi Görev 1.1'in APK'sıyla yapılacak.

### 10.12.2026 · Görev 1.1 · Tema, yazı tipi, simge, sekmeler
- Yapılan: `:core:designsystem` modülü (Android kütüphanesi). Tokenlar `MehazTokens` (DESIGN_TOKENS.json ile eşliği birim testte), Material renk şemasına eşleme, ek renkler (`LocalMehazColors`). Temalar: Sistem · Açık · Koyu · Sepya; dinamik renk yok; seçim cihazda saklanır (SharedPreferences, ayar veritabanı gelince taşınacak). Sistem çubuğu simgeleri seçili temaya uyar.
- Yazı tipleri resmî tam dosyalar: Google Sans Flex (değişken), Amiri Regular/Bold, Amiri Quran; google/fonts deposundan (commit 021c06b). OFL metinleri ve Google Sans Flex marka notu APK'da `assets/lisanslar/`. Referanstaki alt küme dosyaları kullanılmadı.
- Simgeler: brand/ çizgisel simgeler; Hıfz simgesi (rahle üzerinde açık mushaf) yeni çizildi, **öneri**dir. Uygulama simgesi logodan uyarlanabilir simge (orman yeşili zemin, krem + altın logo, tek renkli tema simgesi dahil).
- Alt çubuk `MehazFloatingDock`: yüzen hap, 68dp, kenarlardan 12dp, 4 veya 5 eşit hücre, seçili hücrede yaylı kayan opak kapsül. Şimdilik opak; cam Görev 1.2. Sekmeler: Ara · Araştır · Kütüphane · Menü (Hıfz tanımlı, gizli). Her sekmenin durumu ayrı saklanır; Ara dışında geri → Ara.
- Sekme içerikleri bilinçli olarak boş: Ara'da logo + "Me'haz"; Araştır "Sonraki sürümde"; Kütüphane "Henüz kitap yok."; Menü'de yalnız Görünüm (tema seçimi) ve sürüm. Ekranların asıl içeriği Görev 1.3.
- Sürüm 0.3.0 (3).
- Test: Actions 48645400826 (commit 15963f1) başarılı: iki modülde derleme, birim testler (`:app` AppInfoTest + MainDestinationTest; `:core:designsystem` MehazTokensParityTest + AppThemeTest), iki modülde lint, INTERNET kontrolü, imzalı release + parmak izi doğrulaması geçti. app-release.apk SHA-256 `129c5c5bd50e3064ae6c80f0b1a040822c0035514e3e1d0ee43b02fee7b1ee8d`. Telefonda henüz denenmedi.
- Açık kalan: Hıfz simgesi tasarım onayı (Görev 5.6'ya kadar görünmez). Yazı tipleri APK'yı ~5 MB büyüttü.
- Telefonda deneme (11.12.2026, Xiaomi 14): 0.3.0 kaldırılmadan 0.2.0'ın üzerine kuruldu, tema seçimi korundu → **sabit imza ile güncelleme çalışıyor**. Sekmeler ve temalar görüldü; tema kapat-aç sonrası hatırlanıyor. **Sorun:** büyük sistem yazısında alt çubukta "Kütüphane" etiketi iki yandan kesiliyordu.
- Düzeltme 0.3.1 (4): alt çubuk etiketleri sığmazsa kesilmek yerine küçülüyor (Compose `TextAutoSize`, en az 8sp). Actions 48648061925 (2. deneme, commit 9aefc65) başarılı: derleme, testler, lint, INTERNET ve imza kontrolleri geçti.
- 10.12.2026: GitHub Actions'ın ücretsiz aylık hakkı (çoğunu başka depo kullanmış) bittiği için ilk deneme başlamadı; kullanıcı depoyu **herkese açık** yaptı (açık depoda Actions ücretsiz). Gizli bilgi taraması yapıldı, depoda anahtar/şifre yok; commit'lerde kullanıcının e-postası görünür.
- Telefonda onay: **onaylandı** 11.12.2026 (0.3.1 üzerine kuruldu; büyük yazı dahil)

### 11.12.2026 · Görev 1.2 · Cam alt çubuk ve paneller (Zor)
- Önce: PR #2 (Görev 0.1–1.1) main'e birleştirildi (kullanıcı birleştirme onayını Claude'a bıraktı).
- Yapılan: Haze 1.7.1 ile gerçek arka plan bulanıklığı (K22a). `MehazGlassSurface`: 22dp bulanıklık, tema örtüsü (açık 0.60 / koyu 0.72 / sepya 0.71), 1dp kenar, 6dp gölge; cam kapalıysa aynı ölçülerde opak. Alt çubuk bunu kullanır; seçili kapsül opak, 200ms kayar. `MehazGlassPanel`: alttan cam panel (28dp köşe, en çok %85 yükseklik), tutamaçtan sürükleyerek / karartıya dokunarak / geri ile kapanır.
- Cam ne zaman kapalı: kullanıcı Menü > Görünüm > "Cam görünümü"nü kapatınca (kalıcı), pil tasarrufu açıkken, ısı durumu MODERATE ve üstündeyken (açıklama ayarın altında yazar). Yerel model ve takılma ölçümüne bağlı kapanma ilgili görevlerde.
- Hareket: sekme geçişinde 180ms solma; panel 280ms; sistemde animasyonlar kapalıysa geçişler anında.
- Paneli gerçek bir işte kullanmak için Menü'ye **Hakkında > Lisanslar** eklendi (CLAUDE.md "uygulama içi lisans ekranı" kuralı): her bileşen ve tam lisans metni cam panelde açılır. Bu, Menü'yü alt çubuğun altından kaydırılabilecek kadar uzatır.
- Sürüm 0.4.0 (5).
- İlk CI (f173127) derleme hatası verdi: `AnimatedContent.transitionSpec` içinde @Composable çağrı; düzeltildi (2d5e2c1).
- Denetçi (bağımsız ajan) bulguları ve yapılanlar: (1) aynı derleme hatası — düzeltildi; (2) panel kapanırken içerik boşalıp çöküyordu — son açılan lisans kapanış boyunca gösteriliyor; (3) sürükleme bırakılınca panel sıçrıyordu — kapanırken konum korunuyor, eşik aşılmazsa yumuşakça geri dönüyor; (4) hareket süreleri eşlik testinde eksikti — dördü de test ediliyor; (5) lisans ekranında Compose sürümü eksik/yanlış ve geçişli bileşenler yoktu — düzeltildi; (6) cam kapalıyken içerik yine ayrı katmana çiziliyordu — artık çizilmiyor, durum gecikmesiz; (8) karartıya erişilebilirlik etiketi, kullanılmayan import. Açık bırakılan (7): sistem "animasyonları kaldır" ayarı yalnız açılışta okunuyor; uygulama içi hareket tercihi yok (kart istemiyor).
- Test: Actions 48653165486 (commit 40733b7) başarılı (bir önceki deneme Maven Central 429 hatasıyla bağımlılık indiremeden durmuştu): iki modülde derleme, birim testler (yeni: GlassPolicyTest, LicensesTest, cam ve hareket eşlik testleri), lint, INTERNET kontrolü, imzalı release + parmak izi geçti. app-release.apk SHA-256 `6f37ebe68cdd2c420f6bc94fb5b7751f9ab4c299da6bb1e72f9f85aed8dd3c97`. Telefonda henüz denenmedi.
- Telefonda onay: **onaylandı** 11.12.2026

### 11.12.2026 · Görev 1.3 · Ara, Kütüphane, Menü ekranları (örnek veriyle)
- Kapak şablonu `MehazCover` (designsystem): 2:3, ilim dalı rengi (14 dal, taxonomy.json ile eşlik testi), çift ince altın çerçeve, sade eşkenar dörtgen süs, eser adı (en çok 4 satır, sığmazsa küçülür; Arapça başlık Amiri + sağdan sola), müellif, cilt, altta küçük Me'haz işareti; erişilebilirlik açıklaması tam ad. Çok küçük kapakta yazısız.
- Ara: logo + "Me'haz" (34sp), altında yazı yok; 56dp hap arama alanı (klavyede "Ara"); hücreler **Lafız** (v1.0'da tek kip, seçili) · **Filtre** (seçili dal sayısıyla, cam panelde ilim dalı seçimi); Lafız altında *Tam ifade* · *Tüm kelimeler*. Sorgu gönderilince **Örnek sonuçlar** (etiketli, "sorgunuz kullanılmadı" notuyla): küçük kapak, eser, müellif, eşleşme sayısı, boyalı pasajlar, cilt/sayfa, "Diğer N eşleşme". Klavye açıkken alt çubuk gizlenir. Büyük yazıda hücreler alt alta.
- Kütüphane (Örnek): başlık + ara/filtre/sırala (örnek veride gerçekten çalışır; Türkçe harf duyarsız arama, dal filtresi, eklenme/ad/müellif sırası — birim testli), "Kaldığın yerden devam et" kartı (cilt, sayfa, yüzde çubuğu), ilim dalı rafları (360dp'de 3, büyük yazıda 2 kapak; yatay kayar), "Tümünü gör" → dal ızgarası. Kapağa dokunma → eser ayrıntısı cam panelde ("Okuyucu sonraki sürümde").
- Menü: Defterim · Görünüm · Yönetim · Sistem · Hakkında (simge, ad, alt yazı, ok). Görünüm (tema, cam) ve Hakkında (sürüm, lisanslar) gerçek; Defterim (Örnek notlar, sekmeler), Yönetim ve Sistem (Örnek) yalnız bilgi satırları — düğme yok, "Sonraki sürümde".
- Geri tuşu tek yerden: panel > alt sayfa/sonuçlar > Ara.
- Sürüm 0.5.0 (6).
- Test: Actions 48656875851 (commit 56bf656) başarılı: derleme, birim testler (yeni: IlimDallariTest, OrnekVeriTest, KutuphaneListesiTest, kapak renk eşliği), lint, INTERNET ve imza kontrolleri geçti. app-release.apk SHA-256 `47151a3bf0159e9818d640bf36355c78ed40e768fd50c95c0e6fba1cf5efdf2d`. Telefonda henüz denenmedi.
- Telefonda (0.5.0): kapaklar ve Kütüphane beğenildi; Ara, kategoriler, Menü ve Defterim için revizyon istendi.

### 11.12.2026 · Görev 1.3 revizyonu (kullanıcı geri bildirimi)
- Ara: sohbet kutusu biçimli arama (üstte yazı; altta **+**, "Lafız · Tam ifade" hapı, **↑ Ara**). + ve hap "Arama seçenekleri" panelini açar: arama türü (v1'de yalnız Lafız), eşleşme, ilim dalı. Sonuç ekranında alt çubuk gizli.
- Sonuçlar ana dal → alt dal (K25): dal başlığı kart dışında, her alt dal ayrı kart, en çok 3 pasaj + "Devamı (N)" (örnek veride açılıp kapanır). Birim test: SonucDuzeniTest.
- İlim dalları 14 → 12 ana dal, 59 alt dal, kısa adlar (K24); taxonomy.json schemaVersion 2, DESIGN_TOKENS ve kapak renkleri eşlendi. Örnek eserler alt dala bağlandı; Kur'an-ı Kerim rafı için 2 örnek eser eklendi.
- Filtre (Ara ve Kütüphane): ana dal üç durumlu kutu (hiç/kısmen/tamamı) + okla açılan alt dal çipleri.
- Menü: Defterim büyük kart (4 bölüm kısayolu, örnek sayılar) + ayrı kutulu gruplar (K26). Defterim: tek sıra bölüm seçici (Notlar · Vurgular · Yer İmleri · Pasajlar), bölüm içinde arama, Esere göre / En yeni; not, vurgu, yer imi, pasaj kartları; dokununca eser paneli.
- Belgeler: EKRANLAR, ARAMA §5, URUN, TEST, KARARLAR (K24–K26), REHBER, TASARIM, BELGE_ISLEME.
- Sürüm 0.5.1 (7).
- Test: Actions 48693468539 (commit 7162014) başarılı: derleme, birim testler, lint, INTERNET ve imza kontrolleri. app-release.apk SHA-256 `b9497f217a1f525c5e7fca8dee36806343fa5ba102ef563e6ad594d22fee3610`. Telefonda henüz denenmedi.
- Telefonda onay: bekleniyor (görünüm onayı)

### 11.12.2026 · Görev 1.3 revizyonu 2
- Telefonda (0.5.1): "çok güzel". İstek: Menü'ye her girişte ana liste gelsin. Yapıldı: alt çubuktan Menü seçilince alt sayfa kapanır (Ara ve Kütüphane yerini korur). EKRANLAR.md Menü'ye not. Sürüm 0.5.2 (8). Test: Actions 48695581231 (commit cbb48ca) başarılı. Telefonda henüz denenmedi.
- **Açık soru (kullanıcı önerisi, karar bekliyor):** Ara ve Araştır sekmeleri birleşsin; tek sekme, aynı arama kutusu. + paneli: arama türleri (Lafız · Hibrit · Nakil) ve MİM modları (Tahkik · Mütalaa · Sohbet). Sekme adı (Ara / Araştır) kullanıcıya soruldu. Onaylanırsa: PLAN.md (1.1 sekme listesi, 6.x MİM görevleri), URUN.md (Gezinme, Adlandırma, Görünürlük), EKRANLAR.md (Ara, Araştır), MainDestination ve testleri değişir; karar K27 olarak yazılır. Onaylanmadan uygulanmaz.

### 11.12.2026 · Görev 1.3 revizyonu 3 · Ara + Araştır birleşti (K27)
- Karar: kullanıcı birleşmeyi ve "Araştır" adını onayladı; Claude'un şartlarıyla: açılışta her zaman Lafız, hap kipi hep gösterir, MİM sonucu kitap sonuçlarından açıkça farklı, MİM düğmeleri yalnız MİM kipinde. K27 yazıldı, K03 güncellendi.
- Kod: `MainDestination` — Ara kaldırıldı, Araştır (büyüteç simgesi) başlangıç sekmesi; v1.0'da 3 sekme (Araştır · Kütüphane · Menü), Hıfz ile 4. Boş "Sonraki sürümde" ekranı silindi; arama ekranı Araştır sekmesinde. Eski "ara" yolu Araştır'a düşer. `ic_mehaz_research` MİM kipi için saklı. + panelinde v1.0'da yalnız Lafız (değişmedi). Sürüm 0.5.3 (9).
- Belgeler: PLAN.md (1.1, 1.3, 3.2, 5.6, 6.3, 6.5), URUN.md (MİM tablosu, Gezinme, Adlandırma, Görünürlük, Akışlar), EKRANLAR.md (Araştır: kutu ve arama + MİM kipi), ARAMA.md (Hibrit artık varsayılan değil), KARARLAR, REHBER, README, TASARIM, OKUYUCU, native-kit README.
- Test: MainDestinationTest güncellendi (3/4 sekme, başlangıç Araştır, eski yol). Actions 48696927531 (commit ce01541) başarılı: derleme, birim testler, lint, INTERNET kontrolü, imzalı release + imza doğrulaması geçti. Telefonda henüz denenmedi.
- Telefonda onay: bekleniyor
- Telefonda (0.5.3): **açılışta çöktü.** Sebep: alt çubuk bileşeni yalnız 4 veya 5 sekme kabul ediyordu (`require(items.size in 4..5)`), birleşmeyle sekme sayısı 3'e indi. Birleşmede gözden kaçtı; birim testler yalnız sekme listesini denetlediği için yakalamadı.
- Düzeltme 0.5.4 (10): kabul edilen aralık `MehazDock.SUPPORTED_TAB_COUNTS = 3..4`; yeni test (`dockAcceptsEveryVisibleTabCount`) görünen sekme sayılarının bu aralıkta olduğunu denetler. Çubuğun yerleşimi sekme sayısından bağımsız (hücre = genişlik / sekme sayısı).

- Test: Actions 48698209691 (commit a65fc70) başarılı: derleme, birim testler (yeni test dahil), lint, INTERNET ve imza kontrolleri. app-release.apk SHA-256 `767156e1314db4c1df642d5ee0495029f6976dacdb0d99cd4214db2809be41c3`. Telefonda henüz denenmedi.
- Telefonda onay: **onaylandı** 11.12.2026 (0.5.4 açıldı, çalışıyor; görünüm onayı verildi)

### 11.12.2026 · Görev 2.1 · Okuyucu WebView'de (Zor)
- Yapılan: referans okuyucu `app/src/main/assets/okuyucu/` altında. `reader.js`, `araclar/okuyucu_uyarla.py` ile referanstan üretilir; yalnız ANDROID_UYARLAMA maddeleri değişir (betikte her değişiklik "M<n>" yorumlu). `reader.css`: yalnız yazı tipi yolları (tam resmî dosyalar, `/yazi/`) ve `--sa-t/--sa-b`.
- Güvenlik: WebViewAssetLoader (yalnız 3 okuyucu dosyası + 3 yazı tipi; gerisi 404), ağ/dosya/içerik erişimi ve DOM depolaması kapalı, gezinme engelli, CSP (başlık + meta), köprü `addWebMessageListener` yalnız `https://appassets.androidplatform.net` ve ana çerçeve; her mesaj tür/alan/boyut denetimli (`Kopru.kt`). `addJavascriptInterface` yok.
- Köprü: açılışta meta + kayıtlı durum + kitap; sayfa başına istek (Kotlin `Inflater` ile açar, JS son 12 sayfayı tutar, komşular önceden istenir); kaydet, geri, kopyala (uygulama panosu), sıfırlama onayı (uygulama penceresi), ekran açık kalsın (`FLAG_KEEP_SCREEN_ON`, yalnız okuyucuda), tema (sistem çubuğu simgeleri), panel durumu (Android geri tuşu önce paneli kapatır). Android seçim menüsü bastırılır, tutamaklar kalır. Seçim çubuğu dokunma düzeltmesi (madde 7). Sayfa/kitap değişince seçim çubuğu kapanır. `textZoom=100`.
- Örnek veri: `assets/okuyucu-ornek/ornek-kutuphane.html` (referans demo.html'deki uydurma 3 kitap, Kütüphane.html biçimi). Kütüphane'de "Okuyucu denemesi · Örnek" kartından açılır.
- **Geçici kararlar:** (1) Okuyucu durumu (ayar, konum, yer imi, vurgu, not) Görev 2.2'ye kadar `files/okuyucu/durum.json`; 2.2'de veritabanına geçişle taşınacak. Atomik yazılır; okunamayan dosya silinmez, `durum.json.bozuk-<zaman>` olarak yedeklenir. (2) "Kitapta ara" düğmesi Görev 3.2'ye kadar gizli (Görünürlük kuralı).
- Referansta olmayan küçük eklemeler (hata durumları): "Sayfa açılamadı" bildirimi, "Okuyucu açılamadı." metni; kitap açılınca çubuklar görünür (`barsHidden=false`). Okuyucu arka plana geçerken bekleyen kayıt gönderilir.
- Yeni bağımlılık: androidx.webkit 1.14.0 (Apache-2.0; KAYNAKLAR ve Lisanslar ekranı). Sürüm 0.6.0 (11).
- Denetim: masaüstü Chromium'da köprü taklidiyle (`araclar/okuyucu_dene.js`) üç kitap: sayfa geçişi, ayarlar, içindekiler, dokunarak vurgu, yer imi, geri, kayıt çalıştı; konsol hatası/CSP ihlali yok. Okuyucu birim testleri (MiniJson, KitapPaketi, Kopru, OkuyucuDurumDeposu; 20 test) burada da kotlinc + JUnit ile çalıştırıldı, geçti.
- İlk CI (2a3d3d0) bir testte kaldı: testte görünmez U+2028 karakteri çıplak yazılmıştı; düzeltildi (78be2fb).
- Denetçi bulguları ve yapılanlar: (2) okunamayan durum dosyası üzerine yazılıyordu → yedekleniyor + test; (3) reddedilen/yazılamayan kayıt günlüğe yazılıyor; (4) klavye alt boşluğa giriyordu → yalnız sistem çubukları + çentik; (5) kapanırken ikinci geri basışı yutuluyor, arka plana geçişte kayıt gönderiliyor; (6) WebView görüntüleme süreci çökerse yalnız okuyucu kapanır; (7) çıkışta sistem çubuğu simgeleri o anki uygulama temasına göre; (10) kaynakta görünmez karakter kalmadı. Açık: (8) Android seçim menüsü bastırması telefonda doğrulanacak; ekran döndürülünce okuyucu yeniden yüklenir (konum korunur).

- Test: Actions 48701972325 (commit bb7b845) başarılı: derleme, birim testler, lint (okuyucu kodu ilk kez), INTERNET kontrolü, imzalı release + imza doğrulaması. app-release.apk SHA-256 `5be64123d1c52823460aa88f47e7f75b95307f341ee6754e28e0c1098be9d61a`. Telefonda henüz denenmedi.
- Telefonda (0.6.0, Xiaomi 14, uçak modu): açılış, yatay kaydırma, kaydırıcı, içindekiler, renkli vurgu, kaynaklı kopya, Arapça ve zengin içerik **çalıştı**; Android seçim menüsü bastırılmış, tutamaklar çalışıyor (ekran görüntüsü). **Sorunlar:** (1) aşağı-yukarı kaydırma donuyor, sayfa kaymıyor (Türkçe ve Arapça); (2) aA hiç açılmıyor; (3) panel açıkken geri tuşu paneli kapatmadan okuyucudan çıkıyor; (4) cam "tam çalışmıyor gibi".
- Bu ortamda masaüstü Chromium'da gerçek dokunma olaylarıyla (CDP touch) dikey kaydırma ve aA'ya dokunma çalıştı → sorun JS'de değil, WebView'in Compose içine (AndroidView) gömülmesinde olduğu düşünüldü (kesin değil; cihazda doğrulanamadı).
- Düzeltme 0.6.1 (12): okuyucu kendi ekranına alındı (`OkuyucuActivity`, WebView doğrudan pencerede; Compose yok). Geri tuşu Activity'nin geri yöneticisinde. Ekran dönünce yeniden yüklenmez (configChanges). Okuyucudaki yakalanmamış JS hataları uygulama günlüğüne yazılır ve okuyucuda "Hata: …" bildirimi olarak görünür (telefonda tanı için; referansta yok).

- Test: Actions 48704992222 (commit e486893) başarılı: derleme, birim testler, lint, INTERNET ve imza kontrolleri. app-release.apk SHA-256 `2d99f40e68e770e6a7c9df62576124e9bad3e1c4c2d8f745f6e07cb36db071e8`. Telefonda henüz denenmedi.
- Telefonda (0.6.1): dikey kaydırma, aA ve ekran döndürme **çalıştı**. Sorun: panel (aA veya İçindekiler) açıkken geri tuşu yine Kütüphane'ye atıyor (nedeni cihazda görülemedi; panel durumu uygulamaya ulaşmıyor olabilir).
- Kullanıcı istekleri → K28, K29, K30 (KARARLAR). Düzeltme 0.6.2 (13):
  - Geri tuşu artık okuyucu karar veriyor: uygulama `navBack` gönderir, okuyucu `ack` ile alır. Panel → kapanır; sayfa 2,3… → önceki sayfa; ilk sayfa veya İçindekiler'den atlamadan sonra → kitap kapağı; kapakta 2 sn içinde ikinci geri → çıkış ("Çıkmak için tekrar geri"). Okuyucu cevap vermezse üçüncü basışta uygulama kapatır. Üstteki ← hemen çıkar.
  - Kitap kapağı: kapak, ad, Arapça ad, müellif, sayfa sayısı, "Kaldığın yerden devam et", "Baştan oku", İçindekiler (1–2. düzey, en çok 300 satır). Kayıtlı yeri olmayan kitap kapakla açılır. Kapakta alt çubuk, yer imi ve kaydırarak sayfa çevirme yok.
  - Paneller (okuyucu + `MehazGlassPanel`): sol üstte ✕, başlık ortada; okuyucu panellerine tutamaç ve tutamaç/başlıktan aşağı kaydırarak kapatma eklendi (dışına dokunma ve geri zaten vardı). Uygulamada alttan açılan başka panel yok (yalnız Araştır'ın + paneli, `MehazGlassPanel`).
  - Okuma ayarları: "Okuma ayarlarını varsayılanlara döndür" (yer imi/vurgu/not silinmez).
  - Denetim (bu ortam): okuyucu birim testleri 20/20 geçti (kotlinc + JUnit). Masaüstü Chromium'da dokunma olaylarıyla: kapakla açılış, Baştan oku, 3→2→1→kapak geri sırası, İçindekiler'den atlayıp geri → kapak, panel açıkken geri → yalnız panel kapandı, tutamaçtan aşağı kaydırma → kapandı, dışına dokunma → kapandı, varsayılana dönüş (26px → 18px), kapakta ilk geri bildirim / ikinci geri çıkış. Konsol hatası yok. Arapça kapakta İçindekiler sağdan sola.
  - Denetçi (0.6.2): engelleyici bulgu yok. Düzeltilenler: kapakta "2 sn" sayacı kapağa girip çıkınca sıfırlanıyor (yanlışlıkla çıkış önlendi); `ack` iş bittikten sonra gönderiliyor; eksik müellif/ad/renk bilgisinde kapak çökmüyor, birim adı kaçışlı; kapaktayken sıfırlama kapağı yeniliyor; ilk sayfa açılamazsa kapağa dönülüyor; tutamaçta `touch-action:none`. URUN.md "Kitap ekle → oku" akışı K28'e göre güncellendi.
  - **Açık (Görev 3.2'de karar):** Araştır sonucundan belirli sayfaya açılan okuyucuda geri: şimdilik o sayfa "atlama" sayılır → ilk geri kapağa, kapakta ikinci geri çıkış. URUN.md "geri dönünce sonuçlar yerinde" diyor; arama bağlanınca kullanıcıya sorulacak (ör. ilk geri doğrudan sonuçlara).
  - Test: Actions 48709100111 (commit 1fc64c0) başarılı: derleme, birim testler, lint, INTERNET ve imza kontrolleri. app-release.apk SHA-256 `94cf50688cf82c607ae4120c2c05dcbb7af00b886a45b510eb8bc94847c059bc`. Telefonda henüz denenmedi.
  - **Telefonda onaylandı (0.6.2, 11.12.2026):** kapak, geri sırası, İçindekiler'den atlayıp geri, kapakta iki geri ile çıkış, panellerin dört kapanma yolu, varsayılana dönüş — kullanıcı "hepsi çalışıyor" dedi. Görev 2.1 tamam.
  - Kök neden hâlâ bilinmiyor (0.6.1'de panel durumu uygulamaya ulaşmamış olabilir). Yeni yolda okuyucu cevap vermezse üçüncü geri basışta çıkılır; telefonda bu durum görülürse bildirilmeli.

### 11.12.2026 · Görev 2.2a · Paketli SQLite (Zor, parçalı)
- Yapılan: yeni modül `:core:database`. Resmî SQLite 3.54.1 amalgamation (değiştirilmemiş; kaynak ve SHA-256 `core/database/src/main/cpp/sqlite/KAYNAK.md`) NDK + CMake ile `libmehaz_sqlite.so` olarak derlenir. Ayarlar tek başlıkta (`mehaz_sqlite_ayar.h`): FTS5 açık, dış eklenti yükleme kapalı, çift tırnaklı dizge kapalı, yabancı anahtar varsayılan açık, API zırhı, geçici tablolar bellekte. 16 KB sayfa uyumlu bağlama.
- İnce erişim katmanı (Room yok, K07): `Veritabani` (WAL, yabancı anahtar, 5 sn bekleme; yalnız parametreli sorgu; bir ifadede tek komut; işlem + iç içe SAVEPOINT; `VACUUM INTO` ile yarım kalmayan yedek), `Ifade` (toplu ekleme), `Satir`. Metinler JNI'de UTF-16 geçer (Arapça, emoji, sıfır karakteri bozulmaz).
- Geçiş altyapısı: `GecisYoneticisi` (`user_version`; 1'den boşluksuz; veri varken önce yedek, yedeksiz yükseltme yok; her geçiş kendi işleminde, hata olursa geri alınır; yeni şemaya dokunulmaz). `KutuphaneSemasi`: `library.db` geçiş 1 = `semalar/v1-reader.sql` (test birebir karşılaştırır).
- Birim testleri bilgisayarda gerçek SQLite ile: Gradle aynı C dosyalarını bu makine için derler (`yerelSqliteDerle`), testler onu yükler. 26 test: motor sürümü/ayarları, metin gidiş-dönüş, türler, çoklu komut reddi, işlem geri alma, iç içe işlem, WAL, yedek, FTS5 trigram (Türkçe, Arapça, kelime içi, büyük/küçük harf, iki harf LIKE), geçişler (yedek, hata, yeni şema, sıra), şema kısıtları ve kitap silinince kişisel verinin kalması. Bu ortamda kotlinc + gcc ile çalıştırıldı: 26/26 geçti.
- Uygulamada: Menü › Hakkında'da "Veritabanı: SQLite 3.54.1 · FTS5 açık" satırı (sürüm telefondaki kütüphaneden okunur; yüklenemezse "Veritabanı motoru yüklenemedi"). Lisanslar'a SQLite (kamu malı) eklendi. Sürüm 0.7.0 (14).
- Henüz yok: kitap içe aktarma (2.2b, 2.2c). Okuyucu durumu hâlâ `durum.json`'da; veritabanına taşınması okuyucunun gerçek kitaplara bağlandığı göreve kalır (2.3; kartta bu iş ayrıca yazılı değilse kullanıcıya sorulacak).
- 2.2a CI: Actions 48722574328 (commit 4991642): NDK derlemesi, birim testler (yeni modül dahil), lint ve INTERNET kontrolü geçti.

### 11.12.2026 · Görev 2.2b · Ayrıştırıcı ve HTML temizliği
- `KutuphaneDosyasi` (core:database, `kitap` paketi): Kütüphane.html'i belleğe almadan okur. Tarama bir kez baştan sona geçer, meta'yı okur ve denetler (kimlik, ad, dil, renk, parça boyu, artan sayfa numaraları, içindekiler düzey 1–5, ns, at, unit; aynı kimlik iki kez olamaz), parçaların dosyadaki yerini not eder. Sayfalar kitap kitap, parça parça açılır (base64 → zlib → JSON; boyut sınırlı); parça eksik/bozuksa veya sayfa sayısı/numarası meta ile uyuşmazsa sade Türkçe hata. Parçalar dosyada hangi sırada olursa olsun okunur.
- `HtmlTemizleyici`: H ve F blokları KITAP_BICIMI izin listesine göre yeniden yazılır (script/style/iframe/svg içerikleriyle silinir; on* nitelikleri, dış bağlantı, `javascript:` (karakter kodlu olsa da), izinsiz stil ve dış resim silinir; bilinmeyen etiketin yazısı kalır). Ek güvenlik: okuyucunun kendi öğe kimlikleri (`sheet`, `page` …) kitapta kullanılamaz; test okuyucu dosyalarındaki bütün kimliklerin listede olduğunu denetler. Diğer bloklar değiştirilmez.
- Örnek kitapların zengin içeriği temizlikten birebir aynı çıkıyor (karakter karakter karşılaştırıldı; testte silinen etiket/nitelik sayısı 0).
- `MiniJson` app'ten core:database'e taşındı (okuyucu ve içe aktarma aynı JSON okuyucusunu kullanır).
- Testler (uydurma veri; `UydurmaKutuphane` test dosyası üretir): bu ortamda core:database 51/51 geçti.

### 11.12.2026 · Görev 2.2c · Dosya seçici, ilerleme, iptal, rapor
- Motor (`IceAktarici`, core:database): kitap kitap, her kitap tek işlem; hata veya iptalde o kitap tamamen geri alınır, tamamlananlar kalır. Aynı dosya (SHA-256) yeniden seçilirse kopya oluşmaz ("zaten var"); aynı kimlikli kitap başka dosyadan eklenmişse üzerine yazılmaz ("atlandı"), kişisel veri korunur. book/page/toc yazılır; `ns` sayfaları `searchable=0`; `at` → sayfa başlığı. Arama dizini (page_fts) Görev 3.1'de doldurulur.
- Uygulama: Menü › Yönetim › Kitap Ekle. "Dosya seç" (Android dosya seçici) → dosya uygulamanın özel alanına kopyalanır, özet hesaplanır (boş yer kontrolü: dosyanın iki katı) → içe aktarma. İlerleme: kopyalanan MB, "Kitap 3/9: ad — sayfa / toplam" ve çubuk; İptal düğmesi. Rapor: kitap başına sayfa sayısı ve durum (eklendi / zaten var / atlandı / eklenemedi + sebep), temizlenen HTML öğesi sayısı. Altında kalıcı liste: "Kütüphanede N kitap · M sayfa" ve kitap başına sayfa. Geçici kopya iş bitince silinir. Kitaplar henüz raflarda değil (2.3); ekranda bu açıkça yazıyor.
- İş, ekrandan çıkılsa da uygulama açık kaldıkça sürer. Uygulama tamamen kapatılırsa yarım kitap veritabanında geri alınır (SQLite işlemi), tamamlananlar kalır; dosya yeniden seçilince eksikler eklenir (testli).
- Testler: core:database bu ortamda 59/59 (içe aktarma: ekleme, aynı dosya, başka dosyadan aynı kitap, bozuk kitap, iptal + yeniden deneme, zararlı HTML, kopyalama/özet/iptal, kütüphane olmayan dosya). Uygulama kodu (Compose ekranı) burada derlenemez; CI sonucu aşağıda.
- Sürüm 0.7.1 (15).
- 2.2b CI: Actions 48723314195 geçti. 2.2c CI: Actions 48723697511 (commit 70f9913) geçti (uygulama ekranı derlendi, lint).
- Denetçi (2.2): kritik bulgu: okuyucunun kaçışsız yazdığı alanlar (R blokları, bilinmeyen blok türü, `unit`) yalnız H/F temizlendiği için denetlenmiyordu → artık içe aktarmada denetleniyor (R yalnız virgüllü sayı, tür adı yalnız harf/rakam, içerik metin olmalı, `unit` işaretleme karakteri taşıyamaz); testli. Diğer düzeltmeler: JNI'de betik ve dosya yolu gerçek UTF-8/UTF-16 ile (emoji ve Türkçe klasör adı testli), hata iletileri UTF-16; açık ifade varken kapatma bağlantıyı kapatır (close_v2); okuma bloğu dışına taşınan `Satir` kullanılamaz; kitap okuma sırasında iptal/hata olursa dosya kapanır; büyük parçada aşırı bellek ayırma kaldırıldı; `at` (sayfa başlıkları) okuyucudaki gibi sayfa numarasıyla dizinleniyor (560'tan başlayan kitap testli); metindeki `&` olduğu gibi kalır (vurgu konumu kaymaz), nitelikteki adlı varlık iki kez kaçışlanmaz; `#` bağlantıları okuyucu kimliklerine gidemez; içe aktarmada veritabanı hatası (ör. yer kalmadı) kitap başına raporlanır, Türkçe ileti; boş yer kontrolü dosyanın 4 katı; CI test raporlarına core modülleri eklendi; R8 için JNI koruma kuralı.
- Bu ortamda core:database: 64/64 geçti.
- Açık / sonraki görevlere not: (1) Meta denetimi gerçek dosyada henüz denenmedi; beklenmeyen bir alan biçimi bir kitabı veya dosyayı reddedebilir; telefondaki denemede rapor bunu gösterir. (2) İçe aktarma bir kitap boyunca bağlantıyı kilitler; 2.3'te okuyucu için ayrı okuma bağlantısı düşünülmeli. (3) Geçiş yedekleri (`files/yedek/`) temizlenmiyor; "Depolama ve Yedek" görevinde ele alınacak. (4) Uygulama tamamen kapanırsa içe aktarma durur (arka plan hizmeti yok); yarım kitap geri alınır.
- Test: Actions 48724833832 (commit b7a562b) başarılı: NDK derlemesi, birim testler (app, core:database, core:designsystem), lint, INTERNET ve imza kontrolleri. app-release.apk SHA-256 `70604b516daf4d20a0132a4c5faf83faaf3225926f00e520bc26b2e1203ea431`. Telefonda henüz denenmedi.
- **Telefonda onaylandı (0.7.1, 11.12.2026):** gerçek Kütüphane.html içe aktarıldı: **9 kitap, 10.647 sayfa eklendi** (kabul şartı). Kitap başına: Fetvalar 558, Şafiî İlmihali 387, Minhâcü't-Tâlibîn 374, el-Mecmû' Şerhu'l-Mühezzeb 5.285, Muğni'l-Muhtâc 2.433, Halis ECE Arşivi 1.551, Seminer Mevzuları ve Sualleri 7, İtikadi ve Ameli Mühim Meseleler 30, Tasavvufî Meselelere Fıkhî Bakış 22. Güvenlik temizliği 3 izinsiz HTML öğesi attı (hangi kitapta olduğu raporlanmıyor; 2.3'te o sayfalar okuyucuda görülünce kontrol edilebilir). Aynı dosya ikinci kez: "Bu dosya zaten eklenmiş; kopya oluşturulmadı", sayılar değişmedi. Meta denetimi gerçek dosyada sorunsuz geçti.
- 2.3 için kullanıcıyla konuşulan: Kütüphane.html'de ilim dalı bilgisi yok; kitaplar şimdilik dalsız. 2.3'te kitap–dal bağı geçişle (yedekli) eklenecek, dal kullanıcı tarafından seçilecek, dalsızlar "dalı belirlenmemiş" görünecek; kullanıcı isterse 9 kitap için dal önerisi listesi hazırlanıp onaya sunulacak (model değil, kullanıcı onayı).


### 11.12.2026 · Görev 2.3 · Okuyucuyu gerçek kitaplara bağlama ve kapaklar (Zor)
- Veritabanı: `library.db` geçiş 2 (`semalar/v2-kitap-bilgisi.sql`, kodla birebir, testli): `book.category` (birincil ilim dalı, `cat-NN` veya `cat-NN-MM`; boş = dalı belirlenmemiş) ve `book.volume` (cilt, kısa metin). Yükseltmeden önce tam yedek `files/yedek/` altına alınır (v1 verisinin korunması testli). Not: yedek kütüphane boyutundadır ve silinmez ("Depolama ve Yedek" görevine).
- `Kitaplik` (core:database): raf listesi (sayfa sayısı, ilk/son sayfa, son konum, yüzde), okuyucu bilgisi (Kütüphane.html meta biçimi: nums, toc, ns, unit, `at` sayfa numarasıyla), sayfa (sıra ile, bloklar değiştirilmeden), son konum okuma/yazma (kitapta olmayan sayfa yazılmaz), bilgi düzenleme (ad, müellif, dal, cilt; doğrulamalı; metne dokunmaz).
- Okuyucu: APK içindeki örnek kitaplar kaldırıldı (dosya test verisine taşındı: `core/database/src/test/ornek-kutuphane.html`). Açılışta yalnız açılan kitabın bilgisi okunur, sayfalar tek tek veritabanından gelir. İkinci veritabanı bağlantısı (WAL): içe aktarma sürerken de okuma bekletilmez (testli). `reader.js` değişmedi.
- Son konum veritabanında (`position`). Ayar, yer imi ve vurgu şimdilik `durum.json`'da kalır; veritabanına taşınmaları Görev 2.4'ün işi (kart "Kişisel işaretler ve ayarlar"). Eski `durum.json`'daki konumlar yalnız örnek kitaplara aitti, okuyucuya gönderilmez. Konum yazılamazsa (ör. içe aktarma veritabanını kilitlerken) bellekte bekler, 3 sn sonra yeniden denenir; her kitap için yalnız son sayfa tutulur.
- Okuyucunun kendi kapak sayfası (K28) da ilim dalı seçiliyse dalın renk tonunu alır (veri değişikliği; okuyucu kodu aynı).
- Kütüphane: raflar 12 ana dal sırasıyla + en sonda "Dalı belirlenmemiş"; "Kaldığın yerden devam et" (en son okunan kitap, sayfa, yüzde); kapak altında yüzde ve sayfa sayısı; ara/filtre/sırala gerçek kitaplarla; kitap yoksa "Kitap ekle" yönlendirmesi. Kapağa dokunmak okuyucuyu açar, uzun basmak bilgi panelini (Oku, Bilgileri düzenle). Liste uygulamaya her dönüşte ve içe aktarma bitince yenilenir.
- Bilgileri düzenle: eser adı, müellif, cilt, ilim dalı (ana dal + isteğe bağlı alt dal, renk örnekli); canlı kapak önizlemesi. Kapak Compose ile çizildiği için resim önbelleği yok; bilgi değişince her yerde kendiliğinden yeniden çizilir.
- Sürüm 0.8.0 (16).
- Testler (bu ortamda, kotlinc + gcc): core:database 74/74 (yeni: Kitaplik 8, geçiş 2 ve kısıtlar 2); uygulamanın saf Kotlin testleri 25/25 (KutuphaneListesi, Kopru durum birleştirme/ayırma, okuyucu kapak tonu). Compose ekranları burada derlenemez → CI.
- Denetçi: engelleyici bulgu yok. Düzeltilenler: içe aktarma sırasında konum yazımının düşmesi (bekleyen kayıt + yeniden deneme), okuyucu kapak renginin dala uyması, Kitap Ekle'deki yanlış "dokunup" metni, yer kalmadığında doğru ileti, konum okumasının yazmalarla aynı sırada olması, devam kartı erişilebilirliği, gecikmiş kaydın başka düzenlemeyi kapatması, `at` için üst sınır.
- İlk CI (48731170719) derleme ve testleri geçti, lint bir karakterde (Arapça harf aralığında BOM) durdu; düzeltildi.
- Test: Actions 48732143056 (commit 94ae8ba) başarılı: derleme, birim testler (app, core:database, core:designsystem), lint, INTERNET ve imza kontrolleri. Telefonda henüz denenmedi.
- Açık: (1) Ana sistem teması değişince (uiMode) okuyucu ekranı yeniden kurulur; konum kaybolmaz ama çok kısa bir an kapak/sayfa yeniden yüklenir. (2) Araştır sonucundan okuyucuya açma Görev 3.2'de. (3) Güvenlik temizliğinin attığı 3 öğenin hangi kitapta olduğu hâlâ raporlanmıyor.
- **Telefonda onaylandı (0.8.0, 11.12.2026):** kullanıcı kontrol listesinin tamamı için "hepsi çalışıyor" dedi (raflar, 5.285 sayfalık kitap, kapatıp açınca aynı sayfa, ilim dalı → kapak rengi, bilgi düzenleme, uçak modu). Görev 2.3 tamam.

### 11.12.2026 · Görev 2.4 · Kişisel işaretler ve ayarlar (Parçalı, Zor)
- a–b–c aynı mekanizmayı paylaştığı için birlikte yapıldı; her biri ayrı testli. Şema değişikliği yok (`pref`, `bookmark`, `highlight` v1'de vardı). `reader.js` değişmedi.
- a) Okuma ayarları `pref` tablosunda (`okuyucu.<ad>`). Her ayar OKUYUCU.md tablosuna göre doğrulanır (tema 5 değer, yazı boyutları, satır aralığı 0.05 adım, kalınlık 25 adım, kenar, hizalama, 4 anahtar); geçersiz değer saklanmaz, okuyucu varsayılanı kullanır. "Varsayılanlara döndür" yalnız ayarları değiştirir (testli).
- b) Yer imleri `bookmark`, vurgu ve notlar `highlight` tablosunda (metin sürümü ile). Okuyucu her kayıtta durumun tamamını gönderir; veritabanı buna eşitlenir, yalnız değişen satır yazılır. Kitap silinse de işaretler kalır.
- Eski `files/okuyucu/durum.json` (0.6–0.8'de oluşturulan yer imi, vurgu, not ve ayarlar) ilk açılışta bir kez veritabanına taşınır; dosya silinmez, `durum.json.tasindi-<zaman>` adıyla kalır. Taşıma bir kez yapılır (veritabanında işaretli); var olanın üzerine yazmaz. Taşınamazsa okuyucu o oturumda ayar/işaret yazmaz (eksik veriyle açılıp varsayılanları kaydetmesin), sonraki açılışta yeniden dener.
- Yazma, son sayfa gibi: uygulama ömürlü iş parçacığında; yazılamazsa (ör. kitap eklenirken) bekler ve yeniden denenir; ardışık kayıtlarda yalnız sonuncusu yazılır.
- c) Kopyalama (uygulama panosu, kaynaklı), ekran açık kalsın (FLAG_KEEP_SCREEN_ON), geri tuşu (K28) önceki görevlerden çalışıyor. Sıfırlama: onaydan sonra önce yer imi, vurgu, not, ayar ve son okunan sayfaların kopyası `files/yedek/okuyucu-sifirlama-<zaman>.json` dosyasına yazılır, kopya alınamazsa hiçbir şey silinmez. Sonra hepsi silinir; referans okuyucudaki gibi son okunan sayfalar da silinir (kitaplar kapakla açılır).
- Denetçi bulguları düzeltildi: doğrulamadan geçemeyen gelen öğe artık var olan vurgu/notu silmiyor (en önemlisi; çok uzun not kesiliyor, kaybolmuyor); taşıma hatasında yazma kapalı; taşıma bir kez ve ayarlar anahtar anahtar; geçici okuma hatasında eski dosya "bozuk" sayılmıyor; durum okunamadıysa sıfırlama reddediliyor; güncellemede metin sürümü ve oluşturma zamanı korunuyor.
- Testler (bu ortamda): core:database 87/87 (OkuyucuVerisi 13), uygulamanın saf Kotlin testleri 29/29. OkuyucuActivity ve KutuphaneDeposu'nun iş parçacığı mantığının birim testi yok (Android'e bağlı); telefonda denenmeli.
- Sürüm 0.9.0 (17). CI: 48736729793 (cfd6f0a) ve 48737578889 (düzeltmelerle) başarılı: derleme, birim testler, lint, INTERNET ve imza kontrolleri. Telefonda henüz denenmedi.
- Açık: Defterim ekranı hâlâ örnek veriyle; gerçek yer imi/vurgu/notları göstermesi kendi görevinde.

### 11.12.2026 · Görev 2.4 düzeltmesi (0.9.1) · Telefondaki geri bildirim
- Geri bildirim (0.9.0): eski işaretler ve aA ayarları çalışıyor. Okuyucuda vurgu ve yer imi Defterim'e düşmüyor; vurgu panelinde Kaydet ve Sil çalışmıyor; Defterim'deki notları istenince silebilmek gerekiyor.
- İnceleme: okuyucu bilgisayardaki tarayıcıda (Playwright, telefon ekranı) uydurma kitapla denendi: vurgu ekleme, renk değiştirme, not yazıp Kaydet, Sil ve yer imi doğru kaydı gönderiyor. Gönderilen kayıt veritabanına yazılıp Defterim'den okunuyor (DefterTest). İki sebep bulundu:
  1. Defterim örnek veriyle çalışıyordu, gerçek kayıtları hiç göstermiyordu.
  2. Kenardan kenara ekranda (Android 15+) klavye okuyucunun üstüne açılıyor ve not alanıyla Kaydet/Sil düğmelerini örtüyordu. Klavyeyi kapatmak için geri tuşuna basınca panel kaydetmeden kapanıyordu. Telefonda bu ikinci sebep doğrulanmadı (cihaz kaydı yok); en olası açıklama budur.
- Düzeltme: okuyucu bir kabın içinde; klavye açılınca kabın altı klavye kadar boşaltılıyor ve panel klavyenin üstünde kalıyor (manifestte `adjustResize`). Tarayıcıda ekran klavye kadar küçültülünce Kaydet görünür ve çalışır durumda.
- Defterim gerçek veriyle (kullanıcı isteği; PLAN Görev 4.1'in bir kısmı öne alındı):
  - Notlar, Vurgular ve Yer İmleri `library.db`'den; Pasajlar henüz kaydedilemediği için boş ve açıklamalı.
  - Arama ve sıralama (Esere göre / En yeni) korunuyor. Menüdeki sayılar gerçek; "Örnek" etiketi kalktı.
  - Kayda dokununca kitap o sayfada açılıyor.
  - Her kartta "Sil" var (Notlar'da "Notu sil": vurgu kalır). Her bölümde "Tümünü sil" var; silmeden önce onay isteniyor ve `files/yedek/defterim-silme-<zaman>.json` kopyası alınıyor. Kopya alınamazsa hiçbir şey silinmiyor.
  - Silmeden önce okuyucunun bekleyen kaydı yazılıyor; silinen kayıt geri gelmiyor.
- Denetçi bulguları düzeltildi: okuyucu iki kez açılamıyor (singleTop + 1 sn çift dokunuş engeli; eski kopya silineni geri getirebilirdi); bekleyen kayıt yazılamasa da Defterim okunuyor; silme hata metni düzeltildi; arama doluyken "Tümünü sil" gizli; süreç yeniden kurulunca okuyucu Defterim sayfasında değil son sayfada açılıyor.
- Kalan (Görev 4.1): kayda dokununca vurgunun kendisine kaydırma ve işaretleme (şimdilik yalnız o sayfa açılıyor; geri tuşu önce kitap kapağına gider), filtreler, dışa aktarma, "konum belirsiz" uyarısı, yedek dosyalarının temizliği (4.3).
- Testler (bu ortamda): core:database 91/91 (yeni DefterTest 4), DefterListesiTest 4/4. Sürüm 0.9.1 (18). CI: 48741158100 (27f4d96) ve 48741824407 (18ed3e7, denetçi düzeltmeleriyle) başarılı; release APK artifact 16499821281. Telefonda henüz denenmedi.


### 11.12.2026 · Görev 2.5 · Birebirlik turu
- Yöntem: referans okuyucu (`referans/okuyucu/demo.html`) ile Me'haz okuyucusu aynı uydurma kitaplarla (demo'nun kendi verisi) tarayıcıda, telefon boyutunda (393×851) açıldı. 1) Kod farkı satır satır çıkarıldı, 2) `ekran/` klasöründeki 10 görüntünün aynısı iki okuyucuda çekilip piksel piksel karşılaştırıldı, 3) OKUYUCU.md "Davranışlar" maddeleri otomatik denendi. Betikler: `araclar/birebir/calistir.sh` (yeniden çalıştırılabilir). Uygulama kodu değişmedi; APK 0.9.1 ile aynı.
- Sonuç: izinli uyarlamalar (ANDROID_UYARLAMA M1–M13, K28–K30) dışında fark bulunmadı. Davranış denemeleri 32/32 geçti.

| Konu | Referans | Me'haz | Durum |
|---|---|---|---|
| Sayfa görünümü (Türkçe, Arapça, zengin, Kâğıt/Sepya/Gece/Siyah) | ekran/01, 06, 07, 08 | Aynı yazı tipiyle çizilince piksel piksel aynı (%0,00 fark) | Aynı |
| Yazı tipi | Alt küme woff (ḥ ṣ ʿ yok) | Aynı ailelerin tam resmî dosyaları (OFL) | İzinli ("Yazı tipleri"); harf genişliği çok az farklı, bazı satırlar bir kelime önce/sonra kırılıyor |
| Okuma ayarları paneli | ekran/02–03 | Aynı içerik; üstte tutamaç, ✕ solda, başlık ortada; sonda "Okuma ayarlarını varsayılanlara döndür" | İzinli (K29, K30) |
| İçindekiler paneli | ekran/04 | Aynı; tutamaç ve ✕ solda | İzinli (K29) |
| Seçim çubuğu | ekran/05 | Aynı (sarı, yeşil, pembe, not, kopyala); dokunmatik düzeltmesi | İzinli (M7) |
| Kitap kapağı, geri tuşu | Yok (tarayıcı geçmişi) | Kapak; geri: panel → önceki sayfa / kapak → kapakta ikinci basış çıkar | İzinli (K28, M4) |
| Kütüphane, arama, işaretler sekmeleri | Okuyucu içinde | Compose ekranlarında (Kütüphane, Araştır, Defterim) | İzinli (M1) |
| Veri | Sayfa içine gömülü, localStorage | Sayfa sayfa köprüden, veritabanında | İzinli (M2, M3, M12) |
| Kopyalama, sıfırlama onayı, ekran açık, sistem çubuğu rengi | Tarayıcı | Uygulama | İzinli (M5, M6, M13) |
| Kitapta ara (üstteki büyüteç) | Var | Gizli | Görev 3.2'de gelir (bilinen eksik) |
| Ek: hata bildirimi, "Sayfa açılamadı" uyarısı, komşu sayfa önbelleği 12 | Yok | Var | Telefonda tanı ve güvenlik için; görünüm/davranış değişmez |

- Denenen davranışlar (hepsi ✔): kapak ve "Baştan oku"; kapakta çift geri ile çıkış; son sayfada açılma ve kaydedilme; dokununca çubukları gizle/göster; kaydırarak sayfa çevirme (kısa kaydırma çevirmez); önceki/sonraki; yer imi ekle/kaldır bildirimi; seçim çubuğu; kaynaklı kopya "— Kitap adı, s. N"; not = sarı vurgu + not paneli; vurgu paneli (alıntı, renk, not, Sil, Kaydet); panelin dışa dokunma, ✕ ve geri ile kapanması; sayfa değişince seçim çubuğunun kapanması; içindekilerde bulunulan başlık; içindekilerden atlayınca geri ile kapağa dönüş; gece temasının sistem çubuklarına bildirilmesi; varsayılanlara döndür; sıfırlamanın uygulama onayına gitmesi; dipnot paneli; "İlgili yazılar" bağlantısı; Arapça kitapta sağdan sola alt çubuk.
- Tarayıcıda denenemeyenler (telefonda bakılmalı): cam bulanıklığı, gerçek parmakla seçim tutamakları, 5.285 sayfalık kitapta kaydırıcı ve içindekiler hızı, döndürme.

### 11.12.2026 · Görev 3.1 · Normalizasyon ve dizin (Zor)
- Normalizasyon: `core/database/.../arama/AramaNormu.kt`, `normalize_reference.py`'nin adım adım karşılığı (NFKC, kesme işaretleri, I/İ/ı, hareke ve tatvil, elif/yâ/tâ marbûta/kâf katlama, Arap rakamları, harf-rakam dışı → boşluk). `normalization-tests.json`'daki 20 örneğin hepsi aynı sonuç. Ayrıca 3.000 rastgele metinde (Türkçe, Arapça, sunum biçimleri, hareke, Yunanca, işaretler) Python ile birebir aynı çıktı (vakalar `core/database/src/test/arama/`, üretici `araclar/arama/normalizasyon_vakalari.py`; elde 20.000 vakada da 0 fark). Yunanca Σ'nın kelime sonu kuralında Java ile Python farklıydı; Python gibi elle yazıldı.
- Sayfa metni: `SayfaMetni.kt` (referans `buildIdx`/`h2t`): p, q, h, H aranır; M, F, R, r, x ve aramaya girmeyen sayfalar (ns) girmez; H'de etiket ve dipnot numarası atılır.
- Dizin: `AramaDizini.kt`, `page_fts` (FTS5 trigram, rowid = page.id) normalize metinle. Kitap kitap, 200 sayfalık partiler; her parti dizini ve ilerlemeyi tek işlemde yazar → kesilirse kaldığı yerden sürer, tekrar çalışması bir şey değiştirmez. Metin sürümü veya normalizasyon sürümü değişirse o kitap baştan dizinlenir; olmayan sayfaların dizini silinir; FTS5 bütünlük denetimi başarısızsa dizin güvenle yeniden kurulur (kaynak metne dokunulmaz). "Hazır" yalnız bütün kitaplar bitince.
- Şema v3 (`semalar/v3-arama-dizini.sql`): yalnız yeni `search_index` tablosu (ilerleme kaydı). Geçişten önce yedek alınır; v2→v3 geçişinde veri korunuyor (test).
- Uygulama: dizinleme her açılışta ve kitap eklenince arka planda (düşük öncelik) çalışır. Menü → Yönetim → Depolama ve Yedek → "Arama dizini" satırı gerçek ilerlemeyi gösterir (hazır/toplam sayfa). Arama ekranı henüz bağlı değil (Görev 3.2).
- Hız (bilgisayarda, 9 kitap / 10.647 uydurma sayfa, sayfa başı ~2.500 harf): dizinleme 6,3 sn; hazırken tekrar çalışma 34 ms (bütünlük denetimiyle 0,9 sn, oturumda bir kez); bir arama 12 ms; veritabanı 119 MB (dizin dahil). Telefonda daha yavaş olacaktır; ölçülmedi.
- Testler (bu ortamda): core:database 107/107 (yeni: AramaNormu 3, SayfaMetni 3, AramaDizini 9, v2→v3 geçişi). CI 48746293376 (122a131) ve 48747951516 (2c326c3, denetçi düzeltmeleriyle) başarılı; release APK artifact 16501677934. Telefonda henüz denenmedi. Sürüm 0.10.0 (19).
- Denetçi bulguları düzeltildi: dizin yalnız gerçekten bozuksa (SQLITE_CORRUPT) yeniden kurulur, kilit beklemesi gibi hatalarda dizine dokunulmaz; bütünlük denetimi artık kendiliğinden çalışmaz (yazma kilidini saniyelerce tutuyordu); dizinleme 300 MB'tan az boş yer kalınca durur ve "yer az" gösterir; ilerleme bellekte sayılır (büyük kütüphanede gereksiz sayım yok); normalizasyon bağlantı kilidi dışında; sayfa metninde nbsp, Unicode boşluklar ve yarım HTML kodları referans `h2t` gibi; dizin satırı URUN.md adlarına uysun diye "Depolama ve Yedek" içine taşındı.
- Not (Görev 4.3): şema geçişleri her seferinde `library.db`'nin tam yedeğini alıyor; eski yedekler birikiyor, temizlik o görevde.
- Açık: Android'in Unicode tablosu bilgisayardakinden biraz farklı olabilir (çok nadir harflerde); Türkçe ve Arapça için fark beklenmez. Telefonda denenmedi.

