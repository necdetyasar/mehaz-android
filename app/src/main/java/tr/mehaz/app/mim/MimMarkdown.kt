package tr.mehaz.app.mim

/**
 * Modelin cevabındaki sade Markdown'ı satırlara ayırır (1.14.2): başlık (#), madde (- * •), numaralı madde (1.),
 * alıntı (>) ve satır içi **kalın**, *italik*, `kod`. Kapanmamış işaret düz yazı kalır (yazılırken de bozulmaz).
 * Compose'dan bağımsızdır; ekrana çizim MimScreen'dedir. HTML, bağlantı ve görsel desteklenmez (gösterilmez değil:
 * düz yazı olarak kalır).
 */
object MimMarkdown {
    enum class Tur { PARAGRAF, BASLIK, MADDE, NUMARA, BOS }

    data class Parca(val metin: String, val kalin: Boolean = false, val italik: Boolean = false, val kod: Boolean = false)

    /** [duzey]: başlıkta 1–3; [isaret]: numaralı maddede "1." gibi. */
    data class Satir(val tur: Tur, val parcalar: List<Parca>, val duzey: Int = 0, val isaret: String = "")

    private val BASLIK = Regex("^(#{1,6})\\s+(.*)$")
    private val MADDE = Regex("^(\\s*)[-*•+]\\s+(.*)$")
    private val NUMARA = Regex("^(\\s*)(\\d{1,3})[.)]\\s+(.*)$")
    private val ALINTI = Regex("^>\\s?(.*)$")
    private val CIZGI = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")

    fun coz(metin: String): List<Satir> {
        val l = ArrayList<Satir>()
        for (ham in metin.replace("\r\n", "\n").split('\n')) {
            val s = ham.trimEnd()
            when {
                s.isBlank() -> if (l.isNotEmpty() && l.last().tur != Tur.BOS) l += Satir(Tur.BOS, emptyList())
                CIZGI.matches(s) -> if (l.isNotEmpty() && l.last().tur != Tur.BOS) l += Satir(Tur.BOS, emptyList())
                else -> {
                    BASLIK.matchEntire(s)?.let { m ->
                        l += Satir(Tur.BASLIK, satirIci(m.groupValues[2].trimEnd('#', ' ')), duzey = m.groupValues[1].length.coerceAtMost(3))
                        return@let
                    } ?: MADDE.matchEntire(s)?.let { m ->
                        l += Satir(Tur.MADDE, satirIci(m.groupValues[2]), duzey = if (m.groupValues[1].length >= 2) 1 else 0)
                    } ?: NUMARA.matchEntire(s)?.let { m ->
                        l += Satir(Tur.NUMARA, satirIci(m.groupValues[3]), duzey = if (m.groupValues[1].length >= 2) 1 else 0, isaret = m.groupValues[2] + ".")
                    } ?: ALINTI.matchEntire(s)?.let { m ->
                        // Model metni kaynak sayılmaz: "> " alıntı biçimi verilmez, düz paragraf olur (denetim 1.14.2).
                        l += Satir(Tur.PARAGRAF, satirIci(m.groupValues[1].trim()))
                    } ?: run { l += Satir(Tur.PARAGRAF, satirIci(s.trim())) }
                }
            }
        }
        while (l.isNotEmpty() && l.last().tur == Tur.BOS) l.removeAt(l.lastIndex)
        return l
    }

    /** Satır içi işaretler. `kod` içinde başka işaret aranmaz. */
    fun satirIci(s: String): List<Parca> {
        val out = ArrayList<Parca>()
        val duz = StringBuilder()
        var kalin = false
        var italik = false
        fun bosalt() {
            if (duz.isNotEmpty()) {
                val son = out.lastOrNull()
                if (son != null && son.kalin == kalin && son.italik == italik && !son.kod) {
                    out[out.lastIndex] = son.copy(metin = son.metin + duz)
                } else {
                    out += Parca(duz.toString(), kalin, italik)
                }
                duz.setLength(0)
            }
        }
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '\\' && i + 1 < s.length && s[i + 1] in "*_`#\\" -> { duz.append(s[i + 1]); i += 2; continue }
                c == '`' -> {
                    val son = s.indexOf('`', i + 1)
                    if (son > i + 1) {
                        bosalt()
                        out += Parca(s.substring(i + 1, son), kalin, italik, kod = true)
                        i = son + 1
                        continue
                    }
                }
                (c == '*' || c == '_') && i + 1 < s.length && s[i + 1] == c -> {
                    val isaret = "$c$c"
                    if (kalin || s.indexOf(isaret, i + 2) > i + 2) {
                        bosalt()
                        kalin = !kalin
                        i += 2
                        continue
                    }
                }
                c == '*' || (c == '_' && (i == 0 || !s[i - 1].isLetterOrDigit())) || (c == '_' && italik) -> {
                    // Tek yıldız: açılışta ardından boşluk gelmemeli ve kapanışı bulunmalı ("2 * 3" çarpma kalır).
                    val acilis = !italik && i + 1 < s.length && !s[i + 1].isWhitespace() && kapanisVar(s, i + 1, c)
                    val kapanis = italik && i > 0 && !s[i - 1].isWhitespace()
                    if (acilis || kapanis) {
                        bosalt()
                        italik = !italik
                        i++
                        continue
                    }
                }
            }
            duz.append(c)
            i++
        }
        bosalt()
        return out
    }

    private fun kapanisVar(s: String, bas: Int, c: Char): Boolean {
        var j = bas
        while (j < s.length) {
            if (s[j] == c && !(j + 1 < s.length && s[j + 1] == c) && !s[j - 1].isWhitespace()) return true
            j++
        }
        return false
    }

    /**
     * Akmakta olan cevap: son satırda kapanmamış "**" henüz yazılmakta olan kalın parçanın başıdır; görünmesin
     * diye atılır (1.14.3, kullanıcı: "iki yıldız görünüyor"). Kayıtlı cevaba uygulanmaz.
     */
    fun akanMetin(metin: String): String {
        val bas = metin.lastIndexOf('\n') + 1
        val son = metin.substring(bas)
        val sayi = Regex("\\*\\*").findAll(son).count()
        var m = if (sayi % 2 == 1) metin.substring(0, bas) + son.substring(0, son.lastIndexOf("**")) + son.substring(son.lastIndexOf("**") + 2) else metin
        // Yarım gelen tek yıldız (yeni "**"in ilk yarısı) da beklesin.
        if (m.endsWith("*") && !m.endsWith("**") && !Regex("(^|\\n)\\s*\\*$").containsMatchIn(m)) m = m.dropLast(1)
        return m
    }

    /** İşaretsiz düz metin (kopyalama için): maddeler "• ", başlıklar yalın. */
    fun duzMetin(metin: String): String = coz(metin).joinToString("\n") { s ->
        val ic = s.parcalar.joinToString("") { it.metin }
        when (s.tur) {
            Tur.MADDE -> (if (s.duzey > 0) "    " else "") + "• " + ic
            Tur.NUMARA -> (if (s.duzey > 0) "    " else "") + s.isaret + " " + ic
            Tur.BOS -> ""
            else -> ic
        }
    }
}
