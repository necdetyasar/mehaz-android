package tr.mehaz.app.core.database.kitap

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.Normalizer

/**
 * Eklenen belgeden üretilen bir sayfa (2.4.0, K73). [bloklar] kitap biçimindeki blok dizisidir
 * (`["p", metin]`, `["h1".."h3", başlık]`, `["r", ""]`); [aranabilir] false ise sayfa aramaya girmez.
 */
data class BelgeSayfasi(
    val no: Int,
    val bloklar: List<List<String>>,
    val aranabilir: Boolean = true,
    val baslik: String? = null,
    /** 0 dijital metin; 1 sayfada OCR ile okunmuş, kontrol edilmemiş metin var (K75). */
    val ocr: Int = 0,
    /** OCR güveni (0–100); OCR yoksa null. */
    val ocrGuven: Int? = null,
)

/** Dönüştürülmüş belge: sayfalar ve içindekiler. */
data class BelgeIcerigi(val sayfalar: List<BelgeSayfasi>, val icindekiler: List<IcindekilerSatiri>) {
    /** Markdown'daki ilk 1. düzey başlık ya da null (künye tahmini için). */
    var ilkBaslik: String? = null
        internal set
}

/**
 * TXT, Markdown ve PDF metnini kitap biçimine çevirir (K73, BELGE_ISLEME.md "Ortak hat").
 * Metne bir şey eklemez, uydurmaz: yalnız satırları paragraflara, paragrafları sayfalara böler;
 * PDF'te her sayfada tekrar eden üst/alt bilgiyi ve sayfa numarası satırlarını ayıklar.
 * Android'e bağlı değildir; PDF metni uygulama katmanında (PdfRenderer) okunur, buraya düz metin gelir.
 */
object BelgeMetni {

    /** TXT/MD'de bir sayfanın hedef uzunluğu (karakter); paragraf bölünmez, sayfa bunu biraz aşabilir. */
    const val HEDEF_SAYFA = 2500
    /** Tek paragraf bundan uzunsa cümle sonundan bölünür. */
    const val EN_UZUN_PARAGRAF = 4000
    /**
     * Metni olmayan PDF sayfasındaki not. Kitap metni değil, uygulamanın notudur: künye bloğu ("M") olarak yazılır;
     * okuyucuda künye biçiminde görünür, aramaya, vurguya ve alıntıya girmez; sayfa da aramaya girmez.
     */
    const val BOS_SAYFA_NOTU = "Bu PDF sayfasında okunabilir metin bulunamadı (resim, süsleme ya da boş sayfa olabilir). Özgün sayfayı açıp görebilirsin."
    /** Metin dosyasında sayfa ayracı (\f) ile oluşmuş boş sayfanın notu. */
    const val BOS_METIN_SAYFASI = "Bu sayfa özgün dosyada boş."

    /** Uygulamanın notu olan sayfa (aramaya girmez). */
    internal fun notSayfasi(no: Int, not: String) = BelgeSayfasi(no, listOf(listOf("M", not)), aranabilir = false)

    // ---------------------------------------------------------------- karakter kodlaması

    data class CozulmusMetin(val metin: String, val kodlama: String)

