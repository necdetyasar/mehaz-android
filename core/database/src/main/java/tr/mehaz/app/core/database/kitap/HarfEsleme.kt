package tr.mehaz.app.core.database.kitap

/**
 * Türkçe harfle yazılan Arapça adı ("mülteka", "ibni abidin") harekesiz Arapça kelimeyle eşler (3.8.0, K95).
 * Sözlük değildir: yalnız harflerin hangi Türkçe harfle yazıldığına bakar. Kısa ünlü Arapçada yazılmaz, serbesttir;
 * uzun ünlü (ا و ي) ve ünsüzler tutmalıdır. Girdiler AramaNormu'ndan geçmiştir (Latin harfleri şapkasız, noktasız).
 */
internal object HarfEsleme {
    private const val UNLU = "aeiou"
    private val SES: Map<Char, String> = mapOf(
        'ب' to "bp", 'ت' to "t", 'ث' to "s", 'ج' to "cjg", 'ح' to "h", 'خ' to "h", 'د' to "dt", 'ذ' to "z", 'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "s",
        'ص' to "s", 'ض' to "dz", 'ط' to "t", 'ظ' to "z", 'غ' to "g", 'ف' to "f", 'ق' to "k", 'ك' to "kg", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h",
    )
    /** Tamlama eki ("nurul", "riyazus", "fethu"): Arapçada sonraki kelimenin "el"idir. */
    private val EK = Regex("(?:u[a-z]|il|i|u)$")

    /** Aranacak yazılışlar: olduğu gibi ve tamlama eki atılmış; çift harf tek sayılır (şedde yazılmaz). */
    fun bicimler(latin: String): List<String> {
        val s = tekle(latin)
        val l = LinkedHashSet<String>()
        l += s
        // "Mültekal Ebhur": sondaki l, sonraki kelimenin "el"idir.
        if (s.length >= 5 && s.endsWith("l") && s[s.length - 2] in UNLU) l += s.dropLast(1)
        EK.replace(s, "").takeIf { it.length >= 3 }?.let { l += it }
        return l.toList()
    }

    private fun tekle(s: String): String = buildString { for (c in s) if (isEmpty() || last() != c) append(c) }

    /** 3: kelime tam tutar, 2: sondaki kısa ünlü fazladır ("fethi"), 1: [latin] kelimenin başını tutar (en az 3 harf), 0: tutmaz. */
    fun esle(arapca: String, latin: String): Int {
        if (arapca.isEmpty() || latin.isEmpty()) return 0
        // Hızlı eleme: baştaki ünsüz tutmalı.
        val a0 = SES[arapca[0]]
        if (a0 != null && latin[0] !in a0) return 0
        val n = arapca.length
        val m = latin.length
        // yer[i]: arapçanın ilk i harfi okunduğunda latinde bulunulabilecek yerler (bit kümesi).
        if (m > 62) return 0
        val yer = LongArray(n + 1)
        yer[0] = 1L
        fun kisaUnlu(b: Long): Long {
            var r = b
            for (j in 0 until m) if ((r shr j) and 1L == 1L && latin[j] in UNLU) r = r or (1L shl (j + 1))
            return r
        }
        fun oku(b: Long, harfler: String): Long {
            var r = 0L
            for (j in 0 until m) if ((b shr j) and 1L == 1L && latin[j] in harfler) r = r or (1L shl (j + 1))
            return r
        }
        val son = 1L shl m
        var onEk = false
        for (i in 0 until n) {
            // Kelime ünlüyle başlamaz: baştaki ünlü elif ya da ayndır.
            val b = if (i == 0) yer[0] else kisaUnlu(yer[i])
            // Uzun ünlü, atlanmış kısa ünlünün hemen ardından gelmez: "delail" ile "delil" ayrı kelimedir.
            val u = yer[i]
            if (b and son != 0L) onEk = true
            val c = arapca[i]
            val sonda = i == n - 1
            var r = when (c) {
                'ا' -> oku(u, UNLU) or (if (i == 0) 0L else if (i > 0 && arapca[i - 1] in "ايو") b else 0L)
                'ع' -> b or oku(b, UNLU)
                'ء' -> b
                'و' -> oku(b, "v") or oku(u, if (sonda) "uoa" else "uo")
                'ي' -> oku(b, "y") or oku(u, if (sonda) "iae" else "i")
                'ه' -> oku(b, "h") or (if (sonda) b or oku(b, "t") else 0L)
                else -> SES[c]?.let { oku(b, it) } ?: if (c.isDigit()) oku(b, c.toString()) else 0L
            }
            // Arapçada art arda aynı harf ("الله", "اللباب") Türkçede tek yazılabilir.
            if (i > 0 && arapca[i - 1] == c) r = r or yer[i]
            if (r == 0L) return if (onEk && m >= 3) 1 else 0
            yer[i + 1] = r
        }
        return if (yer[n] and son != 0L) 3 else if (kisaUnlu(yer[n]) and son != 0L) 2 else if (onEk && m >= 3) 1 else 0
    }
}
