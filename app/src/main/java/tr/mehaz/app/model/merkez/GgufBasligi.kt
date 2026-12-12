package tr.mehaz.app.model.merkez

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream

/**
 * GGUF dosyasının başlığından okunan bilgiler (Görev 6.2a). Değerler yalnız dosyadan gelir; bulunmayan alan null kalır,
 * uydurulmaz. Model belleğe yüklenmeden okunur: içe aktarmada denetim, manifest ve bellek planı için.
 */
data class GgufBilgisi(
    val surum: Int,
    val tensorSayisi: Long,
    val mimari: String?,
    val ad: String?,
    val lisans: String?,
    /** llama_ftype (general.file_type); bilinmiyorsa null. */
    val dosyaTuru: Int?,
    val baglamKapasitesi: Int?,
    val katman: Int?,
    val gomme: Int?,
    val basSayisi: Int?,
    /** Katman başına KV baş sayısı: tek değer bütün katmanlar için, dizi katman katman. */
    val kvBas: List<Int>?,
    val anahtarBoyu: Int?,
    val degerBoyu: Int?,
    val anahtarBoyuSwa: Int?,
    val degerBoyuSwa: Int?,
    /** Katman katman kayan pencere (SWA) deseni. */
    val swaDeseni: List<Boolean>?,
    /** KV önbelleğini önceki katmanlardan paylaşan son katman sayısı (Gemma 3n/4). */
    val paylasimliKvKatman: Int?,
    val sozlukBoyu: Int?,
    val sohbetSablonuVar: Boolean,
) {
    /** llama_ftype adı (llama.h); "tahmin edildi" biti (1024) yok sayılır; bilinmeyen değer için null. */
    val niceleme: String? get() = dosyaTuru?.let { NICELEME[it and 1023] }

    companion object {
        /** llama.h LLAMA_FTYPE_* (sabit llama.cpp sürümü). */
        val NICELEME: Map<Int, String> = mapOf(
            0 to "F32", 1 to "F16", 2 to "Q4_0", 3 to "Q4_1", 7 to "Q8_0", 8 to "Q5_0", 9 to "Q5_1",
            10 to "Q2_K", 11 to "Q3_K_S", 12 to "Q3_K_M", 13 to "Q3_K_L", 14 to "Q4_K_S", 15 to "Q4_K_M",
            16 to "Q5_K_S", 17 to "Q5_K_M", 18 to "Q6_K", 19 to "IQ2_XXS", 20 to "IQ2_XS", 21 to "Q2_K_S",
            22 to "IQ3_XS", 23 to "IQ3_XXS", 24 to "IQ1_S", 25 to "IQ4_NL", 26 to "IQ3_S", 27 to "IQ3_M",
            28 to "IQ2_S", 29 to "IQ2_M", 30 to "IQ4_XS", 31 to "IQ1_M", 32 to "BF16", 36 to "TQ1_0",
            37 to "TQ2_0", 38 to "MXFP4_MOE", 39 to "NVFP4", 40 to "Q1_0", 41 to "Q2_0", 42 to "F8_E4M3",
        )
    }
}

class GgufHatasi(mesaj: String) : Exception(mesaj)

/**
 * GGUF başlığı (sürüm 2 ve 3) ve anahtar-değer bölümü. Tensör bilgileri okunmaz.
 * Bozuk ya da kötü niyetli dosyaya karşı sınırlar vardır: aşırı uzun metin, aşırı büyük dizi, derin iç içe dizi reddedilir;
 * büyük diziler (sözlük) belleğe alınmadan atlanır.
 */
object GgufOkuyucu {
    private const val EN_COK_ANAHTAR = 1_000_000L
    private const val EN_UZUN_ANAHTAR = 65_535L
    private const val EN_UZUN_METIN = 256L * 1024 * 1024
    private const val SAKLANAN_METIN = 4096L
    private const val SAKLANAN_DIZI = 4096L
    private const val EN_COK_ELEMAN = 500_000_000L
    private const val EN_DERIN = 4
    private val SAKLANAN_DIZILER = listOf(".attention.head_count_kv", ".attention.head_count", ".attention.sliding_window_pattern")

    fun oku(dosya: File): GgufBilgisi = dosya.inputStream().use { oku(it) }

