package tr.mehaz.app.ses

import tr.mehaz.app.mim.KonusKurallari

/** Sesle ilgili saf metin kuralları (3.4.0, K90). */
object SesMetni {
    /** Tanınan konuşmanın kutuya girişi: ilk harf büyür, öndeki yazıyla arasına boşluk girer. */
    fun birlestir(once: String, soz: String): String {
        val s = soz.trim()
        if (s.isEmpty()) return once
        val o = once.trimEnd()
        return if (o.isEmpty()) s.replaceFirstChar { it.titlecase(TR) } else "$o $s"
    }

    /** Harekeler yazı sınıfında Arap harfi sayılmaz, ayrıca bakılır. */
    private fun arapca(c: Char) = c in '\u0600'..'\u06FF' || Character.UnicodeScript.of(c.code) == Character.UnicodeScript.ARABIC
    private fun okunur(s: String) = s.any { it.isLetterOrDigit() }

    /**
     * Sesli okunacak metin: işaretler ve emoji atılır. Mim'in Türkçe cevabında Arapça okunmaz; ayet sentetik sesle
     * okunmasın diye Arapça yalnız dersin kendi örneklerinde, ayrıca okunur.
     */
    fun sade(metin: String): String = buildString {
        for (c in metin) when {
            arapca(c) || Character.isSurrogate(c) -> {}
            c in "•*#_`~|<>[]{}\"“”«»()" -> append(' ')
            c == '…' -> append('.')
            else -> append(c)
        }
    }.replace(Regex("[ \\t]+"), " ").replace(Regex(" +([.,!?;:])"), "$1").trim()

    /**
     * Akan metinde [verilen]'den sonraki bitmiş cümleler ve yeni yer. Son cümle [bitti] olmadan verilmez; nokta sayı
     * arasındaysa ("17.30", "3. gün") cümle bitmez. Çok uzun cümle virgülden bölünür: ilk ses geç kalmasın.
     */
    fun cumleler(metin: String, verilen: Int, bitti: Boolean): Pair<List<String>, Int> {
        val l = ArrayList<String>()
        return l to bol(metin, verilen, bitti) { ham -> sade(ham).takeIf(::okunur)?.let { l += it } }
    }

    /** Bütün metnin cümleleri, olduğu gibi. */
    fun bol(metin: String): List<String> = ArrayList<String>().also { l -> bol(metin, 0, true) { l += it } }

    fun arapcaHarf(s: String): Int = s.count { arapca(it) && it.isLetter() }

    private inline fun bol(metin: String, verilen: Int, bitti: Boolean, ekle: (String) -> Unit): Int {
        var bas = verilen.coerceAtMost(metin.length)
        var i = bas
        while (i < metin.length) {
            val c = metin[i]
            val son = when {
                c == '\n' -> true
                c in "!?…" -> i + 1 < metin.length && metin[i + 1].isWhitespace()
                c == '.' -> i + 1 < metin.length && metin[i + 1].isWhitespace() && !(i > 0 && metin[i - 1].isDigit() && metin.drop(i + 1).firstOrNull { !it.isWhitespace() }?.isUpperCase() != true)
                c in ",;:" -> i - bas > UZUN && i + 1 < metin.length && metin[i + 1].isWhitespace()
                else -> false
            }
            if (son) { ekle(metin.substring(bas, i + 1)); bas = i + 1 }
            i++
        }
        if (bitti && bas < metin.length) { ekle(metin.substring(bas)); bas = metin.length }
        return bas
    }

    private const val UZUN = 140
    private val TR = java.util.Locale.forLanguageTag("tr")

    /** Sesli konuşmada "tamam", "dur", "kapat" gibi tek söz konuşmayı bitirir. */
    fun bitirMi(soz: String): Boolean = KonusKurallari.sade(soz).trim('.', '!', ',', ' ') in setOf("kapat", "konusmayi kapat", "konusmayi bitir", "gorusuruz", "hosca kal", "hoscakal")
}
