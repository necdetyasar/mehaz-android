# PLAN — sıfırdan çalışan uygulamaya

Aşama sırası ve kapsamın **tek yetkili belgesi** budur. Kullanım: Claude Code'da `/gorev X.Y`.

**Zorluk:** `Standart` = varsayılan model ve seviye. `Zor` = seviyeyi bir kademe artır; bitirince `denetci` alt ajanı çalışır.
**Tek seferde** görev bölünmez. **Parçalı** görevde parçalar (a, b, c…) sırayla yapılır; her parça derlenir ve testten geçer.

## Sürüm kapıları
| Sürüm | Aşamalar | Ne olur |
|---|---|---|
| v1.0 | 0–4 | Kitaplar içe aktarılır, birebir okuyucu, Lafız araması, Defterim, yedek. Günlük kullanıma hazır. |
| v1.5 | 5 | Hıfz sekmesi: plan, tekrar, ezber, hatırlatma, gelişim. Modelsiz çalışır. |
| v2.0 | 6 | Yerel model, Hibrit ve Nakil arama, MİM (Tahkik · Mütalaa · Sohbet). |
| v2.5 | 7 | Nida: yazılı ve sesli sohbet, hafıza, davranış motoru, sesli hatırlatma. |
| v3.0 | 8–9 | Yeni kitap ekleme: TXT, PDF, OCR. |
| v3.5 | 10 | Ezber kontrolü (tilavet tanıma). |
| sonrası | — | `docs/VIZYON.md` (EPUB/DOCX, ilmî araçlar, kırık mana…) |

## Her görevin bitiş şartı
Derleniyor · testler geçiyor (geçmeyenler açıkça yazılı) · INTERNET izni yok · eski kullanıcı verisi korunuyor · STATUS.md güncel · kullanıcıya telefonda kontrol listesi verildi.

---
## Aşama 0 — Kurulum

### 0.1 Boş uygulama ve otomatik APK · Tek seferde · Standart
Oku: `docs/07_KALITE/DERLEME.md`, `docs/04_MIMARI/MIMARI.md` (Teknoloji, Modüller)
- Gradle (Kotlin DSL, version catalog), Kotlin, Compose; `tr.mehaz.app`; minSdk 35; sürümler sabit.
- Yalnız `:app` modülü. Ekranda "Me'haz" ve sürüm numarası.
- INTERNET izni yok; birleştirilmiş manifest kontrolü CI'da başarısız olur. `allowBackup="false"`.
- GitHub Actions: derleme, birim test, lint, indirilebilir debug APK (artifact).
- Bu ortamda (Claude Code bulut oturumu) `./gradlew assembleDebug` çalışıyor mu dene; sonucu STATUS.md'ye yaz. Çalışmıyorsa derleme ve APK'nın tek kaynağı GitHub Actions'tır.

Telefonda: APK Actions sayfasından indirilir, kurulur, açılır.

### 0.2 Sabit imza · Tek seferde · Standart
Oku: `docs/07_KALITE/DERLEME.md` (İmza)
- Tek imza anahtarı; açık hâli depoya, günlüğe, artifact'a yazılmaz. Release APK bu anahtarla imzalanır.
- Kullanıcıya telefondan yapılabilecek adımlar: anahtarı oluşturma, GitHub Secrets'a ekleme, iki ayrı yere yedekleme.

Telefonda: yeni sürüm eskisinin üzerine kurulur (0.1'in APK'sı bir kez kaldırılabilir).

## Aşama 1 — Tasarım ve uygulama kabuğu

