package tr.mehaz.app.core.database.anlam

import java.util.PriorityQueue

class BelirtecleyiciHatasi(mesaj: String) : IllegalArgumentException(mesaj)

/**
 * SentencePiece BPE belirteçleyicisi (Görev 6.3a): anlam modelinin (EmbeddingGemma) kendi `tokenizer.model`
 * dosyasını okur. Ağ yok, ek kütüphane yok; dosya kullanıcının eklediği modelin yanındadır.
 *
 * Kodlama SentencePiece `bpe_model.cc` ile aynı yoldan gider:
 * 1. Normalleştirme: modeldeki ayara göre baştaki "▁" eki ve boşlukların "▁" olması (Gemma: `identity`, ek yok).
 * 2. Kullanıcı tanımlı parçalar (ör. `<start_of_turn>`, çoklu boşluk) bölünmez tek sembol olur; geri kalan harf harf.
 * 3. Yan yana iki sembolün birleşimi sözlükteyse, puanı en yüksek çift birleştirilir (eşitlikte soldaki); tekrar.
 * 4. Sözlükte olmayan sembol bayt yedeğiyle (`<0xNN>`) ya da bilinmeyen belirteçle yazılır.
 *
 * Yalnız BPE modeli kabul edilir; Unigram vb. modelde [BelirtecleyiciHatasi].
 */
