package tr.mehaz.app.ses

import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.mim.Motorlar
import tr.mehaz.app.mim.SesKurulumu
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Sesli okuma (3.4.0, K90): cümle cümle hazırlanır, biri çalarken sıradaki hazırlanır. Kur'an metni hiçbir zaman buraya
 * verilmez. Telefon çalınca, uygulamadan çıkınca ve dinleme başlayınca susar.
 */
object Seslendirici {
    /** Okunanın kimliği (mesaj kimliği, ders satırı); null: susuyor. */
    var okunan by mutableStateOf<Any?>(null)
        private set
    /** İlk ses henüz hazır değil. */
    var hazirlaniyor by mutableStateOf(false)
        private set
    var hata by mutableStateOf<String?>(null)
        private set

    private class Cumle(val metin: String, val dil: String, val yer: Any? = null)
    /** Hoparlör bu noktaya gelince [Okuma.basladi] çağrılır. */
    private class Isaret(val yer: Any)

    /** Cümleleri sırayla alan okuma. */
    class Okuma internal constructor(internal val kimlik: Any, internal val sonra: (tamam: Boolean) -> Unit) {
        private val sira = LinkedBlockingQueue<Any>()
        private var verilen = 0
        @Volatile internal var dur = false
        /** Yeri verilmiş cümle hoparlörden çıkmaya başladı (ana iş parçacığı). */
        var basladi: ((Any) -> Unit)? = null

        /** Kitaptan bir cümle; [yer] okunurken [basladi]'ya döner. */
        fun ekle(metin: String, yer: Any) { sira.put(Cumle(metin, "tr", yer)) }

        /** Akan cevabın şimdiye kadarki tamamı; biten cümleler sıraya girer. */
        fun ver(metin: String, bitti: Boolean) {
            val (l, y) = SesMetni.cumleler(metin, verilen, bitti)
            verilen = y
            l.forEach { sira.put(Cumle(it, "tr")) }
            if (bitti) sira.put(SON)
        }

        internal fun ekle(metin: String, dil: String) { sira.put(Cumle(metin, dil)) }
        /** Başka cümle gelmeyecek. */
        fun bitir() { sira.put(SON) }
        internal fun al(): Any? = sira.poll(100, TimeUnit.MILLISECONDS)
    }

    private val ana = Handler(Looper.getMainLooper())
    private var suren: Okuma? = null
    @Volatile private var iz: AudioTrack? = null

    /** Tek parça metin. Aynı kimlik okunuyorsa susar (düğme aç/kapa). */
    fun oku(c: Context, kimlik: Any, metin: String, dil: String = "tr", sonra: (Boolean) -> Unit = {}) {
        if (okunan == kimlik) { sus(); return }
        val o = basla(c, kimlik, sonra)
        if (dil == "tr") o.ver(metin, true) else { o.ekle(metin, dil); o.bitir() }
    }