    /**
     * Dosya baytlarını metne çevirir: BOM varsa ona göre (UTF-8, UTF-16); yoksa önce katı UTF-8,
     * olmazsa Türkçe Windows kodlaması (windows-1254). Boş bayt (NUL) yoğunsa UTF-16 sayılır.
     */
    fun coz(bayt: ByteArray): CozulmusMetin {
        if (bayt.size >= 3 && bayt[0] == 0xEF.toByte() && bayt[1] == 0xBB.toByte() && bayt[2] == 0xBF.toByte()) {
            return CozulmusMetin(String(bayt, 3, bayt.size - 3, Charsets.UTF_8), "UTF-8")
        }
        if (bayt.size >= 2 && bayt[0] == 0xFF.toByte() && bayt[1] == 0xFE.toByte()) {
            return CozulmusMetin(String(bayt, 2, bayt.size - 2, Charsets.UTF_16LE), "UTF-16")
        }
        if (bayt.size >= 2 && bayt[0] == 0xFE.toByte() && bayt[1] == 0xFF.toByte()) {
            return CozulmusMetin(String(bayt, 2, bayt.size - 2, Charsets.UTF_16BE), "UTF-16")
        }
        // BOM'suz UTF-16: ilk baytların yarısı kadar NUL (Latin harfli metinde).
        val ornek = minOf(bayt.size, 4096)
        if (ornek >= 4) {
            var ciftNul = 0
            var tekNul = 0
            for (i in 0 until ornek) if (bayt[i] == 0.toByte()) { if (i % 2 == 0) ciftNul++ else tekNul++ }
            if (tekNul > ornek / 4 && ciftNul <= ornek / 50) return CozulmusMetin(String(bayt, Charsets.UTF_16LE), "UTF-16")
            if (ciftNul > ornek / 4 && tekNul <= ornek / 50) return CozulmusMetin(String(bayt, Charsets.UTF_16BE), "UTF-16")
        }
        val katiUtf8 = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            CozulmusMetin(katiUtf8.decode(ByteBuffer.wrap(bayt)).toString(), "UTF-8")
        } catch (e: CharacterCodingException) {
            CozulmusMetin(String(bayt, Charset.forName("windows-1254")), "Windows-1254 (Türkçe)")
        }
    }

    // ---------------------------------------------------------------- ortak temizlik

    /** Satır sonlarını \n yapar, NFC'ye çevirir, görünmez denetim karakterlerini atar (\n, \t, \f kalır). */
    fun temizle(metin: String): String {
        val n = Normalizer.normalize(metin.replace("\r\n", "\n").replace('\r', '\n'), Normalizer.Form.NFC)
        val sb = StringBuilder(n.length)
        for (c in n) {
            when {
                c == '\n' || c == '\u000C' -> sb.append(c)
                c == '\t' || c == '\u00A0' -> sb.append(' ')
                c == '\uFEFF' || c == '\u00AD' -> Unit // BOM, yumuşak tire
                c.isISOControl() -> Unit
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private val COK_BOSLUK = Regex(" {2,}")
    private fun satirDuzelt(s: String) = COK_BOSLUK.replace(s.trim(), " ")

    /** Metin çoğunlukla Arapça harfliyse "ar", değilse "tr". */
    fun dil(metin: CharSequence): String {
        var arapca = 0
        var latin = 0
        val son = minOf(metin.length, 400_000)
        for (i in 0 until son) {
            val c = metin[i]
            if (!c.isLetter()) continue
            if (arapcaHarf(c)) arapca++ else if (c.code < 0x0250 || c in '\u1E00'..'\u1EFF') latin++
        }
        return if (arapca > latin) "ar" else "tr"
    }

    /** Metnin yazısı ("tr" soldan, "ar" sağdan) ve Kürtçe olup olmadığı. */
    data class Dil(val yazi: String, val kurtce: Boolean) {
        val kod: String get() = if (kurtce) "ku" else yazi
    }

    /**
     * Kürtçe, harflerinden tanınır: Latin yazıda ê ve w/x/q sıktır, Türkçede yoktur; Arap yazısında ێ ڤ ۆ ڕ ڵ yalnız Kürtçededir.
     * Az metinde karar verilmez.
     */
    fun dilBul(metin: CharSequence): Dil {
        val yazi = dil(metin)
        var harf = 0
        var e = 0
        var wxq = 0
        var ozel = 0
        for (i in 0 until minOf(metin.length, 400_000)) {
            val c = metin[i]
            if (!c.isLetter() || arapcaHarf(c) != (yazi == "ar")) continue
            harf++
            when (c) {
                'ê', 'Ê' -> e++
                'w', 'x', 'q', 'W', 'X', 'Q' -> wxq++
                'ێ', 'ڤ', 'ۆ', 'ڕ', 'ڵ' -> ozel++
            }
        }
        if (harf < 200) return Dil(yazi, false)
        return Dil(yazi, if (yazi == "ar") ozel * 50 > harf else e * 50 > harf && wxq * 50 > harf)
    }

    fun arapcaHarf(c: Char): Boolean =
        c in '\u0600'..'\u06FF' || c in '\u0750'..'\u077F' || c in '\u08A0'..'\u08FF' || c in '\uFB50'..'\uFDFF' || c in '\uFE70'..'\uFEFF'

    // ---------------------------------------------------------------- başlık sezgisi (TXT ve PDF)

    private val TERIM_SONU = setOf('.', ',', ';', ':', '!', '?', '…', '-', '–', '—', '،', '؛', '؟')
    private val BOLUM_KELIMESI = Regex(
        "^(?:[0-9IVXLC]+[.)]?\\s+|(?:birinci|ikinci|üçüncü|dördüncü|beşinci|altıncı|yedinci|sekizinci|dokuzuncu|onuncu)\\s+)?" +
            "(?:bölüm|kısım|fasıl|fasl|bab|bâb|kitâbü|kitabü|mukaddime|önsöz|giriş|sonuç|ek)(?=\\s|$|[:.\\-–—]).*",
        RegexOption.IGNORE_CASE, // Kotlin JVM: IGNORE_CASE Unicode harflerini de kapsar (UNICODE_CASE)
    )
    private val ARAPCA_BOLUM = Regex("^(?:باب|فصل|كتاب|الباب|الفصل|مقدمة|المقدمة|خاتمة|الخاتمة)(?:\\s.*)?$")

    /**
     * 3.0.0 (K76): Arapça başlık kalıbı, hareke ve tatvil silinmiş metinde; başta parantez/köşeli parantez olabilir,
     * sonda iki nokta olabilir. Düzey: كتاب = 1, باب/مقدمة/خاتمة = 2, فصل/فرع/مسألة/تنبيه/تتمة = 3.
     */
    private val ARAPCA_BASLIK = Regex("^[\\s(\\[«{﴿]*(?:و)?(ال)?(كتاب|باب|فصل|فرع|مسالة|مسألة|تنبيه|تتمة|مقدمة|خاتمة)(?=[\\s:)\\]»}﴾]|$).*")
    private val HAREKE = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

    /** Hareke ve tatvil silinmiş Arapça; diğer yazılar aynen. */
    internal fun harekesiz(s: String): String = HAREKE.replace(s, "")

    /** Arapça başlık kelimesine göre İçindekiler düzeyi; başlık değilse null. */
    internal fun arapcaBaslikDuzeyi(satir: String): Int? {
        val s = harekesiz(satir.trim())
        if (s.length < 3 || s.length > 90) return null
        val m = ARAPCA_BASLIK.matchEntire(s) ?: return null
        return when (m.groupValues[2]) {
            "كتاب" -> 1
            "باب", "مقدمة", "خاتمة" -> 2
            else -> 3
        }
    }

    /** Türkçe bölüm kelimesine göre düzey: kitâbü = 1, bölüm/kısım/bab = 2, fasıl = 3; tanınmazsa 1. */
    internal fun baslikDuzeyi(baslik: String): Int {
        arapcaBaslikDuzeyi(baslik)?.let { return it }
        val k = baslik.trim().lowercase(java.util.Locale.forLanguageTag("tr"))
        return when {
            Regex("^(?:[0-9ivxlc]+[.)]?\\s+)?(?:kitâbü|kitabü)\\b").containsMatchIn(k) -> 1
            Regex("(?:^|\\s)(?:fasıl|fasl)\\b").containsMatchIn(k) -> 3
            else -> 1
        }
    }

    /**
     * Tek satırlık paragraf başlık mı? Kısa (2–80 harf), sonu noktalama değil ve ya tamamı büyük harf
     * (en az 3 harf) ya da "Birinci Bölüm", "Bab", "فصل" gibi bölüm kelimesiyle başlıyor. Uydurma yok:
     * yalnız metindeki satır başlık olarak işaretlenir.
     */
    fun baslikMi(satir: String): Boolean {
        val s = satir.trim()
        if (s.length < 2 || s.length > 80) return false
        if (s.last() in TERIM_SONU && !(s.last() == ':' && arapcaBaslikDuzeyi(s) != null)) return false
        if (s.all { it.isDigit() || it.isWhitespace() || !it.isLetterOrDigit() }) return false
        val harfler = s.filter { it.isLetter() }
        if (harfler.length >= 3 && harfler.all { it.isUpperCase() }) return true
        if (s.length <= 60 && BOLUM_KELIMESI.matches(s)) return true
        if (s.length <= 60 && ARAPCA_BOLUM.matches(s)) return true
        // 3.0.0 (K76): harekeli ya da parantezli Arapça başlık ("بَابُ الْمِيَاهِ", "(كتاب الطهارة)", "فصل:").
        if (arapcaBaslikDuzeyi(s) != null) return true
        return false
    }

    // ---------------------------------------------------------------- TXT

    /** Ham paragraf: tür ("p", "h1".."h3", "r") ve metin. */
    internal data class Parca(val tur: String, val metin: String)

    /**
     * Düz metni sayfalara böler. Metinde sayfa ayracı (form feed, \f) varsa sayfalar ona göre;
     * yoksa paragraflar [HEDEF_SAYFA] karakterlik sayfalara toplanır.
     */
    fun txt(hamMetin: String): BelgeIcerigi {
        val metin = temizle(hamMetin)
        if (metin.contains('\u000C')) {
            val sayfalar = metin.split('\u000C').map { txtParcalari(it) }
            return ayrikSayfalar(sayfalar)
        }
        return topla(txtParcalari(metin))
    }

    internal fun txtParcalari(metin: String): List<Parca> {
        val satirlar = metin.split('\n')
        val bosSatir = satirlar.count { it.isBlank() }
        val doluSatir = satirlar.size - bosSatir
        // Boş satır pek yoksa her satır bir paragraftır (ör. Word'den kaydedilmiş metin).
        val satirSatir = doluSatir > 0 && bosSatir * 20 < doluSatir
        val sonuc = ArrayList<Parca>()
        val grup = ArrayList<String>()
        fun grubuBosalt() {
            if (grup.isEmpty()) return
            val g = grup.map { satirDuzelt(it) }.filter { it.isNotEmpty() }
            grup.clear()
            if (g.isEmpty()) return
            // Satırlar bir genişlikte kırılmışsa (en uzunu ≤ 120 ve birden çok satır) birleştir; değilse her satır ayrı.
            val kirik = g.size > 1 && g.maxOf { it.length } in 40..120
            if (kirik) {
                sonuc += Parca("p", satirlariBirlestir(g))
            } else {
                for (s in g) sonuc += if (baslikMi(s)) Parca("h2", s) else Parca("p", s)
            }
        }
        for (s in satirlar) {
            if (satirSatir) {
                val d = satirDuzelt(s)
                if (d.isNotEmpty()) sonuc += if (baslikMi(d)) Parca("h2", d) else Parca("p", d)
                continue
            }
            if (s.isBlank()) grubuBosalt() else grup += s
        }
        grubuBosalt()
        return sonuc
    }

    private val TIRE_SONU = Regex("\\p{L}-$")
    /** Ara söz tiresiyle açılıp satır sonunda kapanan parça ("-vakte hürmeten-"): sondaki tire kelime bölmez (3.0.1). */
    private val ARA_SOZ_SONU = Regex("(?:^|\\s)-\\p{L}[^-]*\\p{L}-$")

    /** Satır sonunda bölünen tamlama ("farz-" + "ı kifâye"): tire kelimenin kendisindendir, kalır (3.0.3). */
    private val TAMLAMA_BASI = Regex("^[ıiuüîû](?![\\p{L}'’])")
    /** Uzun ünlüden sonra tamlama "-yı/-yi" ile yapılır ("gazâ-" + "yı ekber"). */
    private val TAMLAMA_YE = Regex("^y[ıiuüîû](?![\\p{L}'’])")
    private val UZUN_UNLU_SONU = Regex("[âîû]-$")

    private fun satirSonu(sb: CharSequence): CharSequence = sb.subSequence(maxOf(0, sb.length - 120), sb.length)

    /** Satırları tek paragrafta birleştirir; satır sonunda kelime bölen tireyi ("keli-" + "me") kaldırır. */
    internal fun satirlariBirlestir(satirlar: List<String>): String {
        val sb = StringBuilder()
        for (s in satirlar) {
            if (sb.isEmpty()) { sb.append(s); continue }
            val sonraki = s.firstOrNull()
            if (TIRE_SONU.containsMatchIn(sb) && !ARA_SOZ_SONU.containsMatchIn(satirSonu(sb)) && sonraki != null && sonraki.isLowerCase()) {
                val tamlama = TAMLAMA_BASI.containsMatchIn(s) || (TAMLAMA_YE.containsMatchIn(s) && UZUN_UNLU_SONU.containsMatchIn(satirSonu(sb)))
                if (!tamlama) sb.setLength(sb.length - 1)
                sb.append(s)
            } else {
                sb.append(' ').append(s)
            }
        }
        return sb.toString()
    }

    // ---------------------------------------------------------------- Markdown

    private val MD_BASLIK = Regex("^(#{1,6})\\s+(.*?)\\s*#*\\s*$")
    private val MD_AYRAC = Regex("^\\s{0,3}([-*_])(\\s*\\1){2,}\\s*$")
    private val MD_LISTE = Regex("^\\s*[-*+]\\s+(.*)$")
    private val MD_SIRALI = Regex("^\\s*(\\d{1,4})[.)]\\s+(.*)$")
    private val MD_ALINTI = Regex("^\\s*>\\s?")
    private val MD_SETEXT1 = Regex("^=+\\s*$")
    private val MD_SETEXT2 = Regex("^-+\\s*$")
    private val MD_RESIM = Regex("!\\[([^\\]]*)]\\([^)]*\\)")
    private val MD_BAG = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val MD_OTOBAG = Regex("<(https?://[^>\\s]+)>")
    private val MD_KOD = Regex("`([^`]+)`")
    private val MD_KALIN = Regex("(\\*\\*|__)(?=\\S)(.+?)(?<=\\S)\\1")
    private val MD_EGIK_YILDIZ = Regex("(?<![*\\w])\\*(?=\\S)(.+?)(?<=\\S)\\*(?![*\\w])")
    private val MD_EGIK_ALT = Regex("(?<![_\\w])_(?=\\S)(.+?)(?<=\\S)_(?![_\\w])")
    private val HTML_ETIKET = Regex("</?[a-zA-Z][^>]*>")
    private val MD_KACIS = Regex("\\\\([\\\\`*_{}\\[\\]()#+\\-.!>|])")

    /** Satır içi Markdown işaretlerini atar; kalın yazı kitap biçimindeki \u0001…\u0002 olur. */
    internal fun mdSatirIci(s: String): String {
        // Kaçışlı işaret (\*) önce özel alana saklanır ki eğik/kalın sanılmasın; sonda geri konur.
        var t = MD_KACIS.replace(s) { (0xE000 + it.groupValues[1][0].code).toChar().toString() }
        t = MD_RESIM.replace(t) { it.groupValues[1] }
        t = MD_BAG.replace(t) { it.groupValues[1] }
        t = MD_OTOBAG.replace(t) { it.groupValues[1] }
        t = MD_KOD.replace(t) { it.groupValues[1] }
        t = HTML_ETIKET.replace(t, "")
        t = MD_KALIN.replace(t) { "\u0001" + it.groupValues[2] + "\u0002" }
        t = MD_EGIK_YILDIZ.replace(t) { it.groupValues[1] }
        t = MD_EGIK_ALT.replace(t) { it.groupValues[1] }
        t = String(CharArray(t.length) { i -> t[i].let { c -> if (c in '\uE000'..'\uE07F') (c.code - 0xE000).toChar() else c } })
        return satirDuzelt(t)
    }

    /** Markdown'ı sayfalara böler: # başlıklar h1–h3 ve içindekiler, --- ayraç, listeler "• " ile. */
    fun md(hamMetin: String): BelgeIcerigi {
        val satirlar = temizle(hamMetin).replace('\u000C', '\n').split('\n')
        val parcalar = ArrayList<Parca>()
        val paragraf = ArrayList<String>()
        fun bosalt() {
            if (paragraf.isEmpty()) return
            val m = mdSatirIci(satirlariBirlestir(paragraf.map { it.trim() }))
            paragraf.clear()
            if (m.isNotEmpty()) parcalar += Parca("p", m)
        }
        var kodda = false
        var i = 0
        while (i < satirlar.size) {
            val ham = satirlar[i]
            val s = ham.trimEnd()
            i++
            if (s.trimStart().startsWith("```") || s.trimStart().startsWith("~~~")) {
                bosalt()
                kodda = !kodda
                continue
            }
            if (kodda) {
                val d = satirDuzelt(s)
                if (d.isNotEmpty()) parcalar += Parca("p", d)
                continue
            }
            if (s.isBlank()) { bosalt(); continue }
            val baslik = MD_BASLIK.matchEntire(s)
            if (baslik != null) {
                bosalt()
                val duzey = baslik.groupValues[1].length.coerceAtMost(3)
                val b = mdSatirIci(baslik.groupValues[2]).replace("\u0001", "").replace("\u0002", "")
                if (b.isNotEmpty()) parcalar += Parca("h$duzey", b)
                continue
            }
            // Setext başlık: metin satırının altında === ya da ---.
            if (paragraf.size == 1 && (MD_SETEXT1.matches(s) || (MD_SETEXT2.matches(s) && s.length >= 2))) {
                val b = mdSatirIci(paragraf.removeAt(0)).replace("\u0001", "").replace("\u0002", "")
                if (b.isNotEmpty()) parcalar += Parca(if (MD_SETEXT1.matches(s)) "h1" else "h2", b)
                continue
            }
            if (MD_AYRAC.matches(s)) { bosalt(); parcalar += Parca("r", ""); continue }
            val alintisiz = MD_ALINTI.replace(s, "")
            val liste = MD_LISTE.matchEntire(alintisiz)
            if (liste != null) {
                bosalt()
                val t = mdSatirIci(liste.groupValues[1])
                if (t.isNotEmpty()) parcalar += Parca("p", "• $t")
                continue
            }
            val sirali = MD_SIRALI.matchEntire(alintisiz)
            if (sirali != null) {
                bosalt()
                val t = mdSatirIci(sirali.groupValues[2])
                if (t.isNotEmpty()) parcalar += Parca("p", "${sirali.groupValues[1]}. $t")
                continue
            }
            paragraf += alintisiz
            // Satır sonunda iki boşluk = satır kırılması.
            if (ham.endsWith("  ")) bosalt()
        }
        bosalt()
        return topla(parcalar).also { ic -> ic.ilkBaslik = parcalar.firstOrNull { it.tur == "h1" }?.metin }
    }

    // ---------------------------------------------------------------- PDF

    private val SAYFA_NO = Regex("^[\\s\\-–—|•·(\\[]*(?:s\\.|sayfa|sf\\.|page|p\\.)?\\s*\\p{Nd}{1,5}\\s*[\\-–—|•·)\\]]*$", RegexOption.IGNORE_CASE)
    private val RAKAM = Regex("\\p{Nd}+")

    /** Satırın üst/alt bilgi karşılaştırma anahtarı: küçük harf, rakamlar "#", boşluklar tek. */
    private fun ustAltAnahtari(s: String) = COK_BOSLUK.replace(RAKAM.replace(s.lowercase(), "#"), " ").trim()

    /** Üst/alt bilgi adayı: kısa satır (gövde satırı hiçbir zaman tekrar sayılıp atılmaz). */
    private const val EN_UZUN_UST_ALT = 70

    /**
     * PDF'in sayfa metinlerini kitap biçimine çevirir. [sayfaMetinleri] PDF sırasıyla her sayfanın
     * ham metnidir (satırlar \n ile). Sayfa numarası PDF'teki sıradır (1'den). Yapılanlar:
     * her sayfanın ilk/son iki satırında (kısa sayfada birer) sayfaların en az %30'unda (en az 3 sayfa) tekrar eden üst/alt
     * bilgi ve yalnız sayfa numarası olan satırlar atılır; satırlar paragraflara birleştirilir
     * (kelime bölen tire kaldırılır); kısa, büyük harfli ya da "Bölüm" ile başlayan tek satırlar başlık olur.
     * Metni olmayan sayfaya [BOS_SAYFA_NOTU] yazılır ve sayfa aramaya girmez.
     */
    fun pdf(sayfaMetinleri: List<String>): PdfSonucu =
        pdf(PdfGirdisi(sayfaMetinleri.map { m -> temizle(m).replace('\u000C', '\n').split('\n').map { PdfSatiri(it) } }))

    /**
     * PDF dönüştürücüsünün metin sürümü (book.text_revision): 1 = 2.4.0 (Android PDF motoru), 2 = Paket A2 (pdfium,
     * satır kurucu, eski kodlama onarımı); 3 = Paket B (taranmış sayfa ve okunamayan yazı OCR ile); 4 = 3.0.0 (K76: Arapça
     * için Waraqa, yazı tipi öğrenme, döndürülmüş sayfa, yalnız okunamayan parçanın OCR'ı); 5 = 3.0.1 (K78: kelime
     * araları, Arapça harf/hareke/ayraç sırası, satır sonu tiresi);
     * 6 = 3.0.2 (K79: taranmış Arapça sayfada yeni satır kesme, eğiklik düzeltme); 7 = 3.0.3 (K80: Türkçe–Arapça
     * karışık sayfa ve satır, satır sonunda "farz-ı"). Eski sürümle eklenmiş PDF yeniden eklenince yerinde yenilenir; kullanıcının düzelttiği ya da kontrol ettiği sayfalar korunur.
     */
    const val PDF_METIN_SURUMU = 7

    /** PDF okuyucunun bir satırı: [baslik] yazı boyu/kalınlık ipucu, [paragrafBasi] önceki satırla arada boşluk var. */
    data class PdfSatiri(val metin: String, val baslik: Boolean = false, val paragrafBasi: Boolean = false)

    /**
     * PDF okuyucunun çıktısı (Paket A2): sayfa satırları, PDF'in yer imleri (varsa içindekiler bunlardan kurulur,
     * sayfa 1'den) ve basılı sayfa etiketleri (yalnız PDF sırasından farklıysa; her sayfa için bir etiket).
     */
    data class PdfGirdisi(
        val sayfalar: List<List<PdfSatiri>>,
        val yerImleri: List<IcindekilerSatiri> = emptyList(),
        val etiketler: List<String>? = null,
        /** Sayfa başına OCR güveni (Paket B, K75): null olmayan sayfada OCR ile okunmuş metin vardır; eksi değer = OCR'lı, güveni bilinmiyor (Nuqta). */
        val ocrGuveni: List<Int?>? = null,
    )

    /** Okunamayan yazı (eski, çözülemeyen yazı tipi) yerine metinde duran işaret; OCR paketi bunu dolduracak. */
    const val OKUNAMADI_ISARETI = "\u0001[okunamayan yazı · OCR bekliyor]\u0002"
    private val OKUNAMADI = Regex("\uFFFC(?:[\\s\\p{P}]*\uFFFC)*")

    fun pdf(girdi: PdfGirdisi): PdfSonucu {
        var okunamayan = 0
        val sayfalar = girdi.sayfalar.map { satirlar ->
            satirlar.map { s ->
                var m = satirDuzelt(temizle(s.metin).replace('\n', ' ').replace('\u000C', ' '))
                if ('\uFFFC' in m) m = OKUNAMADI.replace(m) { okunamayan++; OKUNAMADI_ISARETI }
                s.copy(metin = m)
            }
        }
        val kenarSayaci = HashMap<String, Int>()
        for (s in sayfalar) {
            val dolu = s.filter { it.metin.isNotEmpty() }.map { it.metin }
            val k = kenarSayisi(dolu.size)
            val kenar = (dolu.take(k) + dolu.takeLast(k)).filter { it.length <= EN_UZUN_UST_ALT }.map { ustAltAnahtari(it) }.filter { it.length >= 3 }.toSet()
            for (a in kenar) kenarSayaci[a] = (kenarSayaci[a] ?: 0) + 1
        }
        val esik = maxOf(3, (sayfalar.size * 0.3).toInt())
        val tekrarlar = kenarSayaci.filterValues { it >= esik }.keys
        // Yalnız sayı olan kenar satırı ancak sayfaların çoğunda varsa sayfa numarası sayılır ve atılır;
        // birkaç sayfada geçen "1453" ya da "(255)" içeriktir, kalır.
        val sayiliSayfa = sayfalar.count { s ->
            val dolu = s.filter { it.metin.isNotEmpty() }
            dolu.isNotEmpty() && (SAYFA_NO.matches(dolu.first().metin) || SAYFA_NO.matches(dolu.last().metin))
        }
        val sayfaNoAtilir = sayiliSayfa >= esik
        var atilanSatir = 0
        var bosSayfa = 0
        val icindekiler = ArrayList<IcindekilerSatiri>()
        val etiketler = girdi.etiketler?.takeIf { it.size == sayfalar.size }
        val sonuc = sayfalar.mapIndexed { i, satirlar ->
            val no = i + 1
            val dolu = satirlar.withIndex().filter { it.value.metin.isNotEmpty() }
            val k = kenarSayisi(dolu.size)
            val kenarSira = (dolu.take(maxOf(k, 1)) + dolu.takeLast(maxOf(k, 1))).map { it.index }.toSet()
            val tekrarSira = (dolu.take(k) + dolu.takeLast(k)).map { it.index }.toSet()
            val kalan = satirlar.filterIndexed { j, s ->
                // Yalnız sayfa numarası olan satır her sayfanın ilk/son satırında atılır; tekrar eden üst/alt bilgi kenar satırlarında.
                val m = s.metin
                val at = (sayfaNoAtilir && j in kenarSira && SAYFA_NO.matches(m)) || (j in tekrarSira && m.length <= EN_UZUN_UST_ALT && ustAltAnahtari(m) in tekrarlar)
                if (at) atilanSatir++
                !at
            }
            val bloklar = pdfBloklari(kalan)
            // Basılı sayfa etiketi atıfta görünür ("— Kitap, s. iv"); okuyucu sayfa başlığını buradan alır.
            val etiket = etiketler?.get(i)?.trim()?.takeIf { it.isNotEmpty() }?.let { "s. ${it.take(40)}" }
            if (bloklar.isEmpty()) {
                bosSayfa++
                notSayfasi(no, BOS_SAYFA_NOTU).copy(baslik = etiket)
            } else {
                for (b in bloklar) if (b[0] == "h2" && icindekiler.size < 2000) {
                    val t = b[1].replace("\u0001", "").replace("\u0002", "").take(200)
                    icindekiler += IcindekilerSatiri(baslikDuzeyi(t), t, no)
                }
                val guven = girdi.ocrGuveni?.getOrNull(i)
                BelgeSayfasi(no, bloklar, baslik = etiket, ocr = if (guven != null) 1 else 0, ocrGuven = guven?.takeIf { it >= 0 }?.coerceIn(0, 100))
            }
        }
        // PDF'in kendi yer imleri varsa içindekiler onlardır (yazarın/yayıncının yaptığı); yoksa tahmin edilen başlıklar.
        val yerImleri = girdi.yerImleri.filter { it.sayfaNo in 1..sayfalar.size && it.baslik.isNotBlank() }
            .map { IcindekilerSatiri(it.duzey.coerceIn(1, 3), satirDuzelt(temizle(it.baslik).replace('\n', ' ')).take(200), it.sayfaNo) }
            .take(5000)
        // 3.0.0 (K76): yer imi yoksa kitabın basılı fihristi (başlık … sayfa); o da yoksa sezilen başlıklar.
        val fihrist = if (yerImleri.isEmpty()) Fihrist.coz(sayfalar.map { sy -> sy.map { it.metin } }, etiketler) else emptyList()
        val secilen = yerImleri.ifEmpty { fihrist.ifEmpty { IcindekilerDuzeni.temizle(icindekiler) } }
        return PdfSonucu(BelgeIcerigi(sonuc, secilen), atilanSatir, bosSayfa, okunamayan, yerImleri.isNotEmpty())
    }

    /** Üst/alt bilgi için bakılan satır sayısı (baştan ve sondan): kısa sayfada 1, 3 satırdan azsa hiç. */
    private fun kenarSayisi(doluSatir: Int) = when {
        doluSatir >= 8 -> 2
        doluSatir >= 3 -> 1
        else -> 0
    }

    data class PdfSonucu(
        val icerik: BelgeIcerigi,
        val atilanSatir: Int,
        val bosSayfa: Int,
        val okunamayanParca: Int = 0,
        val icindekilerYerImlerinden: Boolean = false,
    )

    private val CUMLE_SONU = setOf('.', '!', '?', ':', '…', '"', '”', '»', ')', '؟', '۔')

    /**
     * Satırları paragraf ve başlık bloklarına çevirir. Okuyucunun ipuçları (yazı boyu/kalınlık → başlık, satır arası
     * boşluk → paragraf başı) metin kurallarından önce gelir; ipucu yoksa yalnız metin kuralları çalışır.
     */
    internal fun pdfBloklari(satirlar: List<PdfSatiri>): List<List<String>> {
        val uzunlar = satirlar.filter { it.metin.length > 20 }.map { it.metin.length }.sorted()
        val tipik = if (uzunlar.isEmpty()) 0 else uzunlar[uzunlar.size / 2]
        val bloklar = ArrayList<List<String>>()
        val paragraf = ArrayList<String>()
        var baslikParagrafi = false
        fun bosalt() {
            if (paragraf.isEmpty()) return
            val birlesik = satirlariBirlestir(paragraf)
            // İpuçlu başlık en çok 3 satır / 200 harf; daha uzunu (kalın ya da büyük dizilmiş metin) paragraftır.
            val ipucluBaslik = baslikParagrafi && paragraf.size <= 3 && birlesik.length <= 200
            if (ipucluBaslik || (paragraf.size == 1 && baslikMi(paragraf[0]))) {
                bloklar += listOf("h2", birlesik)
            } else {
                bolunmus(birlesik).forEach { bloklar += listOf("p", it) }
            }
            paragraf.clear()
            baslikParagrafi = false
        }
        for (satir in satirlar) {
            val s = satir.metin
            if (s.isEmpty()) { bosalt(); continue }
            // İpuçlu başlık: büyük/kalın yazı, kısa. Ardışık başlık satırları (iki satıra taşan başlık) birleşir.
            if (satir.baslik && s.length <= EN_UZUN_BASLIK) {
                if (!baslikParagrafi || satir.paragrafBasi) bosalt()
                baslikParagrafi = true
                paragraf += s
                continue
            }
            if (baslikParagrafi || satir.paragrafBasi) bosalt()
            // Başlık sayılabilecek tek satır kendi paragrafıdır (önceki satır cümle sonuyla bittiyse paragraf kapanır).
            if (baslikMi(s) && (paragraf.isEmpty() || paragraf.last().last() in CUMLE_SONU)) {
                bosalt()
                paragraf += s
                bosalt()
                continue
            }
            paragraf += s
            val kisa = tipik > 0 && s.length < tipik * 0.8
            if (kisa && s.last() in CUMLE_SONU) bosalt()
        }
        bosalt()
        return bloklar
    }

    /** İpuçlu başlığın en uzun satırı; daha uzunu gövde yazısıdır (kalın paragraf). */
    private const val EN_UZUN_BASLIK = 160

    // ---------------------------------------------------------------- sayfalama

    /** Çok uzun paragrafı cümle sonlarından (yoksa boşluktan) [EN_UZUN_PARAGRAF]'tan kısa parçalara böler. */
    internal fun bolunmus(p: String): List<String> {
        if (p.length <= EN_UZUN_PARAGRAF) return listOf(p)
        val sonuc = ArrayList<String>()
        var kalan = p
        while (kalan.length > EN_UZUN_PARAGRAF) {
            val pencere = kalan.substring(0, EN_UZUN_PARAGRAF)
            var kes = -1
            for (j in pencere.length - 1 downTo HEDEF_SAYFA / 2) {
                if (pencere[j] in ".!?؟…" && (j + 1 >= pencere.length || pencere[j + 1] == ' ')) { kes = j + 1; break }
            }
            if (kes < 0) kes = pencere.lastIndexOf(' ').takeIf { it > HEDEF_SAYFA / 2 } ?: EN_UZUN_PARAGRAF
            sonuc += kalan.substring(0, kes).trim()
            kalan = kalan.substring(kes).trim()
        }
        if (kalan.isNotEmpty()) sonuc += kalan
        return sonuc
    }

    private fun duzey(tur: String) = when (tur) { "h1" -> 1; "h2" -> 2; else -> 3 }

    /** Paragrafları ardışık sayfalara toplar; 1. düzey başlık (dolu sayfada) yeni sayfa başlatır. */
    internal fun topla(parcalar: List<Parca>): BelgeIcerigi {
        val enKucukDuzey = parcalar.filter { it.tur.startsWith("h") }.minOfOrNull { duzey(it.tur) } ?: 1
        val sayfalar = ArrayList<BelgeSayfasi>()
        val icindekiler = ArrayList<IcindekilerSatiri>()
        var bloklar = ArrayList<List<String>>()
        var uzunluk = 0
        fun sayfaKapat() {
            if (bloklar.isEmpty()) return
            sayfalar += BelgeSayfasi(sayfalar.size + 1, bloklar)
            bloklar = ArrayList()
            uzunluk = 0
        }
        for (p in parcalar) {
            if (p.tur == "r" && bloklar.isEmpty()) continue
            val baslik = p.tur.startsWith("h")
            val parcalari = if (baslik || p.tur == "r") listOf(p.metin) else bolunmus(p.metin)
            for (m in parcalari) {
                val enUst = baslik && duzey(p.tur) == enKucukDuzey
                if (bloklar.isNotEmpty() && (uzunluk + m.length > HEDEF_SAYFA || (enUst && uzunluk > HEDEF_SAYFA / 5))) sayfaKapat()
                if (baslik && icindekiler.size < 5000) {
                    icindekiler += IcindekilerSatiri((duzey(p.tur) - enKucukDuzey + 1).coerceIn(1, 3), m.take(200), sayfalar.size + 1)
                }
                bloklar += listOf(p.tur, m)
                uzunluk += m.length
            }
        }
        sayfaKapat()
        return BelgeIcerigi(sayfalar, icindekiler)
    }

    /** Form feed ile ayrılmış sayfalar: her biri kendi sayfasıdır; boş olanlar atlanmaz, not yazılır. */
    private fun ayrikSayfalar(sayfalar: List<List<Parca>>): BelgeIcerigi {
        // Sondaki boş sayfa (dosya \f ile bitiyorsa) atılır.
        val liste = if (sayfalar.size > 1 && sayfalar.last().isEmpty()) sayfalar.dropLast(1) else sayfalar
        val icindekiler = ArrayList<IcindekilerSatiri>()
        val sonuc = liste.mapIndexed { i, parcalar ->
            val no = i + 1
            if (parcalar.isEmpty()) {
                notSayfasi(no, BOS_METIN_SAYFASI)
            } else {
                for (p in parcalar) if (p.tur.startsWith("h") && icindekiler.size < 5000) icindekiler += IcindekilerSatiri(1, p.metin.take(200), no)
                BelgeSayfasi(no, parcalar.flatMap { p -> if (p.tur == "p") bolunmus(p.metin).map { listOf("p", it) } else listOf(listOf(p.tur, p.metin)) })
            }
        }
        return BelgeIcerigi(sonuc, icindekiler)
    }
}
