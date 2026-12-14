package tr.mehaz.app.mim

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
import tr.mehaz.app.R

/**
 * Mim cevap yazarken (Sor, sohbet, Mana) uygulama arka plana geçse de işin sürmesi için ön plan hizmeti (1.22.0).
 * Bazı telefonlar (ör. MIUI/HyperOS) arka plandaki uygulamayı kapatıyor, yarım cevap kayboluyordu.
 * Hizmet işi kendisi yapmaz; yalnız bildirim gösterir, işlemciyi uyanık tutar ve [MimSohbet] boşalınca kendini kapatır.
 * Kapatmayı hizmet kendisi yapar (dışarıdan stopService yok): "başladı ama ön plana geçmedi" çöküşü olmasın.
 * Ağ kullanmaz.
 */
class MimHizmeti : Service() {
    private val ana = Handler(Looper.getMainLooper())
    private var kilit: PowerManager.WakeLock? = null
    private var calisiyor = false
    private var bosSayac = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startForeground(BILDIRIM_NO, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (t: Throwable) {
            Log.w(ETIKET, "ön plan hizmeti başlamadı", t)
            if (!calisiyor) stopSelf()
            return START_NOT_STICKY
        }
        if (!calisiyor) {
            calisiyor = true
            kilit = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mehaz:mim").apply {
                    setReferenceCounted(false)
                    acquire(KILIT_SURESI)
                }
            ana.postDelayed(::denetle, ARALIK)
        }
        // Süreç kapanırsa yeniden başlatılmaz: yarım iş zaten süreçle birlikte gitmiştir.
        return START_NOT_STICKY
    }

    private fun denetle() {
        if (!calisiyor) return
        if (!MimSohbet.motorMesgul) {
            // Bir sonraki aşama hemen başlayabilir (Sor → cevap); iki bakış boş görünce kapan.
            if (++bosSayac >= 2) { bitir(); return }
        } else {
            bosSayac = 0
            runCatching { getSystemService(NotificationManager::class.java).notify(BILDIRIM_NO, bildirim()) }
            kilit?.let { if (it.isHeld) it.acquire(KILIT_SURESI) }
        }
        ana.postDelayed(::denetle, ARALIK)
    }

    private fun bitir() {
        calisiyor = false
        ana.removeCallbacksAndMessages(null)
        runCatching { kilit?.takeIf { it.isHeld }?.release() }
        kilit = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        calisiyor = false
        ana.removeCallbacksAndMessages(null)
        runCatching { kilit?.takeIf { it.isHeld }?.release() }
        kilit = null
        super.onDestroy()
    }

    private fun bildirim(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(KANAL, "Mim cevap yazıyor", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Mim cevap yazarken uygulamanın kapanmaması için."
                    setShowBadge(false)
                },
            )
        }
        val ac = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val sn = ((SystemClock.elapsedRealtime() - MimSohbet.asamaBaslangici) / 1000).coerceAtLeast(0)
        val metin = when {
            MimSohbet.aracAnahtari != null -> "Mana yazılıyor…"
            else -> when (MimSohbet.calisan) {
                is MimSohbet.Is.ModelHazirlaniyor -> "Model belleğe yükleniyor… $sn sn"
                MimSohbet.Is.KaynakAraniyor -> "Kütüphanede aranıyor… $sn sn"
                MimSohbet.Is.Okuyor -> "Pasajlar okunuyor… $sn sn"
                MimSohbet.Is.Yaziyor -> "Cevap yazılıyor…"
                null -> "Bitiyor…"
            }
        }
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Mim cevap yazıyor")
            .setContentText(metin)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(ac)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val ETIKET = "MehazMimHizmeti"
        private const val KANAL = "mim"
        private const val BILDIRIM_NO = 62
        private const val ARALIK = 2_000L
        private const val KILIT_SURESI = 10 * 60 * 1000L

        /** İş başlarken çağrılır (uygulama ön plandayken). Android izin vermezse iş yine sürer, yalnız korumasız. */
        fun baslat(context: Context) {
            try {
                context.startForegroundService(Intent(context, MimHizmeti::class.java))
            } catch (t: Throwable) {
                Log.w(ETIKET, "hizmet başlatılamadı", t)
            }
        }
    }
}
