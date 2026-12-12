package tr.mehaz.app

import tr.mehaz.app.core.designsystem.DockItem
import tr.mehaz.app.core.designsystem.MehazIcons

/**
 * Alt çubuk sekmeleri, URUN.md "Gezinme" sırasıyla (K42): Araştır · MİM · Kütüphane · Menü.
 * Araştır yalnız kelime aramasıdır; MİM ayrı sekmedir, Vird onun içindedir. Hıfz sekmesi K42 ile kalktı.
 */
enum class MainDestination(val route: String, val label: String, val icon: Int) {
    ARASTIR("arastir", "Araştır", MehazIcons.search),
    MIM("mim", "MİM", MehazIcons.mim),
    KUTUPHANE("kutuphane", "Kütüphane", MehazIcons.library),
    MENU("menu", "Menü", MehazIcons.menu);

    fun toDockItem() = DockItem(key = route, label = label, icon = icon)

    companion object {
        /** Uygulama Araştır ile açılır; Ana Sayfa yoktur. */
        val START = ARASTIR

        val visible: List<MainDestination> get() = entries

        /** Bilinmeyen veya eski yol (ör. kaldırılan "hifz") Araştır'a düşer. */
        fun fromRoute(route: String?): MainDestination = entries.firstOrNull { it.route == route } ?: START
    }
}