    fun oku(girdi: InputStream): GgufBilgisi {
        val o = Okur(DataInputStream(BufferedInputStream(girdi, 1 shl 16)))
        val buyu = o.u32()
        if (buyu != 0x46554747L) throw GgufHatasi("Bu bir GGUF model dosyası değil.") // "GGUF" küçük sonlu
        val surum = o.u32().toInt()
        if (surum != 2 && surum != 3) throw GgufHatasi("GGUF sürümü desteklenmiyor ($surum).")
        val tensor = o.u64()
        val anahtarSayisi = o.u64()
        if (tensor < 0 || anahtarSayisi < 0 || anahtarSayisi > EN_COK_ANAHTAR) throw GgufHatasi("GGUF başlığı bozuk.")

        val metinler = HashMap<String, String>()
        val sayilar = HashMap<String, Long>()
        val diziler = HashMap<String, List<Long>>()
        val diziBoyu = HashMap<String, Long>()
        val metinBoyu = HashMap<String, Long>()
        var saklananEleman = 0L
        for (i in 0 until anahtarSayisi) {
            val anahtar = o.metin(EN_UZUN_ANAHTAR, sakla = true) ?: throw GgufHatasi("GGUF anahtarı bozuk.")
            val tur = o.u32().toInt()
            when (tur) {
                T_STRING -> {
                    val n = o.u64()
                    if (n < 0 || n > EN_UZUN_METIN) throw GgufHatasi("GGUF metni çok uzun.")
                    metinBoyu[anahtar] = n
                    if (n <= SAKLANAN_METIN) metinler[anahtar] = o.baytlar(n.toInt()).toString(Charsets.UTF_8) else o.atla(n)
                }
                T_ARRAY -> {
                    val eleman = o.u32().toInt()
                    val n = o.u64()
                    if (n < 0 || n > EN_COK_ELEMAN) throw GgufHatasi("GGUF dizisi çok büyük.")
                    diziBoyu[anahtar] = n
                    // Yalnız bellek hesabına giren diziler saklanır (toplam sınırlı); gerisi atlanır.
                    if (n <= SAKLANAN_DIZI && tamsayiMi(eleman) && SAKLANAN_DIZILER.any { anahtar.endsWith(it) } &&
                        saklananEleman + n <= SAKLANAN_DIZI * 4
                    ) {
                        saklananEleman += n
                        diziler[anahtar] = List(n.toInt()) { o.tamsayi(eleman) }
                    } else {
                        o.diziAtla(eleman, n, 1)
                    }
                }
                else -> if (tamsayiMi(tur)) sayilar[anahtar] = o.tamsayi(tur) else o.degerAtla(tur, 0)
            }
        }

        val mimari = metinler["general.architecture"]?.takeIf { it.isNotBlank() }
        fun sayi(k: String): Int? = mimari?.let { sayilar["$it.$k"] }?.takeIf { it in 0..Int.MAX_VALUE }?.toInt()
        fun intDizi(k: String): List<Int>? = mimari?.let { a ->
            diziler["$a.$k"]?.takeIf { l -> l.all { it in 0..Int.MAX_VALUE } }?.map { it.toInt() }
        }
        val kvBas = intDizi("attention.head_count_kv") ?: sayi("attention.head_count_kv")?.let { listOf(it) }
        return GgufBilgisi(
            surum = surum,
            tensorSayisi = tensor,
            mimari = mimari,
            ad = metinler["general.name"]?.trim()?.takeIf { it.isNotEmpty() },
            lisans = metinler["general.license"]?.trim()?.takeIf { it.isNotEmpty() },
            dosyaTuru = sayilar["general.file_type"]?.takeIf { it in 0..Int.MAX_VALUE }?.toInt(),
            baglamKapasitesi = sayi("context_length")?.takeIf { it > 0 },
            katman = sayi("block_count")?.takeIf { it > 0 },
            gomme = sayi("embedding_length")?.takeIf { it > 0 },
            basSayisi = sayi("attention.head_count") ?: intDizi("attention.head_count")?.maxOrNull(),
            kvBas = kvBas,
            anahtarBoyu = sayi("attention.key_length"),
            degerBoyu = sayi("attention.value_length"),
            anahtarBoyuSwa = sayi("attention.key_length_swa"),
            degerBoyuSwa = sayi("attention.value_length_swa"),
            swaDeseni = mimari?.let { diziler["$it.attention.sliding_window_pattern"] }?.map { it != 0L },
            paylasimliKvKatman = sayi("attention.shared_kv_layers"),
            sozlukBoyu = diziBoyu["tokenizer.ggml.tokens"]?.takeIf { it in 1..Int.MAX_VALUE }?.toInt(),
            sohbetSablonuVar = (metinBoyu["tokenizer.chat_template"] ?: 0L) > 0L,
        )
    }

