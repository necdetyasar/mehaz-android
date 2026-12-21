# PLAN — sıfırdan çalışan uygulamaya

Aşama sırası ve kapsamın **tek yetkili belgesi** budur. Kullanım: Claude Code'da `/gorev X.Y`.

**Zorluk:** `Standart` = varsayılan model ve seviye. `Zor` = seviyeyi bir kademe artır; bitirince `denetci` alt ajanı çalışır.
**Tek seferde** görev bölünmez. **Parçalı** görevde parçalar (a, b, c…) sırayla yapılır; her parça derlenir ve testten geçer.

## Sürüm kapıları
| Sürüm | Aşamalar | Ne olur |
|---|---|---|
| v1.0 | 0–4 | Kitaplar içe aktarılır, birebir okuyucu, Lafız araması, Defterim, yedek. Günlük kullanıma hazır. |
| v1.5 | T | Nihai tasarım: bütün ekranların son hâli (K42). Henüz çalışmayan bölümler "Önizleme · vX" etiketiyle görünür. Hıfz ve tilavet kalktı. |
| v2.0 | 6 | Yeni düzen (K59, K60): Araştır · Kütüphane · Defterim · Ayarlar; Me'haz › Bul, Mim › Sor · Sohbet · Vird; yerel model, Model Merkezi, iki dilli kaynaklı cevap (Türkçe soru → Türkçe ve Arapça kaynak), tercüme ve kırık mana, sohbet geçmişi. |
| v2.5 | 7 | Vird (MİM sekmesinin içinde): ezber defteri, hatırlatmalar, yazılı ve sesli sohbet, hafıza, haftalık değerlendirme. |
| v3.0 | 8 | Yeni kitap ekleme: TXT, PDF, İşlem Merkezi. |
| v3.5 | 9 | OCR: taranmış PDF'yi metne çevirme. |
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

## Aşama 5 — Hıfz çekirdeği (K42 ile kapandı)
5.1 yapıldı (Kur'an metni, ayet görünümü). 5.2 (ezber ekranı ve tilavet) yapıldı ama telefonda onaylanmadan kullanıcı kararıyla kaldırıldı; 5.3–5.6 iptal. Kullanıcı ezberi Mushaf'tan yapar; uygulamada Arapça Kur'an metni ve tilavet oynatıcısı yoktur. Ezber takibi ve hatırlatmalar Vird'e taşındı (Aşama 7).

## Aşama T — Nihai tasarım ve arayüz iskeleti (K42)
Oku: `docs/08_KARARLAR.md` K42, `docs/01_URUN/EKRANLAR.md`.

### T.1 Nihai tasarım ve temizlik · Parçalı · Zor
- a) Tasarım: bütün ekranların son hâli tasarım tuvalinde (kullanıcı onaylı); her bölümde hangi sürümde çalışacağı yazılı.
- b) Temizlik: Hıfz sekmesi, Kur'an metni, tilavet ve Media3 kalkar; telefondaki `hifz.db` ve tilavet dosyaları silinir (kitap, Defterim, ayar verisine dokunulmaz). Araştır + panelindeki MİM seçenekleri kalkar.
- c) Yerleşim: alt çubuk **Araştır · MİM · Kütüphane · Menü**. Kütüphane sağ üstte ⚙ (kitap ekle, arama dizini, arşiv, kitap depolaması). Menü: Defterim · Görünüm · Yedek ve geri yükleme · Sistem · Hakkında (Yönetim kalkar).
- d) MİM sekmesi önizlemesi: ana sayfa, sohbet (Tahkik · Mütalaa · Sohbet · Vird), geçmiş, ezber defteri, hatırlatmalar, Hafızam, MİM ayarları (Modeller). Henüz çalışmayan her ekran "Önizleme · v2.0/v2.5" etiketli; örnek sohbet ve örnek veriler "Örnek" etiketli ve kaydedilmez. Kaynak kartlarında uydurma kaynak yoktur, yer tutucu vardır.

Telefonda: alt çubukta MİM var, Hıfz yok; Kütüphane ⚙ kitap eklemeyi açar; Menü'de Yedek var; MİM'de örnek soru sorulunca "Örnek" etiketli cevap gelir; kitaplar, notlar, ayarlar yerinde.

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

