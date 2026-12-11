package tr.mehaz.app

import tr.mehaz.app.core.designsystem.DockItem
import tr.mehaz.app.core.designsystem.MehazIcons

/**
 * Alt çubuk sekmeleri, URUN.md "Gezinme" sırasıyla. Arama ve MİM tek sekmede: Araştır (K27).
 * Hıfz sekmesi Görev 5.1 revizyonunda açıldı (K38; önce 5.6 planlanmıştı).
 */
enum class MainDestination(val route: String, val label: String, val icon: Int) {
    ARASTIR("arastir", "Araştır", MehazIcons.search),
    HIFZ("hifz", "Hıfz", MehazIcons.hifz),
    KUTUPHANE("kutuphane", "Kütüphane", MehazIcons.library),
    MENU("menu", "Menü", MehazIcons.menu);

    fun toDockItem() = DockItem(key = route, label = label, icon = icon)

    companion object {
        /** Uygulama Araştır ile açılır; Ana Sayfa yoktur. */
        val START = ARASTIR

        /** Hıfz sekmesi alt çubukta (K38, kullanıcı kararı 11.12.2026). */
        const val HIFZ_ACIK = true

        /** Hıfz sekmesi açık değilken (v1.0) üç sekme. */
        fun visible(hifzEnabled: Boolean): List<MainDestination> =
            entries.filter { it != HIFZ || hifzEnabled }

        fun fromRoute(route: String?): MainDestination = entries.firstOrNull { it.route == route } ?: START
    }
}
