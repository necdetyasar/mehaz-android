package tr.mehaz.app.ses

import android.content.Context

/** Sesli okumanın hızı (3.5.0, K92). [ad] kayıtta durur, değişmez. */
enum class OkumaHizi(val ad: String, val baslik: String, val carpan: Float) {
    YAVAS("yavas", "Yavaş", 0.8f),
    NORMAL("normal", "Normal", 1f),
    HIZLI("hizli", "Hızlı", 1.25f);

    companion object {
        fun of(ad: String?) = entries.firstOrNull { it.ad == ad } ?: NORMAL
        private fun ayar(c: Context) = c.applicationContext.getSharedPreferences("mim", Context.MODE_PRIVATE)
        fun secili(c: Context) = of(ayar(c).getString("okuma_hizi", null))
        fun sec(c: Context, h: OkumaHizi) = ayar(c).edit().putString("okuma_hizi", h.ad).apply()
    }
}
