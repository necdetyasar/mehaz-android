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
import tr.mehaz.app.core.database.sohbet.Hafiza
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.mim.HafizaTuru

/**
 * Söz bildirimi (3.4.0, K90): Mim'e verilen sözün günü akşamı "Bir sözün vardı." der. Sözün kendisi yazılmaz, kilit
 * ekranında görünebilir. Aynı anda tek alarm kuruludur; hafıza değişince yeniden kurulur.
 */
object SozHatirlatma {
    var acik by mutableStateOf(true)
        private set

    private fun kayit(c: Context) = c.getSharedPreferences("soz_bildirimi", Context.MODE_PRIVATE)
    internal fun okuAcik(c: Context) = kayit(c).getBoolean("acik", true)

    fun degistir(c: Context, y: Boolean) {
        val app = c.applicationContext
        acik = y
        kayit(app).edit().putBoolean("acik", y).commit()
        yenile(app)
    }

    /** Hafıza değişince ve uygulama ya da telefon açılınca. */
    fun yenile(c: Context) {
        val app = c.applicationContext
        acik = okuAcik(app)
        KutuphaneDeposu.yazici.execute { runCatching { kur(app) }.onFailure { Log.e(ETIKET, "Söz bildirimi kurulamadı", it) } }
    }

    private fun sozler(app: Context) = Hafiza(KutuphaneDeposu.okuma(app)).liste()
        .filter { it.tur == HafizaTuru.SOZ.ad && it.durum == "active" && it.vakit != null }

    @Synchronized internal fun kur(app: Context) {
        val an = if (okuAcik(app)) SozPlani.sonraki(System.currentTimeMillis(), sozler(app).map { it.vakit!! to it.olusturma }) else null
        val am = app.getSystemService(AlarmManager::class.java)
        val n = PendingIntent.getBroadcast(app, KOD, Intent(app, HatirlatmaAlicisi::class.java).setAction(VAKTI).putExtra(HatirlatmaAlicisi.EK_PLAN, an ?: 0L), BAYRAK)
        if (an == null) { am.cancel(n); return }
        try {
            if (am.canScheduleExactAlarms()) { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, an, n); return }
        } catch (t: SecurityException) {
            Log.w(ETIKET, "Tam vakit izni geri alınmış", t)
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, an, n)
    }

    internal fun vardi(app: Context, plan: Long) {
        val simdi = System.currentTimeMillis()
        val goster = okuAcik(app) && SozPlani.goster(plan, simdi, sozler(app).map { it.vakit!! to it.olusturma }) &&
            !HatirlatmaPlani.sessizMi(java.time.LocalTime.now().let { it.hour * 60 + it.minute }, Hatirlatma.oku(app))
        kur(app)
        if (!goster) return
        val nm = app.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(KANAL, "Sözler", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Mim'e verdiğin sözün günü."
                setSound(
                    Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${app.packageName}/raw/bildirim_ney_kisa"),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
            },
        )
        nm.notify(
            BILDIRIM_NO,
            Notification.Builder(app, KANAL).setSmallIcon(R.drawable.ic_launcher_monochrome).setContentTitle("Bir sözün vardı.").setContentText("Yaptın mı?")
                .setContentIntent(PendingIntent.getActivity(app, KOD + 1, MainActivity.mimNiyeti(app), BAYRAK)).setAutoCancel(true).build(),
        )
    }

    internal const val VAKTI = "tr.mehaz.app.SOZ_VAKTI"
    private const val KANAL = "sozler"
    private const val BILDIRIM_NO = 760
    private const val KOD = 9100
    private const val BAYRAK = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    private const val ETIKET = "MehazSoz"
}

/** Söz bildiriminin saf kuralları. Sözün vakti o günün 22.00'sidir; bildirim iki saat önce gelir. */
object SozPlani {
    private const val ONCE = 2 * 60 * 60_000L
    /** Söz bildirim saatine bu kadar kala verildiyse o akşam ayrıca hatırlatılmaz. */
    private const val EN_AZ = 60 * 60_000L

    private fun anlar(sozler: List<Pair<Long, Long>>) = sozler.map { (vakit, verildi) -> vakit - ONCE to verildi }.filter { (an, v) -> an - v >= EN_AZ }.map { it.first }

    /** [sozler]: vakti ve verildiği an. */
    fun sonraki(simdi: Long, sozler: List<Pair<Long, Long>>): Long? = anlar(sozler).filter { it > simdi }.minOrNull()

    /** Söz bu arada yapıldıysa ya da silindiyse listede yoktur; çok geç varan alarm gösterilmez. */
    fun goster(plan: Long, simdi: Long, sozler: List<Pair<Long, Long>>): Boolean = plan in anlar(sozler) && simdi - plan in -60_000L..ONCE
}