### T.2 Asistan iskeleti (1.15.0) · Tek seferde · Zor
Oku: `docs/08_KARARLAR.md` (K54)
- Sekme adı Asistan; Mim · Vird · Ayn ortak arayüz, ayrı tanım; Ayn için ayrı model yuvası; Claude benzeri çekmece; kategorili Ayarlar; library.db geçiş 8 (kip `ayn`). Kullanıcı isteğiyle 6.5b'den önce yapıldı.

### 6.5 MİM sekmesi: Tahkik · Mütalaa · Sohbet · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md`, `docs/01_URUN/EKRANLAR.md` (MİM)
- a) Sohbet altyapısı, geçmiş (ara, sabitle, yeniden adlandır, sil), durdur. b) Kip ve kapsam seçimi sohbetin altında (K42; Araştır yalnız kelime araması). c) Kaynak kartları; Araştır sonuçlarında "MİM'e sor". (a 1.14.0, b 1.16.0, c 1.17.0 — K57)

> **K59 (14.12.2026):** 6.5c ve 6.6a telefonda denendi; Mim kelime aramasına dayandığı için Arapça kaynağa ulaşamadı. Aşağıdaki T.3 ve 6.6–6.9 eski 6.6 (a–d) ve 6.7'nin (a–c) yerine geçer. 6.6a (1.18.0) yapıldı ama sıralaması 6.6'da kaldırılır.

### T.3 Yeni düzen: Araştır birleşimi, alt çubuk, Ayarlar, Mim çatısı · Parçalı · Zor
Oku: `docs/08_KARARLAR.md` K59, K60, `docs/01_URUN/URUN.md` (Gezinme, Adlandırma), `docs/01_URUN/EKRANLAR.md`. Her parçadan sonra APK ve telefonda kontrol.
- a) **Alt çubuk ve sekmeler:** Claude tarzı düz, yazısız çubuk; Araştır · Kütüphane · Defterim · Ayarlar. Araştır = bugünkü Müzakere ekranı, girişte Me'haz logosu ve "Me'haz"; eski Araştır sekmesi geçici olarak + menüsünden açılır (b'ye kadar). Defterim sekmeye çıkar. Uygulama Araştır ile açılır; kök ekranda geri hareketi uygulamadan çıkar (iki kez).
- b) **Ayarlar sekmesi ve geri dönüş:** bütün ayarlar tek yerde (K60 madde 2); Araştır çekmecesi ⚙ ve Kütüphane ⚙ kalkar; kısayollar (boş Kütüphane'de Kitap ekle, model uyarısında Modeller ›). Her ayar sayfasında sol üstte yuvarlak geri oku ve kenardan kaydırma aynı işi yapar (K60 madde 3); ortak bileşen, bütün alt sayfalarda.
- c) **Bul kipi:** eski Araştır araması aynı algoritmayla (+ menüsünde Me'haz › Bul; Kapsam, Süzgeç, Tam ifade · Tüm kelimeler, anlamca). Sonuç ekranda "N sonuç · K kitap" ve bugünkü sonuç listesi (dal grupları, Devamı, okuyucuda boyalı açılış, dönüşte yer korunur). Geçmiş tutmaz; sohbet açmaz. Okuyucu ve kitap panelindeki "Kitapta ara / bu kitapta ara" bağlantıları Bul'a kapsamıyla gelir. Eski arama geçmişi ve Geçmiş anahtarı kalkar.
- d) **Mim çatısı ve temizlik:** + menüsü Me'haz (Bul) · Mim (Sor · Sohbet · Vird); Ayn ve `llm.ayn` yuvası kalkar; Vird V logosu kalkar; çekmece sadeleşir. Tek seferlik onaylı silme: bütün sohbetler ve arama geçmişi (K60 madde 6; "Önce yedek al"; test: kitap, Defterim, ayar verisi korunur).
- e) **Sor'a geçiş:** Tahkik ve Mütalaa → Sor; tek Kapsam (Tüm kütüphane · dal · seçili kitaplar) ve Süzgeç Bul ile ortak; Katı mod Sor ayarı; Nakil adı ve "Mim'e sor" düğmesi kalkar. (Sor'un yeni iki dilli akışı 6.6'da.)
- f) **Belgeler ve son temizlik:** eski Araştır ve Menü ekranlarının artıkları, URUN (Gezinme, Adlandırma), EKRANLAR, REHBER, ilk açılış ekranının metinleri, lisans ekranı yeri, testler (sekme adları, kipler).
Telefonda: dört simgeli düz çubuk; Bul eskisi gibi arar; ayarlar tek yerde ve her sayfada geri oku ile kaydırma çalışır; sohbetler ve arama geçmişi onayla silindi, kitaplar ve Defterim yerinde.

