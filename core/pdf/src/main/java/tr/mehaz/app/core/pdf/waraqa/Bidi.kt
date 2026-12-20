package tr.mehaz.app.core.pdf.waraqa

/**
 * Görsel (soldan sağa okunan) CTC çıktısını mantıksal Unicode sırasına çevirir. waraqa-rs `bidi.rs`'in (Apache-2.0)
 * Kotlin uyarlamasıdır: üç aday üretilir (adacıklar, ters koşular, rakamlar ayrı adacıklar); adaylardan Unicode BiDi
 * kurallarıyla görsele çevrildiğinde girdiyi birebir veren seçilir.
 */
internal object Bidi {

    private enum class S { L, R, AL, EN, AN, ES, ET, CS, NSM, BN, B, SS, WS, ON }

    private val PARANTEZ = listOf('(' to ')', '[' to ']', '{' to '}')
    private val AYNA = listOf('(' to ')', '[' to ']', '{' to '}', '<' to '>', '«' to '»', '‹' to '›')

    private fun ayna(c: Int): Int {
        for ((a, b) in AYNA) {
            if (c == a.code) return b.code
            if (c == b.code) return a.code
        }
        return c
    }

    private fun kapanisi(c: Int): Int? = PARANTEZ.firstOrNull { it.first.code == c }?.second?.code
    private fun kapanisMi(c: Int) = PARANTEZ.any { it.second.code == c }
    private fun arapNoktalama(c: Int) = c == '،'.code || c == '؛'.code || c == '؟'.code || c == '«'.code || c == '»'.code

    private fun sinif(c: Int): S = when (Character.getDirectionality(c)) {
        Character.DIRECTIONALITY_LEFT_TO_RIGHT -> S.L
        Character.DIRECTIONALITY_RIGHT_TO_LEFT -> S.R
        Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> S.AL
        Character.DIRECTIONALITY_EUROPEAN_NUMBER -> S.EN
        Character.DIRECTIONALITY_ARABIC_NUMBER -> S.AN
        Character.DIRECTIONALITY_EUROPEAN_NUMBER_SEPARATOR -> S.ES
        Character.DIRECTIONALITY_EUROPEAN_NUMBER_TERMINATOR -> S.ET
        Character.DIRECTIONALITY_COMMON_NUMBER_SEPARATOR -> S.CS
        Character.DIRECTIONALITY_NONSPACING_MARK -> S.NSM
        Character.DIRECTIONALITY_BOUNDARY_NEUTRAL -> S.BN
        Character.DIRECTIONALITY_PARAGRAPH_SEPARATOR -> S.B
        Character.DIRECTIONALITY_SEGMENT_SEPARATOR -> S.SS
        Character.DIRECTIONALITY_WHITESPACE -> S.WS
        else -> S.ON
    }

    private fun guclu(k: S): S? = when (k) {
        S.R, S.EN, S.AN -> S.R
        S.L -> S.L
        else -> null
    }

    private fun gucluHali(k: S): S = if (k == S.R || k == S.EN || k == S.AN) S.R else k

    private fun <T> kosular(l: List<T>, p: (T) -> Boolean): List<IntRange> {
        val out = ArrayList<IntRange>()
        var bas = -1
        for (k in l.indices) {
            if (p(l[k])) { if (bas < 0) bas = k } else if (bas >= 0) { out += bas until k; bas = -1 }
        }
        if (bas >= 0) out += bas until l.size
        return out
    }

    private fun kodlar(s: String): IntArray = s.codePoints().toArray()
    private fun yazi(c: List<Int>): String = buildString { c.forEach { appendCodePoint(it) } }

    fun mantiksal(gorsel: String): String {
        if (!rtlVar(gorsel)) return gorsel
        val adaylar = listOf(adaciklar(gorsel, true), tersKosular(gorsel), adaciklar(gorsel, false))
        for (taban in intArrayOf(1, 0)) for (a in adaylar) if (gorseleCevir(a, taban) == gorsel) return a
        return adaylar[0]
    }

    private fun gorseleCevir(metin: String, taban: Int): String {
        val c = kodlar(metin)
        val d = duzeyler(c, taban)
        return yazi(gorselSira(d).map { i -> if (d[i] % 2 == 1) ayna(c[i]) else c[i] })
    }

    private fun parantezCiftleri(c: List<Int>, t: List<S>): List<Pair<Int, Int>> {
        val yigin = ArrayList<Pair<Int, Int>>()
        val ciftler = ArrayList<Pair<Int, Int>>()
        for (k in c.indices) {
            if (t[k] != S.ON) continue
            val kap = kapanisi(c[k])
            if (kap != null) {
                if (yigin.size < 63) yigin += kap to k
            } else if (kapanisMi(c[k])) {
                for (d in yigin.indices.reversed()) {
                    if (yigin[d].first == c[k]) {
                        ciftler += yigin[d].second to k
                        while (yigin.size > d) yigin.removeAt(yigin.size - 1)
                        break
                    }
                }
            }
        }
        return ciftler.sortedWith(compareBy({ it.first }, { it.second }))
    }