### 1.1 Tema, yazı tipi, simge, sekmeler · Tek seferde · Standart
Oku: `docs/02_TASARIM/TASARIM.md` (1–4), `docs/02_TASARIM/DESIGN_TOKENS.json`, `docs/02_TASARIM/native-kit-starter/`, `docs/01_URUN/URUN.md` (Gezinme)
- `:core:designsystem` modülü; tokenlardan tema; açık, koyu, sepya, sistem. Dinamik renk yok.
- Yazı tipleri resmî tam dosyalarla ve OFL lisans metniyle (bulunamazsa referanstaki alt kümeler geçici; STATUS'a yaz).
- Uygulama simgesi logodan. Alt çubuk 3 sekme (Araştır · Kütüphane · Menü; K27 ile Ara ve Araştır birleşti); bileşen 4 sekmeyi de destekler (Hıfz, Görev 5.6'da görünür).

Telefonda: temalar ve sekmeler.

### 1.2 Cam alt çubuk ve paneller · Tek seferde · Zor
Oku: `docs/02_TASARIM/TASARIM.md` (5 Cam, 6 Hareket)
- Haze kütüphanesi (kararlı sürüm, sabit, lisans kaydı) ile gerçek arka plan bulanıklığı; kapatılabilir; opak yedek aynı yerleşim.

Telefonda: uzun liste kayarken alt çubukta takılma yok; cam kapatılabiliyor.

### 1.3 Araştır (arama), Kütüphane, Menü ekranları (örnek veriyle) · Tek seferde · Standart
Oku: `docs/01_URUN/EKRANLAR.md` (Araştır, Kütüphane, Menü), `docs/02_TASARIM/TASARIM.md` (7 Kapak), `docs/01_URUN/URUN.md` (Görünürlük, Adlandırma)
- Veriler uydurmadır ve "Örnek" etiketlidir. Kapak şablonu (2:3, ilim dalı rengi) burada kurulur.
- Araştır ekranında büyük logo ve "Me'haz"; altında yazı yok.

Telefonda: **görünüm onayı.** Kullanıcı beğenmeden Aşama 2'ye geçilmez.

## Aşama 2 — Okuyucu ve kitaplar
Bu aşamanın her görevinde oku: `docs/03_OKUYUCU/` ve `referans/okuyucu/`.

### 2.1 Okuyucu WebView'de · Tek seferde · Zor
- `ANDROID_UYARLAMA.md` güvenlik kurulumu, köprü iskeleti; demo verisi APK içinde.
- Referans kodu `app` varlıklarına uyarlanır; yalnız ANDROID_UYARLAMA'daki maddeler değişir (dokunma hatası düzeltmesi dahil).

Telefonda: uçak modunda açılır; cam, ayarlar, içindekiler, vurgu, Arapça sayfa çalışır. **Bu geçmeden devam edilmez.**

### 2.2 Veritabanı ve Kütüphane.html içe aktarma · Parçalı · Zor
Oku: `docs/04_MIMARI/VERI.md`, `docs/04_MIMARI/semalar/v1-reader.sql`
- a) `:core:database`: **paketli SQLite** (NDK ile derlenen amalgamation; FTS5 açık; ileride sqlite-vec aynı derlemeye eklenecek). FTS5 trigram çalıştığı testle gösterilir. İnce Kotlin erişim katmanı, geçiş altyapısı. Room kullanılmaz (D07).
- b) Ayrıştırıcı, HTML temizliği (`KITAP_BICIMI.md`) ve testleri (uydurma veriyle).
- c) Dosya seçici, ilerleme, iptal, rapor; aynı dosya ikinci kez kopya üretmez.

Telefonda: 9 kitap, 10.647 sayfa; rapor kitap başına sayfa sayısını gösterir.

### 2.3 Okuyucuyu gerçek kitaplara bağlama ve kapaklar · Tek seferde · Zor
Oku: `docs/02_TASARIM/TASARIM.md` (7 Kapak), `docs/05_ARAMA_MIM/veri/taxonomy.json`
- Sayfa, içindekiler, son konum; Kütüphane rafları gerçek kitaplarla; örnek veriler kalkar.
- Kitap bilgisi düzenleme (ad, müellif, ilim dalı, cilt) ve kapağın otomatik güncellenmesi.

Telefonda: 5.285 sayfalık kitap akıcı; kapatıp açınca aynı sayfa; ilim dalı değişince kapak rengi değişir.

