package tr.mehaz.app.core.pdf.waraqa

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.security.MessageDigest

/**
 * Waraqa modellerini ONNX Runtime ile çalıştırır (3.0.0, K76). Dosyalar kullanıcının eklediği ya da uygulamayla gelen
 * ONNX dosyalarıdır; özetleri (SHA-256) waraqa-rs `models.rs`'teki sabit değerlerle karşılaştırılır, tutmayan dosya
 * açılmaz. Ağ yok. Yalnız ONNX Runtime'ın Java API'sini kullanır; aynı kod bilgisayarda gerçek modelle denenir.
 */
class WaraqaOnnx private constructor(
    private val ortam: OrtEnvironment,
    private val okuyucu: OrtSession,
    private val bulucu: OrtSession,
    override val alfabe: List<String>,
    override val satirBoyu: Int,
    override val enGenis: Int,
    override val genislikAdimi: Int,
) : WaraqaModelleri {

    private val bulucuGirdisi = bulucu.inputNames.first()

    override fun satirHaritasi(veri: FloatArray, h: Int, w: Int): Triple<FloatArray, Int, Int> {
        OnnxTensor.createTensor(ortam, FloatBuffer.wrap(veri), longArrayOf(1, 3, h.toLong(), w.toLong())).use { t ->
            bulucu.run(mapOf(bulucuGirdisi to t), calisma).use { r ->
                val cikti = r.get(0) as OnnxTensor
                val sekil = cikti.info.shape
                require(sekil.size == 4 && sekil[0] == 1L && sekil[1] == 1L) { "DBNet çıktı şekli beklenmedik: ${sekil.toList()}" }
                val fb = cikti.floatBuffer
                val p = FloatArray(fb.remaining()).also { fb.get(it) }
                return Triple(p, sekil[2].toInt(), sekil[3].toInt())
            }
        }
    }

    override fun oku(veri: FloatArray, parti: Int, h: Int, w: Int, genislikler: LongArray): WaraqaModelleri.Okuma {
        OnnxTensor.createTensor(ortam, FloatBuffer.wrap(veri), longArrayOf(parti.toLong(), 1, h.toLong(), w.toLong())).use { x ->
            OnnxTensor.createTensor(ortam, LongBuffer.wrap(genislikler), longArrayOf(parti.toLong())).use { g ->
                okuyucu.run(mapOf("image" to x, "widths" to g), calisma).use { r ->
                    require(r.size() >= 2) { "okuyucu en az iki çıktı vermeli" }
                    val lp = r.get(0) as OnnxTensor
                    val sekil = lp.info.shape
                    require(sekil.size == 3 && sekil[0] == parti.toLong()) { "okuyucu çıktı şekli beklenmedik: ${sekil.toList()}" }
                    val fb = lp.floatBuffer
                    val v = FloatArray(fb.remaining()).also { fb.get(it) }
                    val lb = (r.get(1) as OnnxTensor).longBuffer
                    val uz = LongArray(lb.remaining()).also { lb.get(it) }
                    require(uz.size == parti) { "okuyucu uzunluk sayısı tutmadı" }
                    return WaraqaModelleri.Okuma(v, sekil[1].toInt(), sekil[2].toInt(), uz)
                }
            }
        }
    }

    /** Süren ONNX çalışması bir sonraki düğümde hatayla döner (3.0.2: Duraklat ve İptal beklemez). */
    private val calisma = OrtSession.RunOptions()
    private val calismaKilidi = Any()
    private var kapali = false

    override fun durdur() = synchronized(calismaKilidi) { if (!kapali) calisma.setTerminate(true) }

    override fun close() {
        synchronized(calismaKilidi) { kapali = true; runCatching { calisma.close() } }
        runCatching { okuyucu.close() }
        runCatching { bulucu.close() }
    }

    /** Waraqa dosyası: ad ve beklenen SHA-256 (waraqa-rs `models.rs`, v1). */
    enum class Dosya(val ad: String, val ozet: String, val bayt: Long) {
        OKUYUCU_INT8("v1-int8.onnx", "37acb6288f5d557b0dbf16cbd864baa7aedd6cd10e630fbf8f4f2b5ce5b9f8a6", 14_400_000),
        OKUYUCU_FP16("v1.onnx", "4b365feb518204c465543c94174d839234c07d3f00444d1ed9b7d963ee3b65d5", 24_300_000),
        SATIR_BULUCU("lines.onnx", "6e58ad7b36ebe196f8dfabc26bb5a47e2dde247d8aba0c084149a00ef67af85e", 4_800_000),
    }

    class ModelHatasi(mesaj: String) : Exception(mesaj)

    companion object {
        /** Dosyanın SHA-256'sı (küçük harf onaltılık). */
        fun ozet(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { g ->
                val t = ByteArray(1 shl 16)
                while (true) { val n = g.read(t); if (n < 0) break; md.update(t, 0, n) }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        /** Dosya hangi Waraqa dosyası (özete göre); hiçbiri değilse null. */
        fun tani(f: File): Dosya? {
            val o = ozet(f)
            return Dosya.entries.firstOrNull { it.ozet == o }
        }

        /**
         * Okuyucu ve satır bulucuyu açar. [ozetDenetle] false yalnız özeti daha önce denetlenip kaydedilmiş dosyalar
         * içindir (her açılışta 20 MB okumamak için).
         */
        fun ac(okuyucuDosyasi: File, bulucuDosyasi: File, isParcacigi: Int = 2, ozetDenetle: Boolean = true): WaraqaOnnx {
            if (ozetDenetle) {
                val o = tani(okuyucuDosyasi)
                if (o != Dosya.OKUYUCU_INT8 && o != Dosya.OKUYUCU_FP16) throw ModelHatasi("Waraqa okuyucu dosyası tanınmadı (özet tutmadı)")
                if (tani(bulucuDosyasi) != Dosya.SATIR_BULUCU) throw ModelHatasi("Waraqa satır bulucu dosyası tanınmadı (özet tutmadı)")
            }
            val ortam = OrtEnvironment.getEnvironment()
            val secenek = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(isParcacigi)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val okuyucu = ortam.createSession(okuyucuDosyasi.absolutePath, secenek)
            val bulucu = try {
                ortam.createSession(bulucuDosyasi.absolutePath, secenek)
            } catch (e: Exception) {
                okuyucu.close(); throw e
            }
            try {
                val ust = okuyucu.metadata.customMetadata
                val alfabe = JsonDizi.metinler(ust["alphabet"] ?: throw ModelHatasi("okuyucu üst verisinde alfabe yok"))
                if (alfabe.isEmpty()) throw ModelHatasi("okuyucu alfabesi boş")
                fun sayi(ad: String, varsayilan: Int, enAz: Int, enCok: Int): Int {
                    val s = ust[ad] ?: return varsayilan
                    return s.toIntOrNull()?.takeIf { it in enAz..enCok } ?: throw ModelHatasi("okuyucu üst verisi '$ad' geçersiz: $s")
                }
                val boy = sayi("line_height", 64, 1, 1024)
                val adim = sayi("width_stride", 4, 1, 64)
                val gen = sayi("max_width", 512 * 4, GriIslem.EN_DAR_SATIR, 16_384)
                return WaraqaOnnx(ortam, okuyucu, bulucu, alfabe, boy, gen, adim)
            } catch (e: Exception) {
                okuyucu.close(); bulucu.close(); throw e
            }
        }
    }
}

/** Yalnız metin dizisi okuyan küçük JSON çözücü (`["ا","ب",...]`). */
internal object JsonDizi {
    fun metinler(s: String): List<String> {
        val out = ArrayList<String>()
        var i = s.indexOf('[')
        require(i >= 0) { "JSON dizi değil" }
        i++
        while (i < s.length) {
            val c = s[i]
            when {
                c == ']' -> return out
                c == '"' -> {
                    val sb = StringBuilder()
                    i++
                    while (s[i] != '"') {
                        if (s[i] == '\\') {
                            i++
                            when (s[i]) {
                                'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                                'b' -> sb.append('\b'); 'f' -> sb.append('\u000c')
                                'u' -> { sb.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }
                                else -> sb.append(s[i])
                            }
                        } else sb.append(s[i])
                        i++
                    }
                    out += sb.toString()
                    i++
                }
                else -> i++
            }
        }
        throw IllegalArgumentException("JSON dizi kapanmadı")
    }
}
