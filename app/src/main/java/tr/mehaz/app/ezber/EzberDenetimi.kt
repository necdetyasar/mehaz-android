package tr.mehaz.app.ezber

/**
 * Ezberden okunanın mushafla karşılaştırılması (3.5.0, K92). Dinleme modeli yalnız harf yazar; hareke, med ve tecvid
 * hatası burada **görülmez**. Okuyuş durak durak gelir, her parça bulunduğu yerin çevresinde aranır; geri dönüp
 * yeniden okumak hata sayılmaz. Mushaf metni değiştirilmez, yalnız kelimenin durumu bulunur.
 */
class EzberDenetimi(private val ayetler: List<Pair<Int, String>>, private val fatiha: Boolean) {
    enum class Hal { TUTTU, FARKLI, ATLANDI, OKUNMADI }

    /** [metin]: mushaftaki yazılışı, durak işaretiyle birlikte. */
    data class Kelime(val ayet: Int, val metin: String, val hal: Hal)

    private class K(val ayet: Int, val metin: String, val bas: Int, val son: Int)

    private val kelimeler = ArrayList<K>()
    private val harfler: String
    private val tuttu: BooleanArray
    private val gecti: BooleanArray
    /** Son parçanın bittiği yer. */
    private var yer = 0
    /** Yeri bulunamayan parça sayısı. */
    var anlasilmayan = 0
        private set

    init {
        val s = StringBuilder()
        for ((no, metin) in ayetler) for (k in metin.split(' ')) {
            if (k.isEmpty()) continue
            val h = iskelet(k)
            kelimeler += K(no, k, s.length, s.length + h.length)
            s.append(h)
        }
        harfler = s.toString()
        tuttu = BooleanArray(harfler.length)
        gecti = BooleanArray(harfler.length)
    }

    /** Okunmakta olan ayet; henüz bir yer bulunmadıysa null. */
    val ayet: Int? get() = if (yer == 0) null else kelimeler.lastOrNull { it.bas < yer }?.ayet

    /** Bir duraklık okuyuş (modelin yazdığı). Dönen: bölümde yeri bulundu mu. */
    fun ver(okunan: String): Boolean {
        var o = iskelet(okunan)
        for (b in if (fatiha) listOf(ISTIAZE) else listOf(ISTIAZE, BESMELE)) o = o.substring(basta(b, o))
        // Yalnız euzü besmele ya da bir iki harflik ses.
        if (o.length < 3) return true
        // Önce kaldığı yerin çevresi, bulunamazsa bölümün tamamı.
        val e = esle(o, (yer - GERI).coerceAtLeast(0), (yer + ILERI + o.length).coerceAtMost(harfler.length)) ?: esle(o, 0, harfler.length)
        if (e == null) { anlasilmayan++; return false }
        e.tutan.forEach { tuttu[it] = true }
        for (i in e.bas until e.son) gecti[i] = true
        yer = e.son
        return true
    }

    fun sonuc(): List<Kelime> {
        val ilk = gecti.indexOf(true)
        val son = gecti.lastIndexOf(true)
        return kelimeler.map { k ->
            val n = k.son - k.bas
            val t = (k.bas until k.son).count { tuttu[it] }
            Kelime(
                k.ayet, k.metin,
                when {
                    ilk < 0 || k.son <= ilk || k.bas > son -> Hal.OKUNMADI
                    // Elif ve hemzeden ibaret kelime ayırt edilemez.
                    n == 0 || t * 10 >= n * YETER -> Hal.TUTTU
                    // Son durakta yarım bırakılan kelime.
                    k.son > son + 1 -> Hal.OKUNMADI
                    t == 0 || n > 3 && t == 1 -> Hal.ATLANDI
                    else -> Hal.FARKLI
                },
            )
        }
    }

    private class Es(val bas: Int, val son: Int, val tutan: List<Int>)

