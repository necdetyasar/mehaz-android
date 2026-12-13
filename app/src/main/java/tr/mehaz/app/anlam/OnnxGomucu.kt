package tr.mehaz.app.anlam

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import tr.mehaz.app.core.database.anlam.GemmaIstemleri
import tr.mehaz.app.core.database.anlam.Gomucu
import tr.mehaz.app.core.database.anlam.SentencePiece
import tr.mehaz.app.core.database.anlam.Vektor
import java.io.File
import java.nio.LongBuffer

class AnlamModeliHatasi(mesaj: String) : Exception(mesaj)

/** Bellekte açık bir anlam modeli (ONNX Runtime ya da llama.cpp); [AnlamMotoru] ikisini aynı biçimde kullanır. */
interface YerelGomucu : Gomucu, AutoCloseable {
    /**
     * Model kilidi gerektirmeyen belirteç sayacı (varsa); dizinleme sayfa başına onlarca kez sayar. Model kapandıysa
     * [IllegalStateException] verebilir (çağıran modeli yeniden alır).
     */
    val serbestSayac: ((String) -> Int)? get() = null
    override fun close()
}

/**
 * EmbeddingGemma'yı ONNX Runtime ile çalıştırır (Görev 6.3a). Model ve belirteçleyici kullanıcının Model Merkezi'ne
 * eklediği dosyalardır; ağ yok. Girdi: `input_ids` + `attention_mask` (int64); çıktı: `sentence_embedding`
 * (havuzlanmış ve modelin kendi katmanlarından geçmiş vektör). Vektör burada ayrıca L2 normalize edilir.
 *
 * Android'e bağlı değildir (yalnız ONNX Runtime'ın Java API'si); aynı kod bilgisayarda küçük uydurma bir modelle denenir.
 * Aynı anda tek iş: bütün çağrılar nesnenin kilidindedir. İş bitince [close] ile bellek bırakılır.
 */
