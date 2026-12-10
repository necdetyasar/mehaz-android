package tr.mehaz.app

/** Ekranda gösterilen uygulama bilgisi. Android'e bağlı değildir; birim testle denenir. */
object AppInfo {
    const val NAME = "Me'haz"

    fun versionText(versionName: String, versionCode: Int): String =
        "Sürüm $versionName ($versionCode)"
}
