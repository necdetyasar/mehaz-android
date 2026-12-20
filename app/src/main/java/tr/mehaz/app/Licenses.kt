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
        // Eski anlam verisinin okunabilmesi için SQLite ile birlikte derlenir.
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
        LicenseEntry("Google Sans Flex", "google/fonts 021c06b", "OFL-1.1", "lisanslar/google-sans-flex-OFL.txt"),
        LicenseEntry("Amiri", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-OFL.txt"),
        LicenseEntry("Amiri Quran", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-quran-OFL.txt"),
    )
}