### 6.6 Sor: iki dilli kaynaklı cevap · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md` (Akış, Kanıt kapısı), K50, K59.
- a) **Soru çözümü:** dil modeli sorudan yalnız arama terimleri üretir (kısa JSON: Arapça ve Türkçe terim listeleri; izin listesi dışı çıktı atılır; kod doğrular: harf kümesi, uzunluk, sayı). Model yoksa ya da çıktı bozuksa Türkçe anahtar kelimelerle devam edilir ve bu ekranda söylenir. Terimler kaynak sayılmaz; istenirse "Aranan: …" satırında görünür.
- b) **Getirme:** iki dilde Lafız (Tüm kelimeler, yakınlık penceresi) + anlam (Arapça ve Türkçe sorgu) → kanıt kapısı → pasaj, bulunduğu paragraf ve bölüm başlığıyla (belirteç bütçesine göre kırpılır). Kapsam ve Süzgeç uygulanır; dizini bitmemiş kitap "kısmî" diye söylenir. 6.6a'nın kelime puanlı sıralaması kalkar.
- c) **Eleme ve cevap:** model adayları soruya göre eler (ilgili / ilgisiz); yalnız ilgililer numaralanır ve modele gider; cevap Türkçe, [n] atıflı; kartlar yalnız kullanılan pasajlar (ötekiler kapalı "Diğer bulunan pasajlar"). Katı modda model yazmaz, elenmiş pasajlar gösterilir. Aşamalar ekranda: "Soru çözülüyor · Kütüphanede aranıyor · Pasajlar okunuyor · Yazıyor"; Durdur her aşamada.
- d) **Kalite seti:** kullanıcının gerçek soruları (ör. mestler üzerine meshin süresi, teyemmümün yapılışı, abdestin farzları) beklenen kitap ve sayfalarıyla telefonda ölçülür: doğru pasaj ilk 5'te mi, Arapça kaynak geldi mi, süre. Sonuç STATUS'a; kapı gevşetilmez.
Telefonda: mesh süresi sorusunda "bir gün bir gece / üç gün üç gece" pasajı gelir; Arapça kitapta karşılığı varsa o da gelir; ilgisiz pasaj kart olmaz.
- **K67 (1.24.1, kullanıcı kararı):** d) Ayarlar › Arama ölçümü olarak yapıldı (üç yöntem kıyası). İsteğe bağlı Türkçe→Arapça arama sözlüğü (kaynak değil, "Aranan"da görünür, varsayılan kapalı) ve yeni sıralama (dil başına RRF, Arapça kotası); ölçüm kazanç gösterince açılır.
- **K68 (1.25.0, kullanıcı kararı):** araştırma 01'den yedi ek: ölçümde kanal izi, kayıp noktası, ölçütler, gruplar, dosya ve geçmiş; Sor'un yedi arama yöntemi; alıntı denetimi (kesik alıntı uyarısı); bozan/şart/hüküm sorularında cevap cümlesi; anlam dizininde bölüm yolu (yeniden dizinleme); Arapça yazım seçeneği; Qwen3-Embedding desteği.

