# Dış kaynaklar ve lisanslar
Aralık 2026 araştırmasıdır; sürüm ve commit'ler kullanıldıkları görevde sabitlenir. Her kullanımdan önce LICENSE, model kartı ve veri hakları kontrol edilir; uygulama içi lisans ekranına yazılır. Ücretli API veya çevrimiçi servis kullanılmaz.

## Kullanılacak bileşenler
| Bileşen | Kullanım | Lisans / not |
|---|---|---|
| llama.cpp (github.com/ggml-org/llama.cpp), `examples/llama.android` | Yerel dil modeli, Android bağlaması. **Görev 6.1'de sabitlendi:** alt modül `native/llm/llama.cpp`, commit `8b80239087ffda0531dd438f8646f34720636b24` (2026-12-11) | MIT |
| llama.cpp ile gelenler: cpp-httplib 0.70.0, JSON for Modern C++ 3.12.0, subprocess.h (sheredom) | `llama-common` içinde derlenir. İndirme kodu çağrılmaz; uygulamada INTERNET izni yok | MIT · MIT · Kamu malı (Unlicense) |
| Arm KleidiAI v1.32.0 | arm64 matris çekirdekleri (llama.cpp derlemede indirir, MD5 sabit) | Apache-2.0 |
| LLVM OpenMP (libomp), LLVM libc++ (c++_shared), NDK 27.3 | arm64 çoklu iş parçacığı; ortak C++ kütüphanesi (libomp.so, libc++_shared.so APK'da) | Apache-2.0 + LLVM istisnası |
| Gemma 4 E2B/E4B/12B (Google) | Dil modeli adayı | Apache-2.0 |
| Qwen3.5 0.8B/2B/4B/9B | Dil modeli adayı | Model kartına bakılır (Apache-2.0 bekleniyor) |
| EmbeddingGemma 308M | Anlam araması ve Vird hafızası. **Görev 6.3:** kullanıcı ONNX dosyasını + `tokenizer.model`'i Model Merkezi'ne ekler (APK'da yok). **1.13.0 (K52):** ya da GGUF dosyasını (ör. ggml-org/embeddinggemma-300M-GGUF, Q8_0); llama.cpp ile çalışır | Gemma kullanım şartları |
| Qwen3-Embedding 0.6B (Alibaba Qwen) | **1.25.0 (K68):** ikinci anlam modeli seçeneği; kullanıcı GGUF dosyasını (ör. Qwen/Qwen3-Embedding-0.6B-GGUF, Q8_0) Model ekle ile ekler (APK'da yok, indirme yok). llama.cpp ile son belirteç havuzlaması; istem model kartındaki "Instruct: … Query:" biçimi. Seçilince dizin baştan kurulur; Arama ölçümüyle EmbeddingGemma'yla karşılaştırılır | Apache-2.0 |
| TranslateGemma 4B (Google, Ocak 2026) | **1.24.0 (K66):** isteğe bağlı **Mana modeli** yuvasına (`llm.tercume`) önerilen model; Arapça → Türkçe kırık mana. Kullanıcı dosyayı (GGUF ya da `.litertlm`) Ayarlar › Kurulum › Model ekle ile ekler, sonra modelin ⋯ menüsünden "Mana için kullan" (APK'da yok, indirme yok); resmî GGUF yok, topluluk dönüşümü (ör. Q4_K_M ~2,5 GB) telefonda denenerek seçilir | Gemma kullanım şartları |
| ONNX Runtime Android | Anlam, tilavet tanıma. **Görev 6.3'te sabitlendi: 1.28.0** (1.29.0+ Android paketi ağ telemetrisi ve INTERNET izni ekliyor; K49) | MIT (+ ThirdPartyNotices) |
| LiteRT-LM (github.com/google-ai-edge/LiteRT-LM) `litertlm-android` 0.21.0; içinde LiteRT 2.5.0 (ynnpack, gpu), Gson 2.14.0 | **3.7.0 (K94):** Dil modelini grafik çipinde çalıştırır | Apache-2.0 |
| Gemma 4 E4B, LiteRT-LM biçimi (huggingface.co/litert-community/gemma-4-E4B-it-litert-lm) | **3.7.0 (K94):** önerilen Dil modeli; kullanıcı ekler | Apache-2.0 |
| Multilingual Reranker small v1.2, GGUF Q8_0 (huggingface.co/Q-P1NG/multilingual-reranker-small-GGUF) | **3.7.0 (K94):** önerilen Eleyici; kullanıcı ekler | Apache-2.0 |
| sherpa-onnx (github.com/k2-fsa/sherpa-onnx) 2.0.4, `static-link-onnxruntime` AAR (SHA-256 `native/ses/build.gradle.kts`'de sabit) | **3.4.0 (K90):** Dinleme ve Ses motoru | Apache-2.0 (içinde ONNX Runtime, nlohmann/json, utf8proc MIT; kissfft BSD-3-Clause) |
| mihu turkish-stt-66m-v2 (huggingface.co/mihuai/turkish-stt-66m-v2) | Türkçe dinleme; kullanıcı ekler, "Powered by mihu" yazısı gerekir | mihu Community License 1.0 (yıllık gelir 500.000 dolar altı) |
| NVIDIA Nemotron 3.5 ASR streaming 0.6B, sherpa-onnx int8 | İsteğe bağlı Arapça dinleme; kullanıcı ekler | OpenMDW-1.1 |
| seda-v0.2-tiny (atasoglu) | Türkçe dinleme (akışlı) | Model CC BY-SA 4.0; kod Apache-2.0 |
| Türkçe Whisper base/small (sherpa-onnx int8) | Türkçe dinleme adayı | Apache-2.0 |
| Zerre TTS, Okur TTS | Türkçe konuşma adayı | Apache-2.0 |
| seda-tts | Türkçe konuşma adayı | Model kartına bakılır |
| Supertonic 3 (huggingface.co/Supertone/supertonic-3) | Mim'in sesi (**3.4.0**, `M1`; kullanıcı ekler). **3.3.4'te (K89)** iki kısa bildirim sesi (`bildirim_selam`, `bildirim_vakit`) bununla üretildi; model APK'da yok | Model OpenRAIL-M |
| Silero VAD | Ses algılama | MIT |
| sqlite-vec | Vektör araması (SQLite içinde). **Görev 6.3'te sabitlendi:** v0.1.9 amalgamation, `core/database/src/main/cpp/sqlite-vec` (kaynak ve özet `KAYNAK.md`) | MIT/Apache-2.0 |
| SQLite | Veritabanı | Kamu malı |
| py-fsrs 6.3.0 (open-spaced-repetition) | Ezber defterinin tekrar günleri (FSRS-6). **3.3.2'de (K87)** formül ve varsayılan değerler Kotlin'e uyarlandı (`core/database/ezber/Fsrs.kt`); paketin çıktısı testte karşılaştırma değeridir. Bağımlılık eklenmedi | MIT |
| ~~Tanzil Kur'an metni~~ | K42 ile kaldırıldı | — |
| quran-json 3.1.2 (npm; QuranEnc metni, Hafs, Medine yazısı) | **3.5.0 (K92):** ezber dinleme. Derlemede indirilir, paketin ve çıkan metnin SHA-256'sı `app/build.gradle.kts`'de sabit. İkinci bir kaynakla (fawazahmed0/quran-api) karşılaştırıldı: 6.236 ayette fark yok. Metin değiştirilmez, yalnız üç eski tenvin işaretinin kodu yazı tipine göre yenilenir | CC BY-SA 4.0 |
| Şamile künyeleri (huggingface.co/datasets/AuthenticIlm/Shamela4_Full_DB; sürüm `SamileListesi.SURUM`) | **3.8.0 (K95):** 8.589 kitabın adı, müellifi, baskısı ve dosya adresi. Kitap metni depoda ve APK'da yoktur; kullanıcı indirir | Sayfada MIT işaretli; aynı sayfa araştırma ve kişisel kullanım der, muhakkik ve yayınevi haklarını hatırlatır. Uygulama ticarî dağıtılacaksa yeniden bakılır |
| quran-asr-small (huggingface.co/Abdou/quran-asr-small, `89fa27a5f643fe6c565725f7869a7312337d9e3c`) | **3.5.0 (K92):** ezber dinleme modeli; kullanıcı ekler (`model.int8.onnx`, `tokens.txt`, 36 MB). Yalnız harf yazar, hareke yazmaz | MIT |
| quran-recitation-errors (huggingface.co/datasets/sobolev210) | Ezber dinlemenin sunucudaki ölçümü; depoda ve APK'da yok | MIT |
| FastConformer-Quran (Muno459) | Tilavet tanıma adayı | NPL-1.1: kâr amacı yasak; taban model NVIDIA CC-BY-4.0 atıf |
| Tilawi Quran ASR | Tilavet tanıma adayı | Kod MIT; model hakları ayrıca |
| Tesseract OCR — Tesseract4Android (github.com/adaptech-cz/Tesseract4Android) `4.9.0`, `tesseract4android-openmp` (JitPack) | **2.6.0 (K75, Paket B):** taranmış PDF sayfası ve okunamayan satırlar telefonda OCR ile okunur. İçinde Tesseract 5.5.1, Leptonica 1.85.0, libjpeg 9f, libpng 1.6.48 (16 KB sayfa destekli) | Apache-2.0 (Tesseract, Tesseract4Android); Leptonica (BSD-2 benzeri), libjpeg (IJG), libpng (libpng lisansı). Tam metin: uygulamada `lisanslar/tesseract-lisanslari.txt` |
| tessdata_fast (github.com/tesseract-ocr/tessdata_fast) `87416418657359cb625c412a48b6e1d6d41c29bd`: `tur.traineddata`, `ara.traineddata` | **2.6.0 (K75):** OCR dil verisi; derlemede indirilir, SHA-256 sabit (`app/build.gradle.kts`), depoya girmez (~6 MB; tessdata_best ~20 MB ile release APK 61 MB olup 50 MB sınırını aşıyordu, isabet farkı uydurma sayfalarda 1–2 puan) | Apache-2.0 |
| ONNX Runtime (Microsoft) `onnxruntime-android 1.28.0` | **3.0.0 (K76):** Waraqa modellerini telefonda çalıştırır. 1.29+ ağ telemetrisi ve INTERNET izni getirdiği için (K49) 1.28.0'da sabit | MIT — uygulamada `lisanslar/onnxruntime-MIT.txt` |
| Waraqa (huggingface.co/ieasybooks-org/waraqa, sürüm `v1`): `models/v1-int8.onnx` (SHA-256 37acb628…), `book/lines.onnx` (6e58ad7b…); çalışma kodu waraqa-rs'den Kotlin'e uyarlandı (`core/pdf/.../waraqa`) | **3.0.0 (K76):** Arapça ve karma sayfaların varsayılan OCR motoru (satır bulucu PP-OCRv5 DBNet + CTC satır okuyucu). Derlemede indirilir, SHA-256 sabit, depoya girmez (~19 MB) | Apache-2.0 (Waraqa, PaddleOCR) |
| llama.cpp (github.com/ggml-org/llama.cpp) commit `5aeac37a35b44fde4bdffaec9159f2fcb253b622`, git alt modülü `native/nuqta/llama.cpp`; KleidiAI v1.31.0 derlemede gelir | **3.0.0 (K76):** isteğe bağlı Nuqta motorunu çalıştırır (mtmd). **3.1.0 (K81):** Mim'in Anlam ve Dil modellerini de çalıştırır; `llama-common` ile cpp-httplib (MIT) ve subprocess.h (kamu malı) de derlenir, ağ kodu çağrılmaz. İçinde nlohmann/json (MIT), stb_image, miniaudio | MIT — uygulamada `lisanslar/llama-cpp-MIT.txt` |
| Nuqta Arabic OCR 0.8B GGUF (Q4_K_M e68f6da1…, Q8_0 9e668a31…, mmproj-f16 ca24aaf3…); JNI köprüsü nuqta-ocr `apps/core/nuqta_core.cpp`'den uyarlandı | **3.0.0 (K76), 3.0.2 (K79):** yalnız "Örnek sayfa dene". Model APK'ya ve depoya girmez; kullanıcı indirip Ayarlar → Kütüphane → OCR'dan ekler, SHA-256 denetlenir | Apache-2.0 |
| Android PdfRenderer (platform, API 35 metin okuma) | **2.4.0 (K73):** metinli PDF'ten sayfa metni; ek kütüphane değil, Android'in parçası | Android platformu (Apache-2.0) |
| PDFium — pdfium-binaries (github.com/bblanchon/pdfium-binaries), `chromium/8206` | **2.5.0 (K74, Paket A2):** PDF metin katmanı glif glif (konum, yazı tipi, boyut), yer imleri, sayfa etiketleri. Kendi JNI köprümüzle (`core/pdf`, dlopen); ikili derlemede indirilir, SHA-256 sabit (`core/pdf/build.gradle.kts`), depoya girmez. arm64-v8a ~7 MB (16 KB hizalı). PdfRenderer yalnız yedek yol | PDFium BSD-3-Clause; pdfium-binaries MIT; içine derlenenler: FreeType (FTL/GPLv2 seçimli), HarfBuzz (MIT), ICU (Unicode), zlib, libjpeg-turbo (IJG/BSD), OpenJPEG (BSD-2), libpng, Little CMS (MIT), AGG 2.3, Abseil/Highway/fast_float/simdutf/dragonbox (Apache-2.0/MIT/BSL). Tam metin: uygulamada `lisanslar/pdfium-lisanslari.txt` |
| Deneme PDF üretimi (yalnız geliştirme): reportlab, arabic-reshaper, python-bidi, pypdf, Playwright/Chromium | `core/pdf/src/test/pdf/uret.py` uydurma PDF'leri üretir; APK'ya ve derlemeye girmez | BSD · MIT · LGPL-3.0 · BSD · Apache-2.0 |
| Haze (chrisbanes/haze) | Cam bulanıklığı | Apache-2.0 |
| Media3 (v2.5'te sesli hatırlatma için yeniden), WorkManager, Compose, Material 3 | Android | Apache-2.0 |
| Google Sans Flex, Amiri, Amiri Quran | Yazı tipleri | OFL |
| OpenAmika (github.com/zeekk0/OpenAmika) | Vird hafızası mimarisi (Kotlin uyarlaması) | Kod MIT; avatar/ses varlıkları ayrı ve kısıtlı — alınmaz |

## Sabitlenmiş derleme bağımlılıkları
Sürümler `gradle/libs.versions.toml` ve `gradle/wrapper/gradle-wrapper.properties` içinde sabittir.

> **2.1.0 (K70):** ONNX Runtime, LiteRT-LM (+ Gson) ve llama.cpp (+ cpp-httplib, JSON, subprocess.h, KleidiAI, libomp, libc++_shared) APK'dan çıkarıldı; `native/llm` modülü ve alt modülü silindi. Yukarıdaki model ve motor satırları geçmiş kayıttır, APK'da değildir.

| Bileşen | Sürüm | Görev | Lisans |
|---|---|---|---|
| Gradle (wrapper) | 8.14.3 | 0.1 | Apache-2.0 |
| Android Gradle Plugin | 8.13.0 | 0.1 | Apache-2.0 |
| Kotlin (+ Compose derleyici eklentisi) | 2.2.21 | 0.1 | Apache-2.0 |
| Jetpack Compose BOM (ui, material3, ui-tooling) | 2025.09.00 | 0.1 | Apache-2.0 |
| AndroidX Activity Compose | 1.11.0 (Görev 1.2'de 1.10.1'den yükseltildi: Haze, Activity 1.11.0 istiyor) | 0.1 | Apache-2.0 |
| AndroidX WebKit (androidx.webkit:webkit) | 1.14.0 | 2.1 | Apache-2.0 |
| SQLite (resmî amalgamation, `core/database/src/main/cpp/sqlite`, değiştirilmemiş; kaynağı ve özetleri `KAYNAK.md`) | 3.54.1 | 2.2 | Kamu malı (public domain) |
| sqlite-vec (amalgamation, değiştirilmemiş; `core/database/src/main/cpp/sqlite-vec/KAYNAK.md`) | v0.1.9 | 6.3; 3.1.0'dan beri Sor'un anlam araması | MIT veya Apache-2.0 (MIT metni APK'da) |
| Android NDK / CMake (yalnız derleme) | 27.3.13750724 / 3.22.1 | 2.2 | Apache-2.0 ve diğerleri (derleme aracı; APK'ya NDK'dan yalnız sistem kütüphanelerine bağlantı girer) |
| JUnit (yalnız test) | 4.13.2 | 0.1 | EPL-1.0 |
| Haze (dev.chrisbanes.haze:haze) | 1.7.1 (Compose ui/foundation'ı 1.9.3'e çeker; Gradle bunu sabit çözer) | 1.2 | Apache-2.0 |
| Geçişli AndroidX/Kotlin bileşenleri (core, lifecycle, savedstate, collection, kotlinx-coroutines…) | bağımlılıklarla gelen sürümler | 0.1+ | Apache-2.0 |
| Google Sans Flex (değişken, tam dosya) | google/fonts @ 021c06b · SHA-256 a9ac7707… | 1.1 | OFL-1.1 (+ Google marka notu, `assets/lisanslar/google-sans-flex-TRADEMARKS.md`) |
| Google Sans Flex Bold (sabit örnek, `google_sans_flex_bold.ttf`) | Yukarıdaki dosyadan fontTools 4 `varLib.instancer` ile wght=700, opsz=18, wdth=100 (1.14.3; metin içi kalın) | 1.1 | OFL-1.1 (aynı lisans; ad korunmuş adlar içermez) |
| Amiri Regular, Bold | google/fonts @ 021c06b (aliftype/amiri 04d40ee) | 1.1 | OFL-1.1 |
| Amiri Quran | google/fonts @ 021c06b (aliftype/amiri 480bb74) | 1.1 | OFL-1.1 |

Lisans metinleri APK'ya girer (`app/src/main/assets/lisanslar/apache-2.0.txt`, `core/designsystem/src/main/assets/lisanslar/`, `core/database/src/main/assets/lisanslar/`) ve Menü > Hakkında > Lisanslar'da gösterilir (`Licenses.kt`; listesi bu tabloyla aynı tutulur).

## İncelenecek örnek projeler (kod kopyalanmaz, fikir ve yapı)
| Proje | Neden |
|---|---|
| kotlin-rag (rkshani) | Kotlin modüler yerel RAG: vektör + BM25, sayfa numaralı PDF, OCR, sesli soru, kaynak gösterme |
| vireo-android (kareem1207) | llama.cpp ~250 satır JNI, ısı yöneticisi, gerçek atıf, EmbeddingGemma |
| PocketRAG-Android | Atıf çiplerinden sayfaya gitme |
| hifz-trainer (Mohammed-Abdelaziem) | Sabak/Sabki/Manzil + FSRS |
| tahfez, HifzApp (Navas329) | Ayet tekrar sayısı ve aralık döngüsü |
| quran-hifz-warsh | Mushaf sayfasında gizle/göster ezber |
| iShamela, libaby | Kitap başına SQLite, Arapça harekesiz arama |
| Arabic-Islamic-Rag (Ihebdhouibi) | Şamile tabanlı RAG tasarımı; râvi, isnad, ayet-tefsir bağları, Arapça kök sözlüğü (VIZYON) |
| Shamela Link | Alıntıdan önce sayfayı okuma, cilt/sayfa atıf disiplini |
| hifz-tasmeea | **3.8.0 (K95):** karışan ayetleri yan yana gösterme fikri; kod ve model alınmadı |
| Readest (AGPL) | **3.8.0 (K95):** iki kitabı birlikte açma fikri; kod alınmadı |
| ashira-memory | İlişki odaklı eşlikçi hafızası fikri |
| takhrij (MIT, v2.5.0) | **1.25.0 (K68):** alıntı denetiminin yöntemi (birebir / normalize / yaklaşık eşleşme, kesik alıntıda olumsuzluk ve istisna uyarısı) Kotlin'de yeniden yazıldı (`AlintiDenetimi.kt`); kod ve Kur'an/hadis verisi alınmadı |
| dalil (MIT) | **1.25.0 (K68):** RRF ağırlıkları ve aday bütçesi seçeneklerine örnek (Arama ölçümü yöntemleri); kod alınmadı |
| quran-muaalem | Tecvid hatası tespiti araştırması (VIZYON) |

## Kullanılmayanlar ve sebebi
| Aday | Sebep |
|---|---|
| Piper Türkçe sesi | CC BY-NC-SA (ticari olmayan) |
| Meta MMS-TTS | CC BY-NC |
| opennur/tilawa modeli | Ticari olmayan paylaşım şartlı |
| Iqra (Crescent Labs) | Sunucuya bağlı ses araması |
| Mem0, Letta, Cognee, EverOS | Python/sunucu tabanlı; telefona taşınamaz (fikirler not edildi) |
| Gemma 4 dahili ses girişi | llama.cpp'de ses hattı henüz uçtan uca çalışmıyor |
| Adhan (namaz vakti) | Kapsam dışı (K15) |
| Hazır llama.cpp AAR paketleri | Eski llama.cpp sürümüne bağlı; yeni modelleri geç destekler |