### 2.4 Kişisel işaretler ve ayarlar · Parçalı · Zor
- a) Okuma ayarları. b) Yer imi, vurgu, not. c) Kopyalama, ekran açık, geri tuşu, sıfırlama.

Telefonda: `OKUYUCU.md` ayar tablosunun her satırı.

### 2.5 Birebirlik turu · Tek seferde · Standart
- `referans/okuyucu/ekran/` ve `OKUYUCU.md` davranışları madde madde karşılaştırılır; fark tablosu STATUS.md'ye.

Telefonda: eski HTML ile yan yana karşılaştırma.

## Aşama 3 — Arama

### 3.1 Normalizasyon ve dizin · Tek seferde · Zor
Oku: `docs/05_ARAMA_MIM/ARAMA.md` (1–3), `docs/05_ARAMA_MIM/veri/normalize_reference.py`, `normalization-tests.json`
- Kotlin karşılığı bütün örnekleri geçer; mevcut kitaplar dizinlenir; kesilirse kaldığı yerden sürer.

### 3.2 Araştır ekranında Lafız ve kitapta ara · Tek seferde · Zor
Oku: `docs/05_ARAMA_MIM/ARAMA.md` (4–5), `docs/01_URUN/EKRANLAR.md` (Araştır), `docs/03_OKUYUCU/OKUYUCU.md` (son bölüm)
- Lafız modu (Tam ifade / Tüm kelimeler), kitap kapsamı, eser başına üç pasaj, devamını yükle, geçmiş.
- Hibrit ve Nakil düğmeleri bu sürümde **görünmez** (Görünürlük kuralı).

Telefonda: Türkçe ve Arapça arama; sonuç doğru sayfayı boyalı açar; geri dönünce sonuçlar yerinde.

## Aşama 4 — v1.0

### 4.1 Defterim · Tek seferde · Standart
Oku: `docs/01_URUN/EKRANLAR.md` (Defterim)

### 4.2 Yedek ve geri yükleme · Parçalı · Zor
Oku: `docs/04_MIMARI/VERI.md` (Yedek)
- a) Yedek al. b) Doğrula ve geri yükle (önce deneme gösterimi).

Telefonda: yedekten kitap, not ve konum geri gelir.

### 4.2c Yönetim ekranı sadeleştirme ve kitap silme · Tek seferde · Standart
Oku: `docs/01_URUN/EKRANLAR.md` (Menü › Yönetim), K35, K36
- Kitap Ekle kartı: tek satır özet + "Dosya seç"; ilerleme düğmenin içinde; sonuçta her kitap yeşil tik / kırmızı çarpı (sebep); ekrandan çıkınca başarılılar kaybolur, eklenemeyenler kalır. "Eklenen kitaplar" listesi yok.
- Yedek ayrı kart: kapsam seçimi (Kişisel / Tam), "Yedek al" ve "Geri yükle"; ilerleme düğmenin içinde; başarı birkaç saniye tikle görünüp düğmeler geri gelir, hata kalır; deneme gösterimi alttan açılan panelde.
- Depolama yer tutucusu kalkar (4.3'te gerçek veriyle gelir); arama dizini yalnız hazırlanırken veya sorun varsa görünür.
- Kitap silme: Kütüphane'de kapağa uzun bas › "Kitabı sil". Onay penceresinde sayılar; kitaba ait not/vurgu/yer imi/pasaj yalnız kutu işaretlenirse silinir. Kitap, sayfalar, içindekiler, son sayfa, dizin tek işlemde gider; sonra veritabanı küçültülür.

Telefonda: Yönetim sade; kitap silinir, notlar seçime göre kalır veya gider, kitap yeniden eklenince saklanan notlar geri gelir.

### 4.3 Sistem kaydı, depolama, temizlik · Tek seferde · Standart
Oku: `docs/04_MIMARI/VERI.md` (Temizlik), `docs/01_URUN/EKRANLAR.md` (Sistem)

### 4.4 Süzgeçler: Araştır ve Defterim · Tek seferde · Standart
Oku: `docs/05_ARAMA_MIM/ARAMA.md` (4), `docs/01_URUN/EKRANLAR.md` (Araştır, Defterim)
- Araştır: + panelinde Kapsam'ın altında süzgeç: müellif, eser, dil (ilim dalı Kapsam'da, K32). Seçim hapında özet; süzgeç yüzünden sonuç yoksa sebep ve "Süzgeci kaldır".
- Defterim: filtre (eser, tarih aralığı, vurgu rengi); arama ve sıralamayla birlikte çalışır; "Bu bölüm" dışa aktarması süzülmüş kayıtları alır.
- Kullanıcı isteğiyle eklendi (11.12.2026): belgede vardı, hiçbir kartta yoktu.

