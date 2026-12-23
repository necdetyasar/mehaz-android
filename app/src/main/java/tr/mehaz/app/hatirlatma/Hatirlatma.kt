package tr.mehaz.app.hatirlatma

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.MainActivity
import tr.mehaz.app.R
import tr.mehaz.app.ezber.EzberDefteri
import java.time.LocalDate

/**
 * Ezber hatırlatması (3.3.2, K87). Aynı anda tek alarm kuruludur: sıradaki saat; o varınca bir sonraki kurulur. "Ertele"
 * ayrı alarmdır. Metni kod yazar, model çalışmaz. Kurallar [HatirlatmaPlani]'nda. Ağ yok.
 */
object Hatirlatma {
    var ayar by mutableStateOf(HatirlatmaAyari())
        private set

    private fun kayit(c: Context) = c.getSharedPreferences("ezber_hatirlatma", Context.MODE_PRIVATE)
    private fun alarm(c: Context) = c.getSystemService(AlarmManager::class.java)
    private fun bildirimci(c: Context) = c.getSystemService(NotificationManager::class.java)

    private fun oku(c: Context): HatirlatmaAyari = kayit(c).let { k ->
        val v = HatirlatmaAyari()
        HatirlatmaAyari(
            acik = k.getBoolean("acik", false),
            saatler = k.getString("saatler", null)?.split(",")?.mapNotNull { it.toIntOrNull()?.takeIf { s -> s in 0 until 1440 } }?.distinct()?.sorted()?.take(HatirlatmaPlani.EN_COK) ?: v.saatler,
            sessizBas = k.getInt("sessiz_bas", v.sessizBas), sessizSon = k.getInt("sessiz_son", v.sessizSon),
        )
    }

    /** Uygulama açılınca, telefon açılınca ve güncellenince: ayar okunur, alarm yeniden kurulur. */
    @Synchronized fun yukle(c: Context) {
        val app = c.applicationContext
        ayar = oku(app)
        // Vakti geçmiş ama henüz varmamış alarm (uygulama tam o an açıldı ya da telefon kapalıydı) ezilmez, gösterilir.
        val bekleyen = kayit(app).getLong("plan", 0L).takeIf { ayar.acik && it in 1..System.currentTimeMillis() }
        if (bekleyen != null) arkada { vardi(app, bekleyen, ertelenen = false) } else kur(app, ayar)
        // Telefon yeniden başlayınca silinen erteleme de geri kurulur.
        kayit(app).getLong("ertele", 0L).takeIf { it > System.currentTimeMillis() }?.let { if (ayar.acik) alarmKur(app, it, ERTELENEN) }
    }

    @Synchronized fun degistir(c: Context, y: HatirlatmaAyari) {
        val app = c.applicationContext
        val eski = oku(app)
        kayit(app).edit().putBoolean("acik", y.acik).putString("saatler", y.saatler.sorted().joinToString(","))
            .putInt("sessiz_bas", y.sessizBas).putInt("sessiz_son", y.sessizSon).commit()
        val hemen = HatirlatmaPlani.hemen(System.currentTimeMillis(), eski, y)
        ayar = y.copy(saatler = y.saatler.sorted())
        if (!y.acik) {
            alarm(app).cancel(niyet(app, 0, ERTELENEN))
            kayit(app).edit().remove("ertele").commit()
            bildirimci(app).cancel(BILDIRIM_NO)
        }
        if (hemen != null) {
            kayit(app).edit().putLong("plan", hemen).commit()
            arkada { vardi(app, hemen, ertelenen = false) }
        } else kur(app, y)
    }

    private fun arkada(is_: () -> Unit) = Thread({ runCatching(is_).onFailure { Log.e(ETIKET, "Hatırlatma işlenemedi", it) } }, "hatirlatma").start()

    /** "Sıradaki: bugün 17.00" ya da neden gelmeyeceği. */
    fun siradaki(c: Context, bolum: Int, kalan: Int): String = HatirlatmaPlani.siradaki(System.currentTimeMillis(), ayar, susGun(c.applicationContext), bolum, kalan)

    private fun susGun(c: Context) = kayit(c).getLong("sus_gun", -1).takeIf { it >= 0 }

