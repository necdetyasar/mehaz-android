package tr.mehaz.app

/** APK'ya giren üçüncü taraf bileşenler ve lisansları (docs/09_KAYNAKLAR.md ile aynı tutulur). */
data class LicenseEntry(val name: String, val version: String, val license: String, val asset: String)

object Licenses {
    private const val APACHE = "lisanslar/apache-2.0.txt"

    val entries = listOf(
        LicenseEntry("Jetpack Compose", "BOM 2025.09.00; ui ve foundation 1.9.3 (Haze gereği)", "Apache-2.0", APACHE),
        LicenseEntry("AndroidX Activity", "1.11.0", "Apache-2.0", APACHE),
        LicenseEntry("Kotlin standart kütüphanesi", "2.3.21", "Apache-2.0", APACHE),
        LicenseEntry("Haze (chrisbanes/haze)", "1.7.1", "Apache-2.0", APACHE),
        LicenseEntry("AndroidX WebKit", "1.14.0", "Apache-2.0", APACHE),
        LicenseEntry("SQLite", "3.54.1 (FTS5; uygulamayla derlenir)", "Kamu malı", "lisanslar/sqlite-kamu-mali.txt"),
        // Sor'un anlam araması (3.1.0, K81); SQLite ile birlikte derlenir.
        LicenseEntry("sqlite-vec", "v0.1.9 (SQLite ile birlikte derlenir)", "MIT veya Apache-2.0", "lisanslar/sqlite-vec-MIT.txt"),
        LicenseEntry(
            "Diğer AndroidX ve Kotlin bileşenleri",
            "core, lifecycle, savedstate, collection, kotlinx-coroutines…; bağımlılıklarla gelir",
            "Apache-2.0",
            APACHE,
        ),
        // Paket A2 (K74): PDF metin katmanı. Lisans dosyası derlemede ikiliyle gelen metinlerden kurulur.
        LicenseEntry(
            "PDFium (pdfium-binaries, bblanchon)",
            "chromium/8206; içinde FreeType, HarfBuzz, ICU, zlib, libjpeg-turbo, OpenJPEG, libpng, Little CMS, AGG, Abseil…",
            "BSD-3-Clause (PDFium) · MIT (pdfium-binaries) · bileşenlerin kendi lisansları",
            "lisanslar/pdfium-lisanslari.txt",
        ),
        // Paket B (K75): taranmış PDF için OCR. tessdata_fast (tur, ara) derlemede indirilir, SHA-256 sabit.
        LicenseEntry(
            "Tesseract OCR (Tesseract4Android, adaptech-cz)",
            "Tesseract4Android 4.9.0 (Tesseract 5.5.1; içinde Leptonica 1.85.0, libjpeg 9f, libpng 1.6.48, LLVM OpenMP)",
            "Apache-2.0 (Tesseract, Tesseract4Android) · Leptonica, libjpeg (IJG), libpng kendi lisanslarıyla",
            "lisanslar/tesseract-lisanslari.txt",
        ),
        LicenseEntry("tessdata_fast (tur, ara)", "tesseract-ocr/tessdata_fast 8741641", "Apache-2.0", APACHE),
        // 3.0.0 (K76): Arapça OCR. Waraqa modelleri derlemede indirilir (SHA-256 sabit); Nuqta dosyalarını kullanıcı ekler.
        LicenseEntry("ONNX Runtime (Microsoft)", "onnxruntime-android 1.28.0", "MIT", "lisanslar/onnxruntime-MIT.txt"),
        LicenseEntry(
            "Waraqa (ieasybooks-org/waraqa)",
            "v1: satır okuyucu v1-int8.onnx, satır bulucu lines.onnx (PP-OCRv5 DBNet tabanlı); kod waraqa-rs'den Kotlin'e uyarlandı",
            "Apache-2.0 (Waraqa, PaddleOCR PP-OCRv5)",
            APACHE,
        ),
        LicenseEntry(
            "llama.cpp (ggml-org) — Mim ve Nuqta motoru için",
            "5aeac37 (ggml, llama-common, mtmd; içinde nlohmann/json, cpp-httplib, subprocess.h, stb_image, miniaudio, KleidiAI v1.31.0)",
            "MIT · bileşenlerin kendi lisansları",
            "lisanslar/llama-cpp-MIT.txt",
        ),
        // 3.7.0 (K94): Dil modeli grafik çipinde.
        LicenseEntry("LiteRT-LM (Google AI Edge)", "0.21.0 (içinde LiteRT 2.5.0, Gson 2.14.0)", "Apache-2.0", APACHE),
        LicenseEntry("LiteRT-LM bileşenleri", "Abseil, XNNPACK, SentencePiece…; LiteRT-LM ile gelir", "Bileşenlerin kendi lisansları", "lisanslar/litertlm-bilesenler.txt"),
        LicenseEntry("Multilingual Reranker small v1.2", "Model APK'da değildir; kullanıcı ekler", "Apache-2.0", APACHE),
        LicenseEntry(
            "Nuqta Arabic OCR (köprü kodu nuqta-ocr'den uyarlandı)",
            "Model APK'da değildir; kullanıcı ekler (0.8B GGUF Q4_K_M / Q8_0 + mmproj)",
            "Apache-2.0",
            APACHE,
        ),
        // 3.3.2 (K87): ezber defterinin tekrar günleri; formül ve varsayılan değerler Kotlin'e uyarlandı.
        LicenseEntry("FSRS-6 (open-spaced-repetition/py-fsrs)", "6.3.0; formülden uyarlandı", "MIT", "lisanslar/fsrs-MIT.txt"),
        // 3.4.0 (K90): Dinleme ve Ses. Motor derlemede indirilir (SHA-256 sabit); modelleri kullanıcı ekler, APK'da yoktur.
        LicenseEntry(
            "sherpa-onnx (k2-fsa) — Dinleme ve Ses motoru",
            "2.0.4, static-link-onnxruntime (içinde ONNX Runtime, kaldi-native-fbank, kissfft, OpenFst, kaldifst, kaldi-decoder, kaldi-hmm-gmm, simple-sentencepiece, utf8proc, nlohmann/json)",
            "Apache-2.0 · ONNX Runtime, nlohmann/json, utf8proc MIT · kissfft BSD-3-Clause",
            APACHE,
        ),
        LicenseEntry("mihu turkish-stt-66m-v2 — Powered by mihu", "Model APK'da değildir; kullanıcı ekler", "mihu Community License 1.0", "lisanslar/mihu-turkish-stt.txt"),
        LicenseEntry("Supertonic 3 (Supertone)", "Model APK'da değildir; kullanıcı ekler", "OpenRAIL-M", "lisanslar/supertonic-openrail-m.txt"),
        // 3.5.0 (K92): ezber dinleme. Metin derlemede indirilir (SHA-256 sabit); modeli kullanıcı ekler.
        LicenseEntry("Kur'an metni (QuranEnc, quran-json)", "quran-json 3.1.2; metin değiştirilmedi, yalnız üç tenvin işaretinin kodu yenilendi", "CC BY-SA 4.0", "lisanslar/mushaf-CC-BY-SA-4.0.txt"),
        LicenseEntry("quran-asr-small (Abdou)", "Model APK'da değildir; kullanıcı ekler", "MIT", "lisanslar/quran-asr-MIT.txt"),
        // 3.8.0 (K95): yalnız künye listesi; kitap metni APK'da değildir.
        LicenseEntry("Şamile kitap listesi (AuthenticIlm/Shamela4_Full_DB)", "Yalnız künyeler; kitabı kullanıcı indirir", "MIT (veri sayfasındaki işaret)", "lisanslar/samile-liste.txt"),
        LicenseEntry("Google Sans Flex", "google/fonts 021c06b", "OFL-1.1", "lisanslar/google-sans-flex-OFL.txt"),
        LicenseEntry("Amiri", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-OFL.txt"),
        LicenseEntry("Amiri Quran", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-quran-OFL.txt"),
    )
}
