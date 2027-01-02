package tr.mehaz.app.kutuphane

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import tr.mehaz.app.MainActivity
import tr.mehaz.app.MenuSayfa
import tr.mehaz.app.PilIsisi
import tr.mehaz.app.R
import tr.mehaz.app.yz.TelefonModeli

/**
 * Uzun kitap ekleme (OCR) sürerken uygulamayı ve işlemciyi ayakta tutan ön plan hizmeti (Paket B, K75). İşi kendisi
 * yapmaz; [IceAktarma] işçisi çalışırken bildirimde ilerlemeyi gösterir, iş bitince kapanır. Uygulama kapatılırsa
 * iş yarıda kalır; açılışta "Sürdür" ile kaldığı yerden sürer. Kitabı [IceAktarma] indirir (K100), telefon modelini
 * [TelefonModeli] (K106).
 */
class IceAktarmaHizmeti : Service() {
    private val ana = Handler(Looper.getMainLooper())
    private var kilit: PowerManager.WakeLock? = null
    private var calisiyor = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == UYAN) {
            // Soğuma alarmı: kısa süre uyanık kalınır, işçi dereceye yeniden bakar.
            if (calisiyor) {
                uyanikKal = SystemClock.elapsedRealtime() + BAKIS_SURESI
                alarmKurulu = false
                ana.removeCallbacksAndMessages(null)
                denetle()
            } else stopSelf()
            return START_NOT_STICKY
        }
        try {
            startForeground(BILDIRIM_NO, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (t: Throwable) {
            Log.w(ETIKET, "ön plan hizmeti başlamadı", t)
            if (!calisiyor) stopSelf()
            return START_NOT_STICKY
        }
        if (!calisiyor) {
            calisiyor = true
            kilit = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Mehaz:ice-aktarma").apply { setReferenceCounted(false) }
            ana.post(::denetle)
        }
        // Süreç kapanıp yeniden başlarsa iş yoktur; hizmet kendiliğinden yeniden başlamaz.
        return START_NOT_STICKY
    }

    private fun denetle() {
        if (!calisiyor) return
        // İki dosya arasındaki kısa boşlukta kapanmasın: sırada dosya varken (duraklatılmadıysa) sürer.
        if (!IceAktarma.calisiyor && (IceAktarma.kuyruk.isEmpty() || IceAktarma.duraklatildi) && TelefonModeli.suren == null) {
            bitir()
            return
        }
        if (IceAktarma.sogutuluyor && TelefonModeli.suren == null && SystemClock.elapsedRealtime() > uyanikKal) {
            // Soğurken işlemci uyanık tutulmaz (3.5.0, K92); ekran kapalıysa alarm yeniden baktırır.
            if (!alarmKurulu) {
                alarmKurulu = true
                getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + SOGUMA_ARASI, uyanma())
            }
            kilit?.takeIf { it.isHeld }?.release()
        } else {
            // Süreli kilit: her denetimde yenilenir; hizmet takılırsa kendiliğinden düşer.
            kilit?.acquire(KILIT_SURESI)
        }
        getSystemService(NotificationManager::class.java)?.notify(BILDIRIM_NO, bildirim())
        ana.postDelayed(::denetle, ARALIK)
    }

    private var uyanikKal = 0L
    private var alarmKurulu = false

    private fun uyanma() = PendingIntent.getService(this, 3, Intent(this, IceAktarmaHizmeti::class.java).setAction(UYAN), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun bitir() {
        calisiyor = false
        getSystemService(AlarmManager::class.java).cancel(uyanma())
        ana.removeCallbacksAndMessages(null)
        kilit?.takeIf { it.isHeld }?.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        calisiyor = false
        ana.removeCallbacksAndMessages(null)
        kilit?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    private fun bildirim(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(KANAL, "Kitap ve model ekleme", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Kitap ya da telefon modeli eklenirken ilerlemeyi gösterir."
                setShowBadge(false)
            },
        )
        val model = TelefonModeli.suren.takeIf { !IceAktarma.calisiyor }
        val ac = PendingIntent.getActivity(
            this, 1, if (model != null) MainActivity.ayarNiyeti(this, MenuSayfa.MODEL_BUL) else Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val (metin, yapilan, toplam) = model?.let { Triple("${it.model.ad} · ${TelefonModeli.yazi(it)}", (it.yapilan * 100 / it.model.bayt.coerceAtLeast(1)).toInt(), 100) } ?: IceAktarma.bildirimOzeti()
        val yazi = metin + PilIsisi.ek(this)
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(if (model != null) "Me'haz · model ekleniyor" else "Me'haz · kitap ekleniyor")
            .setContentText(yazi)
            .setStyle(Notification.BigTextStyle().bigText(yazi))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(ac)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .apply { if (toplam > 0) setProgress(toplam, yapilan.coerceIn(0, toplam), false) }
            .build()
    }

    companion object {
        private const val ETIKET = "MehazIceAktarmaHizmeti"
        private const val KANAL = "ice-aktarma"
        private const val BILDIRIM_NO = 62
        private const val SONUC_KANALI = "ice-aktarma-sonuc"
        private const val SONUC_NO = 63

        /**
         * Kitap eklendi ya da eklenemedi (3.0.3): yalnız uygulama önde değilken. Kitap adı kilit ekranında görünmez.
         * Dokununca Kütüphane açılır.
         */
        fun sonucBildir(context: Context, baslik: String, metin: String) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(SONUC_KANALI, "Kitap ekleme sonucu", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Kitap eklenince ya da eklenemeyince haber verir."
                },
            )
            val ac = PendingIntent.getActivity(
                context, 2, MainActivity.kitapEkleNiyeti(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            fun kur(m: String) = Notification.Builder(context, SONUC_KANALI)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(baslik).setContentText(m).setStyle(Notification.BigTextStyle().bigText(m))
                .setAutoCancel(true).setContentIntent(ac)
            val acik = kur("Ayrıntı için dokun").build()
            runCatching { nm.notify(SONUC_NO, kur(metin).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(acik).build()) }
                .onFailure { Log.w(ETIKET, "Sonuç bildirimi gösterilemedi", it) }
        }

        fun sonucuKaldir(context: Context) {
            context.getSystemService(NotificationManager::class.java)?.cancel(SONUC_NO)
        }
        private const val ARALIK = 3_000L
        private const val UYAN = "tr.mehaz.app.OCR_UYAN"
        private const val SOGUMA_ARASI = 3 * 60 * 1000L
        private const val BAKIS_SURESI = 20_000L
        private const val KILIT_SURESI = 10 * 60 * 1000L

        fun baslat(context: Context) {
            try {
                context.startForegroundService(Intent(context, IceAktarmaHizmeti::class.java))
            } catch (t: Throwable) {
                // Android izin vermezse iş yalnız uygulama açıkken sürer.
                Log.w(ETIKET, "hizmet başlatılamadı; iş uygulama açıkken sürer", t)
            }
        }
    }
}
