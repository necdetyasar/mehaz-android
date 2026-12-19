package tr.mehaz.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Yazı ölçeği ve hareket ayarı; ekran bu durumu izler. Ayar dosyası "gorunum" (tema ve camla aynı, yedeğe girer). */
object ArayuzAyari {
    var olcek by mutableStateOf(YaziOlcegi.VARSAYILAN)
        private set
    var hareket by mutableStateOf(HareketAyari.SISTEM)
        private set
    var yaziTipi by mutableStateOf(YaziTipi.VARSAYILAN)
        private set

    private fun prefs(context: Context) = context.getSharedPreferences("gorunum", Context.MODE_PRIVATE)

    fun yukle(context: Context) {
        val p = prefs(context)
        olcek = YaziOlcegi.gecerli(p.getInt(OLCEK, YaziOlcegi.VARSAYILAN))
        hareket = HareketAyari.anahtardan(p.getString(HAREKET, null))
        yaziTipi = YaziTipi.anahtardan(p.getString(YAZI_TIPI, null))
    }

    fun yaziTipiYap(context: Context, t: YaziTipi) {
        yaziTipi = t
        prefs(context).edit().putString(YAZI_TIPI, t.anahtar).apply()
    }

    fun olcekYap(context: Context, yuzde: Int) {
        olcek = YaziOlcegi.gecerli(yuzde)
        prefs(context).edit().putInt(OLCEK, olcek).apply()
    }

    fun hareketYap(context: Context, h: HareketAyari) {
        hareket = h
        prefs(context).edit().putString(HAREKET, h.anahtar).apply()
    }

    const val OLCEK = "olcek"
    const val HAREKET = "hareket"
    const val YAZI_TIPI = "yazi_tipi"
}