Telefonda: müellif seçince yalnız onun kitaplarından sonuç; dil "Arapça" seçince yalnız Arapça kitaplar; Defterim'de bir eser ve yeşil renk süzülünce sayılar doğru.

### 4.5 Eksik kalanlar: ilk açılış, Görünüm ayarları, kitap arşivi · Tek seferde · Standart
Oku: `docs/01_URUN/URUN.md` (Akışlar › İlk açılış), `docs/01_URUN/EKRANLAR.md` (Kütüphane, Menü › Görünüm)
- İlk açılış: kısa ve atlanabilir; tema seçimi, Kütüphane.html ekleme (Kitap Ekle'ye götürür). Hesap yok, izin istenmez. Bir kez gösterilir.
- Menü › Görünüm: yazı ölçeği (uygulama arayüzü; okuyucunun kendi ayarı ayrı kalır) ve hareket azaltma (Sistem · Açık · Kapalı).
- Kütüphane: kapağa uzun basınca "Arşivle"; arşivdeki kitap raflarda ve aramada görünmez, "Arşiv" listesinden geri alınır; kitap ve kişisel kayıtlar silinmez (şema değişikliği = geçiş + test + yedek).
- Kullanıcı onayıyla eklendi (11.12.2026): Aşama 0–5 analizinde belgede olup hiçbir kartta olmadığı bulundu.

Telefonda: uygulama verisi silinince ilk açılış görünür, atlanabilir, bir daha çıkmaz; yazı ölçeği büyüyünce menüler büyür; bir kitap arşivlenince raftan ve aramadan kalkar, geri alınınca notlarıyla döner.

**v1.0: uygulama günlük kullanıma hazır.**

## Aşama 5 — Hıfz çekirdeği (modelsiz)
Bu aşamanın her görevinde oku: `docs/06_HIFZ_NIDA/HIFZ.md` ilgili bölüm ve `docs/04_MIMARI/semalar/hifz.sql`.

### 5.1 Hıfz veritabanı ve Kur'an metni · Tek seferde · Zor
- Ayrı `hifz.db` (aynı paketli SQLite). `:feature:hifz` ve `:domain:hifz` modülleri.
- Tanzil metnini kullanıcı dosya seçiciyle verir; biçim, ayet sayısı (6.236) ve özet kontrolü; lisans bildirimi saklanır.
- Ayet görünümü (sure/cüz/sayfa seçimi), Amiri Quran yazı tipi.

Telefonda: Fâtiha ve Bakara'nın ilk ayetleri doğru; uçak modunda açılıyor.

### 5.2 Ezber ekranı ve tilavet · Tek seferde · Zor
- Tilavet seslerini kullanıcı ekler (sure veya cüz bazında, dosya seçiciyle).
- Bak/gizle, ilk kelime ipucu, ayet tekrar sayısı (1/3/5/7/10), aralık döngüsü (A–B), ayetler arası duraklama.
- Media3 ile oynatma; arka planda ve kilit ekranında devam.

Telefonda: bir ayeti 5 kez, sonra aralığı döngüyle dinle; ekran kapanınca ses sürer.

### 5.3 Tekrar motoru · Tek seferde · Zor
- **Önce:** `hifz.db` yedeğe girer (Kişisel ve Tam yedek, geri yükleme; VERI.md "Hıfz verisi"). Ezber kaydı bundan sonra oluşur.
- Yeni Ders · Yakın Tekrar · Eski Tekrar döngüsü + FSRS-6 (resmî FSRS-Kotlin; altın test verisiyle karşılaştırma).
- Değerlendirme: Tekrar · Zor · İyi · Kolay; "Yarım kaldı" ayrı. Geri al.
- Kurulum sihirbazı: mevcut ezber, günlük süre, hoca düzeni.

Telefonda: bir bölümü değerlendir, ertesi günün planında doğru yerde gör.

### 5.4 Günlük plan ve Bugün ekranı · Tek seferde · Standart
- Bugün ekranı: "2 dakikayla başla", günün görevleri, bekleyen tekrar. Kaçırılan günler bildirim yağmuru üretmez.

### 5.5 Hatırlatma motoru · Parçalı · Zor
Oku: `docs/06_HIFZ_NIDA/HATIRLATMA.md`, `docs/06_HIFZ_NIDA/politika.json`
- a) **Önce Xiaomi denemesi:** kesin alarm, ekran kapalı, pil tasarrufu, yeniden başlatma; sonuç STATUS'a.
- b) Politika motoru (sessiz saat, günlük sınır, bekleme süresi, sürüm kontrolü) + birim testleri (`senaryolar.json`).
- c) Bildirim, ertele, bugün durdur; izin reddinde uygulama içi kutu.