    private fun kur(app: Context, a: HatirlatmaAyari) {
        val sira = HatirlatmaPlani.sonraki(System.currentTimeMillis(), a, susGun(app))
        kayit(app).edit().apply { if (sira == null) remove("plan") else putLong("plan", sira) }.commit()
        if (sira == null) alarm(app).cancel(niyet(app, 0, SAATI)) else alarmKur(app, sira, SAATI)
    }

    private fun alarmKur(app: Context, plan: Long, is_: String) {
        val am = alarm(app)
        val n = niyet(app, plan, is_)
        try {
            if (am.canScheduleExactAlarms()) { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, plan, n); return }
        } catch (t: SecurityException) {
            Log.w(ETIKET, "Tam vakit izni geri alınmış", t)
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, plan, n)
    }

    @Synchronized internal fun vardi(app: Context, plan: Long, ertelenen: Boolean) {
        val a = oku(app)
        val kurulu = kayit(app).getLong(if (ertelenen) "ertele" else "plan", 0L)
        if (ertelenen) kayit(app).edit().remove("ertele").commit()
        // Sıradaki önce kurulur: bildirim hazırlanamasa da zincir kopmaz.
        if (plan == kurulu || !ertelenen) kur(app, a)
        val simdi = System.currentTimeMillis()
        if (!HatirlatmaPlani.goster(plan, kurulu, simdi, a, susGun(app), kalan = 1)) return
        val (kalan, metin) = EzberDefteri.bildirimIcin(app)
        if (kalan > 0) goster(app, metin)
    }

    /** "Ertele": yarım saat sonra yeniden. */
    @Synchronized internal fun ertele(app: Context) {
        bildirimci(app).cancel(BILDIRIM_NO)
        val t = HatirlatmaPlani.ertele(System.currentTimeMillis(), oku(app)) ?: return
        kayit(app).edit().putLong("ertele", t).commit()
        alarmKur(app, t, ERTELENEN)
    }

    /** "Tamamlandı": bugün bir daha gelmez; ezber defteri açılır, nasıl geçtiğini kullanıcı orada işaretler. */
    @Synchronized fun tamam(c: Context) {
        val app = c.applicationContext
        bildirimci(app).cancel(BILDIRIM_NO)
        alarm(app).cancel(niyet(app, 0, ERTELENEN))
        kayit(app).edit().putLong("sus_gun", LocalDate.now().toEpochDay()).remove("ertele").commit()
        kur(app, oku(app))
    }

    private fun goster(app: Context, metin: Pair<String, String>) {
        val nm = bildirimci(app)
        nm.createNotificationChannel(
            NotificationChannel(BildirimDenemesi.KANAL, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH).apply { description = "Ezber ve tekrar hatırlatmaları." },
        )
        val dokun = PendingIntent.getActivity(app, KOD + 2, MainActivity.ezberNiyeti(app, tamam = false), BAYRAK)
        val bitti = PendingIntent.getActivity(app, KOD + 3, MainActivity.ezberNiyeti(app, tamam = true), BAYRAK)
        val sade = Notification.Builder(app, BildirimDenemesi.KANAL).setSmallIcon(R.drawable.ic_launcher_monochrome).setContentTitle("Me'haz").setContentText("Hatırlatma").build()
        nm.notify(
            BILDIRIM_NO,
            Notification.Builder(app, BildirimDenemesi.KANAL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(metin.first)
                .setContentText(metin.second)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(sade)
                .setContentIntent(dokun)
                .setAutoCancel(true)
                .addAction(Notification.Action.Builder(null, "Ertele", niyet(app, 0, ERTELE)).build())
                .addAction(Notification.Action.Builder(null, "Tamamlandı", bitti).build())
                .build(),
        )
    }

    private fun niyet(c: Context, plan: Long, is_: String): PendingIntent = PendingIntent.getBroadcast(
        c, KOD, Intent(c, HatirlatmaAlicisi::class.java).setAction(is_).putExtra(BildirimDenemesi.EK_PLAN, plan), BAYRAK,
    )

    internal const val SAATI = "tr.mehaz.app.EZBER_SAATI"
    internal const val ERTELENEN = "tr.mehaz.app.EZBER_ERTELENEN"
    internal const val ERTELE = "tr.mehaz.app.EZBER_ERTELE"
    private const val BAYRAK = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    private const val BILDIRIM_NO = 750
    private const val KOD = 9000
    private const val ETIKET = "MehazHatirlatma"
}
