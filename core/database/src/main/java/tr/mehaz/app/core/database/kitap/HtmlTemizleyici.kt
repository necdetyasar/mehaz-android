package tr.mehaz.app.core.database.kitap

/**
 * Kitap HTML'inin güvenlik temizliği (KITAP_BICIMI.md, "Güvenlik temizliği"; H ve F blokları).
 *
 * İzin listesi yaklaşımı: girdi ayrıştırılır, yalnız izinli etiket ve nitelikler yeniden yazılır.
 * - İzinsiz etiket: etiketi atılır, içindeki yazı kalır (yazı ve vurgu konumları değişmesin diye).
 *   Ancak script, style ve benzeri "içi yürütülebilir/yazı olmayan" etiketler içerikleriyle silinir.
 * - Yorum, DOCTYPE, CDATA, işlem talimatı silinir.
 * - Yazı aynen kalır; yalnız tek başına `&`, `<`, `>` kaçışlı yazılır (tarayıcıda görünen yazı aynıdır).
 * - Nitelik değerleri çözülür, denetlenir, kaçışlı ve çift tırnakla yeniden yazılır.
 * - Okuyucunun kendi öğe kimlikleri ([OKUYUCU_KIMLIKLERI]) kitap içinde kullanılamaz; bu kimlikler atılır
 *   (aynı kimlik okuyucunun panellerini bozardı).
 */
object HtmlTemizleyici {

    val IZINLI_ETIKETLER = setOf(
        "div", "p", "span", "i", "b", "em", "strong", "u", "s", "sub", "sup", "br", "blockquote", "aside",
        "h1", "h2", "h3", "h4", "h5", "ul", "ol", "li", "a", "details", "summary", "table", "tbody", "tr",
        "td", "th", "mark", "img",
    )

    val IZINLI_NITELIKLER = setOf(
        "class", "id", "dir", "lang", "role", "tabindex", "aria-hidden", "aria-label", "data-n", "data-hz",
        "data-t", "data-mk", "width", "alt", "style", "href", "src",
    )

    /** İçeriğiyle birlikte silinen etiketler (yazı değil, kod veya gömülü içerik). */
    private val ICERIGIYLE_SILINEN = setOf(
        "script", "style", "template", "noscript", "iframe", "object", "embed", "svg", "math", "textarea",
        "title", "xmp", "noembed", "noframes", "select", "head", "frameset", "applet", "audio", "video",
        "canvas", "plaintext",
    )

    /** İçeriği ham yazı olan etiketler: kapanışına kadar etiket aranmaz. */
    private val HAM_ICERIKLI = setOf("script", "style", "textarea", "title", "xmp", "iframe", "noembed", "noframes", "noscript", "plaintext")

    private val BOS_ETIKETLER = setOf("br", "img")

    /** Okuyucu sayfasındaki (index.html ve reader.js) öğe kimlikleri; kitap içeriğinde kullanılamaz. */
    val OKUYUCU_KIMLIKLERI = setOf(
        "app", "v-reader", "rTop", "back", "rTitle", "rsearch", "tocb", "trk", "hToc", "bmb", "aab", "rScroll", "page", "pill",
        "pm2", "pc", "pm", "rBot", "prv", "slider", "pn", "nxt", "selbar", "bd", "sheet", "toast",
        "say", "sPrv", "sPly", "sNxt", "sKap", "lis", "iki", "ayni",
        "pp", "pn2", "hDevam", "hBas", "bf", "bq", "bl", "bmore", "gp", "gpb", "hd", "tf", "tl", "tced", "tcun", "dflt", "rst", "hn", "hq", "hs", "hsv",
    )

    private val STIL = Regex("""^\s*--lv\s*:\s*(-?\d{1,3}(?:\.\d{1,3})?)\s*;?\s*$""")
    private val VERI_RESMI = Regex("""^data:image/(png|jpeg|gif|webp);base64,[A-Za-z0-9+/=\s]+$""")
    private val ADLI_VARLIK = Regex("""^&[a-zA-Z][a-zA-Z0-9]{1,31};""")
    private val CAPA = Regex("""^#[A-Za-z0-9_.:-]{0,128}$""")

    data class Sonuc(val html: String, val silinenEtiket: Int, val silinenNitelik: Int)

    fun temizle(girdi: String): String = temizleRaporlu(girdi).html

