package tr.mehaz.app.ses

/**
 * Kitabın sesli okunacak metni (3.6.0, K93). Türkçe okunur; Arapça ibare ve ayet atlanır (Kur'an metni sentetik sesle
 * okunmaz). Dinî kısaltmalar açılır: "Hz." cümleyi bölmez, "(s.a.v.)" harf harf okunmaz.
 */
object KitapMetni {
    private const val SAV = "sallallahu aleyhi ve sellem"
    /** Kısaltmanın ardı: cümle bitiyorsa nokta kalır. */
    private const val SON = "(?=\\s+\\p{Lu}|\\s*$)"

    private val ACILIM: List<Pair<Regex, String>> = listOf(
        "\\(\\s*s\\.?\\s?a\\.?\\s?[vs]\\.?\\s*\\)" to " $SAV ",
        "\\bs\\.\\s?a\\.\\s?[vs]\\." to SAV,
        "\\(\\s*a\\.?\\s?s\\.?\\s*\\)" to " aleyhisselam ",
        "\\(\\s*r\\.?\\s?anhüma\\.?\\s*\\)" to " radıyallahu anhüma ",
        "\\(\\s*r\\.?\\s?anh[aâ]\\.?\\s*\\)" to " radıyallahu anha ",
        "\\(\\s*r\\.?\\s?a\\.?\\s*\\)" to " radıyallahu anh ",
        "\\(\\s*r\\.?\\s?aleyh\\.?\\s*\\)|\\(\\s*rh\\.?\\s?a\\.?\\s*\\)" to " rahmetullahi aleyh ",
        "\\(\\s*c\\.?\\s?c\\.?\\s*\\)" to " celle celalühü ",
        "\\bHz\\." to "Hazreti",
        "\\b[Bb]kz?\\." to "bakınız",
        "\\bvb\\.$SON" to "ve benzeri.", "\\bvb\\." to "ve benzeri",
        "\\bvs\\.$SON" to "vesaire.", "\\bvs\\." to "vesaire",
        "\\bDr\\." to "Doktor", "\\bProf\\." to "Profesör",
        "\\bs\\.\\s?(?=\\d)" to "sayfa ", "\\bc\\.\\s?(?=\\d)" to "cilt ", "\\bmd\\.\\s?(?=\\d)" to "madde ",
    ).map { (k, a) -> Regex(k) to a }

    /** Satır sonunda bölünmüş kelime: "ki- tap". Madde harfi ("a- Farz") bölünmüş sayılmaz. */
    private val BOLUNMUS = Regex("(?<=\\p{L}{2})- (?=\\p{Ll}{2})")
    private val ISARET_YIGINI = Regex("[,;:](?=\\s*[,;:.!?])")

    /** Bir paragrafın okunacak cümleleri; okunacak Türkçe yoksa boş. */
    fun cumleler(ham: String): List<String> {
        var t = ham.replace("\u00AD", "").replace('\uFD3E', ' ').replace('\uFD3F', ' ').replace(BOLUNMUS, "")
        for ((k, a) in ACILIM) t = t.replace(k, a)
        return SesMetni.bol(t).mapNotNull { c ->
            val s = SesMetni.sade(c).replace(ISARET_YIGINI, "").trim(' ', ',', ';', ':', '-', '–', '—')
            // Arapça cümlenin arasında kalan tek tük harf ya da yalnız sayı okunmaz.
            s.takeIf { harf(it) >= 2 && !(kelime(it) < 3 && SesMetni.arapcaHarf(c) > harf(it)) }
        }
    }

    private fun harf(s: String) = s.count { it.isLetter() }
    private fun kelime(s: String) = s.split(' ').count { k -> k.count { it.isLetter() } > 1 }
}
