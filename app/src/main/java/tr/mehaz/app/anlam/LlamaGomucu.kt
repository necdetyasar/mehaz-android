package tr.mehaz.app.anlam

import android.content.Context
import tr.mehaz.app.core.database.anlam.GemmaIstemleri
import tr.mehaz.app.core.database.anlam.Vektor
import tr.mehaz.app.llm.GommeModeli
import tr.mehaz.app.llm.ModelHatasi
import java.io.File

/**
 * EmbeddingGemma GGUF'u llama.cpp ile çalıştırır (1.13.0, K52). [OnnxGomucu] ile aynı istem kalıpları ve aynı
 * belirteç düzeni ([bos] + metin + [eos], en çok [EN_COK_BELIRTEC]); vektör burada L2 normalize edilir.
 * Parçalar yerel tarafta dolgusuz paketlenir (aynı çalıştırmada birden çok parça), sıralamaya gerek yoktur.
 */
class LlamaGomucu private constructor(
    private val model: GommeModeli,
    override val modelOzeti: String,
) : YerelGomucu {
    override val boyut: Int get() = model.boyut

    override fun belirtecSay(metin: String): Int = sar { model.say(metin) }

    /**
     * Model kilidi ([AnlamMotoru]) olmadan sayım: dizinleme sayfa başına onlarca kez sayar. Model bu arada kapanırsa
     * [IllegalStateException] verir; [AnlamMotoru] o zaman modeli yeniden alır.
     */
    override val serbestSayac: (String) -> Int get() = { m -> model.say(m) }

    override fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray> =
        gom(parcalar.map { (b, m) -> GemmaIstemleri.belge(b, m) })

    override fun sorgu(metin: String): FloatArray = gom(listOf(GemmaIstemleri.sorgu(metin))).single()

    private fun gom(metinler: List<String>): List<FloatArray> = sar {
        model.hesapla(metinler, EN_COK_BELIRTEC).map { v ->
            Vektor.normalize(v) ?: throw AnlamModeliHatasi("Model geçersiz (sıfır ya da sonsuz) vektör üretti.")
        }
    }

    private inline fun <T> sar(b: () -> T): T = try {
        b()
    } catch (e: ModelHatasi) {
        throw AnlamModeliHatasi(e.message ?: "Anlam modeli çalışmadı.")
    } catch (e: IllegalStateException) {
        throw AnlamModeliHatasi("Anlam modeli kapalı.")
    }

    override fun close() = model.close()

    companion object {
        /** ONNX yoluyla aynı sınır (parçalar ~400 belirteç). */
        const val EN_COK_BELIRTEC = 1024

        fun ac(context: Context, gguf: File, modelOzeti: String, isParcacigi: Int = 4): LlamaGomucu {
            val m = try {
                GommeModeli.ac(context, gguf, isParcacigi)
            } catch (e: ModelHatasi) {
                throw AnlamModeliHatasi(e.message ?: "Anlam modeli açılamadı.")
            }
            if (m.boyut !in 1..4096) {
                m.close()
                throw AnlamModeliHatasi("Vektör boyutu desteklenmiyor (${m.boyut}).")
            }
            return LlamaGomucu(m, modelOzeti)
        }
    }
}
