package tr.mehaz.app.ses

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.mim.ModelKaydi
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.mim.Motorlar
import tr.mehaz.app.motor.DinlemeModeli
import tr.mehaz.app.motor.EzberModeli
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Mikrofon ve yazıya çevirme (3.4.0, K90). Mikrofon yalnız kullanıcı basınca açılır; ses dosyaya yazılmaz, çevrilince
 * bellekten silinir. Aynı anda tek dinleme vardır ve o sırada Mim konuşmaz ([Seslendirici] susar).
 */
object Dinleyici {
    enum class Hal { KAPALI, DINLIYOR, YAZIYOR }

    var hal by mutableStateOf(Hal.KAPALI)
        private set
    /** Dinleten kutunun ya da ekranın adı; başka kutunun mikrofonu açık görünmesin. */
    var sahip by mutableStateOf<Any?>(null)
        private set
    /** Konuşurken büyüyen yazı. */
    var metin by mutableStateOf("")
        private set
    /** Sesin yüksekliği, 0–1. */
    var seviye by mutableFloatStateOf(0f)
        private set

    private class Is(val sahip: Any, val parca: ((String) -> Unit)?, val sonra: (String, String?) -> Unit) {
        @Volatile var dur = false
        @Volatile var iptal = false
    }

    private val ana = Handler(Looper.getMainLooper())
    private var suren: Is? = null

    fun izinVar(c: Context) = c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /**
     * Dinlemeye başlar (ana iş parçacığı). [kendiBitsin]: konuşan susunca biter (sesli konuşma); değilse yeniden basınca,
     * uzun sessizlikte ya da [EN_UZUN] sonunda. [sonra] ana iş parçacığında: yazı ve varsa hata.
     */
    fun basla(c: Context, rol: ModelRolu, sahip: Any, kendiBitsin: Boolean, dil: String? = null, sonra: (String, String?) -> Unit) =
        basla(c, rol, Is(sahip, null, sonra), kendiBitsin, dil)

    /**
     * Ezber dinleme (3.5.0, K92): okuyuş duraklarından bölünür, her parçanın yazısı [parca]'ya gelir (arka iş parçacığı).
     * Kullanıcı bitirince ya da uzun sessizlikte biter; son parça da işlendikten sonra [sonra] çağrılır.
     */
    fun ezber(c: Context, sahip: Any, parca: (String) -> Unit, sonra: (String?) -> Unit) =
        basla(c, ModelRolu.EZBER, Is(sahip, parca) { _, hata -> sonra(hata) }, kendiBitsin = false, dil = null)

    private fun basla(c: Context, rol: ModelRolu, i: Is, kendiBitsin: Boolean, dil: String?) {
        iptal()
        Seslendirici.sus()
        val app = c.applicationContext
        suren = i
        sahip = i.sahip
        metin = ""
        seviye = 0f
        hal = Hal.DINLIYOR
        Thread({ calis(app, rol, i, kendiBitsin, dil) }, "mim-dinleme").start()
    }

    /** Konuşma bitti: söylenen yazıya çevrilir. */
    fun bitir() { suren?.let { it.dur = true; if (hal == Hal.DINLIYOR) hal = Hal.YAZIYOR } }

    /** Bırak: hiçbir şey yazılmaz. [sahip] verilirse yalnız onun dinlemesi. */
    fun iptal(sahip: Any? = null) {
        val i = suren ?: return
        if (sahip != null && i.sahip != sahip) return
        i.iptal = true
        i.dur = true
        kapat(i)
    }

    private fun kapat(i: Is) {
        if (suren !== i) return
        suren = null
        sahip = null
        hal = Hal.KAPALI
        seviye = 0f
    }