class SentencePiece private constructor(
    private val parcalar: Array<String>,
    private val puanlar: FloatArray,
    private val turler: IntArray,
    private val ekBasta: Boolean,
    private val bosluklariKacir: Boolean,
    private val fazlaBoslukSil: Boolean,
    private val baytYedegi: Boolean,
) {
    private val kimlik = HashMap<String, Int>(parcalar.size * 2)
    /** Kullanıcı tanımlı parçalar ilk karakterine göre, uzundan kısaya (her konumda yalnız ilgili liste denenir). */
    private val kullaniciTanimli: Map<Char, List<String>>
    private val baytKimligi = IntArray(256) { -1 }

    /** Özel belirteçler; modelde yoksa -1. */
    val bos: Int
    val bas: Int
    val son: Int
    val bilinmeyen: Int
    val sozlukBoyutu: Int get() = parcalar.size

    init {
        for (i in parcalar.indices) {
            if (turler[i] == TUR_BAYT) {
                BAYT.matchEntire(parcalar[i])?.let { baytKimligi[it.groupValues[1].toInt(16)] = i }
                continue
            }
            if (turler[i] == TUR_KULLANILMAYAN) continue
            kimlik.putIfAbsent(parcalar[i], i)
        }
        kullaniciTanimli = parcalar.indices.filter { turler[it] == TUR_KULLANICI && parcalar[it].isNotEmpty() }
            .map { parcalar[it] }.sortedByDescending { it.length }.groupBy { it[0] }
        bilinmeyen = turler.indexOfFirst { it == TUR_BILINMEYEN }
        bos = kontrol("<pad>")
        bas = kontrol("<bos>", "<s>")
        son = kontrol("<eos>", "</s>")
        if (bilinmeyen < 0 && !baytYedegi) throw BelirtecleyiciHatasi("Belirteçleyicide bilinmeyen belirteç ve bayt yedeği yok.")
    }

    private fun kontrol(vararg adlar: String): Int {
        for (a in adlar) {
            val i = parcalar.indices.firstOrNull { parcalar[it] == a && turler[it] == TUR_KONTROL }
            if (i != null) return i
        }
        return -1
    }

    fun parca(id: Int): String = parcalar[id]

    /** Metni belirteç kimliklerine çevirir (özel belirteç eklemez). */
    fun kodla(metin: String): IntArray {
        val n = normallestir(metin)
        if (n.isEmpty()) return IntArray(0)
        val semboller = ArrayList<String>()
        val bolunmez = ArrayList<Boolean>()
        var i = 0
        while (i < n.length) {
            val ut = kullaniciTanimli[n[i]]?.firstOrNull { n.startsWith(it, i) }
            if (ut != null) {
                semboller += ut
                bolunmez += true
                i += ut.length
            } else {
                val cp = n.codePointAt(i)
                val k = Character.charCount(cp)
                semboller += n.substring(i, i + k)
                bolunmez += false
                i += k
            }
        }
        birlestir(semboller, bolunmez)
        val sonuc = ArrayList<Int>(semboller.size)
        for (s in semboller) {
            val id = kimlik[s]
            if (id != null) {
                sonuc += id
            } else if (baytYedegi) {
                for (b in s.toByteArray(Charsets.UTF_8)) {
                    val bi = baytKimligi[b.toInt() and 0xFF]
                    sonuc += if (bi >= 0) bi else bilinmeyenVeyaHata()
                }
            } else {
                sonuc += bilinmeyenVeyaHata()
            }
        }
        return sonuc.toIntArray()
    }

    private fun bilinmeyenVeyaHata(): Int =
        if (bilinmeyen >= 0) bilinmeyen else throw BelirtecleyiciHatasi("Belirteçleyici bu karakteri yazamıyor.")

    /** Belirteç sayısı (parçalama için; özel belirteçler hariç). */
    fun say(metin: String): Int = kodla(metin).size

    private fun normallestir(metin: String): String {
        var t = metin
        if (fazlaBoslukSil) t = t.trim(' ').replace(Regex(" {2,}"), " ")
        if (t.isEmpty()) return t
        if (ekBasta) t = " $t"
        if (bosluklariKacir) t = t.replace(' ', BOSLUK)
        return t
    }

    /** Çift kuyruklu BPE birleştirmesi: sembol listesi yerinde değişir. */
    private fun birlestir(semboller: ArrayList<String>, bolunmez: ArrayList<Boolean>) {
        val n = semboller.size
        if (n < 2) return
        val metin = arrayOfNulls<String>(n)
        for (k in 0 until n) metin[k] = semboller[k]
        val onceki = IntArray(n) { it - 1 }
        val sonraki = IntArray(n) { if (it + 1 < n) it + 1 else -1 }
        val sabit = BooleanArray(n) { bolunmez[it] }

        // (puan, sol konum, sol metin uzunluğu, sağ metin uzunluğu): eski kayıtlar uzunluk eşleşmezse atılır.
        class Aday(val puan: Float, val sol: Int, val sag: Int, val solUz: Int, val sagUz: Int)
        val kuyruk = PriorityQueue<Aday>(compareByDescending<Aday> { it.puan }.thenBy { it.sol })
        fun dene(sol: Int, sag: Int) {
            if (sol < 0 || sag < 0 || sabit[sol] || sabit[sag]) return
            val a = metin[sol]!!
            val b = metin[sag]!!
            val id = kimlik[a + b] ?: return
            if (turler[id] == TUR_KULLANICI) return
            kuyruk += Aday(puanlar[id], sol, sag, a.length, b.length)
        }
        for (k in 0 until n - 1) dene(k, k + 1)
        while (kuyruk.isNotEmpty()) {
            val c = kuyruk.poll()
            val a = metin[c.sol] ?: continue
            val b = metin[c.sag] ?: continue
            if (sonraki[c.sol] != c.sag || a.length != c.solUz || b.length != c.sagUz) continue
            metin[c.sol] = a + b
            metin[c.sag] = null
            val s = sonraki[c.sag]
            sonraki[c.sol] = s
            if (s >= 0) onceki[s] = c.sol
            dene(onceki[c.sol], c.sol)
            dene(c.sol, s)
        }
        semboller.clear()
        var k = 0
        while (k >= 0) {
            semboller += metin[k]!!
            k = sonraki[k]
        }
    }

    companion object {
        const val BOSLUK = '▁'
        private const val TUR_NORMAL = 1
        private const val TUR_BILINMEYEN = 2
        private const val TUR_KONTROL = 3
        private const val TUR_KULLANICI = 4
        private const val TUR_KULLANILMAYAN = 5
        private const val TUR_BAYT = 6
        private const val MODEL_BPE = 2
        private val BAYT = Regex("<0x([0-9A-Fa-f]{2})>")
        /** Sözlük için üst sınır (bozuk dosya belleği doldurmasın); Gemma ~262 bin. */
        const val EN_COK_PARCA = 1_000_000

        /** `tokenizer.model` (SentencePiece ModelProto, protobuf) baytlarından. Bozuk dosyada [BelirtecleyiciHatasi]. */
        fun oku(bayt: ByteArray): SentencePiece {
            val parcalar = ArrayList<String>()
            val puanlar = ArrayList<Float>()
            val turler = ArrayList<Int>()
            var modelTuru = 1 // SentencePiece varsayılanı Unigram
            var baytYedegi = false
            var ekBasta = true
            var kacir = true
            var fazlaSil = true
            try {
                val p = Proto(bayt, 0, bayt.size)
                while (p.kaldi()) {
                    val (alan, tur) = p.etiket()
                    when {
                        alan == 1 && tur == 2 -> {
                            if (parcalar.size >= EN_COK_PARCA) throw BelirtecleyiciHatasi("Belirteçleyici sözlüğü çok büyük.")
                            val q = p.alt()
                            var metin = ""
                            var puan = 0f
                            var t = TUR_NORMAL
                            while (q.kaldi()) {
                                val (a, tt) = q.etiket()
                                when {
                                    a == 1 && tt == 2 -> metin = q.metin()
                                    a == 2 && tt == 5 -> puan = q.ondalik()
                                    a == 3 && tt == 0 -> t = q.tam().toInt()
                                    else -> q.atla(tt)
                                }
                            }
                            parcalar += metin
                            puanlar += puan
                            turler += t
                        }
                        alan == 2 && tur == 2 -> {
                            val q = p.alt()
                            while (q.kaldi()) {
                                val (a, tt) = q.etiket()
                                when {
                                    a == 3 && tt == 0 -> modelTuru = q.tam().toInt()
                                    a == 35 && tt == 0 -> baytYedegi = q.tam() != 0L
                                    else -> q.atla(tt)
                                }
                            }
                        }
                        alan == 3 && tur == 2 -> {
                            val q = p.alt()
                            while (q.kaldi()) {
                                val (a, tt) = q.etiket()
                                when {
                                    a == 3 && tt == 0 -> ekBasta = q.tam() != 0L
                                    a == 4 && tt == 0 -> fazlaSil = q.tam() != 0L
                                    a == 5 && tt == 0 -> kacir = q.tam() != 0L
                                    else -> q.atla(tt)
                                }
                            }
                        }
                        else -> p.atla(tur)
                    }
                }
            } catch (e: BelirtecleyiciHatasi) {
                throw e
            } catch (e: RuntimeException) {
                throw BelirtecleyiciHatasi("Belirteçleyici dosyası okunamadı (tokenizer.model bozuk ya da başka biçimde).")
            }
            if (parcalar.isEmpty()) throw BelirtecleyiciHatasi("Belirteçleyici dosyasında sözlük yok.")
            if (modelTuru != MODEL_BPE) throw BelirtecleyiciHatasi("Bu belirteçleyici BPE değil; EmbeddingGemma'nın tokenizer.model dosyası gerekli.")
            return SentencePiece(
                parcalar.toTypedArray(), puanlar.toFloatArray(), turler.toIntArray(),
                ekBasta, kacir, fazlaSil, baytYedegi,
            )
        }
    }

    /** En küçük protobuf okuyucusu: yalnız gereken alan türleri (0 varint, 1 64-bit, 2 uzunluklu, 5 32-bit). */
    private class Proto(private val b: ByteArray, private var i: Int, private val son: Int) {
        fun kaldi(): Boolean = i < son

        fun tam(): Long {
            var sonuc = 0L
            var kay = 0
            while (true) {
                if (i >= son || kay > 63) throw IllegalStateException("varint")
                val x = b[i++].toInt() and 0xFF
                sonuc = sonuc or ((x and 0x7F).toLong() shl kay)
                if (x and 0x80 == 0) return sonuc
                kay += 7
            }
        }

        fun etiket(): Pair<Int, Int> {
            val e = tam()
            return (e ushr 3).toInt() to (e and 7).toInt()
        }

        private fun uzunluk(): Int {
            val n = tam()
            if (n < 0 || n > son - i) throw IllegalStateException("uzunluk")
            return n.toInt()
        }

        fun alt(): Proto {
            val n = uzunluk()
            val p = Proto(b, i, i + n)
            i += n
            return p
        }

        fun metin(): String {
            val n = uzunluk()
            val s = String(b, i, n, Charsets.UTF_8)
            i += n
            return s
        }

        fun ondalik(): Float {
            if (son - i < 4) throw IllegalStateException("float")
            val v = (b[i].toInt() and 0xFF) or ((b[i + 1].toInt() and 0xFF) shl 8) or
                ((b[i + 2].toInt() and 0xFF) shl 16) or ((b[i + 3].toInt() and 0xFF) shl 24)
            i += 4
            return java.lang.Float.intBitsToFloat(v)
        }

        fun atla(tur: Int) {
            when (tur) {
                0 -> tam()
                1 -> { if (son - i < 8) throw IllegalStateException("64"); i += 8 }
                2 -> { val n = uzunluk(); i += n }
                5 -> { if (son - i < 4) throw IllegalStateException("32"); i += 4 }
                else -> throw IllegalStateException("tür $tur")
            }
        }
    }
}