### 6.7 Tercüme ve kırık mana · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MODELLER.md`, `docs/03_OKUYUCU` (seçim çubuğu), K59. Ayet sentetik sesle okunmaz.
- a) **Tercüme modeli yuvası ve deneme:** Model Merkezi'nde "Tercüme modeli" (yuva `llm.tercume`); TranslateGemma 4B GGUF kullanıcı tarafından dosyadan eklenir (indirme yok). 10 Arapça pasajla Gemma 4 E4B ile karşılaştırma: hız, bellek, kullanıcı değerlendirmesi. Lisans `docs/09_KAYNAKLAR.md` ve lisans ekranına. Sonuç KARARLAR'a.
- b) **Kartta ve okuyucuda:** Arapça kaynak kartında ve okuyucuda Arapça seçimde: Tercüme (anlamca) · Kırık mana · Açıkla · İ'rab. Arapça asıl üstte, Türkçesi altta; "Mim tercümesi · kaynak değil" etiketli. Tercüme yuvası boşsa dil modeli kullanılır. Kırık mana kelime/kelime grubu sırasıyla, genel dil modelinden; uyarı notu.
- c) **Kök ve lügat:** önce kütüphanedeki lügatlerden (kaynaklı, Bul ile); meal kütüphanede varsa oradan.
- **K63 (1.22.0, kullanıcı kararı):** kartta yalnız **Kitapta aç · Künyeyle kopyala · Mana** kalır (Tercüme, Açıkla, İ'rab ve Tercüme modeli yuvası arayüzden kalktı; a–b'nin bu kısımları iptal). c) Lügat: Mana satırındaki kelimeye dokununca ilim dalı Sözlük olan kitaplarda aranır (model yok). Okuyucudaki Arapça seçim araçları ve meal sonraki iş. Aynı sürümde Sor sözlüksüz ve anlam ağırlıklı oldu, `.litertlm` modelleri GPU'da çalışır (K63).

### 6.8 Doğrulama, kaynak açma ve kayıt · Parçalı · Zor
Oku: `docs/05_ARAMA_MIM/MIM.md` (Doğrulama, Yayın), K57.
- a) **Alıntı eşleşmesi:** modelin cümleleri ve tırnaklı alıntıları atıf yaptığı pasajla karşılaştırılır; eşleşen "pasajda var", eşleşmeyen "pasajda yok" işareti alır (model metni yine kaynak sayılmaz). Etiket buna göre: "Mim'in özeti, doğrulanmadı" yalnız doğrulanamayan cümlelerde.
- b) **Okuyucuda tam yer:** "Kitapta aç" alıntının kendisini (sayfa içinde başı–sonu) işaretli açar ve oraya kaydırır.
- c) **Defterim'e kaydet:** kaynak kartı (künye + özgün alıntı, varsa tercümesi etiketiyle) Defterim › Pasajlar'a; model metni ayrı ve "Mim'in özeti" etiketli.
- d) **Künye ve şerh:** künye kopyala (eser, müellif, baskı, cilt, sayfa veritabanından); kitap bilgisine "şerh ettiği kitap" alanı (geçiş + test); Şerhiyle aç (telefonda üst üste).
- **K66 (1.24.0, kullanıcı kararı):** Sor model yazdırmadığı için a) kalkar. b) "Aç", c) "Defterim'e kaydet" ve d) (Baskı, Şerh ettiği kitap, şema v9; kartta Metni aç / Şerhini aç, otomatik karşılaştırma yok) 1.24.0'da yapıldı. 6.7: Tam mana kalktı; isteğe bağlı Mana modeli (yuva `llm.tercume`) ve okuyucuda Arapça seçimde Mana 1.24.0'da.

### 6.9 Sor içinde istek türleri · Tek seferde · Zor
6.6–6.8 bittikten sonra; ayrı menü yok, yazarak: tahric (ayet/hadis hangi kitaplarda; yalnız bulunan yerler, sayfasıyla) · görüş karşılaştırma (mezhep/müellif; her görüş kaynaklı, yoksa "bulunamadı") · konu taraması (kitap kitap kaynaklı özet) · ıstılah (önce tarif pasajları).
- **K66 (1.24.0):** modelsiz yapıldı (Sor model yazdırmaz): tahric tam ifadeyle; görüş karşılaştırma eser başına bir pasaj; konu taraması kitap kitap, eser başına iki; ıstılah tarif kalıbı taşıyan pasaj önce. "Özet" yazılmaz.

**v2.0**

## Aşama 7 — Vird (MİM sekmesinin içinde)
Bu aşamanın her görevinde oku: `docs/06_HIFZ_VIRD/VIRD.md`.

### 7.1 Ezber defteri ve motivasyon · Tek seferde · Standart
- Arapça metin olmadan: sure/cüz/sayfa bazında ezber durumu (Yeni · Tekrarda · Ezberde), bugünün işleri, "Yaptım". Önce yedeğe girer (Kişisel ve Tam yedek).
- Motivasyon metinleri (`docs/06_HIFZ_VIRD/motivasyon.json`; ayet/hadis içermez). Modelsiz çalışır.

