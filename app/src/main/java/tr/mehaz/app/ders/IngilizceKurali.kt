package tr.mehaz.app.ders

/**
 * İngilizce cevabın denetimi (3.5.0, K92). Büyük küçük harf, noktalama, kısaltma (I'm, don't) ve rakamla yazılan sayı fark
 * etmez; Türkçe klavyenin ı ve İ harfi de i sayılır. Model karışmaz.
 */
object IngilizceKurali {
    private val SAYILAR = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve")
    /** "'s" bunlardan sonra "is" demektir; öbür adlarda sahiplik ekidir ve kalır. */
    private val IS = Regex("\\b(he|she|it|what|where|who|how|that|there|here|name)'s\\b")

    /** Karşılaştırılacak kelimeler. */
    fun kelimeler(s: String): List<String> {
        var t = s.replace('İ', 'i').replace('ı', 'i').replace(Regex("[’‘`´]"), "'").lowercase(java.util.Locale.ROOT)
        t = t.replace("o'clock", "oclock").replace(Regex("\\bo clock\\b"), "oclock").replace(IS, "$1 is")
        t = t.replace(Regex("\\bcan't\\b|\\bcannot\\b"), "can not").replace(Regex("\\bwon't\\b"), "will not").replace(Regex("n't\\b"), " not")
        t = t.replace(Regex("'m\\b"), " am").replace(Regex("'re\\b"), " are").replace(Regex("'ve\\b"), " have").replace(Regex("'ll\\b"), " will").replace(Regex("'d\\b"), " would")
        t = t.replace("'", "").replace(Regex("\\bin ?sha ?allah\\b"), "inshallah")
        return t.split(Regex("[^\\p{L}\\p{Nd}]+")).filter { it.isNotEmpty() }.map { k -> k.toIntOrNull()?.let(SAYILAR::getOrNull) ?: k }
    }

    /** [DersKurali.Sonuc.harfler]: cevap en çok bir harf uzaktır. */
    fun denetle(cevap: String, dogrular: List<String>): DersKurali.Sonuc {
        val c = kelimeler(cevap)
        val sonuclar = dogrular.map { d ->
            val k = kelimeler(d)
            val dogru = c == k
            // Cevaptaki her kelime bir kez sayılır.
            val kalan = c.toMutableList()
            val l = d.split(' ').filter { it.isNotEmpty() }.map { g -> g to (dogru || kelimeler(g).all(kalan::remove)) }
            DersKurali.Sonuc(dogru, dogru || uzaklik(c.joinToString(" "), k.joinToString(" ")) <= 1, l)
        }
        return sonuclar.firstOrNull { it.dogru } ?: sonuclar.firstOrNull { it.harfler } ?: sonuclar.maxBy { s -> s.kelimeler.count { it.second } }
    }

    private fun uzaklik(a: String, b: String): Int {
        var once = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val s = IntArray(b.length + 1)
            s[0] = i
            for (j in 1..b.length) s[j] = minOf(once[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1, once[j] + 1, s[j - 1] + 1)
            once = s
        }
        return once[b.length]
    }
}