Telefonda: sessiz saatte hatırlatma gelmez; günlük sınır aşılmaz; telefon yeniden başlayınca hatırlatma sürer.

### 5.6 Gelişim, motivasyon, Hıfz bölümleri · Tek seferde · Standart
- Gelişim ekranı (7/30 gün, zayıf bölgeler; az veride "henüz yeterli veri yok").
- Motivasyon metinleri paketi (`docs/06_HIFZ_NIDA/motivasyon.json`; ayet/hadis içermez).
- ~~Hıfz sekmesi alt çubukta görünür~~ — K38 ile Görev 5.1 revizyonunda açıldı (11.12.2026). Burada: Bugün · Ezber · Gelişim bölüm seçicisi.

**v1.5**

## Aşama 6 — Yerel model ve MİM
Bu aşamanın her görevinde oku: `docs/05_ARAMA_MIM/MODELLER.md`.

### 6.1 Model denemesi · Tek seferde · Zor
- llama.cpp resmî Android bağlamasından (`examples/llama.android`) uyarlanan `:native:llm` modülü; commit sabit; 16 KiB hizalı.
- Gemma 4 E4B ve Qwen3.5 4B (Q4_K_M) kullanıcı tarafından dosya seçiciyle verilir; hız, ilk token, bellek, ısı ölçülür; 10 Türkçe + 10 Arapça soru.
- Sonuç ve seçim `docs/08_KARARLAR.md`'ye.

### 6.2 Model Merkezi · Parçalı · Zor
- a) İçe aktarma, özet doğrulama, manifest. b) Canlı bellek planlaması, rol başına etkin model. c) Silme, geri dönüş, test düğmesi.

### 6.3 Anlam dizini ve Hibrit · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/ARAMA.md` (6–7)
- a) EmbeddingGemma (ONNX Runtime) + sqlite-vec paketli SQLite'a. b) Arka planda dizinleme, kaldığı yerden. c) Hibrit (RRF) ve + panelinde Hibrit seçeneği.

### 6.4 Nakil modu · Tek seferde · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md` (Kanıt kapısı)

### 6.5 Araştır'da MİM kipi: Tahkik · Mütalaa · Sohbet · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md`, `docs/01_URUN/EKRANLAR.md` (Araştır › MİM kipi)
- a) Sohbet altyapısı, geçmiş, durdur. b) + panelinde üç mod ve kapsam seçimi (K27; açılış kipi Lafız kalır). c) MİM cevabının kitap sonuçlarından ayrı görünümü.

