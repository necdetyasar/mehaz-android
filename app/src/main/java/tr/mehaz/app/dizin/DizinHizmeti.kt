package tr.mehaz.app.dizin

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
import android.util.Log
import tr.mehaz.app.MainActivity
import tr.mehaz.app.R
import tr.mehaz.app.anlam.AnlamDizinleyici
import tr.mehaz.app.anlam.AnlamDurumu
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu

/**
 * Dizinleri (lafız ve anlam) uygulama kapalıyken ve ekran kilitliyken de tamamlayan ön plan hizmeti (Görev 6.3
 * düzeltmesi, K49). Bildirimde ilerleme ve Durdur düğmesi görünür. İş sürerken işlemci uyanık tutulur (kısmi uyanık
 * kalma kilidi); beklerken (ısı, pil) bırakılır. İki dizin de bitince ya da beklenecek bir şey kalmayınca kendini kapatır.
 * Ağ kullanmaz; yalnız telefondaki kitaplardan dizin üretir.
 *
 * Tür "özel kullanım" (specialUse): "veri eşitleme" türü Android 15'te günde 6 saatle sınırlı; ilk anlam dizini bundan
 * uzun sürebilir (kullanıcı onayı, K49). Uygulama Play Store'dan dağıtılmıyor.
 */
class DizinHizmeti : Service() {
    private val ana = Handler(Looper.getMainLooper())
    private var kilit: PowerManager.WakeLock? = null
    private var calisiyor = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == DURDUR) {
            Dizinler.anlamiDurdur(this)
            bitir()
            return START_NOT_STICKY
        }
        try {
            startForeground(BILDIRIM_NO, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (t: Throwable) {
            // Arka plandan başlatılamadı (Android kısıtı): uygulama açılınca yeniden denenir.
            Log.w(ETIKET, "ön plan hizmeti başlamadı", t)
            stopSelf()
            return START_NOT_STICKY
        }
        Dizinler.bekliyorKaydet(this, true)
        // Sistem hizmeti yeniden başlattıysa (süreç kapanmıştı) işi dizinleyicilere yeniden ver. Dizinleyicinin
        // kendisi başlattıysa burada yeniden başlatılmaz (döngü olmasın).
        if (intent == null) Dizinler.baslat(this)
        if (!calisiyor) {
            calisiyor = true
            ana.postDelayed(::denetle, ILK_BAKIS)
        }
        return START_STICKY
    }

    /** Birkaç saniyede bir: bildirimi güncelle, uyanık kalma kilidini ayarla, iş bittiyse kapan. */
    private fun denetle() {
        if (!calisiyor) return
        val arama = AramaDizinleyici.durum
        val anlam = AnlamDizinleyici.durum
        val aramaBitti = arama is DizinDurumu.Hazir || arama is DizinDurumu.Hata || arama is DizinDurumu.YerYok
        val anlamBitti = anlam is AnlamDurumu.Hazir || anlam is AnlamDurumu.ModelYok || anlam is AnlamDurumu.Hata ||
            (anlam is AnlamDurumu.Bekliyor && anlam.kalici)
        if (aramaBitti && anlamBitti) {
            Dizinler.bekliyorKaydet(this, false)
            bitir()
            return
        }
        val isliyor = arama is DizinDurumu.Hazirlaniyor || anlam is AnlamDurumu.Hazirlaniyor ||
            arama is DizinDurumu.Bilinmiyor || anlam is AnlamDurumu.Bilinmiyor
        if (isliyor) uyanikTut() else birak()
        getSystemService(NotificationManager::class.java)?.notify(BILDIRIM_NO, bildirim())
        ana.postDelayed(::denetle, ARALIK)
    }

    private fun uyanikTut() {
        val k = kilit ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Mehaz:dizin").apply { setReferenceCounted(false) }
            .also { kilit = it }
        // Süreli: hizmet bir sebeple takılırsa kilit kendiliğinden düşer; her denetimde yenilenir.
        k.acquire(KILIT_SURESI)
    }

    private fun birak() {
        kilit?.takeIf { it.isHeld }?.release()
    }

    private fun bitir() {
        calisiyor = false
        ana.removeCallbacksAndMessages(null)
        birak()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        calisiyor = false
        ana.removeCallbacksAndMessages(null)
        birak()
        super.onDestroy()
    }

    private fun bildirim(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(KANAL, "Dizin hazırlama", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Kitaplar aramaya hazırlanırken ilerlemeyi gösterir."
                    setShowBadge(false)
                },
            )
        }
        val ac = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val durdur = PendingIntent.getService(
            this, 1, Intent(this, DizinHizmeti::class.java).setAction(DURDUR),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val (metin, hazir, toplam) = Dizinler.ozet(AramaDizinleyici.durum, AnlamDizinleyici.durum)
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Me'haz · dizin hazırlanıyor")
            .setContentText(metin)
            .setStyle(Notification.BigTextStyle().bigText(metin))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(ac)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .apply { if (toplam > 0) setProgress(toplam, hazir.coerceIn(0, toplam), false) }
            .addAction(Notification.Action.Builder(null, "Anlam dizinini durdur", durdur).build())
            .build()
    }

    companion object {
        private const val ETIKET = "MehazDizinHizmeti"
        private const val KANAL = "dizin"
        private const val BILDIRIM_NO = 61
        private const val DURDUR = "tr.mehaz.app.dizin.DURDUR"
        private const val ILK_BAKIS = 1_500L
        private const val ARALIK = 5_000L
        private const val KILIT_SURESI = 10 * 60 * 1000L

        /** Hizmeti başlatır; Android izin vermezse (arka plandan başlatma kısıtı) yalnız uygulama içinde sürer. */
        fun baslat(context: Context) {
            try {
                context.startForegroundService(Intent(context, DizinHizmeti::class.java))
            } catch (t: Throwable) {
                Log.w(ETIKET, "hizmet başlatılamadı; uygulama açıkken sürer", t)
            }
        }
    }
}
