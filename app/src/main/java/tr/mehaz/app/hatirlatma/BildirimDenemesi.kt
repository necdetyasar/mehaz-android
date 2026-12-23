package tr.mehaz.app.hatirlatma

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.MainActivity
import tr.mehaz.app.R

/** Bildirim denemesinin Android yanı: alarm kurma, bildirim, kayıt. Kurallar [DenemeKaydi]'nda. Ağ yok. */
object BildirimDenemesi {
    var anlar by mutableStateOf<List<DenemeAni>>(emptyList())
        private set

    private fun ayar(c: Context) = c.getSharedPreferences("hatirlatma", Context.MODE_PRIVATE)
    private fun alarm(c: Context) = c.getSystemService(AlarmManager::class.java)
    private fun bildirimci(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun tamVar(c: Context) = alarm(c).canScheduleExactAlarms()
    fun bildirimAcik(c: Context) = bildirimci(c).areNotificationsEnabled()

    @Synchronized fun yukle(c: Context) { anlar = DenemeKaydi.oku(ayar(c).getString(ANAHTAR, null)) }

    /** Süreç hemen ardından kapanabilir: yazma beklenir. */
    private fun kaydet(c: Context, l: List<DenemeAni>) {
        ayar(c).edit().putString(ANAHTAR, DenemeKaydi.yaz(l)).commit()
        anlar = l
    }

    @Synchronized fun baslat(c: Context) {
        val app = c.applicationContext
        temizle(app)
        val l = DenemeKaydi.anlar(System.currentTimeMillis(), tamVar(app))
        kaydet(app, l)
        l.forEach { kur(app, it) }
    }

    @Synchronized fun bitir(c: Context) {
        temizle(c.applicationContext)
        kaydet(c.applicationContext, emptyList())
    }

    private fun temizle(app: Context) {
        for (a in DenemeKaydi.oku(ayar(app).getString(ANAHTAR, null))) {
            for (t in AlarmTuru.entries) alarm(app).cancel(varisNiyeti(app, a, t))
            bildirimci(app).cancel(BILDIRIM_NO + a.no)
        }
    }

    private fun kur(app: Context, a: DenemeAni) {
        val am = alarm(app)
        if (a.esnek == null) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.plan, varisNiyeti(app, a, AlarmTuru.ESNEK))
        if (a.tamKuruldu && a.tam == null) try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.plan, varisNiyeti(app, a, AlarmTuru.TAM))
        } catch (t: SecurityException) {
            Log.w(ETIKET, "Tam vakit izni geri alınmış", t)
        }
    }

    /** Telefon açılınca ya da uygulama güncellenince alarmlar silinmiş olur; vakti gelmeyenler yeniden kurulur. */
    @Synchronized internal fun yenidenKur(c: Context) {
        val simdi = System.currentTimeMillis()
        yukle(c)
        anlar.filter { it.plan > simdi }.forEach { kur(c.applicationContext, it) }
    }

    @Synchronized internal fun vardi(c: Context, no: Int, plan: Long, tur: AlarmTuru) {
        yukle(c)
        val (l, goster) = DenemeKaydi.vardi(anlar, no, plan, tur, System.currentTimeMillis())
        if (l === anlar) return
        kaydet(c, l)
        if (goster) kaydet(c, l.map { if (it.no == no) it.copy(gorundu = goster(c, it)) else it })
    }

    @Synchronized internal fun dugme(c: Context, no: Int, ertele: Boolean) {
        yukle(c)
        bildirimci(c).cancel(BILDIRIM_NO + no)
        if (ertele) {
            val (l, yeni) = DenemeKaydi.ertele(anlar, no, System.currentTimeMillis(), tamVar(c))
            kaydet(c, l)
            yeni?.let { kur(c.applicationContext, it) }
        } else kaydet(c, anlar.map { if (it.no == no) it.copy(dugme = "Tamamlandı'ya basıldı") else it })
    }

    private fun goster(c: Context, a: DenemeAni): Boolean {
        val nm = bildirimci(c)
        nm.createNotificationChannel(
            NotificationChannel(KANAL, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH).apply { description = "Ezber ve tekrar hatırlatmaları." },
        )
        if (!nm.areNotificationsEnabled() || nm.getNotificationChannel(KANAL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        val ac = PendingIntent.getActivity(
            c, BILDIRIM_NO, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun dugme(ad: String, is_: String) = Notification.Action.Builder(null, ad, yayin(c, is_, a, KOD_DUGME + a.no * 2 + if (is_ == ERTELE) 1 else 0)).build()
        nm.notify(
            BILDIRIM_NO + a.no,
            Notification.Builder(c, KANAL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("Me'haz · bildirim denemesi")
                .setContentText("Planlanan ${DenemeKaydi.saat(a.plan)}. Bu bir denemedir.")
                .setContentIntent(ac)
                .setAutoCancel(true)
                .addAction(dugme("10 dk ertele", ERTELE))
                .addAction(dugme("Tamamlandı", TAMAM))
                .build(),
        )
        // Sistem bildirimi hemen listeye almayabilir; kısa süre bakılır.
        repeat(10) {
            if (nm.activeNotifications.any { it.id == BILDIRIM_NO + a.no }) return true
            Thread.sleep(100)
        }
        return false
    }

    private fun varisNiyeti(c: Context, a: DenemeAni, t: AlarmTuru) = yayin(c, if (t == AlarmTuru.TAM) VARIS_TAM else VARIS_ESNEK, a, KOD_VARIS + a.no * 2 + t.ordinal)

    private fun yayin(c: Context, is_: String, a: DenemeAni, kod: Int): PendingIntent = PendingIntent.getBroadcast(
        c, kod, Intent(c, HatirlatmaAlicisi::class.java).setAction(is_).putExtra(EK_NO, a.no).putExtra(EK_PLAN, a.plan),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    internal const val VARIS_ESNEK = "tr.mehaz.app.HATIRLATMA_VARDI"
    internal const val VARIS_TAM = "tr.mehaz.app.HATIRLATMA_VARDI_TAM"
    internal const val ERTELE = "tr.mehaz.app.HATIRLATMA_ERTELE"
    internal const val TAMAM = "tr.mehaz.app.HATIRLATMA_TAMAM"
    internal const val EK_NO = "no"
    internal const val EK_PLAN = "plan"
    private const val ANAHTAR = "deneme"
    internal const val KANAL = "hatirlatma"
    private const val BILDIRIM_NO = 700
    private const val KOD_VARIS = 7000
    private const val KOD_DUGME = 8000
    private const val ETIKET = "MehazHatirlatma"
}

/** Alarm, bildirim düğmeleri ve telefonun açılması. İş kısadır, arka iş parçacığında yapılır. */
class HatirlatmaAlicisi : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val no = intent.getIntExtra(BildirimDenemesi.EK_NO, -1)
        val plan = intent.getLongExtra(BildirimDenemesi.EK_PLAN, 0L)
        val sonuc = goAsync()
        Thread({
            try {
                when (intent.action) {
                    BildirimDenemesi.VARIS_ESNEK -> BildirimDenemesi.vardi(app, no, plan, AlarmTuru.ESNEK)
                    BildirimDenemesi.VARIS_TAM -> BildirimDenemesi.vardi(app, no, plan, AlarmTuru.TAM)
                    BildirimDenemesi.ERTELE -> BildirimDenemesi.dugme(app, no, ertele = true)
                    BildirimDenemesi.TAMAM -> BildirimDenemesi.dugme(app, no, ertele = false)
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        BildirimDenemesi.yenidenKur(app)
                        Hatirlatma.yukle(app)
                    }
                    Hatirlatma.SAATI -> Hatirlatma.vardi(app, plan, ertelenen = false)
                    Hatirlatma.ERTELENEN -> Hatirlatma.vardi(app, plan, ertelenen = true)
                    Hatirlatma.ERTELE -> Hatirlatma.ertele(app)
                }
            } catch (t: Throwable) {
                Log.e("MehazHatirlatma", "Hatırlatma işlenemedi", t)
            } finally {
                sonuc.finish()
            }
        }, "hatirlatma").start()
    }
}
