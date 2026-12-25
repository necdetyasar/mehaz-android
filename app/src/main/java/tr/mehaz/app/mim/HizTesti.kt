package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.motor.DilModeli
import java.util.Locale

/** Dil modelinin bu telefondaki yazma hızı (3.8.0, K95): sabit bir istek yazdırılır, cevap saklanmaz. */
object HizTesti {
    /** [saniyede]: saniyede kelime; null: sürüyor ya da olmadı. */
    data class Durum(val model: String, val acilis: Double? = null, val ilk: Double? = null, val saniyede: Double? = null, val grafik: Boolean = false, val hizli: Boolean = false, val hata: String? = null) {
        val suruyor: Boolean get() = saniyede == null && hata == null
    }

    var durum by mutableStateOf<Durum?>(null)
        private set
    private val ana = Handler(Looper.getMainLooper())
    @Volatile private var is_ = 0
    @Volatile private var yazan: DilModeli? = null

    fun baslat(c: Context, k: ModelKaydi) {
        if (durum?.suruyor == true) return
        val app = c.applicationContext
        val no = ++is_
        durum = Durum(k.id)
        Thread({
            val r = runCatching {
                val t0 = System.nanoTime()
                Motorlar.dil(app, k, { no == is_ }) { m ->
                    yazan = m
                    m.surdur()
                    check(no == is_) { "bırakıldı" }
                    val t1 = System.nanoTime()
                    var ilk = 0L
                    val metin = m.yaz(listOf(DilModeli.Mesaj(DilModeli.Rol.KULLANICI, ISTEK)), 220, 0f, 0) { if (ilk == 0L) ilk = System.nanoTime(); no == is_ }
                    val son = System.nanoTime()
                    val sure = (son - ilk) / 1e9
                    val kelime = metin.split(Regex("\\s+")).count { it.isNotEmpty() }
                    check(ilk != 0L && kelime > 5 && sure > 0) { "kısa cevap" }
                    Durum(k.id, (t1 - t0) / 1e9, (ilk - t1) / 1e9, kelime / sure, m.grafik, m.hizli)
                }
            }.onFailure { Log.w("MehazHiz", "hız ölçülemedi", it) }.getOrElse { Durum(k.id, hata = "Ölçülemedi") }
            yazan = null
            ana.post { if (no == is_) durum = r }
        }, "hiz-testi").start()
    }

    fun kapat() {
        is_++
        if (durum?.suruyor == true) yazan?.durdur()
        durum = null
    }

    fun sayi(d: Double): String = String.format(Locale.forLanguageTag("tr"), if (d < 10) "%.1f" else "%.0f", d)

    private const val ISTEK = "Bir çocuğa yağmurun nasıl oluştuğunu altı cümleyle anlat."
}
