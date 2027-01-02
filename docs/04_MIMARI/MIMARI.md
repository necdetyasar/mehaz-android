# Mimari

## Hedef
Yalnız Android: telefon, tablet, katlanabilir. ARM64 gerçek cihaz, x86_64 emülatör. Masaüstü, iOS, web kodu yok. Derleme ve test için Linux, Python ve NDK araçları serbesttir; uygulama internete yalnız `Ag.kt`'den, kitap ve model indirme ile yapay zekâ için çıkar (K100, K101, K106).

## Teknoloji
| Alan | Seçim |
|---|---|
| Dil, arayüz | Kotlin, Jetpack Compose, Material 3 (Expressive yalnız kararlı API), AndroidX Navigation |
| Okuyucu | WebView + APK içi HTML/CSS/JS (tek istisna, `docs/03_OKUYUCU`) |
| Veritabanı | **Paketli SQLite** (NDK ile derlenen amalgamation, FTS5 açık) + ince Kotlin erişim katmanı. Room yok. |
| Eşzamanlılık | Coroutines, Flow/StateFlow, tek yönlü veri akışı |
| Arka plan | Ön plan hizmeti (görünür uzun işler) |
| Yedek çeviri (K103, K106) | Telefondaki GGUF modeli, llama.cpp (`yz/TelefonModeli`, `yz/ModelArama`, `native/nuqta/.../ceviri.h`); yalnız indirirken ağ kullanır |
| Kitap deposu (K106) | Kullanıcının özel Hugging Face deposu (`kutuphane/KitapDeposu`, `DepoKitabi`) |
| Sor, hazırlık, tercüme | İnternetteki model, kullanıcının anahtarıyla (`app/yz`). Kod model adı bilmez (`docs/05_ARAMA_SOR/TERCUME.md`) |
| OCR modelleri | Tesseract, ONNX Runtime (Waraqa), llama.cpp (Nuqta) |
| Bağımlılık enjeksiyonu | Küçük el yazımı DI; gerekmedikçe kütüphane yok |

minSdk 35, hedef/derleme SDK ve NDK kararlı sürümde sabit; yerel kütüphaneler 16 KiB hizalı.

## Kurallar
- Arayüz doğrudan SQL, JNI veya dosya çağırmaz. Modüller ihtiyaç doğdukça açılır; boş modül açılmaz.

## Modüller
| Modül | Sorumluluk |
|---|---|
| app | Ekranlar, gezinme, okuyucu, içe aktarma, OCR işi, yedek, manifest |
| core:database | Paketli SQLite (FTS5), şema ve geçişler, arama, kitap biçimleri, yedek, sistem kaydı |
| core:designsystem | Tokenlar, tema, simgeler, cam, kapak |
| core:pdf | pdfium ile PDF metni, yazı tipi öğrenme, Waraqa OCR |
| native:nuqta | llama.cpp: isteğe bağlı Nuqta OCR ve yedek çeviri modeli |

## Dayanıklılık
- Her şema değişikliği: işlem içinde geçiş + öncesinde yedek + bütünlük kontrolü; ileri sürüm şemayı sessizce düşürmez.
- Sözleşmeler sürümlüdür: kitap biçimi, yedek.
- Uzun işler: kira (lease) + kontrol noktası; aynı iş iki kez çalışmaz; iptal güvenlidir; kaldığı yerden sürer.
- Merkezi hata kodları, domain sonuç tipleri. Yerel bellek sahipliği ve iş parçacığı güvenliği JNI sınırında testlidir.
- Yeni model veya dizin sürümü eskisiyle karışmaz; hazır olunca atomik geçiş.
