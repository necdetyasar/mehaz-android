package tr.mehaz.app.hatirlatma

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Hatırlatmaların bağlı olduğu iki izin. */
object BildirimIzni {
    fun acik(c: Context) = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    fun tamVakit(c: Context) = c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}

/** Alarm, bildirim düğmeleri ve telefonun açılması. İş kısadır, arka iş parçacığında yapılır. */
class HatirlatmaAlicisi : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val plan = intent.getLongExtra(EK_PLAN, 0L)
        val sonuc = goAsync()
        Thread({
            try {
                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        // Kaldırılan bildirim denemesinin (3.5.0, K92) kaydı.
                        app.deleteSharedPreferences("hatirlatma")
                        Hatirlatma.yukle(app)
                        SozHatirlatma.kur(app)
                        MimHatirlatma.vardi(app)
                    }
                    Hatirlatma.SAATI -> Hatirlatma.vardi(app, plan, ertelenen = false)
                    Hatirlatma.ERTELENEN -> Hatirlatma.vardi(app, plan, ertelenen = true)
                    Hatirlatma.ERTELE -> Hatirlatma.ertele(app)
                    MimHatirlatma.VAKTI -> MimHatirlatma.vardi(app)
                    MimHatirlatma.SUSTUR -> MimHatirlatma.sustur(app, plan.toInt())
                    SozHatirlatma.VAKTI -> SozHatirlatma.vardi(app, plan)
                }
            } catch (t: Throwable) {
                Log.e("MehazHatirlatma", "Hatırlatma işlenemedi", t)
            } finally {
                sonuc.finish()
            }
        }, "hatirlatma").start()
    }

    internal companion object {
        const val EK_PLAN = "plan"
    }
}
