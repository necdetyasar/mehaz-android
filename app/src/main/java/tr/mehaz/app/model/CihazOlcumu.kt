package tr.mehaz.app.model

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import java.io.File

/** Bir andaki cihaz durumu. Ölçülemeyen değer null kalır (uydurulmaz). */
data class CihazOlcumu(
    val bosBellek: Long,
    val toplamBellek: Long,
    val esik: Long,
    val dusukBellek: Boolean,
    /** İşlemin o anki bellek kullanımı (VmRSS) ve açılıştan beri en yükseği (VmHWM), bayt. */
    val rss: Long?,
    val tepeRss: Long?,
    val pilSicakligi: Double?,
    val pilYuzdesi: Int?,
    /** PowerManager ısı durumu: 0 yok · 1 hafif · 2 orta · 3 ağır · 4 kritik · 5 acil · 6 kapanma. */
    val isilDurum: Int?,
    /** 10 sn sonrası için ısı payı (1.0 = sınır); desteklenmiyorsa null. */
    val isilPay: Float?,
) {
    companion object {
        fun olc(context: Context): CihazOlcumu {
            val am = context.getSystemService(ActivityManager::class.java)
            val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            val pm = context.getSystemService(PowerManager::class.java)
            val pil = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val sicaklik = pil?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }
            val seviye = pil?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val olcek = pil?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val durum = runCatching { File("/proc/self/status").readText() }.getOrNull()
            return CihazOlcumu(
                bosBellek = mi.availMem,
                toplamBellek = mi.totalMem,
                esik = mi.threshold,
                dusukBellek = mi.lowMemory,
                rss = durum?.let { procKb(it, "VmRSS") },
                tepeRss = durum?.let { procKb(it, "VmHWM") },
                pilSicakligi = sicaklik?.let { it / 10.0 },
                pilYuzdesi = if (seviye >= 0 && olcek > 0) seviye * 100 / olcek else null,
                isilDurum = pm?.currentThermalStatus,
                isilPay = pm?.getThermalHeadroom(10)?.takeIf { !it.isNaN() },
            )
        }

        /** /proc/self/status satırından kB değerini bayta çevirir ("VmRSS:   123456 kB"). */
        fun procKb(metin: String, anahtar: String): Long? =
            metin.lineSequence().firstOrNull { it.startsWith("$anahtar:") }
                ?.substringAfter(':')?.trim()?.substringBefore(' ')?.toLongOrNull()?.let { it * 1024 }
    }
}
