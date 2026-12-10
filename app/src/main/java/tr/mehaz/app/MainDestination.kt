package tr.mehaz.app

import tr.mehaz.app.core.designsystem.DockItem
import tr.mehaz.app.core.designsystem.MehazIcons

/** Alt çubuk sekmeleri, URUN.md "Gezinme" sırasıyla. Hıfz Görev 5.6'da görünür olur. */
enum class MainDestination(val route: String, val label: String, val icon: Int) {
    ARA("ara", "Ara", MehazIcons.search),
    ARASTIR("arastir", "Araştır", MehazIcons.research),
    HIFZ("hifz", "Hıfz", MehazIcons.hifz),
    KUTUPHANE("kutuphane", "Kütüphane", MehazIcons.library),
    MENU("menu", "Menü", MehazIcons.menu);

    fun toDockItem() = DockItem(key = route, label = label, icon = icon)

    companion object {
        /** Uygulama Ara ile açılır; Ana Sayfa yoktur. */
        val START = ARA

        /** Hıfz sekmesi açık değilken (v1.0) dört sekme. */
        fun visible(hifzEnabled: Boolean): List<MainDestination> =
            entries.filter { it != HIFZ || hifzEnabled }

        fun fromRoute(route: String?): MainDestination = entries.firstOrNull { it.route == route } ?: START
    }
}
