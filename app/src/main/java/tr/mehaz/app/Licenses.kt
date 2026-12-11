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
        LicenseEntry("AndroidX Media3 (ExoPlayer, Session)", "1.8.0", "Apache-2.0", APACHE),
        LicenseEntry("Guava (Media3 ile gelir)", "Media3 1.8.0'ın istediği sürüm", "Apache-2.0", APACHE),
        LicenseEntry("SQLite", "3.54.1 (FTS5; uygulamayla derlenir)", "Kamu malı", "lisanslar/sqlite-kamu-mali.txt"),
        LicenseEntry(
            "Diğer AndroidX ve Kotlin bileşenleri",
            "core, lifecycle, savedstate, collection, kotlinx-coroutines…; bağımlılıklarla gelir",
            "Apache-2.0",
            APACHE,
        ),
        LicenseEntry("Google Sans Flex", "google/fonts 021c06b", "OFL-1.1", "lisanslar/google-sans-flex-OFL.txt"),
        LicenseEntry("Amiri", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-OFL.txt"),
        LicenseEntry("Amiri Quran", "google/fonts 021c06b", "OFL-1.1", "lisanslar/amiri-quran-OFL.txt"),
        LicenseEntry(
            "Tanzil Kur'an meta verisi (sure, cüz, sayfa)",
            "Quran Metadata 1.0 (quran-data.js)",
            "CC BY 3.0",
            "lisanslar/tanzil-cc-by-3.0.txt",
        ),
    )
}
