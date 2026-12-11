# Dış kaynaklar ve lisanslar
Aralık 2026 araştırmasıdır; sürüm ve commit'ler kullanıldıkları görevde sabitlenir. Her kullanımdan önce LICENSE, model kartı ve veri hakları kontrol edilir; uygulama içi lisans ekranına yazılır. Ücretli API veya çevrimiçi servis kullanılmaz.

## Kullanılacak bileşenler
| Bileşen | Kullanım | Lisans / not |
|---|---|---|
| llama.cpp (github.com/ggml-org/llama.cpp), `examples/llama.android` | Yerel dil modeli, Android bağlaması | MIT |
| Gemma 4 E2B/E4B/12B (Google) | Dil modeli adayı | Apache-2.0 |
| Qwen3.5 0.8B/2B/4B/9B | Dil modeli adayı | Model kartına bakılır (Apache-2.0 bekleniyor) |
| EmbeddingGemma 308M | Anlam araması ve Nida hafızası | Gemma kullanım şartları |
| ONNX Runtime Android | Anlam, tilavet tanıma | MIT |
| sherpa-onnx (github.com/k2-fsa/sherpa-onnx) | Dinleme, konuşma, ses algılama | Apache-2.0 |
| seda-v0.2-tiny (atasoglu) | Türkçe dinleme (akışlı) | Model CC BY-SA 4.0; kod Apache-2.0 |
| Türkçe Whisper base/small (sherpa-onnx int8) | Türkçe dinleme adayı | Apache-2.0 |
| Zerre TTS, Okur TTS | Türkçe konuşma adayı | Apache-2.0 |
| seda-tts | Türkçe konuşma adayı | Model kartına bakılır |
| Silero VAD | Ses algılama | MIT |
| sqlite-vec | Vektör araması (SQLite içinde) | MIT/Apache-2.0 |
| SQLite | Veritabanı | Kamu malı |
| FSRS-Kotlin (open-spaced-repetition) | Tekrar zamanlaması (FSRS-6) | MIT |
| py-fsrs / ts-fsrs | Altın test verisi üretimi (yalnız test) | MIT |
| Tanzil Kur'an metni | Kanonik metin | CC BY 3.0, değiştirmeme ve kaynak bildirimi koşulu |
| FastConformer-Quran (Muno459) | Tilavet tanıma adayı | NPL-1.1: kâr amacı yasak; taban model NVIDIA CC-BY-4.0 atıf |
| Tilawi Quran ASR | Tilavet tanıma adayı | Kod MIT; model hakları ayrıca |
| Tesseract + tessdata | OCR | Apache-2.0 |
| Haze (chrisbanes/haze) | Cam bulanıklığı | Apache-2.0 |
| Media3, WorkManager, Compose, Material 3 | Android | Apache-2.0 |
| Google Sans Flex, Amiri, Amiri Quran | Yazı tipleri | OFL |
| OpenAmika (github.com/zeekk0/OpenAmika) | Nida hafızası mimarisi (Kotlin uyarlaması) | Kod MIT; avatar/ses varlıkları ayrı ve kısıtlı — alınmaz |

## Sabitlenmiş derleme bağımlılıkları
Sürümler `gradle/libs.versions.toml` ve `gradle/wrapper/gradle-wrapper.properties` içinde sabittir.

| Bileşen | Sürüm | Görev | Lisans |
|---|---|---|---|
| Gradle (wrapper) | 8.14.3 | 0.1 | Apache-2.0 |
| Android Gradle Plugin | 8.13.0 | 0.1 | Apache-2.0 |
| Kotlin (+ Compose derleyici eklentisi) | 2.2.21 | 0.1 | Apache-2.0 |
| Jetpack Compose BOM (ui, material3, ui-tooling) | 2025.09.00 | 0.1 | Apache-2.0 |
| AndroidX Activity Compose | 1.11.0 (Görev 1.2'de 1.10.1'den yükseltildi: Haze, Activity 1.11.0 istiyor) | 0.1 | Apache-2.0 |
| AndroidX WebKit (androidx.webkit:webkit) | 1.14.0 | 2.1 | Apache-2.0 |
| SQLite (resmî amalgamation, `core/database/src/main/cpp/sqlite`, değiştirilmemiş; kaynağı ve özetleri `KAYNAK.md`) | 3.54.1 | 2.2 | Kamu malı (public domain) |
| Android NDK / CMake (yalnız derleme) | 27.3.13750724 / 3.22.1 | 2.2 | Apache-2.0 ve diğerleri (derleme aracı; APK'ya NDK'dan yalnız sistem kütüphanelerine bağlantı girer) |
| JUnit (yalnız test) | 4.13.2 | 0.1 | EPL-1.0 |
| Haze (dev.chrisbanes.haze:haze) | 1.7.1 (Compose ui/foundation'ı 1.9.3'e çeker; Gradle bunu sabit çözer) | 1.2 | Apache-2.0 |
| AndroidX Media3 (media3-exoplayer, media3-session; geçişli media3-common, media3-container, media3-decoder, media3-extractor, androidx.media) | 1.8.0 | 5.2 | Apache-2.0 |
| Guava (com.google.guava:guava, Android sürümü; Media3 ile gelir) ve failureaccess | Media3 1.8.0'ın istediği sürüm | 5.2 | Apache-2.0 |
| Geçişli AndroidX/Kotlin bileşenleri (core, lifecycle, savedstate, collection, kotlinx-coroutines…) | bağımlılıklarla gelen sürümler | 0.1+ | Apache-2.0 |
| Google Sans Flex (değişken, tam dosya) | google/fonts @ 021c06b · SHA-256 a9ac7707… | 1.1 | OFL-1.1 (+ Google marka notu, `assets/lisanslar/google-sans-flex-TRADEMARKS.md`) |
| Amiri Regular, Bold | google/fonts @ 021c06b (aliftype/amiri 04d40ee) | 1.1 | OFL-1.1 |
| Amiri Quran | google/fonts @ 021c06b (aliftype/amiri 480bb74) | 1.1 | OFL-1.1 |
| Tanzil Quran Metadata (quran-data.js 1.0; yalnız sure ayet sayıları, Arapça adlar, Medenî/Mekkî, 30 cüz ve 604 sayfa başı → `domain/hifz/.../MushafVerisi.kt`) | 1.0 (© 2008-2009 Tanzil.info; iki bağımsız kopya birebir aynı, üretici `araclar/hifz/`) | 5.1 | CC BY 3.0 (`assets/lisanslar/tanzil-cc-by-3.0.txt`) |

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
| ashira-memory | İlişki odaklı eşlikçi hafızası fikri |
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
