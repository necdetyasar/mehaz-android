package tr.mehaz.app.core.database.kitap

import java.io.File
import java.util.zip.ZipFile

/**
 * 3.0.0 (K76, Görev 11.5): yeni kitap biçimleri. Her biçim Markdown'a çevrilir, sonra [BelgeMetni.md] ile sayfalara
 * bölünür (başlıklar İçindekiler olur). Biçime özgü ayar yoktur; çevrilemeyen dosya [KitapDosyasiHatasi] verir.
 *  - EPUB: OPF'teki okuma sırası (spine), XHTML'deki h1–h6 başlık, p/div/li paragraf.
 *  - DOCX (Word): word/document.xml paragrafları; başlık düzeyi biçem adından ("heading 1") ya da ana hat düzeyinden.
 *  - OpenITI mARkdown: "### |" başlık düzeyleri, "# " paragraf, "~~" süren satır; sayfa ve el yazması işaretleri atılır.
 */
object Bicimler {

    /** Zip içindeki tek dosya için en çok (sıkıştırılmamış) boyut: sıkıştırma bombasına karşı. */
    private const val EN_BUYUK_GIRDI = 64L * 1024 * 1024
    /** Toplam çıkan metin sınırı (metin dosyalarıyla aynı: 20 MB). */
    private const val EN_BUYUK_METIN = 20 * 1024 * 1024

    private const val EN_COK_TARAMA = 1_000_000_000L

    // ------------------------------------------------------------ ortak

    /** Metindeki Markdown işaretlerini kaçırır (kitap metni işaret sanılmasın). */
    internal fun kacir(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (c in s) {
            if (c in "\\`*_[]") sb.append('\\')
            sb.append(c)
        }
        // Satır başında başlık, liste, alıntı, tablo sanılabilecek işaretler.
        val t = sb.toString()
        return if (t.isNotEmpty() && (t[0] in "#-+>|" || Regex("^\\d+[.)]\\s").containsMatchIn(t))) "\\" + t else t
    }

