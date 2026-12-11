package tr.mehaz.app.hifz

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import tr.mehaz.app.domain.hifz.MushafBilgisi
import tr.mehaz.app.domain.hifz.TilavetPlani
import java.io.File

/**
 * Ekran tarafı: [TilavetServisi]'ne bağlanan Media3 denetleyicisi ve ekranda gösterilen oynatma durumu
 * (Görev 5.2). Bütün çağrılar ana iş parçacığındandır.
 */
object TilavetCalar {
    /** Çalan öge (ayet okunuşu veya duraklama); oynatma yoksa null. */
    var calan: TilavetPlani.Oge? by mutableStateOf(null)
        private set

    /** Ses şu an akıyor mu (duraklatılmışsa false). */
    var caliyor: Boolean by mutableStateOf(false)
        private set

    /** Oynatma listesi kurulu ve bitmemiş (çalıyor veya duraklatılmış). */
    var etkin: Boolean by mutableStateOf(false)
        private set

    var hata: String? by mutableStateOf(null)
        private set

    /** Son başlatılan planın kârîsi (o kârî silinirse çalma durur). */
    var calanKari: String? = null
        private set

    private var gelecek: ListenableFuture<MediaController>? = null
    private var denetleyici: MediaController? = null
    private val bekleyen = ArrayList<(MediaController) -> Unit>()

    private val dinleyici = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = guncelle(player)

        override fun onPlayerError(error: PlaybackException) {
            val oge = calan as? TilavetPlani.Oge.Ses
            val yer = oge?.let { MushafBilgisi.konum(it.sira).let { (s, a) -> " ($s:$a)" } }.orEmpty()
            hata = "Ses çalınamadı$yer. Dosya bozuk veya desteklenmeyen biçimde olabilir."
            Log.w(ETIKET, "Oynatma hatası", error)
        }
    }

    private fun guncelle(p: Player) {
        etkin = p.mediaItemCount > 0 && p.playbackState != Player.STATE_IDLE && p.playbackState != Player.STATE_ENDED
        caliyor = etkin && p.playWhenReady
        calan = if (etkin) TilavetPlani.oge(p.currentMediaItem?.mediaId) else null
    }

    /** Servise bağlanır (gerekirse başlatır); bağlıysa hemen [blok] çalışır. */
    private fun ile(context: Context, blok: (MediaController) -> Unit) {
        denetleyici?.let { blok(it); return }
        bekleyen += blok
        if (gelecek != null) return
        val app = context.applicationContext
        val f = MediaController.Builder(app, SessionToken(app, ComponentName(app, TilavetServisi::class.java)))
            .setListener(object : MediaController.Listener {
                // Servis kapanınca eski denetleyici bırakılır; sonraki işlem yeniden bağlanır.
                override fun onDisconnected(controller: MediaController) {
                    controller.removeListener(dinleyici)
                    if (denetleyici === controller) {
                        denetleyici = null
                        gelecek = null
                        etkin = false
                        caliyor = false
                        calan = null
                    }
                }
            })
            .buildAsync()
        gelecek = f
        f.addListener({
            try {
                val c = f.get()
                denetleyici = c
                c.addListener(dinleyici)
                guncelle(c)
                val isler = bekleyen.toList()
                bekleyen.clear()
                isler.forEach { it(c) }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Oynatıcıya bağlanılamadı", t)
                hata = "Oynatıcı açılamadı."
                bekleyen.clear()
                gelecek = null
            }
        }, app.mainExecutor)
    }

    /** Ekran açılınca: önceden süren oynatma varsa durumunu göstermek için bağlanır. */
    fun baglan(context: Context) = ile(context) {}

    /**
     * Planı çalar. [dosyalar]: ayet sırası → mutlak dosya yolu. Duraklama sessizlikleri önbellekte bir kez yazılır.
     * Başlıklar sistem medya bildiriminde görünür ("2:255 · 3/5").
     */
    fun baslat(context: Context, plan: TilavetPlani.Plan, dosyalar: Map<Int, String>, ayar: TilavetPlani.Ayar, kari: String) {
        hata = null
        val app = context.applicationContext
        val idler = ArrayList<String>()
        val yollar = ArrayList<String>()
        val basliklar = ArrayList<String>()
        try {
            for (o in plan.ogeler) {
                idler += o.medyaId
                when (o) {
                    is TilavetPlani.Oge.Ses -> {
                        yollar += dosyalar[o.sira] ?: error("Ses yok: ${o.sira}")
                        val (s, a) = MushafBilgisi.konum(o.sira)
                        basliklar += if (o.toplam > 1) "$s:$a · ${o.no}/${o.toplam}" else "$s:$a"
                    }
                    is TilavetPlani.Oge.Sessizlik -> {
                        yollar += sessizlik(app, o.saniye).absolutePath
                        basliklar += "Duraklama"
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(ETIKET, "Plan hazırlanamadı", t)
            hata = "Oynatma hazırlanamadı."
            return
        }
        val args = Bundle().apply {
            putStringArrayList(TilavetServisi.IDLER, idler)
            putStringArrayList(TilavetServisi.YOLLAR, yollar)
            putStringArrayList(TilavetServisi.BASLIKLAR, basliklar)
            putString(TilavetServisi.KARI, kari)
            putBoolean(TilavetServisi.DONGU, ayar.dongu)
            putFloat(TilavetServisi.HIZ, ayar.hiz)
        }
        calanKari = kari
        ile(app) { c -> c.sendCustomCommand(SessionCommand(TilavetServisi.KOMUT, Bundle.EMPTY), args) }
    }

    fun duraklat() {
        denetleyici?.pause()
    }

    fun devam() {
        denetleyici?.play()
    }

    fun durdur() {
        calanKari = null
        denetleyici?.run {
            stop()
            clearMediaItems()
        }
    }

    /** Hız çalarken de hemen değişir. */
    fun hiz(h: Float) {
        denetleyici?.setPlaybackSpeed(h)
    }

    fun hatayiKapat() {
        hata = null
    }

    private fun sessizlik(app: Context, saniye: Int): File {
        val f = File(app.cacheDir, "tilavet-sessiz-$saniye.wav")
        // 8 kHz, mono, 16 bit: 44 bayt başlık + saniyede 16.000 bayt. Doğru boyuttaysa yeniden üretilmez.
        if (!f.isFile || f.length() != 44L + 16_000L * saniye) f.writeBytes(TilavetPlani.sessizWav(saniye))
        return f
    }

    private const val ETIKET = "TilavetCalar"
}