class OnnxGomucu private constructor(
    private val ortam: OrtEnvironment,
    private val oturum: OrtSession,
    /** Belirteçleyici yalnız okunur; birden çok iş parçacığından kullanılabilir. */
    val belirtecleyici: SentencePiece,
    override val modelOzeti: String,
    override val boyut: Int,
) : YerelGomucu {

    @Volatile private var kapali = false

    override val serbestSayac: (String) -> Int get() = belirtecleyici::say

    private val sp get() = belirtecleyici

    override fun belirtecSay(metin: String): Int = sp.say(metin)

    override fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray> =
        gom(parcalar.map { (b, m) -> GemmaIstemleri.belge(b, m) })

    override fun sorgu(metin: String): FloatArray = gom(listOf(GemmaIstemleri.sorgu(metin))).single()

    /**
     * Metinleri [PARTI]'şer gömer; her metin [EN_COK_BELIRTEC]'e kısaltılır. Bir partideki metinler en uzununa
     * dolgu ile uzatıldığı için metinler önce uzunluğa göre sıralanır (boşa hesap azalır), sonuç asıl sıraya döner.
     */
    fun gom(metinler: List<String>): List<FloatArray> = synchronized(this) {
        check(!kapali) { "anlam modeli kapalı" }
        val kimlik = metinler.map { kimlikler(it) }
        val sira = kimlik.indices.sortedBy { kimlik[it].size }
        val sonuc = arrayOfNulls<FloatArray>(metinler.size)
        for (grup in sira.chunked(PARTI)) {
            val v = calistir(grup.map { kimlik[it] })
            grup.forEachIndexed { i, asil -> sonuc[asil] = v[i] }
        }
        sonuc.map { it!! }
    }

    private fun kimlikler(metin: String): IntArray {
        val govde = sp.kodla(metin)
        val ozel = (if (sp.bas >= 0) 1 else 0) + (if (sp.son >= 0) 1 else 0)
        val n = minOf(govde.size, EN_COK_BELIRTEC - ozel)
        val l = ArrayList<Int>(n + ozel)
        if (sp.bas >= 0) l += sp.bas
        for (i in 0 until n) l += govde[i]
        if (sp.son >= 0) l += sp.son
        return l.toIntArray()
    }

    private fun calistir(girdiler: List<IntArray>): List<FloatArray> {
        val uz = girdiler.maxOf { it.size }.coerceAtLeast(1)
        val pad = (if (sp.bos >= 0) sp.bos else 0).toLong()
        val ids = LongArray(girdiler.size * uz) { pad }
        val maske = LongArray(girdiler.size * uz)
        girdiler.forEachIndexed { r, g ->
            for (i in g.indices) {
                ids[r * uz + i] = g[i].toLong()
                maske[r * uz + i] = 1L
            }
        }
        val sekil = longArrayOf(girdiler.size.toLong(), uz.toLong())
        try {
            OnnxTensor.createTensor(ortam, LongBuffer.wrap(ids), sekil).use { tId ->
                OnnxTensor.createTensor(ortam, LongBuffer.wrap(maske), sekil).use { tMaske ->
                    oturum.run(mapOf(GIRDI_KIMLIK to tId, GIRDI_MASKE to tMaske), setOf(CIKTI)).use { r ->
                        @Suppress("UNCHECKED_CAST")
                        val dizi = r.get(CIKTI).orElseThrow { AnlamModeliHatasi("Model vektör üretmedi.") }.value as? Array<FloatArray>
                            ?: throw AnlamModeliHatasi("Modelin çıktısı beklenen biçimde değil (float vektör).")
                        if (dizi.size != girdiler.size) throw AnlamModeliHatasi("Model eksik vektör üretti.")
                        return dizi.map { v ->
                            if (v.size != boyut) throw AnlamModeliHatasi("Vektör boyutu değişti (${v.size}).")
                            Vektor.normalize(v) ?: throw AnlamModeliHatasi("Model geçersiz (sıfır ya da sonsuz) vektör üretti.")
                        }
                    }
                }
            }
        } catch (e: OrtException) {
            throw AnlamModeliHatasi("Anlam modeli çalışmadı: ${e.message?.take(200)}")
        }
    }

    override fun close() = synchronized(this) {
        if (!kapali) {
            kapali = true
            runCatching { oturum.close() }
        }
    }

    companion object {
        const val GIRDI_KIMLIK = "input_ids"
        const val GIRDI_MASKE = "attention_mask"
        const val CIKTI = "sentence_embedding"
        /** Bir çalıştırmada metin: telefonda bellek ve gecikme dengesi. */
        const val PARTI = 4
        /** Parçalar ~400 belirteçtir; EmbeddingGemma 2048'e kadar okur. */
        const val EN_COK_BELIRTEC = 1024

        /**
         * Modeli açar ve kısa bir denemeyle boyutunu öğrenir. Girdi/çıktı adları EmbeddingGemma ONNX biçimine uymazsa
         * açıklamayla reddeder. [isParcacigi]: işlemci çekirdeği.
         */
        fun ac(model: File, belirtecleyici: File, modelOzeti: String, isParcacigi: Int = 4): OnnxGomucu {
            val sp = SentencePiece.oku(belirtecleyici.readBytes())
            val ortam = OrtEnvironment.getEnvironment()
            val ayar = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(isParcacigi.coerceIn(1, 8))
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val oturum = try {
                ortam.createSession(model.absolutePath, ayar)
            } catch (e: OrtException) {
                throw AnlamModeliHatasi("ONNX dosyası açılamadı: ${e.message?.take(200)}")
            } finally {
                ayar.close()
            }
            try {
                val girdiler = oturum.inputNames
                val fazla = girdiler - setOf(GIRDI_KIMLIK, GIRDI_MASKE)
                if (GIRDI_KIMLIK !in girdiler || GIRDI_MASKE !in girdiler || fazla.isNotEmpty()) {
                    throw AnlamModeliHatasi("Bu ONNX modelinin girdileri tanınmadı (${girdiler.joinToString()}). EmbeddingGemma ONNX dosyası gerekli.")
                }
                if (CIKTI !in oturum.outputNames) {
                    throw AnlamModeliHatasi("Bu ONNX modelinde \"$CIKTI\" çıktısı yok. EmbeddingGemma ONNX dosyası gerekli.")
                }
                val g = OnnxGomucu(ortam, oturum, sp, modelOzeti, boyut = 0)
                val deneme = g.olcuOgren()
                return OnnxGomucu(ortam, oturum, sp, modelOzeti, deneme)
            } catch (t: Throwable) {
                runCatching { oturum.close() }
                throw t
            }
        }
    }

    /** Boyutu bilmeden tek bir deneme çalıştırması (yalnız [ac] içinden). */
    private fun olcuOgren(): Int = synchronized(this) {
        val g = kimlikler(GemmaIstemleri.sorgu("deneme"))
        try {
            OnnxTensor.createTensor(ortam, LongBuffer.wrap(LongArray(g.size) { g[it].toLong() }), longArrayOf(1, g.size.toLong())).use { a ->
                OnnxTensor.createTensor(ortam, LongBuffer.wrap(LongArray(g.size) { 1L }), longArrayOf(1, g.size.toLong())).use { m ->
                    oturum.run(mapOf(GIRDI_KIMLIK to a, GIRDI_MASKE to m), setOf(CIKTI)).use { r ->
                        @Suppress("UNCHECKED_CAST")
                        val v = (r.get(CIKTI).orElse(null)?.value as? Array<FloatArray>)?.singleOrNull()
                            ?: throw AnlamModeliHatasi("Modelin çıktısı beklenen biçimde değil (float vektör).")
                        if (v.size !in 1..4096) throw AnlamModeliHatasi("Vektör boyutu desteklenmiyor (${v.size}).")
                        if (Vektor.normalize(v) == null) throw AnlamModeliHatasi("Model geçersiz vektör üretti.")
                        v.size
                    }
                }
            }
        } catch (e: OrtException) {
            throw AnlamModeliHatasi("Anlam modeli çalışmadı: ${e.message?.take(200)}")
        }
    }
}