    private val VARLIK = Regex("&(#x[0-9a-fA-F]+|#\\d+|[a-zA-Z]+);")
    private val ADLI = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to "\u00A0",
        "shy" to "", "zwnj" to "\u200C", "zwj" to "\u200D", "lrm" to "", "rlm" to "", "mdash" to "—", "ndash" to "–",
        "hellip" to "…", "laquo" to "«", "raquo" to "»", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”",
    )

    internal fun varliklar(s: String): String = VARLIK.replace(s) { m ->
        val v = m.groupValues[1]
        when {
            v.startsWith("#x") || v.startsWith("#X") -> v.substring(2).toIntOrNull(16)?.let { cp -> runCatching { String(Character.toChars(cp)) }.getOrNull() } ?: m.value
            v.startsWith("#") -> v.substring(1).toIntOrNull()?.let { cp -> runCatching { String(Character.toChars(cp)) }.getOrNull() } ?: m.value
            else -> ADLI[v] ?: m.value
        }
    }

    private fun ZipFile.oku(ad: String): String? {
        val e = getEntry(ad) ?: return null
        if (e.isDirectory) return null
        if (e.size > EN_BUYUK_GIRDI) throw KitapDosyasiHatasi("Dosyanın içindeki bir parça çok büyük; eklenemedi.")
        getInputStream(e).use { girdi ->
            val b = girdi.readNBytes(EN_BUYUK_GIRDI.toInt() + 1)
            if (b.size > EN_BUYUK_GIRDI) throw KitapDosyasiHatasi("Dosyanın içindeki bir parça çok büyük; eklenemedi.")
            return BelgeMetni.coz(b).metin.also(::kapanmayanDenetle)
        }
    }

    private val CIFTLER = listOf("<" to ">", "<!--" to "-->", "<![cdata[" to "]]>", "<?" to "?>", "<head" to "</head", "<script" to "</script", "<style" to "</style", "<svg" to "</svg", "<math" to "</math", "<nav" to "</nav", "<w:p" to "</w:p>", "<w:style" to "</w:style>", "<w:t" to "</w:t>", "<w:deltext" to "</w:deltext>")

    /**
     * Kötü niyetli ya da bozuk dosyada kapanmayan milyonlarca etiket, düzenli ifadeyi saatlerce çalıştırabilir. Her açılıştan kapanışına
     * olan uzaklıkların toplamı ölçülür; olağan kitapta metnin birkaç katıdır.
     */
    internal fun kapanmayanDenetle(metin: String) {
        val s = metin.lowercase(java.util.Locale.ROOT)
        for ((bas, son) in CIFTLER) {
            var toplam = 0L
            var kapanis = 0
            var i = s.indexOf(bas)
            while (i >= 0) {
                if (kapanis < i + bas.length && kapanis >= 0) kapanis = s.indexOf(son, i + bas.length)
                toplam += (if (kapanis < 0) s.length else kapanis) - i
                if (toplam > EN_COK_TARAMA) throw KitapDosyasiHatasi("Dosya bozuk: etiketleri kapanmıyor.")
                i = s.indexOf(bas, i + bas.length)
            }
        }
    }

    private fun zip(dosya: File): ZipFile = try {
        ZipFile(dosya)
    } catch (e: Exception) {
        throw KitapDosyasiHatasi("Dosya açılamadı (bozuk ya da desteklenmeyen sıkıştırma).")
    }

    private fun sinir(sb: StringBuilder) {
        if (sb.length > EN_BUYUK_METIN) throw KitapDosyasiHatasi("Kitabın metni çok büyük (en çok 20 MB). Dosyayı bölüp ayrı ayrı ekleyin.")
    }

    // ------------------------------------------------------------ HTML (EPUB)

    private val ATILAN = Regex("<(head|script|style|svg|math)\\b[^>]*>.*?</\\1\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    /** EPUB 3 içindekiler gezinmesi metne karışmasın (denetçi, 11.6). */
    private val NAV_TOC = Regex("<nav\\b[^>]*epub:type=\"toc\"[^>]*>.*?</nav\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val YORUM = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    /** Dosyanın teknik başlığı: `<?xml … ?>` ve `<!DOCTYPE … [ … ]>`; metin değildir (3.0.2). */
    private val BILDIRIM = Regex("<\\?.*?\\?>|<!DOCTYPE\\b(?:[^>\\[]++|\\[.*?\\])*+>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val CDATA = Regex("<!\\[CDATA\\[(.*?)\\]\\]>", RegexOption.DOT_MATCHES_ALL)
    /** EPUB dönüştürücüsünün sürümü: daha düşük sürümle eklenmiş aynı dosya yerinde yenilenir. */
    const val EPUB_METIN_SURUMU = 2
    private val ETIKET = Regex("<(/?)([a-zA-Z][a-zA-Z0-9:]*)([^>]*)>")
    private val BLOK = setOf("p", "div", "li", "blockquote", "tr", "section", "article", "aside", "dd", "dt", "pre", "table", "ul", "ol", "figure", "figcaption", "body", "footer", "header", "hr")

    private fun bildirimsiz(html: String): String =
        BILDIRIM.replace(CDATA.replace(YORUM.replace(html, "")) { it.groupValues[1].replace("&", "&amp;").replace("<", "&lt;") }, "")

    /** XHTML gövdesini Markdown'a çevirir. */
    internal fun htmlMd(html: String): String {
        val temiz = ATILAN.replace(NAV_TOC.replace(bildirimsiz(html), " "), " ")
        val sb = StringBuilder()
        val paragraf = StringBuilder()
        var baslik = 0
        fun bosalt() {
            val t = varliklar(paragraf.toString()).replace(Regex("[ \\t\\r\\n\\u00A0]+"), " ").trim()
            paragraf.setLength(0)
            if (t.isEmpty()) return
            if (baslik > 0) sb.append("#".repeat(baslik.coerceAtMost(6))).append(' ').append(kacir(t).trimStart('\\')).append("\n\n")
            else sb.append(t.split('\n').joinToString("\n") { kacir(it) }).append("\n\n")
        }
        var i = 0
        for (m in ETIKET.findAll(temiz)) {
            paragraf.append(temiz, i, m.range.first)
            i = m.range.last + 1
            val kapanis = m.groupValues[1] == "/"
            val ad = m.groupValues[2].lowercase().substringAfter(':')
            when {
                ad.length == 2 && ad[0] == 'h' && ad[1] in '1'..'6' -> {
                    bosalt()
                    baslik = if (kapanis) 0 else ad[1] - '0'
                }
                ad == "br" -> paragraf.append(' ')
                ad in BLOK -> bosalt()
                ad == "img" && !kapanis -> {
                    // Resmin yerine alt metni (varsa) yazılır.
                    val alt = Regex("alt=\"([^\"]*)\"").find(m.groupValues[3])?.groupValues?.get(1)?.trim().orEmpty()
                    if (alt.isNotEmpty()) paragraf.append(' ').append(alt).append(' ')
                }
            }
        }
        paragraf.append(temiz, i, temiz.length)
        bosalt()
        return sb.toString()
    }

    private val SAYFA_DISI = Regex("<(nav|footer|aside|form|noscript|template)\\b[^>]*>.*?</\\1\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

    /** Tek HTML sayfası (4.3.0): gezinme, altlık ve kod atılır, başlık ve paragraflar kalır. */
    fun htmlBelgesiMd(html: String): String = htmlMd(SAYFA_DISI.replace(html, " "))

    private fun yolBirlestir(taban: String, href: String): String {
        val h = href.substringBefore('#').let { h -> runCatching { java.net.URLDecoder.decode(h.replace("+", "%2B"), "UTF-8") }.getOrDefault(h) }
        val parcalar = ArrayList<String>()
        for (p in (if (h.startsWith("/")) h.drop(1) else taban + h).split('/')) {
            when (p) {
                "", "." -> Unit
                ".." -> if (parcalar.isNotEmpty()) parcalar.removeAt(parcalar.size - 1)
                else -> parcalar += p
            }
        }
        return parcalar.joinToString("/")
    }

    private fun nitelik(etiket: String, ad: String): String? =
        Regex("\\b$ad\\s*=\\s*(\"([^\"]*)\"|'([^']*)')").find(etiket)?.let { it.groupValues[2].ifEmpty { it.groupValues[3] } }

    /**
     * encryption.xml'de yazı tipi gizleme (IDPF, Adobe) dışında şifrelenmiş öğe var mı. Her EncryptedData ayrı
     * değerlendirilir: yazı tipi gizlemesiyle gerçek şifreleme aynı dosyada olabilir (denetçi, 11.6).
     */
    internal fun drmVar(sifre: String): Boolean {
        val gizleme = Regex("http://www\\.idpf\\.org/2008/embedding|http://ns\\.adobe\\.com/pdf/enc#RC")
        val ogeler = Regex("<(?:\\w+:)?EncryptedData\\b.*?</(?:\\w+:)?EncryptedData\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(sifre).map { it.value }.toList()
        if (ogeler.isEmpty()) return Regex("<(?:\\w+:)?EncryptedData\\b", RegexOption.IGNORE_CASE).containsMatchIn(sifre)
        return ogeler.any { !gizleme.containsMatchIn(it) }
    }

    /** EPUB → Markdown. DRM'li (şifreli içerikli) EPUB eklenemez. */
    fun epubMd(dosya: File): String = zip(dosya).use { z ->
        val sifre = z.oku("META-INF/encryption.xml")
        if (sifre != null && drmVar(sifre)) throw KitapDosyasiHatasi("Bu EPUB kopya korumalı (DRM); eklenemez.")
        val kap = z.oku("META-INF/container.xml") ?: throw KitapDosyasiHatasi("EPUB bozuk: container.xml yok.")
        val opfYol = Regex("<rootfile[^>]*>").findAll(kap).mapNotNull { nitelik(it.value, "full-path") }.firstOrNull()
            ?: throw KitapDosyasiHatasi("EPUB bozuk: içerik listesi bulunamadı.")
        val opf = z.oku(opfYol) ?: throw KitapDosyasiHatasi("EPUB bozuk: içerik listesi okunamadı.")
        val taban = opfYol.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        val ogeler = HashMap<String, Pair<String, String>>()
        for (m in Regex("<(opf:)?item\\b[^>]*>").findAll(opf)) {
            val id = nitelik(m.value, "id") ?: continue
            val href = nitelik(m.value, "href") ?: continue
            ogeler[id] = href to (nitelik(m.value, "media-type") ?: "")
        }
        val sira = Regex("<(opf:)?itemref\\b[^>]*>").findAll(opf).mapNotNull { nitelik(it.value, "idref") }.distinct().toList()
        val baslik = Regex("<dc:title[^>]*>(.*?)</dc:title>", RegexOption.DOT_MATCHES_ALL).find(opf)?.groupValues?.get(1)?.let { varliklar(it).trim() }
        val sb = StringBuilder()
        var okunan = 0L
        for (id in sira) {
            val (href, tur) = ogeler[id] ?: continue
            if (tur.isNotEmpty() && "html" !in tur) continue
            val html = z.oku(yolBirlestir(taban, href)) ?: continue
            // Açılınca devleşen (sıkıştırma bombası) dosya sonsuza kadar sürmesin.
            okunan += html.length
            if (okunan > EN_COK_TARAMA / 2) throw KitapDosyasiHatasi("EPUB bozuk: içeriği çok büyük.")
            sb.append(htmlMd(html))
            sinir(sb)
        }
        if (sb.isBlank()) throw KitapDosyasiHatasi("EPUB'da okunabilir metin bulunamadı.")
        // Başlık yoksa kitabın adı ilk başlık olur (künye tahmini için).
        if (!sb.trimStart().startsWith("#") && !baslik.isNullOrBlank()) sb.insert(0, "# ${kacir(baslik)}\n\n")
        sb.toString()
    }

    // ------------------------------------------------------------ DOCX

    private val W_P = Regex("<w:p\\b[^>]*/>|<w:p\\b[^>]*>(.*?)</w:p>", RegexOption.DOT_MATCHES_ALL)
    private val W_PARCA = Regex("<w:t\\b[^>]*>(.*?)</w:t>|<w:t\\b[^>]*/>|<w:(tab|br|cr)\\b[^>]*/?>|<w:delText\\b[^>]*>.*?</w:delText>", RegexOption.DOT_MATCHES_ALL)

    /** Biçem kimliği → başlık düzeyi (1…): "heading N" adlı biçemler ve ana hat düzeyi taşıyanlar. */
    private fun docxBasliklar(stiller: String?): Map<String, Int> {
        if (stiller == null) return emptyMap()
        val sonuc = HashMap<String, Int>()
        for (m in Regex("<w:style\\b([^>]*)>(.*?)</w:style>", RegexOption.DOT_MATCHES_ALL).findAll(stiller)) {
            val id = nitelik(m.groupValues[1], "w:styleId") ?: continue
            val govde = m.groupValues[2]
            val ad = Regex("<w:name\\b[^>]*w:val=\"([^\"]*)\"").find(govde)?.groupValues?.get(1)?.lowercase().orEmpty()
            val duzey = Regex("^(heading|başlık|baslik)\\s*(\\d)$").find(ad)?.groupValues?.get(2)?.toIntOrNull()
                ?: if (ad == "title") 1 else null
                ?: Regex("<w:outlineLvl\\b[^>]*w:val=\"(\\d)\"").find(govde)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
            if (duzey != null && duzey in 1..6) sonuc[id] = duzey
        }
        return sonuc
    }

    /** DOCX → Markdown. */
    fun docxMd(dosya: File): String = zip(dosya).use { z ->
        val belge = z.oku("word/document.xml") ?: throw KitapDosyasiHatasi("Word dosyası bozuk: document.xml yok.")
        val basliklar = docxBasliklar(z.oku("word/styles.xml"))
        val sb = StringBuilder()
        val govde = belge.substringAfter("<w:body", belge)
        for (p in W_P.findAll(govde)) {
            val ic = p.groupValues[1]
            if (ic.isEmpty()) continue
            val stil = Regex("<w:pStyle\\b[^>]*w:val=\"([^\"]*)\"").find(ic)?.groupValues?.get(1)
            val duzey = stil?.let { basliklar[it] }
                ?: Regex("<w:pPr>.*?<w:outlineLvl\\b[^>]*w:val=\"(\\d)\".*?</w:pPr>", RegexOption.DOT_MATCHES_ALL).find(ic)?.groupValues?.get(1)?.toIntOrNull()?.plus(1)
            val metin = StringBuilder()
            for (r in W_PARCA.findAll(ic)) {
                when {
                    r.value.startsWith("<w:delText") -> Unit // silinmiş (izlenen değişiklik) metin
                    r.groupValues[2] == "tab" -> metin.append(' ')
                    r.groupValues[2] == "br" || r.groupValues[2] == "cr" -> metin.append('\n')
                    else -> metin.append(varliklar(r.groupValues[1]))
                }
            }
            val t = metin.toString().replace(Regex("[ \\t\\u00A0]+"), " ").trim()
            if (t.isEmpty()) continue
            if (duzey != null && duzey in 1..6 && t.length <= 200) {
                sb.append("#".repeat(duzey)).append(' ').append(kacir(t.replace('\n', ' ')).trimStart('\\')).append("\n\n")
            } else {
                sb.append(t.split('\n').joinToString("\n") { kacir(it.trim()) }).append("\n\n")
            }
            sinir(sb)
        }
        if (sb.isBlank()) throw KitapDosyasiHatasi("Word dosyasında okunabilir metin bulunamadı.")
        sb.toString()
    }

    // ------------------------------------------------------------ OpenITI mARkdown

    /** Dosya OpenITI mARkdown mı (ilk satırdaki sihirli işaret). */
    fun openItiMi(ilk: String): Boolean = ilk.trimStart('\uFEFF').startsWith("######OpenITI#")

    private val ITI_SAYFA = Regex("\\s*PageV\\d+P\\d+\\s*")
    private val ITI_MS = Regex("\\s*\\bms\\d+\\b\\s*")
    private val ITI_ISARET = Regex("@[A-Z]{2,3}@|@\\d{2,3}\\b|#~:[^:]*:")

    private fun itiSatir(s: String): String =
        ITI_ISARET.replace(ITI_MS.replace(ITI_SAYFA.replace(s, " "), " "), "").replace("%~%", " … ").replace(Regex("\\s+"), " ").trim()

    /** OpenITI mARkdown → Markdown. Üst bilgi (#META#) atılır. */
    fun openItiMd(metin: String): String {
        val sb = StringBuilder()
        val paragraf = StringBuilder()
        fun bosalt() {
            val t = paragraf.toString().trim()
            paragraf.setLength(0)
            if (t.isNotEmpty()) sb.append(kacir(t)).append("\n\n")
        }
        var ustBilgi = true
        for (ham in metin.lineSequence()) {
            val s = ham.trimEnd()
            if (ustBilgi) {
                if (s.startsWith("#META#Header#End")) ustBilgi = false
                if (s.startsWith("#META#") || s.startsWith("######OpenITI#")) continue
                ustBilgi = false
            }
            when {
                s.startsWith("### ") -> {
                    bosalt()
                    val govde = s.removePrefix("### ")
                    val cizgi = govde.takeWhile { it == '|' }.length
                    val duzey = if (cizgi > 0) cizgi.coerceAtMost(6) else 3
                    val t = itiSatir(govde.drop(cizgi).trimStart('$', '@', ' '))
                    if (t.isNotEmpty()) sb.append("#".repeat(duzey)).append(' ').append(kacir(t).trimStart('\\')).append("\n\n")
                }
                s.startsWith("# ") -> { bosalt(); paragraf.append(itiSatir(s.removePrefix("# "))).append(' ') }
                s.startsWith("~~") -> paragraf.append(itiSatir(s.removePrefix("~~"))).append(' ')
                s.isBlank() -> Unit
                s.startsWith("#") -> Unit // bilinmeyen yönerge satırı
                else -> paragraf.append(itiSatir(s)).append(' ')
            }
            sinir(sb)
        }
        bosalt()
        return sb.toString()
    }
}
