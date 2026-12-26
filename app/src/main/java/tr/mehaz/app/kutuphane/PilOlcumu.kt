package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock

/**
 * OCR'ın pilden harcadığı (3.5.0, K92): telefonun pil sayacının farkı, işin başı ile sonu arasında. Aynı anda ekran ve
 * başka işler de harcar; yaklaşık değerdir. Şarjdayken ya da telefon sayaç vermiyorsa ölçülmez.
 */
class PilOlcumu(context: Context) {
    private val app = context.applicationContext
    private val bas = sayac()
    private val basAn = SystemClock.elapsedRealtime()

    private fun sayac(): Long? {
        val b = app.getSystemService(BatteryManager::class.java)
        if (b.isCharging) return null
        return b.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).takeIf { it > 0 }
    }

    /** Kayıtlar'a "Pil kullanımı" satırı; bir dakikadan kısa iş yazılmaz. */
    fun yaz() {
        val sn = (SystemClock.elapsedRealtime() - basAn) / 1000
        val m = fark(bas, sayac()) ?: return
        if (sn >= 60) Sistem.olay(app, "PIL_KULLANIMI", mapOf("is" to OCR, "sure_sn" to sn, "mah" to m))
    }

    companion object {
        private const val OCR = 2L

        /** Sayaçlar mikroamper-saattir. */
        fun fark(once: Long?, sonra: Long?): Long? = if (once == null || sonra == null || sonra > once) null else (once - sonra + 500) / 1000
    }
}
