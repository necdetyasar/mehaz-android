package tr.mehaz.app.hatirlatma

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.MainActivity
import tr.mehaz.app.R
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.mim.MimIsKurali
import tr.mehaz.app.mim.MimIsi
import tr.mehaz.app.mim.MimIsi.Tekrar

/**
 * Mim'e kurdurulan hatırlatmalar (3.8.0, K95). Yalnız kullanıcı karttaki düğmeye basınca kurulur. Aynı anda tek alarm
 * kuruludur: en yakını; çalınca sıradaki kurulur. Kilit ekranında ne olduğu yazmaz.
 */
object MimHatirlatma {
    data class Kayit(val id: Long, val ne: String, val an: Long, val tekrar: Tekrar, val uyandir: Boolean)

    var liste by mutableStateOf<List<Kayit>>(emptyList())
        private set

    private fun depo(c: Context) = c.getSharedPreferences("mim_hatirlatma", Context.MODE_PRIVATE)

    @Synchronized internal fun oku(c: Context): List<Kayit> = coz(runCatching { MiniJson.oku(depo(c).getString("liste", "[]")!!) }.getOrNull())

    /** Kayıt ya da yedekteki liste; tanınmayan satır atılır. */
    internal fun coz(o: Any?): List<Kayit> = (o as? List<*>).orEmpty().mapNotNull { x ->
        val m = x as? Map<*, *> ?: return@mapNotNull null
        Kayit(
            (m["id"] as? Number)?.toLong() ?: return@mapNotNull null, (m["ne"] as? String ?: "").take(100), (m["an"] as? Number)?.toLong() ?: return@mapNotNull null,
            Tekrar.entries.firstOrNull { it.name == m["tekrar"] } ?: Tekrar.YOK, m["uyandir"] == true,
        )
    }.distinctBy { it.id }.take(EN_COK)

    internal fun yaziya(l: List<Kayit>): List<Map<String, Any?>> = l.map { linkedMapOf("id" to it.id, "ne" to it.ne, "an" to it.an, "tekrar" to it.tekrar.name, "uyandir" to it.uyandir) }

    @Synchronized internal fun yaz(c: Context, l: List<Kayit>) {
        val app = c.applicationContext
        val s = l.sortedBy { it.an }.take(EN_COK)
        depo(app).edit().putString("liste", MiniJson.yaz(yaziya(s))).commit()
        android.os.Handler(android.os.Looper.getMainLooper()).post { liste = s }
        kur(app, s)
    }

    fun yukle(c: Context) {
        val app = c.applicationContext
        val l = oku(app)
        android.os.Handler(android.os.Looper.getMainLooper()).post { liste = l }
        if (l.isNotEmpty()) kur(app, l)
    }

    /** Dönüş: kaydın kimliği; saati geçtiyse ya da çok fazla hatırlatma varsa null. */
    @Synchronized fun ekle(c: Context, h: MimIsi.Hatirlat): Long? {
        val l = oku(c)
        val an = MimIsKurali.sonraki(h.an, h.tekrar, System.currentTimeMillis()) ?: return null
        if (l.size >= EN_COK) return null
        val id = maxOf(System.currentTimeMillis(), (l.maxOfOrNull { it.id } ?: 0L) + 1)
        yaz(c, l + Kayit(id, h.ne, an, h.tekrar, h.uyandir))
        return id
    }

    @Synchronized fun sil(c: Context, id: Long) {
        c.getSystemService(NotificationManager::class.java).cancel(ETIKET, id.hashCode())
        yaz(c, oku(c).filter { it.id != id })
    }