    private fun duzeyler(c: IntArray, taban: Int): IntArray {
        val n = c.size
        val turler = c.map { sinif(it) }
        val gercek = (0 until n).filter { turler[it] != S.BN }
        val t = gercek.map { turler[it] }.toMutableList()
        val sos = if (taban % 2 == 1) S.R else S.L
        val gomme = sos
        for (k in t.indices) if (t[k] == S.NSM) t[k] = if (k > 0) t[k - 1] else sos
        var son = sos
        for (k in t.indices) {
            if (t[k] == S.R || t[k] == S.L || t[k] == S.AL) son = t[k] else if (t[k] == S.EN && son == S.AL) t[k] = S.AN
        }
        for (k in t.indices) if (t[k] == S.AL) t[k] = S.R
        if (t.size >= 3) for (k in 1 until t.size - 1) {
            if (t[k] == S.ES && t[k - 1] == S.EN && t[k + 1] == S.EN) t[k] = S.EN
            else if (t[k] == S.CS && t[k - 1] == t[k + 1] && (t[k - 1] == S.EN || t[k - 1] == S.AN)) t[k] = t[k - 1]
        }
        for (r in kosular(t) { it == S.ET }) {
            if ((r.first > 0 && t[r.first - 1] == S.EN) || (r.last + 1 < t.size && t[r.last + 1] == S.EN)) for (k in r) t[k] = S.EN
        }
        for (k in t.indices) if (t[k] == S.ES || t[k] == S.ET || t[k] == S.CS) t[k] = S.ON
        son = sos
        for (k in t.indices) {
            if (t[k] == S.R || t[k] == S.L) son = t[k] else if (t[k] == S.EN && son == S.L) t[k] = S.L
        }
        val gercekKod = gercek.map { c[it] }
        for ((ac, kap) in parantezCiftleri(gercekKod, t)) {
            var l = false
            var r = false
            for (k in ac + 1 until kap) when (guclu(t[k])) { S.L -> l = true; S.R -> r = true; else -> {} }
            if (!l && !r) continue
            val ic = (gomme == S.L && l) || (gomme == S.R && r)
            val yon = if (ic) gomme else (ac - 1 downTo 0).firstNotNullOfOrNull { guclu(t[it]) } ?: sos
            t[ac] = yon
            t[kap] = yon
        }
        for (r in kosular(t) { it == S.B || it == S.SS || it == S.WS || it == S.ON }) {
            val once = if (r.first > 0) gucluHali(t[r.first - 1]) else sos
            val sonra = if (r.last + 1 < t.size) gucluHali(t[r.last + 1]) else sos
            val dolgu = if (once == sonra) once else gomme
            for (k in r) t[k] = dolgu
        }
        val d = IntArray(n) { taban }
        for ((j, i) in gercek.withIndex()) {
            val x = t[j]
            d[i] = if (taban % 2 == 0) taban + when (x) { S.R -> 1; S.AN, S.EN -> 2; else -> 0 }
            else taban + (if (x == S.L || x == S.EN || x == S.AN) 1 else 0)
        }
        for (i in 0 until n) if (turler[i] == S.BN) d[i] = if (i > 0) d[i - 1] else if (i + 1 < n) d[i + 1] else taban
        var i = n
        while (i > 0 && (turler[i - 1] == S.WS || turler[i - 1] == S.BN)) { i--; d[i] = taban }
        return d
    }

    private fun gorselSira(d: IntArray): List<Int> {
        val sira = d.indices.toMutableList()
        val enAzTek = d.filter { it % 2 == 1 }.minOrNull() ?: return sira
        val enCok = d.maxOrNull() ?: 0
        for (duzey in enCok downTo enAzTek) {
            for (r in kosular(sira) { d[it] >= duzey }) sira.subList(r.first, r.last + 1).reverse()
        }
        return sira
    }

    private fun rtlVar(s: String): Boolean {
        val c = kodlar(s)
        if (c.any { val k = sinif(it); k == S.R || k == S.AL }) return true
        if (c.any { sinif(it) == S.L }) return false
        return c.any { sinif(it) == S.AN || arapNoktalama(it) }
    }

    private fun tersKosular(gorsel: String): String {
        val ters = kodlar(gorsel).reversed().map { ayna(it) }
        val d = duzeyler(ters.toIntArray(), 1)
        val out = ArrayList<Int>(ters.size)
        var imlec = 0
        for (r in kosular(d.toList()) { it % 2 == 0 }) {
            out.addAll(ters.subList(imlec, r.first))
            for (k in r.reversed()) out += ayna(ters[k])
            imlec = r.last + 1
        }
        out.addAll(ters.subList(imlec, ters.size))
        return yazi(out)
    }

    private enum class Ada { LTR, RTL, RAKAM, NOTR }

    private fun acikParantez(c: List<Int>): Int {
        var b = 0
        for (x in c) if (kapanisi(x) != null) b++ else if (kapanisMi(x)) b--
        return b
    }

    private fun adaciklar(gorsel: String, rakamBirlesir: Boolean): String {
        val c = kodlar(gorsel).toList()
        val tur = c.map {
            when (sinif(it)) {
                S.L -> Ada.LTR
                S.EN, S.AN -> if (rakamBirlesir) Ada.LTR else Ada.RAKAM
                S.R, S.AL -> Ada.RTL
                else -> Ada.NOTR
            }
        }
        val parcalar = ArrayList<String>()
        var i = 0
        while (i < c.size) {
            if (tur[i] == Ada.LTR || tur[i] == Ada.RAKAM) {
                val k = tur[i]
                var j = i
                var son = i
                while (j < c.size && tur[j] != Ada.RTL && !((tur[j] == Ada.LTR || tur[j] == Ada.RAKAM) && tur[j] != k)) {
                    if (tur[j] == k) son = j
                    j++
                }
                while (son + 1 < c.size && kapanisMi(c[son + 1]) && acikParantez(c.subList(i, son + 1)) > 0) son++
                parcalar += yazi(c.subList(i, son + 1))
                i = son + 1
            } else {
                parcalar += yazi(listOf(ayna(c[i])))
                i++
            }
        }
        return parcalar.reversed().joinToString("")
    }
}
