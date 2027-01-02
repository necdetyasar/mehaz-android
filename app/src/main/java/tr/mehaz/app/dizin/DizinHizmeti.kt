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
import android.os.SystemClock
import android.util.Log
import tr.mehaz.app.MainActivity
import tr.mehaz.app.MenuSayfa
import tr.mehaz.app.PilIsisi
import tr.mehaz.app.R
import tr.mehaz.app.kutuphane.AramaDizinleyici
import tr.mehaz.app.kutuphane.DizinDurumu
import tr.mehaz.app.sor.Hazirlayici
import tr.mehaz.app.sor.HazirlikDurumu

/**
 * Kelime dizinini uygulama kapalıyken ve ekran kilitliyken de tamamlayan ön plan hizmeti (Görev 6.3
 * düzeltmesi, K49). Bildirimde ilerleme ve Durdur düğmesi görünür. İş sürerken işlemci uyanık tutulur (kısmi uyanık
 * kalma kilidi); beklerken (ısı, pil) bırakılır. İki dizin de bitince ya da beklenecek bir şey kalmayınca kendini kapatır.
 * Kelime dizini ağ kullanmaz; Sor hazırlığı kitap sayfalarını yapay zekâya sorar (K101).
 *
 * Tür "özel kullanım" (specialUse): "veri eşitleme" türü Android 15'te günde 6 saatle sınırlı; büyük kütüphanede ilk dizin bundan
 * uzun sürebilir (kullanıcı onayı, K49). Uygulama Play Store'dan dağıtılmıyor.
 */
class DizinHizmeti : Service() {
    private val ana = Handler(Looper.getMainLooper())
    private var kilit: PowerManager.WakeLock? = null
    private var calisiyor = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == DURDUR) {
            // Eski sürümün bildirim düğmesinden kalmış istek: hizmet kapanır.
            if (!calisiyor) { stopSelf(); return START_NOT_STICKY }
            return START_STICKY
        }
        try {
            startForeground(BILDIRIM_NO, bildirim(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } catch (t: Throwable) {
            // Arka plandan başlatılamadı (Android kısıtı): uygulama açılınca yeniden denenir.
            Log.w(ETIKET, "ön plan hizmeti başlamadı", t)
            // Zaten ön planda çalışıyorsa (ikinci başlatma) çalışan iş kapanmasın.
            if (!calisiyor) stopSelf()
            return if (calisiyor) START_STICKY else START_NOT_STICKY
        }
        Dizinler.bekliyorKaydet(this, true)
        // Sistem hizmeti yeniden başlattıysa (süreç kapanmıştı) işi dizinleyicilere yeniden ver. Dizinleyicinin
        // kendisi başlattıysa burada yeniden başlatılmaz (döngü olmasın).
        if (intent == null || intent.action == SURDUR) Dizinler.baslat(this)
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
        val aramaBitti = arama is DizinDurumu.Hazir || arama is DizinDurumu.Hata || arama is DizinDurumu.YerYok
        if (aramaBitti && !Hazirlayici.isVar) {
            Dizinler.bekliyorKaydet(this, false)
            bitir()
            return
        }
        // Tarama ısı ya da pil yüzünden beklerken işlemci uyanık tutulmaz.
        val isliyor = arama is DizinDurumu.Hazirlaniyor || arama is DizinDurumu.Bilinmiyor || (Hazirlayici.isVar && Hazirlayici.durum !is HazirlikDurumu.Bekliyor)
        // İlerleme uzun süre değişmiyorsa (takılmış iş) işlemci boşuna uyanık tutulmaz.
        val ozet = Dizinler.ozet(arama, Hazirlayici.durum)
        val simdi = SystemClock.elapsedRealtime()
        if (ozet != sonOzet) {
            sonOzet = ozet
            sonDegisim = simdi
        }
        if (isliyor && simdi - sonDegisim < TAKILMA) uyanikTut() else birak()
        getSystemService(NotificationManager::class.java)?.notify(BILDIRIM_NO, bildirim())
        ana.postDelayed(::denetle, ARALIK)
    }

    private var sonOzet: Triple<String, Int, Int>? = null
    private var sonDegisim = 0L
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
            // Numara ayrı: aynı numaralı öteki bildirimlerin niyetini değiştirmesin.
            this, BILDIRIM_NO, MainActivity.ayarNiyeti(this, if (Dizinler.sorIsi(AramaDizinleyici.durum, Hazirlayici.durum)) MenuSayfa.YAPAY_ZEKA else MenuSayfa.KITAPLAR),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val (metin, hazir, toplam) = Dizinler.ozet(AramaDizinleyici.durum, Hazirlayici.durum)
        val yazi = metin + PilIsisi.ek(this)
        return Notification.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(Dizinler.baslik(AramaDizinleyici.durum, Hazirlayici.durum))
            .setContentText(yazi)
            .setStyle(Notification.BigTextStyle().bigText(yazi))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(ac)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .apply { if (toplam > 0) setProgress(toplam, hazir.coerceIn(0, toplam), false) }
            .build()
    }

    companion object {
        private const val ETIKET = "MehazDizinHizmeti"
        private const val KANAL = "dizin"
        private const val BILDIRIM_NO = 61
        private const val DURDUR = "tr.mehaz.app.dizin.DURDUR"
        private const val SURDUR = "tr.mehaz.app.dizin.SURDUR"
        /** Bu kadar süre ilerleme yoksa uyanık kalma kilidi bırakılır. */
        private const val TAKILMA = 30 * 60 * 1000L
        private const val ILK_BAKIS = 1_500L
        private const val ARALIK = 5_000L
        private const val KILIT_SURESI = 10 * 60 * 1000L

        /** Telefon açılınca / güncellemeden sonra: hizmet hemen başlar, dizinleyicileri kendisi çalıştırır. */
        fun surdur(context: Context) {
            try {
                context.startForegroundService(Intent(context, DizinHizmeti::class.java).setAction(SURDUR))
            } catch (t: Throwable) {
                Log.w(ETIKET, "hizmet sürdürülemedi; uygulama açılınca sürer", t)
            }
        }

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