### 7.2 Hatırlatma motoru · Parçalı · Zor
Oku: `docs/06_HIFZ_VIRD/HATIRLATMA.md`, `docs/06_HIFZ_VIRD/politika.json`
- a) **Önce Xiaomi denemesi:** kesin alarm, ekran kapalı, pil tasarrufu, yeniden başlatma; sonuç STATUS'a.
- b) Politika motoru (sessiz saat, günlük sınır, bekleme süresi, sürüm kontrolü) + birim testleri (`senaryolar.json`).
- c) Bildirim, ertele, bugün durdur; izin reddinde uygulama içi kutu.

### 7.3 Vird yazılı sohbet · Tek seferde · Zor
- Vird kişiliği, ezber defteri bağlamı, dinî soruyu Mim › Sor'a yönlendirme (K59) ve kaynak kartıyla gösterme; öneriler onay kartıyla.
- Giriş noktaları: MİM ana sayfasındaki Vird kartı, sohbetteki Vird kipi, simgeye uzun basınca "Vird ile konuş".

### 7.4 Hafıza (OpenAmika uyarlaması) · Parçalı · Zor
Oku: `docs/06_HIFZ_VIRD/HAFIZA.md`
- a) OpenAmika'yı sabit commit'te incele, Kotlin karşılığını tasarla, lisans bildirimi.
- b) Hafıza kayıtları, kanıt bağları, geri çağırma. c) Hafızam ekranı: gör, düzelt, sil.

### 7.5 Davranış motoru ve haftalık değerlendirme · Tek seferde · Zor

### 7.6 Türkçe dinleme · Tek seferde · Zor
- sherpa-onnx; seda-v0.2-tiny ve Türkçe Whisper (base) karşılaştırması; bas-konuş, düzenlenebilir metin.

### 7.7 Türkçe konuşma · Tek seferde · Zor
- Zerre, Okur ve seda-tts telefonda denenir; kullanıcı dinleyip seçer. Vird cevaplarını sesli okur, kesilebilir. Kur'an ayeti sesle okunmaz.

### 7.8 Sesli hatırlatma · Tek seferde · Standart

**v2.5**

## Aşama 8 — Yeni kitap: TXT ve PDF (v3.0)
Oku: `docs/05_ARAMA_MIM/BELGE_ISLEME.md`
> **2.4.0 (K73), Paket A:** 8.1 (PdfRenderer API 35 ile metin; Türkçe/Arapça sıra telefonda denenecek), 8.2 (TXT ve MD; İçe aktarma ekranı ✓ adım listesiyle) ve 8.3 (metinli PDF → kitap biçimi) birlikte yapıldı; otomatik künye ve ilim dalı, şema v10. Kullanıcı onayıyla paket paket ilerlenir: **B** = 9.1–9.3 OCR + 8.4 özgün sayfa; **C** = ikinci OCR motoru, EPUB/DOCX, fotoğraf.
>
> **2.5.0 (K74), Paket A2:** 8.1 yeniden: PDF metni pdfium ile glif glif okunur, satırlar geometriden kurulur (hareke, sütun, görsel sıra), eski Arapça kodlamalar belge kanıtıyla çözülür, çözülemeyen yazı "OCR bekliyor" işaretlenir; İçindekiler PDF yer imlerinden, basılı sayfa numarası etiketlerden; 2.4.0 ile eklenmiş PDF yeniden eklenince yerinde yenilenir. Ayrıntı `docs/05_ARAMA_MIM/ARAPCA_PDF.md` §6. Sıradaki: Paket B.
>
> **2.6.0 (K75), Paket B:** 9.1–9.3 ve 8.4 birlikte: taranmış sayfa ve okunamayan satır telefonda Tesseract ile okunur (Türkçe, Arapça), kaldığı yerden sürer; sayfada "OCR – kontrol edilmedi" şeridi, **Özgün sayfa** ekranı, **Kontrol et / Düzelt** (şema v11). Okuyucu yerleşimi telefonda kullanıcı onayına sunuldu. Sıradaki: Paket C (kullanıcı onayıyla).