    private fun calis(app: Context, rol: ModelRolu, i: Is, kendiBitsin: Boolean, dil: String?) {
        val bas = SystemClock.elapsedRealtime()
        var sonuc = ""
        var hata: String? = null
        var acildi = 0L
        var ses = 0L
        // Telefon çalınca mikrofon kapanır; sesli konuşmada yarım söz Mim'e gitmez.
        var kesildi = false
        val odak = SesOdagi(app) { kesildi = true; i.dur = true }
        val kuyruk = LinkedBlockingQueue<FloatArray>()
        val kayit = Thread({ kaydet(app, i, kuyruk) }, "mim-mikrofon")
        try {
            val k = Modeller.model(app, rol) ?: throw ModelHatasi("Dinleme modeli yok.")
            if (!odak.al(dinleme = true)) throw ModelHatasi("Mikrofon başka işte.")
            // Model açılırken söylenen de kaçmasın: kayıt hemen başlar, kuyrukta bekler.
            kayit.start()
            if (i.parca != null) Motorlar.ezber(app, k) { m ->
                acildi = SystemClock.elapsedRealtime() - bas
                ses = ezberle(i, m, kuyruk, kayit)
            } else Motorlar.dinleme(app, k) { m ->
                acildi = SystemClock.elapsedRealtime() - bas
                m.basla(dil).use { a ->
                    var sessizBas = 0L
                    while (true) {
                        val p = kuyruk.poll(200, TimeUnit.MILLISECONDS)
                        if (i.iptal) return@use
                        if (p === SON) break
                        if (p == null) { if (!kayit.isAlive && kuyruk.isEmpty()) break else continue }
                        if (p === BOZUK) throw ModelHatasi("Mikrofon açılamadı.")
                        ses += p.size
                        val sustu = a.ver(p)
                        val y = a.metin()
                        if (y != sonuc) { sonuc = y; sessizBas = ses; ana.post { if (suren === i) metin = y } }
                        val sessiz = (ses - sessizBas) / DinlemeModeli.HIZ
                        if (kendiBitsin && (sustu && y.isNotEmpty() || y.isEmpty() && sessiz >= BOS_BEKLEME)) i.dur = true
                        if (!kendiBitsin && sessiz >= UZUN_SESSIZLIK || ses / DinlemeModeli.HIZ >= EN_UZUN) i.dur = true
                    }
                    if (!i.iptal) sonuc = a.bitir()
                }
            }
        } catch (t: Throwable) {
            Log.e("MehazDinleme", "Dinlenemedi", t)
            Sistem.olay(app, "SES_HATASI", hata = t)
            hata = (t as? ModelHatasi)?.message ?: "Dinlenemedi."
        } finally {
            i.dur = true
            runCatching { kayit.join(1_000) }
            odak.birak()
        }
        if (hata == null && !i.iptal) Sistem.olay(app, "SES_DINLENDI", mapOf("acilis_ms" to acildi, "ses_sn" to ses / DinlemeModeli.HIZ, "sure_sn" to (SystemClock.elapsedRealtime() - bas) / 1000))
        ana.post {
            if (i.iptal) return@post
            kapat(i)
            i.sonra(sonuc, hata ?: if (kesildi && kendiBitsin) "Dinleme kesildi." else null)
        }
    }

    /** Dönen: dinlenen örnek sayısı. */
    private fun ezberle(i: Is, m: EzberModeli, kuyruk: LinkedBlockingQueue<FloatArray>, kayit: Thread): Long {
        val kesici = DurakKesici(DinlemeModeli.HIZ)
        var ses = 0L
        var sonParca = 0L
        while (true) {
            val p = kuyruk.poll(200, TimeUnit.MILLISECONDS)
            if (i.iptal) return ses
            if (p === SON) break
            if (p == null) { if (!kayit.isAlive && kuyruk.isEmpty()) break else continue }
            if (p === BOZUK) throw ModelHatasi("Mikrofon açılamadı.")
            ses += p.size
            for (x in kesici.ver(p)) { i.parca!!(m.yaz(x)); sonParca = ses }
            if ((ses - sonParca) / DinlemeModeli.HIZ >= EZBER_SESSIZLIK || ses / DinlemeModeli.HIZ >= EZBER_EN_UZUN) i.dur = true
        }
        kesici.bitir()?.let { if (!i.iptal) i.parca!!(m.yaz(it)) }
        return ses
    }

    /** İzin [izinVar] ile önceden denetlenir. */
    @SuppressLint("MissingPermission")
    private fun kaydet(app: Context, i: Is, kuyruk: LinkedBlockingQueue<FloatArray>) {
        var r: AudioRecord? = null
        try {
            if (!izinVar(app)) { kuyruk.put(BOZUK); return }
            val enAz = AudioRecord.getMinBufferSize(DinlemeModeli.HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            r = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, DinlemeModeli.HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(enAz, DinlemeModeli.HIZ))
            if (r.state != AudioRecord.STATE_INITIALIZED) { kuyruk.put(BOZUK); return }
            r.startRecording()
            if (r.recordingState != AudioRecord.RECORDSTATE_RECORDING) { kuyruk.put(BOZUK); return }
            val t = ShortArray(PARCA)
            while (!i.dur) {
                val n = r.read(t, 0, t.size)
                if (n < 0) { kuyruk.put(BOZUK); return }
                if (n == 0) continue
                val f = FloatArray(n) { t[it] / 32768f }
                kuyruk.put(f)
                val y = Math.sqrt(f.sumOf { (it * it).toDouble() } / n)
                val s = ((20 * Math.log10(y + 1e-6) + 55) / 40).coerceIn(0.0, 1.0).toFloat()
                ana.post { if (suren === i) seviye = seviye * 0.6f + s * 0.4f }
            }
        } catch (t: Throwable) {
            Log.e("MehazDinleme", "Mikrofon okunamadı", t)
            kuyruk.put(BOZUK)
        } finally {
            runCatching { r?.stop() }
            r?.release()
            kuyruk.put(SON)
        }
    }

    private val SON = FloatArray(0)
    private val BOZUK = FloatArray(0)
    /** 100 ms. */
    private const val PARCA = DinlemeModeli.HIZ / 10
    /** Bir basışta en çok bu kadar saniye. */
    private const val EN_UZUN = 120
    private const val UZUN_SESSIZLIK = 8
    private const val BOS_BEKLEME = 12
    /** Ezber dinlerken: takılıp düşünmeye yer kalsın; bir cüz bir oturuşta sığsın. */
    private const val EZBER_SESSIZLIK = 60
    private const val EZBER_EN_UZUN = 90 * 60
}