### 6.6 İddia doğrulama ve kaynak açma · Parçalı · Zor
- Alıntı eşleşmesi, kaynak kartı, okuyucuda tam yerin açılması, Defterim'e kaydet.

**v2.0**

## Aşama 7 — Nida
Bu aşamanın her görevinde oku: `docs/06_HIFZ_NIDA/NIDA.md`.

### 7.1 Nida yazılı sohbet · Tek seferde · Zor
- Nida kişiliği, Hıfz bağlamı (plan, ilerleme), dinî soruyu MİM Tahkik'e yönlendirme ve kaynak kartıyla gösterme.
- Giriş noktaları: Hıfz ekranındaki Nida düğmesi ve uygulama simgesine uzun basınca açılan "Nida ile konuş" kısayolu.

### 7.2 Hafıza (OpenAmika uyarlaması) · Parçalı · Zor
Oku: `docs/06_HIFZ_NIDA/HAFIZA.md`
- a) OpenAmika'yı sabit commit'te incele, `brain/` hafıza kodunun Kotlin karşılığını tasarla, lisans bildirimi.
- b) Hafıza kayıtları, kanıt bağları, geri çağırma (BM25 + EmbeddingGemma). c) Hafızam ekranı: gör, düzelt, sil.

### 7.3 Davranış motoru ve muhasebe · Tek seferde · Zor
- Strateji istatistikleri, haftalık muhasebe önerisi (kullanıcı onayıyla).

### 7.4 Türkçe dinleme · Tek seferde · Zor
- sherpa-onnx; seda-v0.2-tiny ve Türkçe Whisper (base) karşılaştırması; bas-konuş, düzenlenebilir metin.

### 7.5 Türkçe konuşma · Tek seferde · Zor
- Zerre, Okur ve seda-tts telefonda denenir; kullanıcı dinleyip seçer. Nida cevaplarını sesli okur, kesilebilir.

### 7.6 Sesli hatırlatma · Tek seferde · Standart
- Hatırlatma sesleri önceden hazırlanır; alarm anında model çalışmaz.

**v2.5**

## Aşama 8 — Yeni kitap: TXT ve PDF
Oku: `docs/05_ARAMA_MIM/BELGE_ISLEME.md`

### 8.1 PDF denemesi · Tek seferde · Zor
Kullanıcıdan Türkçe ve Arapça metinli birer PDF istenir. `PdfRenderer` metni doğru sırada veriyor mu, konum bilgisi, içindekiler; değilse lisansı uygun kütüphane. Sonuç KARARLAR'a.
### 8.2 TXT ekleme ve İşlem Merkezi · Tek seferde · Standart
### 8.3 Metinli PDF → kitap biçimi · Parçalı · Zor
### 8.4 Özgün PDF sayfası görünümü · Tek seferde · Zor
Okuyucuya düğme eklemeden önce yerleşim kullanıcıya onaylatılır.

## Aşama 9 — OCR
Oku: `docs/05_ARAMA_MIM/BELGE_ISLEME.md` (OCR)
### 9.1 OCR denemesi (kalite ve süre) · Tek seferde · Zor
### 9.2 Sayfa sayfa OCR, kaldığı yerden · Parçalı · Zor
### 9.3 "OCR – kontrol edilmedi" etiketi ve düzeltme · Tek seferde · Standart

## Aşama 10 — Ezber kontrolü
Oku: `docs/06_HIFZ_NIDA/HIFZ.md` (Ezber kontrolü)
### 10.1 Tilavet tanıma denemesi · Tek seferde · Zor
FastConformer-Quran ve Tilawi aynı kayıtlarla karşılaştırılır; ölçüm STATUS'a.
### 10.2 Kelime hizalama ve uyarı · Parçalı · Zor
Hoca doğrulamalı kabul testi (`docs/07_KALITE/TEST.md` T-ASR) geçmeden otomatik uyarı kapalı kalır.

---
## Görünürlük özeti
Henüz yapılmamış özellik arayüzde görünmez. Ayrıntı: `docs/01_URUN/URUN.md` (Görünürlük).