### 8.1 PDF denemesi · Tek seferde · Zor
Kullanıcıdan Türkçe ve Arapça metinli birer PDF istenir. `PdfRenderer` metni doğru sırada veriyor mu, konum bilgisi, içindekiler; değilse lisansı uygun kütüphane. Sonuç KARARLAR'a.
### 8.2 TXT ekleme ve İşlem Merkezi · Tek seferde · Standart
### 8.3 Metinli PDF → kitap biçimi · Parçalı · Zor
### 8.4 Özgün PDF sayfası görünümü · Tek seferde · Zor
Okuyucuya düğme eklemeden önce yerleşim kullanıcıya onaylatılır.

## Aşama 9 — OCR (v3.5)
Oku: `docs/05_ARAMA_MIM/BELGE_ISLEME.md` (OCR)
> **2.0.0 (K69):** yapay zekâ arayüzden gizlendi; arama yalnız Türkçe kitaplarda Lafız. Sıradaki iş: Aşama 9 OCR / kitap ekleme (araştırma 02), kullanıcı onayıyla.

### 9.1 OCR denemesi (kalite ve süre) · Tek seferde · Zor
### 9.2 Sayfa sayfa OCR, kaldığı yerden · Parçalı · Zor
### 9.3 "OCR – kontrol edilmedi" etiketi ve düzeltme · Tek seferde · Standart

## Aşama 11 — Son sürüm 3.0.0 (K76)
Oku: `docs/arastirma/05_OCR_ARAPCA_ARAMA.md` (§4–5, nihai plan). Kullanıcı onayı 20.12.2026: kalan her şey tek sürümde, bölüm bölüm; Nuqta model dosyaları APK'ya girmez (kullanıcı ekler). Waraqa'nın küçük modelleri (~19 MB) derlemede indirilip APK'ya gömülür, depoya girmez (K76, `docs/09_KAYNAKLAR.md`).
> **3.0.0 (21.12.2026):** 11.1–11.6 kodlandı ve bilgisayarda test edildi (STATUS); telefonda deneme ve kullanıcı onayı bekliyor.

### 11.1 Arapça arama · Tek seferde · Zor
Araştır ve okuyucuda Arapça Tam ifade / Tüm kelimeler; Dil: Hepsi · Türkçe · Arapça; ﷲ = الله (normalizasyon sürüm 2, dizin arka planda yenilenir); sağdan sola pasaj.
### 11.2 İçindekiler · Tek seferde · Zor
Yer imi → OCR başlığı → basılı fihrist → büyük/kalın satır → başlık kalıbı (باب، فصل، كتاب، مسألة, Bab, Fasıl); okuyucuda "Başlık olarak ekle", İçindekiler'de düzenle/sil (şema v12, yedeğe girer).
### 11.3 OCR motorları · Parçalı · Zor
a) Waraqa (ONNX Runtime + PP-OCRv5 satır bulucu, Arapça varsayılan) · b) Nuqta 0.8B (llama.cpp + mtmd, kullanıcı ekler, hassas) · c) motor seçimi satır/sayfa bazında, Tesseract Türkçe · d) Ayarlar › Kütüphane › OCR (model ekle, örnek sayfa dene, Hız/Hassasiyet) · e) duraklat / sürdür.
### 11.4 Metinli Arapça PDF: yazı tipi öğrenme · Tek seferde · Zor
Örnek sayfaların OCR'ı ile glif → harf tablosu, ayrılmış sayfalarda sınama; tutmazsa sayfa OCR'ı. Bozuk metin sessizce yazılmaz.
### 11.5 Yeni biçimler · Tek seferde · Standart
EPUB, DOCX, OpenITI mARkdown, fotoğraf/galeri, kamera (sistem uygulaması, izin yok), parolalı PDF.
### 11.6 Küçük eksikler ve kapanış · Tek seferde · Standart
Kopyada ve Defterim'de OCR etiketi, döndürülmüş sayfa kırpması, yalnız okunamayan kısmın OCR'ı, özgün PDF'i yeniden bağlama, kitap dili elle; lisanslar, belgeler, denetçi, imzalı APK.

## Aşama 10 — Ezber kontrolü (K42 ile iptal)
Kullanıcı kararıyla plandan çıkarıldı.

---
## Görünürlük özeti
K42 (kullanıcı kararı): bütün ekranlar nihai tasarımıyla görünür; henüz çalışmayan bölüm "Önizleme · vX" etiketi taşır, düğmesi "Bu özellik vX'te gelir" der; örnek veri "Örnek" etiketlidir ve kaydedilmez. Ayrıntı: `docs/01_URUN/URUN.md` (Görünürlük).
