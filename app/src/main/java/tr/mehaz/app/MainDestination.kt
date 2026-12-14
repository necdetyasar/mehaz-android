package tr.mehaz.app

import tr.mehaz.app.core.designsystem.DockItem
import tr.mehaz.app.core.designsystem.MehazIcons

/**
 * Alt çubuk sekmeleri (K60, 1.19.0): Araştır · Kütüphane · Defterim · Ayarlar. Yalnız simge, etiketsiz.
 * Araştır, Mim'in sohbet ekranıdır (Bul · Sor · Sohbet · Vird; K59). Eski Müzakere ve Menü yolları yeni sekmelere düşer.
 */
enum class MainDestination(val route: String, val label: String, val icon: Int, val doluIcon: Int) {
    ARASTIR("arastir", "Araştır", MehazIcons.search, MehazIcons.searchDolu),
    KUTUPHANE("kutuphane", "Kütüphane", MehazIcons.library, MehazIcons.libraryDolu),
    DEFTERIM("defterim", "Defterim", MehazIcons.notebook, MehazIcons.notebookDolu),
    AYARLAR("ayarlar", "Ayarlar", MehazIcons.settings, MehazIcons.settingsDolu);

    fun toDockItem() = DockItem(key = route, label = label, icon = icon)

    companion object {
        /** Uygulama Araştır ile açılır; Ana Sayfa yoktur. */
        val START = ARASTIR

        val visible: List<MainDestination> get() = entries

        /** Eski yollar: "mim" (Müzakere) Araştır'a, "menu" Ayarlar'a; bilinmeyen yol Araştır'a düşer. */
        fun fromRoute(route: String?): MainDestination = when (route) {
            "mim" -> ARASTIR
            "menu" -> AYARLAR
            else -> entries.firstOrNull { it.route == route } ?: START
        }
    }
}