    /** [o]'nun, bölümün [bas]–[son] arasındaki en yakın yeri; benzemiyorsa null. */
    private fun esle(o: String, bas: Int, son: Int): Es? {
        val m = son - bas
        if (m <= 0 || o.length.toLong() * m > EN_COK_IS) return null
        val yon = Array(o.length + 1) { ByteArray(m + 1) }
        var once = IntArray(m + 1)
        // Bölümün başından atlamak bedavadır; kaldığı yerden uzaklaşmak eşitlikte yeğlenmez.
        for (i in 1..o.length) {
            val simdi = IntArray(m + 1)
            simdi[0] = i
            yon[i][0] = EK
            for (j in 1..m) {
                val c = once[j - 1] + if (o[i - 1] == harfler[bas + j - 1]) 0 else DEGISIK
                val e = once[j] + 2
                val s = simdi[j - 1] + 2
                if (c <= e && c <= s) { simdi[j] = c; yon[i][j] = CAPRAZ } else if (e <= s) { simdi[j] = e; yon[i][j] = EK } else { simdi[j] = s; yon[i][j] = EKSIK }
            }
            once = simdi
        }
        val enAz = once.min()
        if (enAz > o.length * 2 * BENZEMEZ / 10) return null
        val adaylar = (1..m).filter { once[it] == enAz }.ifEmpty { return null }
        val bitis = adaylar.minBy { kotlin.math.abs(bas + it - (yer + o.length)) }
        var i = o.length
        var j = bitis
        val tutan = ArrayList<Int>()
        while (i > 0 && j > 0) when (yon[i][j]) {
            CAPRAZ -> { if (o[i - 1] == harfler[bas + j - 1]) tutan += bas + j - 1; i--; j-- }
            EK -> i--
            else -> j--
        }
        if (tutan.isEmpty()) return null
        return Es(tutan.last(), tutan.first() + 1, tutan)
    }

    /** [b] ile başlıyorsa kaç harfi onundur; değilse 0. */
    private fun basta(b: String, o: String): Int {
        val n = minOf(o.length, b.length + 4)
        var once = IntArray(n + 1) { it }
        for (i in 1..b.length) {
            val s = IntArray(n + 1)
            s[0] = i
            for (j in 1..n) s[j] = minOf(once[j - 1] + if (b[i - 1] == o[j - 1]) 0 else 1, once[j] + 1, s[j - 1] + 1)
            once = s
        }
        val j = (0..n).minBy { once[it] * 100 - it.coerceAtMost(b.length) }
        return if (once[j] * 4 <= b.length) j else 0
    }

    companion object {
        /** Kelimenin harflerinden onda kaçı tutarsa doğru sayılır; model de bir harfi yanlış yazabilir. */
        private const val YETER = 6
        /** Harflerin onda bundan çoğu tutmazsa parça bu bölümden değildir. */
        private const val BENZEMEZ = 5
        private const val GERI = 250
        private const val ILERI = 500
        private const val EN_COK_IS = 12_000_000L
        private const val DEGISIK = 3
        private const val CAPRAZ: Byte = 0
        private const val EK: Byte = 1
        private const val EKSIK: Byte = 2

        /**
         * Harflerin iskeleti: hareke ve işaretler düşer, yazılış farkları birleşir. Elif ve hemze sayılmaz; mushaf
         * yazısında bazen harf, bazen küçük işarettir.
         */
        fun iskelet(s: String): String = buildString {
            for (c in s) when (c) {
                'ى', 'ئ', 'ی' -> append('ي')
                'ؤ' -> append('و')
                'ة' -> append('ه')
                'ک' -> append('ك')
                'ا', 'أ', 'إ', 'آ', 'ٱ', 'ء' -> Unit
                in 'ب'..'غ', in 'ف'..'ي' -> append(c)
                else -> Unit
            }
        }

        private val ISTIAZE = iskelet("اعوذ بالله من الشيطان الرجيم")
        private val BESMELE = iskelet("بسم الله الرحمن الرحيم")
    }
}
