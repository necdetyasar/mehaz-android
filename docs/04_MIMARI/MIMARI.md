# Mimari

## Hedef
Yalnız Android: telefon, tablet, katlanabilir. ARM64 gerçek cihaz, x86_64 emülatör. Masaüstü, iOS, web kodu yok. Derleme ve test için Linux, Python ve NDK araçları serbesttir; Me'haz çalışırken internet kullanmaz; ağ işi ayrı yardımcı uygulamadadır (K99).

## Teknoloji
| Alan | Seçim |
|---|---|
| Dil, arayüz | Kotlin, Jetpack Compose, Material 3 (Expressive yalnız kararlı API), AndroidX Navigation |
| Okuyucu | WebView + APK içi HTML/CSS/JS (tek istisna, `docs/03_OKUYUCU`) |
| Veritabanı | **Paketli SQLite** (NDK ile derlenen amalgamation, FTS5 açık; v2.0'da sqlite-vec aynı derlemeye) + ince Kotlin erişim katmanı. Room yok. |
| Eşzamanlılık | Coroutines, Flow/StateFlow, tek yönlü veri akışı |
| Arka plan | Ön plan hizmeti (görünür uzun işler) |
| Anlam, Eleyici, Dil modelleri | llama.cpp (GGUF), `native/nuqta` › `mehaz_model`, işlemcide; Dil ayrıca LiteRT-LM ile grafik çipinde. Kod model adı bilmez (`docs/05_ARAMA_SOR/MODELLER.md`) |
| OCR modelleri | Tesseract, ONNX Runtime (Waraqa), llama.cpp (Nuqta) |
| Bağımlılık enjeksiyonu | Küçük el yazımı DI; gerekmedikçe kütüphane yok |

minSdk 35, hedef/derleme SDK ve NDK kararlı sürümde sabit; yerel kütüphaneler 16 KiB hizalı.

## Kurallar
- Arayüz doğrudan SQL, JNI veya dosya çağırmaz. Modüller ihtiyaç doğdukça açılır; boş modül açılmaz.

## Modüller (4.0.0)
| Modül | Sorumluluk |
|---|---|
| app | Ekranlar, gezinme, okuyucu, içe aktarma, OCR işi, yedek, manifest |
| core:database | Paketli SQLite (FTS5), şema ve geçişler, arama, kitap biçimleri, yedek, sistem kaydı |
| core:designsystem | Tokenlar, tema, simgeler, cam, kapak |
| core:pdf | pdfium ile PDF metni, yazı tipi öğrenme, Waraqa OCR |
| core:ag | Me'haz ile yardımcı arasındaki dil: işler ve izinli adresler |
| native:nuqta | llama.cpp: Sor'un modelleri ve isteğe bağlı Nuqta OCR |
| yardimci | Ayrı APK (`tr.mehaz.yardimci`); INTERNET izni yalnız burada |

## Dayanıklılık
- Her şema değişikliği: işlem içinde geçiş + öncesinde yedek + bütünlük kontrolü; ileri sürüm şemayı sessizce düşürmez.
- Sözleşmeler sürümlüdür: kitap biçimi, model manifest, SourceRef, olay, yedek.
- Uzun işler: kira (lease) + kontrol noktası; aynı iş iki kez çalışmaz; iptal güvenlidir; kaldığı yerden sürer.
- Merkezi hata kodları, domain sonuç tipleri. Yerel bellek sahipliği ve iş parçacığı güvenliği JNI sınırında testlidir.
- Yeni model veya dizin sürümü eskisiyle karışmaz; hazır olunca atomik geçiş.
