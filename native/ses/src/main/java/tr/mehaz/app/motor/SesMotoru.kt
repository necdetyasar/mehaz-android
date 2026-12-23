package tr.mehaz.app.motor

import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import com.k2fsa.sherpa.onnx.OfflineZipformerCtcModelConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File
import java.io.RandomAccessFile

/** Konuşmayı yazıya çeviren açık model (3.4.0, K90; sherpa-onnx). Ses dosyaya yazılmaz, yalnız bellekten geçer. */
class DinlemeModeli private constructor(private var r: OnlineRecognizer?, private val dil: String?) : AutoCloseable {
    /** Süren bir dinleme. [ver] çağrıldıkça [metin] büyür. Tek iş parçacığından kullanılır. */
    inner class Akim internal constructor(private val s: OnlineStream) : AutoCloseable {
        private var acik = true

        /** 16 kHz tek kanal ses. Dönen: konuşan sustu mu ([SUSMA] saniye). */
        fun ver(ses: FloatArray): Boolean = kullan { r ->
            s.acceptWaveform(ses, HIZ)
            while (r.isReady(s)) r.decode(s)
            r.isEndpoint(s)
        }

        fun metin(): String = kullan { it.getResult(s).text.trim() }

        /** Konuşma bitti: sondaki kelime de çıksın diye kısa sessizlik eklenir. */
        fun bitir(): String = kullan { r ->
            s.acceptWaveform(FloatArray(HIZ * 6 / 5), HIZ)
            s.inputFinished()
            while (r.isReady(s)) r.decode(s)
            r.getResult(s).text.trim()
        }

        override fun close() = synchronized(this@DinlemeModeli) { if (acik) { acik = false; s.release() } }
    }

    private fun <T> kullan(blok: (OnlineRecognizer) -> T): T = synchronized(this) { blok(checkNotNull(r) { "model kapalı" }) }

    /** Modelin yazabildiği başka bir dil istenebilir ([istenen]; tek dilli modelde etkisizdir). */
    fun basla(istenen: String? = null): Akim = kullan { r -> Akim(r.createStream("").also { if (dil != null) it.setOption("language", istenen ?: dil) }) }

    override fun close() = synchronized(this) { r?.release(); r = null }

    companion object {
        const val HIZ = 16_000
        const val SUSMA = 1.6f

        /** [dil]: çok dilli modelde istenen dil; tek dilli modelde null. */
        fun ac(encoder: File, decoder: File, joiner: File, tokens: File, dil: String?, cekirdek: Int): DinlemeModeli {
            hazirla()
            val sessiz = EndpointRule(false, 3600f, 0f)
            val c = OnlineRecognizerConfig(
                featConfig = FeatureConfig(HIZ, 80),
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(encoder.path, decoder.path, joiner.path), tokens = tokens.path, numThreads = cekirdek, provider = "cpu",
                ),
                // Konuşma başlamadan geçen sessizlik ve konuşmanın uzunluğu tek başına bitirmez.
                endpointConfig = EndpointConfig(sessiz, EndpointRule(true, SUSMA, 0f), EndpointRule(false, 0f, 3600f)),
                enableEndpoint = true,
                // Işın araması tek dilli küçük modelde ölçülür fark verir; çok dilli büyük model yalnız "greedy" destekler.
                decodingMethod = if (dil == null) "modified_beam_search" else "greedy_search",
            )
            return DinlemeModeli(yap { OnlineRecognizer(null, c) }, dil)
        }
    }
}

/** Kur'an okuyuşunu harf harf yazan açık model (3.5.0, K92): bir duraklık ses verilir, yazısı bir kerede çıkar. */
class EzberModeli private constructor(private var r: OfflineRecognizer?) : AutoCloseable {
    /** 16 kHz tek kanal ses; en çok yarım dakika verilmesi yeğlenir. */
    fun yaz(ses: FloatArray): String = synchronized(this) {
        val m = checkNotNull(r) { "model kapalı" }
        val s = m.createStream()
        try {
            s.acceptWaveform(ses, DinlemeModeli.HIZ)
            m.decode(s)
            m.getResult(s).text.trim()
        } finally {
            s.release()
        }
    }

    override fun close() = synchronized(this) { r?.release(); r = null }

    companion object {
        fun ac(model: File, tokens: File, cekirdek: Int): EzberModeli {
            hazirla()
            val c = OfflineRecognizerConfig(
                featConfig = FeatureConfig(DinlemeModeli.HIZ, 80),
                modelConfig = OfflineModelConfig(zipformerCtc = OfflineZipformerCtcModelConfig(model.path), tokens = tokens.path, numThreads = cekirdek, provider = "cpu"),
            )
            return EzberModeli(yap { OfflineRecognizer(null, c) })
        }
    }
}

/** Yerel kod bu sınıfın `invoke` yöntemini adı ve imzasıyla arar; lambda yazılırsa küçültmede kaybolabilir. 1: sürdür, 0: kes. */
internal class SesParcasi(private val parca: (FloatArray) -> Boolean) : (FloatArray) -> Int {
    override fun invoke(ses: FloatArray): Int = if (parca(ses)) 1 else 0
}

/** Yazıyı sese çeviren açık model (3.4.0, K90). */
class SesModeli private constructor(private var t: OfflineTts?) : AutoCloseable {
    val hiz: Int = t!!.sampleRate()
    val sesSayisi: Int = t!!.numSpeakers()

