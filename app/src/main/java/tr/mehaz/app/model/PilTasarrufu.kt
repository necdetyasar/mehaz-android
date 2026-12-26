package tr.mehaz.app.model

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import tr.mehaz.app.kutuphane.Sistem

/**
 * Pil tasarrufu (3.5.0, K92): modeller daha az çekirdekle çalışır, boşta kalınca daha çabuk kapanır, kitap taraması
 * yalnız şarjda sürer. Telefonun kendi pil tasarrufu açıkken kendiliğinden devrededir.
 */
object PilTasarrufu {
    private fun ayar(c: Context) = c.getSharedPreferences("model", Context.MODE_PRIVATE)

    fun acik(c: Context): Boolean = ayar(c).getBoolean("pil_tasarrufu", false)

    fun telefonda(c: Context): Boolean = c.getSystemService(PowerManager::class.java).isPowerSaveMode

    fun etkin(c: Context): Boolean = acik(c) || telefonda(c)

    fun sec(c: Context, y: Boolean) {
        val app = c.applicationContext
        ayar(app).edit().putBoolean("pil_tasarrufu", y).apply()
        // Açık model eski çekirdek sayısıyla sürmesin; kullanılan kapanmaz.
        Thread({ Motorlar.bostakileriKapat() }, "model-kapatma").start()
        AnlamDizinleyici.yenidenBasla(app)
    }

    /** Dil ve Anlam modelinin çekirdek sayısı. */
    fun cekirdek(rol: ModelRolu, telefon: Int, tasarruf: Boolean): Int = when {
        rol == ModelRolu.DIL -> telefon.coerceIn(2, if (tasarruf) 3 else 6)
        else -> telefon.coerceIn(2, if (tasarruf) 2 else 4)
    }

    /** Kullanılmayan model bu kadar saniye sonra kapanır. */
    fun bosSure(tasarruf: Boolean): Long = if (tasarruf) 45L else 180L
}

/**
 * Bir işin pilden harcadığı (3.5.0, K92): telefonun pil sayacının farkı, işin başı ile sonu arasında. Aynı anda ekran ve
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

    /** Harcanan mAh; ölçülemediyse null. */
    fun mah(): Long? = fark(bas, sayac())

    /** Kayıtlar'a "Pil kullanımı" satırı; bir dakikadan kısa iş yazılmaz. */
    fun yaz(is_: Is) {
        val sn = (SystemClock.elapsedRealtime() - basAn) / 1000
        val m = mah() ?: return
        if (sn >= 60) Sistem.olay(app, "PIL_KULLANIMI", mapOf("is" to is_.no, "sure_sn" to sn, "mah" to m))
    }

    enum class Is(val no: Long) { TARAMA(1), OCR(2) }

    companion object {
        /** Sayaçlar mikroamper-saattir. */
        fun fark(once: Long?, sonra: Long?): Long? = if (once == null || sonra == null || sonra > once) null else (once - sonra + 500) / 1000
    }
}