    private fun kur(app: Context, l: List<Kayit>) {
        val am = app.getSystemService(AlarmManager::class.java)
        val n = PendingIntent.getBroadcast(app, KOD, Intent(app, HatirlatmaAlicisi::class.java).setAction(VAKTI), BAYRAK)
        val k = l.minByOrNull { it.an }
        if (k == null) { am.cancel(n); return }
        try {
            if (am.canScheduleExactAlarms()) {
                // Uyandırma telefonun alarmı gibi kurulur: uyku kipinde gecikmez, durum çubuğunda saat görünür.
                if (k.uyandir) am.setAlarmClock(AlarmManager.AlarmClockInfo(k.an, dokun(app)), n) else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, k.an, n)
                return
            }
        } catch (t: SecurityException) {
            Log.w(ETIKET, "Tam vakit izni geri alınmış", t)
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, k.an, n)
    }

    /** Alarm çaldı ya da telefon açıldı: vakti gelenler gösterilir, tekrarlayanlar ileri alınır, sıradaki kurulur. */
    @Synchronized internal fun vardi(app: Context) {
        val simdi = System.currentTimeMillis()
        val (gelen, bekleyen) = oku(app).partition { it.an <= simdi + 1_000 }
        yaz(app, bekleyen + gelen.mapNotNull { k -> MimIsKurali.sonraki(k.an, k.tekrar, simdi + 1_000)?.let { k.copy(an = it) } })
        gelen.filter { simdi - it.an < GEC }.forEach { goster(app, it, simdi) }
    }

    internal fun sustur(app: Context, no: Int) = app.getSystemService(NotificationManager::class.java).cancel(ETIKET, no)

    private fun goster(app: Context, k: Kayit, simdi: Long) {
        // Telefon kapalıyken geçen uyandırma sonradan alarm gibi çalmaz.
        val uyandir = k.uyandir && simdi - k.an < 10 * 60_000L
        val nm = app.getSystemService(NotificationManager::class.java)
        val kanal = if (uyandir) "mim_uyandirma" else "mim_hatirlatma"
        nm.createNotificationChannel(
            NotificationChannel(kanal, if (uyandir) "Mim uyandırma" else "Mim hatırlatma", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                setSound(
                    Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${app.packageName}/raw/" + if (uyandir) "bildirim_ney" else "bildirim_ney_kisa"),
                    AudioAttributes.Builder().setUsage(if (uyandir) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
            },
        )
        val sade = Notification.Builder(app, kanal).setSmallIcon(R.drawable.ic_launcher_monochrome).setContentTitle("Me'haz").setContentText("Hatırlatma").build()
        val no = k.id.hashCode()
        val b = Notification.Builder(app, kanal).setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(k.ne.ifEmpty { if (uyandir) "Uyanma vakti" else "Hatırlatma" }).setContentText("Vakti geldi")
            .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(sade).setContentIntent(dokun(app)).setAutoCancel(true)
        if (uyandir) {
            val sustur = PendingIntent.getBroadcast(app, KOD + 2 + (no and 0xFFF), Intent(app, HatirlatmaAlicisi::class.java).setAction(SUSTUR).putExtra(HatirlatmaAlicisi.EK_PLAN, no.toLong()), BAYRAK)
            b.setCategory(Notification.CATEGORY_ALARM).setTimeoutAfter(SURE).addAction(Notification.Action.Builder(null, "Sustur", sustur).build())
        }
        // Susturulana (en çok beş dakika) dek yeniden çalar.
        nm.notify(ETIKET, no, b.build().apply { if (uyandir) flags = flags or Notification.FLAG_INSISTENT })
    }

    private fun dokun(app: Context) = PendingIntent.getActivity(app, KOD + 1, MainActivity.mimNiyeti(app), BAYRAK)

    internal const val VAKTI = "tr.mehaz.app.MIM_VAKTI"
    internal const val SUSTUR = "tr.mehaz.app.MIM_SUSTUR"
    const val EN_COK = 50
    private const val GEC = 12 * 60 * 60_000L
    private const val SURE = 5 * 60_000L
    private const val KOD = 9200
    private const val BAYRAK = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    private const val ETIKET = "MehazMimHatirlatma"
}
