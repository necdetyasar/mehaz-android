package tr.mehaz.app.model.merkez

import java.io.ByteArrayOutputStream

/** Testler için uydurma GGUF başlığı üretir (gerçek model değil; yalnız anahtar-değer bölümü). */
class GgufYazici(private val surum: Int = 3) {
    private val kv = ByteArrayOutputStream()
    private var sayi = 0L
    var anahtarSayisiniBoz: Long? = null

    private fun ByteArrayOutputStream.le(v: Long, n: Int) { for (i in 0 until n) write(((v shr (8 * i)) and 0xFF).toInt()) }
    private fun ByteArrayOutputStream.metin(s: String) { val b = s.toByteArray(); le(b.size.toLong(), 8); write(b) }

    fun metin(k: String, v: String) = apply { kv.metin(k); kv.le(8, 4); kv.metin(v); sayi++ }
    fun u32(k: String, v: Long) = apply { kv.metin(k); kv.le(4, 4); kv.le(v, 4); sayi++ }
    fun i32(k: String, v: Int) = apply { kv.metin(k); kv.le(5, 4); kv.le(v.toLong(), 4); sayi++ }
    fun f32(k: String, v: Float) = apply { kv.metin(k); kv.le(6, 4); kv.le(v.toRawBits().toLong(), 4); sayi++ }
    fun i32Dizi(k: String, v: List<Int>) = apply { kv.metin(k); kv.le(9, 4); kv.le(5, 4); kv.le(v.size.toLong(), 8); v.forEach { kv.le(it.toLong(), 4) }; sayi++ }
    fun boolDizi(k: String, v: List<Boolean>) = apply { kv.metin(k); kv.le(9, 4); kv.le(7, 4); kv.le(v.size.toLong(), 8); v.forEach { kv.le(if (it) 1 else 0, 1) }; sayi++ }
    fun metinDizi(k: String, v: List<String>) = apply { kv.metin(k); kv.le(9, 4); kv.le(8, 4); kv.le(v.size.toLong(), 8); v.forEach { kv.metin(it) }; sayi++ }
    fun f32Dizi(k: String, n: Int) = apply { kv.metin(k); kv.le(9, 4); kv.le(6, 4); kv.le(n.toLong(), 8); repeat(n) { kv.le(0, 4) }; sayi++ }
    /** Dizi içinde dizi (iki tane, her biri iki u32). */
    fun icIceDizi(k: String) = apply {
        kv.metin(k); kv.le(9, 4); kv.le(9, 4); kv.le(2, 8)
        repeat(2) { kv.le(4, 4); kv.le(2, 8); kv.le(1, 4); kv.le(2, 4) }
        sayi++
    }
    /** Ham dizi başlığı (sayısı bozuk dosya için). */
    fun hamDizi(k: String, eleman: Int, n: Long) = apply { kv.metin(k); kv.le(9, 4); kv.le(eleman.toLong(), 4); kv.le(n, 8); sayi++ }

    fun bayt(): ByteArray {
        val o = ByteArrayOutputStream()
        o.write("GGUF".toByteArray())
        o.le(surum.toLong(), 4)
        o.le(123, 8)
        o.le(anahtarSayisiniBoz ?: sayi, 8)
        o.write(kv.toByteArray())
        o.write(ByteArray(64)) // tensör bilgisi yerine dolgu
        return o.toByteArray()
    }

    companion object {
        /** Gemma 4 E4B benzeri uydurma başlık (sayılar gerçek modelden alınmadı; yalnız biçim denemesi). */
        fun gemmaBenzeri(sablon: Boolean = true, mimari: String = "gemma4") = GgufYazici()
            .metin("general.architecture", mimari)
            .metin("general.name", "Deneme Model")
            .metin("general.license", "apache-2.0")
            .u32("general.file_type", 15)
            .u32("$mimari.context_length", 131072)
            .u32("$mimari.block_count", 6)
            .u32("$mimari.embedding_length", 2048)
            .u32("$mimari.attention.head_count", 8)
            .i32Dizi("$mimari.attention.head_count_kv", listOf(2, 2, 2, 2, 2, 2))
            .u32("$mimari.attention.key_length", 512)
            .u32("$mimari.attention.value_length", 512)
            .u32("$mimari.attention.key_length_swa", 256)
            .u32("$mimari.attention.value_length_swa", 256)
            .boolDizi("$mimari.attention.sliding_window_pattern", listOf(true, true, false, true, true, false))
            .u32("$mimari.attention.shared_kv_layers", 2)
            .f32("$mimari.rope.freq_base", 10000f)
            .f32Dizi("$mimari.rope.ozel", 5000)
            .icIceDizi("ozel.ic_ice")
            .metinDizi("tokenizer.ggml.tokens", List(1000) { "t$it" })
            .apply { if (sablon) metin("tokenizer.chat_template", "x".repeat(10_000)) }
    }
}
