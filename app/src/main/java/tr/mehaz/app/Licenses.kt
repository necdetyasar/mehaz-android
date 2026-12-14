package tr.mehaz.app

/** APK'ya giren üçüncü taraf bileşenler ve lisansları (docs/09_KAYNAKLAR.md ile aynı tutulur). */
data class LicenseEntry(val name: String, val version: String, val license: String, val asset: String)

object Licenses {
    private const val APACHE = "lisanslar/apache-2.0.txt"

    val entries = listOf(
        LicenseEntry("Jetpack Compose", "BOM 2025.09.00; ui ve foundation 1.9.3 (Haze gereği)", "Apache-2.0", APACHE),
        LicenseEntry("AndroidX Activity", "1.11.0", "Apache-2.0", APACHE),
        LicenseEntry("Kotlin standart kütüphanesi", "2.2.21", "Apache-2.0", APACHE),
        LicenseEntry("Haze (chrisbanes/haze)", "1.7.1", "Apache-2.0", APACHE),
        LicenseEntry("AndroidX WebKit", "1.14.0", "Apache-2.0", APACHE),
        LicenseEntry("SQLite", "3.54.1 (FTS5; uygulamayla derlenir)", "Kamu malı", "lisanslar/sqlite-kamu-mali.txt"),
        // Görev 6.3: anlam araması. Model dosyası (EmbeddingGemma) APK'da yoktur; kullanıcı ekler (Gemma kullanım şartları).
        LicenseEntry("sqlite-vec", "v0.1.9 (SQLite ile birlikte derlenir)", "MIT veya Apache-2.0", "lisanslar/sqlite-vec-MIT.txt"),
        LicenseEntry("Google LiteRT-LM (Android)", "0.16.1 · .litertlm dil modelleri, GPU/CPU; içindeki LiteRT çalışma zamanıyla", "Apache-2.0", APACHE),
        LicenseEntry("Gson (LiteRT-LM ile gelir)", "bağımlılıkla gelen sürüm", "Apache-2.0", APACHE),
        LicenseEntry("ONNX Runtime (Android)", "1.28.0 · içindeki üçüncü taraf bileşenler aynı metinde", "MIT", "lisanslar/onnxruntime-MIT.txt"),
        LicenseEntry(
            "Diğer AndroidX ve Kotlin bileşenleri",
            "core, lifecycle, savedstate, collection, kotlinx-coroutines…; bağımlılıklarla gelir",
            "Apache-2.0",
            APACHE,
        ),
        // Görev 6.1: yerel dil modeli motoru (native/llm). Model dosyaları APK'da yoktur; lisansları model eklenirken gösterilir.
        // Görev 6.7a: Tercüme modeli (TranslateGemma 4B önerilir) de kullanıcı dosyasıdır (Gemma kullanım şartları; docs/09_KAYNAKLAR.md).
        LicenseEntry("llama.cpp ve ggml", "commit 8b80239 (2026-12-11)", "MIT", "lisanslar/llama-cpp-MIT.txt"),
        LicenseEntry("cpp-httplib, JSON for Modern C++, subprocess.h", "llama.cpp içinde gelir; ağ kodu kullanılmaz", "MIT · Kamu malı", "lisanslar/llama-cpp-MIT.txt"),
        LicenseEntry("Arm KleidiAI", "v1.32.0 (llama.cpp ile derlenir, arm64)", "Apache-2.0", APACHE),
        LicenseEntry("LLVM OpenMP ve libc++", "Android NDK 27.3", "Apache-2.0 + LLVM istisnası", "lisanslar/llvm-exception.txt"),
        LicenseEntry("Google Sans Flex", "google/fonts 021c06b", "OFL-1.1", "lisanslar/google-sans-flex-OFL.txt"),
        LicenseEntry("Amiri", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-OFL.txt"),
        LicenseEntry("Amiri Quran", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-quran-OFL.txt"),
    )
}