    /** Sırayla dolacak okuma (ana iş parçacığı). [sonra]: bitti (true) ya da kesildi. */
    fun basla(c: Context, kimlik: Any, sonra: (Boolean) -> Unit = {}): Okuma {
        sus()
        Dinleyici.iptal()
        val app = c.applicationContext
        if (app.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_MUSIC) == 0) Toast.makeText(app, "Medya sesi kapalı", Toast.LENGTH_SHORT).show()
        val o = Okuma(kimlik, sonra)
        suren = o
        okunan = kimlik
        hazirlaniyor = true
        hata = null
        Thread({ calis(app, o) }, "mim-ses").start()
        return o
    }

    /** Hemen susar. */
    fun sus() {
        val o = suren ?: return
        o.dur = true
        runCatching { iz?.pause(); iz?.flush() }
        kapat(o, tamam = false)
    }

    private fun kapat(o: Okuma, tamam: Boolean) {
        if (suren !== o) return
        suren = null
        okunan = null
        hazirlaniyor = false
        o.sonra(tamam)
    }

    private fun calis(app: Context, o: Okuma) {
        val bas = SystemClock.elapsedRealtime()
        var ilk = 0L
        var cumle = 0L
        var hataYazisi: String? = null
        var t: AudioTrack? = null
        val odak = SesOdagi(app) { sus() }
        val hazir = LinkedBlockingQueue<Any>(3)
        var calan: Thread? = null
        try {
            val k = Modeller.model(app, ModelRolu.SES) ?: throw ModelHatasi("Ses modeli yok.")
            val ses = SesKurulumu.sesler(app, k.id).gecerli(SesKurulumu.kayitliSes(app))
            val hizi = OkumaHizi.secili(app).carpan
            if (!odak.al(dinleme = false)) throw ModelHatasi("Şu an ses açılamıyor.")
            while (!o.dur) {
                val x = o.al() ?: continue
                if (x === SON) break
                x as Cumle
                Motorlar.ses(app, k) { m ->
                    val iz_ = t ?: iz(m.hiz).also { y ->
                        t = y
                        iz = y
                        calan = Thread({ cal(o, y, hazir) }, "mim-hoparlor").apply { start() }
                    }
                    check(iz_.sampleRate == m.hiz)
                    if (x.yer != null) while (!o.dur && !hazir.offer(Isaret(x.yer), 100, TimeUnit.MILLISECONDS)) Unit
                    // Ses parçası sırada yer açılana dek bekler; susturulunca hemen bırakır.
                    m.oku(x.metin, x.dil, ses.coerceAtMost(m.sesSayisi - 1), hizi) { p ->
                        if (ilk == 0L) { ilk = SystemClock.elapsedRealtime() - bas; ana.post { if (suren === o) hazirlaniyor = false } }
                        while (!o.dur && !hazir.offer(p, 100, TimeUnit.MILLISECONDS)) Unit
                        !o.dur
                    }
                    while (!o.dur && !hazir.offer(FloatArray(m.hiz * ARA_MS / 1000), 100, TimeUnit.MILLISECONDS)) Unit
                }
                cumle++
            }
            while (!o.dur && calan != null && !hazir.offer(SON, 100, TimeUnit.MILLISECONDS)) Unit
            calan?.join()
        } catch (e: Throwable) {
            Log.e("MehazSes", "Okunamadı", e)
            Sistem.olay(app, "SES_HATASI", hata = e)
            hataYazisi = (e as? ModelHatasi)?.message ?: "Okunamadı."
            o.dur = true
            calan?.join()
        } finally {
            iz = null
            runCatching { t?.stop() }
            t?.release()
            odak.birak()
        }
        if (cumle > 0) Sistem.olay(app, "SES_OKUNDU", mapOf("ilk_ms" to ilk, "cumle" to cumle, "sure_sn" to (SystemClock.elapsedRealtime() - bas) / 1000))
        ana.post { if (suren === o) { hata = hataYazisi; kapat(o, tamam = hataYazisi == null) } }
    }

    private fun iz(hiz: Int): AudioTrack {
        val b = AudioFormat.Builder().setSampleRate(hiz).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
        val enAz = AudioTrack.getMinBufferSize(hiz, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        return AudioTrack.Builder().setAudioAttributes(SesOdagi.NITELIK).setAudioFormat(b).setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(maxOf(enAz, hiz)).build()
    }

    private fun cal(o: Okuma, t: AudioTrack, hazir: LinkedBlockingQueue<Any>) {
        var yazilan = 0L
        try {
            t.play()
            while (!o.dur) {
                val x = hazir.poll(100, TimeUnit.MILLISECONDS) ?: continue
                if (x === SON) break
                if (x is Isaret) { ana.post { if (suren === o) o.basladi?.invoke(x.yer) }; continue }
                x as FloatArray
                var i = 0
                while (i < x.size && !o.dur) {
                    val n = t.write(x, i, minOf(4096, x.size - i), AudioTrack.WRITE_BLOCKING)
                    if (n < 0) return
                    i += n
                }
                yazilan += x.size
            }
            // Son ses hoparlörden çıkana dek beklenir; yoksa son hece kesilir.
            val son = SystemClock.elapsedRealtime() + 3_000
            while (!o.dur && (t.playbackHeadPosition.toLong() and 0xFFFFFFFFL) < yazilan && SystemClock.elapsedRealtime() < son) Thread.sleep(20)
        } catch (e: IllegalStateException) {
            Log.w("MehazSes", "Ses kesildi", e)
        }
    }

    private val SON = Any()
    private const val ARA_MS = 180
}