    fun temizleRaporlu(girdi: String): Sonuc {
        val c = Cozumleyici(girdi)
        c.calis()
        return Sonuc(c.cikti.toString(), c.silinenEtiket, c.silinenNitelik)
    }

    private class Cozumleyici(val s: String) {
        val cikti = StringBuilder(s.length)
        var i = 0
        var silinenEtiket = 0
        var silinenNitelik = 0

        fun calis() {
            while (i < s.length) {
                val ch = s[i]
                if (ch == '<') etiketVeyaYazi() else yazi()
            }
        }

        /** Etiket dışındaki yazı: `<`'a kadar. */
        private fun yazi() {
            val bas = i
            while (i < s.length && s[i] != '<') i++
            yaziYaz(s, bas, i)
        }

        private fun yaziYaz(k: String, bas: Int, son: Int) {
            var j = bas
            while (j < son) {
                when (val ch = k[j]) {
                    // '&' olduğu gibi kalır: tarayıcı aynı yazıyı gösterir (vurgu konumları kaymaz);
                    // karakter varlığı etiket oluşturamaz.
                    '<' -> cikti.append("&lt;")
                    '>' -> cikti.append("&gt;")
                    else -> cikti.append(ch)
                }
                j++
            }
        }

        private fun etiketVeyaYazi() {
            // s[i] == '<'
            if (s.startsWith("<!--", i)) {
                val son = s.indexOf("-->", i + 4)
                i = if (son < 0) s.length else son + 3
                return
            }
            val sonraki = s.getOrNull(i + 1)
            if (sonraki == '!' || sonraki == '?') {
                // DOCTYPE, CDATA, işlem talimatı: '>'e kadar sil
                val son = s.indexOf('>', i + 2)
                i = if (son < 0) s.length else son + 1
                silinenEtiket++
                return
            }
            val kapanis = sonraki == '/'
            val adBas = if (kapanis) i + 2 else i + 1
            if (adBas >= s.length || !s[adBas].isAsciiLetter()) {
                // "<" bir etiket başlatmıyor: yazıdır
                cikti.append("&lt;")
                i++
                return
            }
            var j = adBas
            while (j < s.length && !s[j].isWhitespace() && s[j] != '/' && s[j] != '>') j++
            val ad = s.substring(adBas, j).lowercase()
            i = j
            val nitelikler = nitelikleriOku()
            // '>' ya da '/>' tüketilir
            var kendiKapanan = false
            if (s.startsWith("/>", i)) {
                kendiKapanan = true
                i += 2
            } else if (i < s.length && s[i] == '>') {
                i++
            }

            if (kapanis) {
                if (ad in IZINLI_ETIKETLER && ad !in BOS_ETIKETLER) cikti.append("</").append(ad).append('>')
                else silinenEtiket++
                return
            }
            if (ad in ICERIGIYLE_SILINEN) {
                silinenEtiket++
                if (!kendiKapanan || ad in HAM_ICERIKLI) icerigiAtla(ad)
                return
            }
            if (ad !in IZINLI_ETIKETLER) {
                silinenEtiket++
                silinenNitelik += nitelikler.size
                return
            }
            cikti.append('<').append(ad)
            for ((n, v) in nitelikler) {
                val temiz = niteligiDenetle(ad, n, v)
                if (temiz == null) {
                    silinenNitelik++
                    continue
                }
                cikti.append(' ').append(n)
                if (temiz.isNotEmpty() || v != null) {
                    cikti.append("=\"")
                    degerYaz(temiz)
                    cikti.append('"')
                }
            }
            cikti.append('>')
        }

        /** Silinen etiketin kapanışına kadar her şeyi atlar (iç içe aynı ad sayılır, ham içerikte sayılmaz). */
        private fun icerigiAtla(ad: String) {
            val ham = ad in HAM_ICERIKLI
            var derinlik = 1
            while (i < s.length) {
                val lt = s.indexOf('<', i)
                if (lt < 0) {
                    i = s.length
                    return
                }
                i = lt
                if (s.regionMatches(lt, "</$ad", 0, ad.length + 2, ignoreCase = true) && adSonu(lt + 2 + ad.length)) {
                    derinlik--
                    val gt = s.indexOf('>', lt)
                    i = if (gt < 0) s.length else gt + 1
                    if (derinlik == 0) return
                } else if (!ham && s.regionMatches(lt, "<$ad", 0, ad.length + 1, ignoreCase = true) && adSonu(lt + 1 + ad.length)) {
                    derinlik++
                    i = lt + 1
                } else {
                    i = lt + 1
                }
            }
        }

