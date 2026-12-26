# Mimari

## Hedef
Yalnız Android: telefon, tablet, katlanabilir. ARM64 gerçek cihaz, x86_64 emülatör. Masaüstü, iOS, web kodu yok. Derleme ve test için Linux, Python ve NDK araçları serbesttir; uygulama çalışırken internet kullanmaz.

## Teknoloji
| Alan | Seçim |
|---|---|
| Dil, arayüz | Kotlin, Jetpack Compose, Material 3 (Expressive yalnız kararlı API), AndroidX Navigation |
| Okuyucu | WebView + APK içi HTML/CSS/JS (tek istisna, `docs/03_OKUYUCU`) |
| Veritabanı | **Paketli SQLite** (NDK ile derlenen amalgamation, FTS5 açık; v2.0'da sqlite-vec aynı derlemeye) + ince Kotlin erişim katmanı. Room yok. |
| Eşzamanlılık | Coroutines, Flow/StateFlow, tek yönlü veri akışı |
| Arka plan | WorkManager (bakım, dizinleme), AlarmManager (hatırlatma), ön plan hizmeti (görünür uzun işler, ses) |
| Ses oynatma | Media3 |
| Mim: Anlam ve Dil modeli (3.1.0) | llama.cpp (GGUF), `native/nuqta` › `mehaz_model`; işlemcide. Kod model adı bilmez (`docs/05_ARAMA_SOR/MODELLER.md`) |
| OCR, ses modelleri | Tesseract, ONNX Runtime (Waraqa), llama.cpp (Nuqta); dinleme ve ses sherpa-onnx (`native/ses`, 3.4.0) |
| Bağımlılık enjeksiyonu | Küçük el yazımı DI; gerekmedikçe kütüphane yok |
| Hafızlık algoritması | FSRS-Kotlin (resmî, FSRS-6) |

minSdk 35, hedef/derleme SDK ve NDK kararlı sürümde sabit; yerel kütüphaneler 16 KiB hizalı.

## Katmanlar
```
:app → :feature:* → :domain:* → :core:contracts
:app → :data:*    → :core:database / :core:storage / :core:contracts
:data:assistant → :native:llm (llama.cpp)
:data:search    → :native:sqlite (FTS5 + sqlite-vec) / ONNX Runtime
:data:voice     → sherpa-onnx
:feature:*      → :core:designsystem
```
- Arayüz doğrudan SQL, JNI veya dosya çağırmaz. Domain katmanı Android'e bağlı değildir.
- Bir feature modülü başka bir feature'ın içine bağlanmaz; ortak arayüzle konuşur.
- Modüller ihtiyaç doğdukça açılır; boş modül açılmaz. Görev 0.1 yalnız `:app` kurar.

## Bugünkü modüller (3.0.0)
| Modül | Sorumluluk |
|---|---|
| app | Ekranlar, gezinme, okuyucu, içe aktarma, OCR işi, yedek, manifest |
| core:database | Paketli SQLite (FTS5), şema ve geçişler, arama, kitap biçimleri, yedek, sistem kaydı |
| core:designsystem | Tokenlar, tema, simgeler, cam, kapak |
| core:pdf | pdfium ile PDF metni, yazı tipi öğrenme, Waraqa OCR |
| native:ses | Dinleme ve Ses motoru (sherpa-onnx, K90) |
| native:nuqta | İsteğe bağlı Nuqta OCR (llama.cpp) |

Aşağıdaki katman ve modül hedefi 3.0.0'da bu ayrıntıda açılmadı; Mim ve Vird eklenirken yol gösterir, boş modül açılmaz.

## Modüller (hedef)
| Modül | Sorumluluk |
|---|---|
| core:contracts | Kimlikler, SourceRef, hata kodları, olay tipleri |
| core:designsystem | Tokenlar, tema, simgeler, cam, ortak bileşenler |
| core:database | Paketli SQLite, işlem, geçiş, FTS yeteneği |
| core:storage | Dosya seçici (SAF), dosya sahipliği, özet (SHA-256), atomik yazma |
| core:diagnostics | Olay kaydı, sınırlı günlük, kişisel veri ayıklama, çökme toplama |
| domain:catalog / data:catalog | Eser, baskı, cilt, ilim dalı, kapak bilgisi |
| domain:reader | Sayfa, içindekiler, konum, işaretler |
| domain:search / data:search | Lafız, anlam, Hibrit birleştirme, Nakil |
| domain:evidence | Kanıt kapısı, iddia doğrulama |
| domain:assistant / data:assistant | MİM sohbeti, RAG, model çalıştırma |
| domain:hifz / data:hifz | Kur'an metni, ezber birimi, tekrar, plan, oturum |
| domain:reminder / data:reminder | Politika motoru, alarm, bildirim, teslim kaydı |
| domain:vird / data:vird | Vird sohbeti, hafıza, davranış motoru, muhasebe |
| data:voice | Dinleme, konuşma, ses algılama |
| domain:documents / data:documents | Belge işleme, OCR (v3.0) |
| domain:system | Cihaz durumu, tanılama kuralları, güvenli onarım, temizlik |
| domain:backup | Yedek yazma, doğrulama, geri yükleme |
| native:sqlite, native:llm | NDK köprüleri |
| feature:ara, arastir, hifz, kutuphane, okuyucu, menu | Ekranlar ve ViewModel'ler |
| app | Gezinme, DI, yaşam döngüsü, manifest |

## Temel arayüzler
- `SearchUseCase(sorgu, mod, filtre, imleç)` → eser grupları, her biri `Match` (SourceRef, eşleşme türü, puan, kesit), kapsam bilgisi, sonraki imleç.
- `EvidencePolicy.admit(SourceRef)` → kabul/ret + sebep. `ClaimVerifier.assess(iddia, kanıt)` → destekli / kısmen / desteksiz / çelişkili.
- `AnswerProvider`: `probe`, `estimate`, `generate` (akış), `cancel`, `close`. Tek ağır kaynak koordinatörü; aynı anda tek büyük model.
- `ReviewScheduler.review(kart, değerlendirme, an)` → yeni durum, sonraki tarih, sebep (saf fonksiyon).
- `PlanBuilder.build(girdi)` → günlük plan (deterministik).
- `PolicyEngine.evaluate(eylem, bağlam)` → İZİN / RED(sebep) / ERTELE(zaman, sebep) / ONAY_GEREK(sebep). Model kararı geçersiz kılamaz.
- `MemoryRepository.find(sorgu)` → amaç ve izin kapsamına göre kayıtlar.
- `SpeechRecognizer.transcribe(ses)`, `SpeechSynthesizer.synthesize(metin)`, `RecitationEngine.evaluate(ses, beklenen)` (yapılmadı).
- `ClockPort.now()` — zaman her yerde enjekte edilir, testler sahte saatle çalışır.
- `RepairAction`: yalnız izin listesindeki türler; önizleme, çalıştır, geri al.

## Dayanıklılık
- Her şema değişikliği: işlem içinde geçiş + öncesinde yedek + bütünlük kontrolü; ileri sürüm şemayı sessizce düşürmez.
- Sözleşmeler sürümlüdür: kitap biçimi, model manifest, SourceRef, olay, yedek.
- Uzun işler: kira (lease) + kontrol noktası; aynı iş iki kez çalışmaz; iptal güvenlidir; kaldığı yerden sürer.
- Merkezi hata kodları, domain sonuç tipleri. Yerel bellek sahipliği ve iş parçacığı güvenliği JNI sınırında testlidir.
- Yeni model veya dizin sürümü eskisiyle karışmaz; hazır olunca atomik geçiş.