    // GGUF değer türleri
    private const val T_U8 = 0
    private const val T_I8 = 1
    private const val T_U16 = 2
    private const val T_I16 = 3
    private const val T_U32 = 4
    private const val T_I32 = 5
    private const val T_F32 = 6
    private const val T_BOOL = 7
    private const val T_STRING = 8
    private const val T_ARRAY = 9
    private const val T_U64 = 10
    private const val T_I64 = 11
    private const val T_F64 = 12

    private fun tamsayiMi(t: Int) = t in setOf(T_U8, T_I8, T_U16, T_I16, T_U32, T_I32, T_BOOL, T_U64, T_I64)

    private fun sabitBoy(t: Int): Int = when (t) {
        T_U8, T_I8, T_BOOL -> 1
        T_U16, T_I16 -> 2
        T_U32, T_I32, T_F32 -> 4
        T_U64, T_I64, T_F64 -> 8
        else -> -1
    }

    private class Okur(private val g: DataInputStream) {
        private val b8 = ByteArray(8)

        private fun oku(n: Int) {
            try {
                g.readFully(b8, 0, n)
            } catch (e: EOFException) {
                throw GgufHatasi("GGUF dosyası eksik ya da bozuk.")
            }
        }

        private fun le(n: Int): Long {
            oku(n)
            var r = 0L
            for (i in n - 1 downTo 0) r = (r shl 8) or (b8[i].toLong() and 0xFF)
            return r
        }

        fun u32(): Long = le(4)

        /** u64; 2^63 üstü negatif döner ve çağıran reddeder. */
        fun u64(): Long = le(8)

        fun tamsayi(t: Int): Long = when (t) {
            T_U8, T_BOOL -> le(1)
            T_I8 -> le(1).toByte().toLong()
            T_U16 -> le(2)
            T_I16 -> le(2).toShort().toLong()
            T_U32 -> le(4)
            T_I32 -> le(4).toInt().toLong()
            T_U64, T_I64 -> le(8)
            else -> throw GgufHatasi("GGUF değer türü beklenmiyor.")
        }

        fun baytlar(n: Int): ByteArray {
            val a = ByteArray(n)
            try {
                g.readFully(a)
            } catch (e: EOFException) {
                throw GgufHatasi("GGUF dosyası eksik ya da bozuk.")
            }
            return a
        }

        fun atla(n: Long) {
            var kalan = n
            while (kalan > 0) {
                val s = g.skip(kalan)
                if (s <= 0) {
                    if (g.read() < 0) throw GgufHatasi("GGUF dosyası eksik ya da bozuk.")
                    kalan--
                } else {
                    kalan -= s
                }
            }
        }

        fun metin(enCok: Long, sakla: Boolean): String? {
            val n = u64()
            if (n < 0 || n > enCok) throw GgufHatasi("GGUF metni çok uzun.")
            return if (sakla) baytlar(n.toInt()).toString(Charsets.UTF_8) else { atla(n); null }
        }

        fun degerAtla(t: Int, derinlik: Int) {
            when (t) {
                T_STRING -> metin(EN_UZUN_METIN, sakla = false)
                T_ARRAY -> {
                    val e = u32().toInt()
                    val n = u64()
                    if (n < 0 || n > EN_COK_ELEMAN) throw GgufHatasi("GGUF dizisi çok büyük.")
                    diziAtla(e, n, derinlik + 1)
                }
                else -> {
                    val b = sabitBoy(t)
                    if (b < 0) throw GgufHatasi("GGUF değer türü bilinmiyor ($t).")
                    atla(b.toLong())
                }
            }
        }

        fun diziAtla(e: Int, n: Long, derinlik: Int) {
            if (derinlik > EN_DERIN) throw GgufHatasi("GGUF dizisi çok derin.")
            val b = sabitBoy(e)
            if (b > 0) {
                atla(Math.multiplyExact(n, b.toLong()))
            } else {
                for (i in 0 until n) degerAtla(e, derinlik)
            }
        }
    }
}