        private fun adSonu(k: Int) = k >= s.length || s[k].isWhitespace() || s[k] == '>' || s[k] == '/'

        private fun nitelikleriOku(): List<Pair<String, String?>> {
            val liste = ArrayList<Pair<String, String?>>()
            while (true) {
                while (i < s.length && (s[i].isWhitespace() || (s[i] == '/' && !s.startsWith("/>", i)))) i++
                if (i >= s.length || s[i] == '>' || s.startsWith("/>", i)) return liste
                val bas = i
                while (i < s.length && !s[i].isWhitespace() && s[i] != '=' && s[i] != '>' && !s.startsWith("/>", i)) i++
                val ad = s.substring(bas, i).lowercase()
                while (i < s.length && s[i].isWhitespace()) i++
                var deger: String? = null
                if (i < s.length && s[i] == '=') {
                    i++
                    while (i < s.length && s[i].isWhitespace()) i++
                    if (i < s.length && (s[i] == '"' || s[i] == '\'')) {
                        val q = s[i]
                        val son = s.indexOf(q, i + 1)
                        deger = if (son < 0) s.substring(i + 1) else s.substring(i + 1, son)
                        i = if (son < 0) s.length else son + 1
                    } else {
                        val vb = i
                        while (i < s.length && !s[i].isWhitespace() && s[i] != '>') i++
                        deger = s.substring(vb, i)
                    }
                }
                if (ad.isNotEmpty() && liste.none { it.first == ad }) liste += ad to deger?.let(::cozumle)
            }
        }

        /** İzinliyse temiz değeri, değilse null döndürür. */
        private fun niteligiDenetle(etiket: String, ad: String, deger: String?): String? {
            if (ad !in IZINLI_NITELIKLER) return null
            val v = deger ?: ""
            return when (ad) {
                "style" -> STIL.find(v)?.let { "--lv:${it.groupValues[1]}" }
                "href" -> if (etiket == "a" && CAPA.matches(v) && v.drop(1) !in OKUYUCU_KIMLIKLERI) v else null
                "src" -> if (etiket == "img" && VERI_RESMI.matches(v)) v.filterNot { it.isWhitespace() } else null
                "id" -> if (v.isNotEmpty() && v !in OKUYUCU_KIMLIKLERI) v else null
                else -> v
            }
        }

        private fun degerYaz(v: String) {
            for ((k, ch) in v.withIndex()) {
                when (ch) {
                    // Çözülemeyen adlı varlık (ör. &eacute;) olduğu gibi kalır; iki kez kaçışlanmaz.
                    '&' -> if (ADLI_VARLIK.containsMatchIn(v.substring(k, minOf(v.length, k + 34)))) cikti.append('&') else cikti.append("&amp;")
                    '"' -> cikti.append("&quot;")
                    '<' -> cikti.append("&lt;")
                    '>' -> cikti.append("&gt;")
                    else -> cikti.append(ch)
                }
            }
        }
    }

    private fun Char.isAsciiLetter() = this in 'a'..'z' || this in 'A'..'Z'

    private val ADLI = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "colon" to ":", "tab" to "\t", "newline" to "\n")

    /** Nitelik değerindeki karakter varlıklarını çözer (denetimden önce; ör. `&#106;avascript:`). */
    internal fun cozumle(v: String): String {
        if ('&' !in v) return v
        val sb = StringBuilder(v.length)
        var j = 0
        while (j < v.length) {
            if (v[j] == '&') {
                val m = Regex("""^&(#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z][a-zA-Z0-9]{1,31});?""").find(v.substring(j, minOf(v.length, j + 40)))
                if (m != null) {
                    val g = m.groupValues[1]
                    val kod = when {
                        g.startsWith("#x") || g.startsWith("#X") -> g.substring(2).toIntOrNull(16)
                        g.startsWith("#") -> g.substring(1).toIntOrNull()
                        else -> null
                    }
                    val metin = when {
                        kod != null && kod in 1..0x10FFFF && kod !in 0xD800..0xDFFF -> String(Character.toChars(kod))
                        kod != null -> "�"
                        else -> ADLI[g.lowercase()]
                    }
                    if (metin != null) {
                        sb.append(metin)
                        j += m.value.length
                        continue
                    }
                }
            }
            sb.append(v[j])
            j++
        }
        return sb.toString()
    }
}