    /** Bir cümleyi seslendirir. [parca] false dönerse kesilir; ses parça parça gelir. */
    fun oku(metin: String, dil: String, ses: Int, hizi: Float = 1f, parca: (FloatArray) -> Boolean) {
        synchronized(this) {
            val m = checkNotNull(t) { "model kapalı" }
            m.generateWithConfigAndCallback(metin, GenerationConfig(speed = hizi, sid = ses, numSteps = ADIM, extra = mapOf("lang" to dil)), SesParcasi(parca))
        }
    }

    override fun close() = synchronized(this) { t?.release(); t = null }

    companion object {
        private const val ADIM = 8

        fun ac(d: SesDosyalari, cekirdek: Int): SesModeli {
            hazirla()
            val c = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    supertonic = OfflineTtsSupertonicModelConfig(d.sure.path, d.metin.path, d.tahmin.path, d.ses.path, d.ayar.path, d.harfler.path, d.sesler.path),
                    numThreads = cekirdek, provider = "cpu",
                ),
            )
            return SesModeli(yap { OfflineTts(null, c) })
        }
    }
}

class SesDosyalari(val sure: File, val metin: File, val tahmin: File, val ses: File, val ayar: File, val harfler: File, val sesler: File)

private var hazir = false

@Synchronized private fun hazirla() {
    if (hazir) return
    try {
        System.loadLibrary("sherpa-onnx-jni")
    } catch (e: UnsatisfiedLinkError) {
        throw ModelHatasi("Ses motoru bu telefonda yüklenemedi.")
    }
    hazir = true
}

private fun <T> yap(blok: () -> T): T = try {
    blok()
} catch (e: ModelHatasi) {
    throw e
} catch (t: Throwable) {
    throw ModelHatasi("Model açılamadı: dosya bozuk ya da bu model türü desteklenmiyor.")
}

/**
 * Dosyalar motora verilmeden önceki denetim. Motor tanımadığı dosyada uygulamayı kapatabildiği için künye burada okunur:
 * tür adı ONNX dosyasının sonundaki künyede düz yazıdır.
 */
object SesDenetimi {
    private fun ad(f: String) = f.lowercase(java.util.Locale.ROOT)
    private fun onnx(f: String) = ad(f).endsWith(".onnx")

    /** Seçilen dosya adlarından dinleme modelinin dört parçası; eksikse adı yazan hata. */
    fun dinleme(adlar: Collection<String>): List<String> = listOf("encoder", "decoder", "joiner").map { p ->
        adlar.firstOrNull { p in ad(it) && onnx(it) } ?: throw ModelHatasi("Eksik dosya: $p. Dört dosyayı birlikte seç.")
    } + (adlar.firstOrNull { "tokens" in ad(it) && ad(it).endsWith(".txt") } ?: throw ModelHatasi("Eksik dosya: tokens.txt. Dört dosyayı birlikte seç."))

    fun ses(adlar: Collection<String>): List<String> {
        fun bul(p: String, son: String) = adlar.firstOrNull { p in ad(it) && ad(it).endsWith(son) } ?: throw ModelHatasi("Bu bir ses modeli değil ($p yok).")
        return listOf(bul("duration_predictor", ".onnx"), bul("text_encoder", ".onnx"), bul("vector_estimator", ".onnx"), bul("vocoder", ".onnx"), bul("tts", ".json"), bul("unicode_indexer", ".bin"), bul("voice", ".bin"))
    }

    /** Ezber dinleme modelinin iki parçası. */
    fun ezber(adlar: Collection<String>): List<String> = listOf(
        adlar.firstOrNull(::onnx) ?: throw ModelHatasi("Eksik dosya: model. İki dosyayı birlikte seç."),
        adlar.firstOrNull { "tokens" in ad(it) && ad(it).endsWith(".txt") } ?: throw ModelHatasi("Eksik dosya: tokens.txt. İki dosyayı birlikte seç."),
    )

    /** Tek parça, harf yazan, akışsız model; başka tür dosyada motor uygulamayı kapatabilir. */
    fun ezberKunyesi(model: File) {
        val s = kuyruk(model)
        if ("model_type" !in s || "zipformer2_ctc" !in s || "decode_chunk_len" in s) throw ModelHatasi("Bu bir ezber dinleme modeli değil.")
    }

    /** Akışlı dinleme modelinin künyesi; değilse ya da iki ayrı modelin parçaları karışmışsa hata. */
    fun encoder(encoder: File, decoder: File) {
        val s = kuyruk(encoder)
        val kucuk = "model_type" in s && "zipformer" in s && "decode_chunk_len" in s
        val buyuk = "model_type" in s && "window_size" in s && "chunk_shift" in s
        if (!kucuk && !buyuk) throw ModelHatasi("Bu dinleme modeli desteklenmiyor.")
        if (kucuk != ("context_size" in kuyruk(decoder))) throw ModelHatasi("Dosyalar aynı modelin değil. Dördünü aynı sayfadan indir.")
    }

    /** Harf listesi [dil] ile yazabiliyor mu; dönen: model çok dilli mi. */
    fun harfler(tokens: File, dil: String): Boolean {
        val t = tokens.readText()
        val arapca = t.any { it in '\u0621'..'\u064A' }
        val turkce = "ğ" in t && "ş" in t && "ı" in t
        if (dil == "ar" && !arapca) throw ModelHatasi("Bu model Arapça bilmiyor.")
        if (dil == "tr" && !turkce) throw ModelHatasi("Bu model Türkçe bilmiyor.")
        return arapca && turkce
    }

    private fun kuyruk(f: File): String = RandomAccessFile(f, "r").use { r ->
        val n = minOf(r.length(), 64L * 1024).toInt()
        val b = ByteArray(n)
        r.seek(r.length() - n)
        r.readFully(b)
        String(b, Charsets.ISO_8859_1)
    }
}
