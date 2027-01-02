package tr.mehaz.app

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Küçük Word (.docx) yazıcısı (4.3.0, K106): yalnız paragraflar ve biçemler. Arapça parçalar sağdan sola işaretlenir;
 * Word karışık satırı böylece doğru dizer.
 */
internal class WordYazici {
    enum class Bicem(val kimlik: String) { AD("Title"), BILGI("Bilgi"), BASLIK("Heading1"), ESER("Heading2"), METIN("Normal"), ALINTI("Quote"), KAYNAK("Kaynak"), KUNYE("Bibliography") }

    private val govde = StringBuilder()

    /** [onek]: satırın başındaki kalın yazı. Metindeki satır sonları korunur. */
    fun paragraf(bicem: Bicem, metin: String, onek: String = "") {
        govde.append("<w:p><w:pPr><w:pStyle w:val=\"${bicem.kimlik}\"/>")
        if (sagdanSola(metin)) govde.append("<w:bidi/>")
        govde.append("</w:pPr>")
        if (onek.isNotEmpty()) parca(onek, arapca = false, kalin = true)
        for ((p, ar) in parcala(metin)) parca(p, ar, kalin = false)
        govde.append("</w:p>")
    }

    private fun parca(metin: String, arapca: Boolean, kalin: Boolean) {
        govde.append("<w:r>")
        if (arapca || kalin) govde.append("<w:rPr>").append(if (kalin) "<w:b/>" else "").append(if (arapca) "<w:rtl/>" else "").append("</w:rPr>")
        metin.split('\n').forEachIndexed { i, s ->
            if (i > 0) govde.append("<w:br/>")
            if (s.isNotEmpty()) govde.append("<w:t xml:space=\"preserve\">").append(kacir(s)).append("</w:t>")
        }
        govde.append("</w:r>")
    }

    fun dosya(): ByteArray {
        val o = ByteArrayOutputStream()
        ZipOutputStream(o).use { z ->
            fun ekle(ad: String, icerik: String) { z.putNextEntry(ZipEntry(ad)); z.write((BAS + icerik).toByteArray(Charsets.UTF_8)); z.closeEntry() }
            ekle("[Content_Types].xml", TURLER)
            ekle("_rels/.rels", """<Relationships xmlns="$PAKET"><Relationship Id="rId1" Type="$BAG/officeDocument" Target="word/document.xml"/></Relationships>""")
            ekle("word/_rels/document.xml.rels", """<Relationships xmlns="$PAKET"><Relationship Id="rId1" Type="$BAG/styles" Target="styles.xml"/></Relationships>""")
            ekle("word/styles.xml", BICEMLER)
            ekle("word/document.xml", """<w:document xmlns:w="$W"><w:body>$govde<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1417" w:right="1417" w:bottom="1417" w:left="1417" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr></w:body></w:document>""")
        }
        return o.toByteArray()
    }

    companion object {
        /** İlk harfi Arapça olan paragraf sağdan başlar. */
        fun sagdanSola(s: String): Boolean = s.firstOrNull { it.isLetter() }?.let { KutuphaneListesi.arapcaMi(it.toString()) } == true

        /** Metni (parça, Arapça mı) diye böler; iki Arapça kelime arasındaki boşluk ve noktalama Arapçaya aittir. */
        internal fun parcala(s: String): List<Pair<String, Boolean>> {
            val l = ArrayList<Pair<String, Boolean>>()
            var bas = 0
            while (bas < s.length) {
                val ilk = (bas until s.length).firstOrNull { arapca(s[it]) }
                if (ilk == null) { l += s.substring(bas) to false; break }
                if (ilk > bas) l += s.substring(bas, ilk) to false
                var son: Int = ilk
                var i: Int = ilk + 1
                while (i < s.length && !(s[i].isLetter() && !arapca(s[i])) && s[i] != '\n') { if (arapca(s[i])) son = i; i++ }
                l += s.substring(ilk, son + 1) to true
                bas = son + 1
            }
            return l
        }

        private fun arapca(c: Char) = KutuphaneListesi.arapcaMi(c.toString())

        /** XML'de yeri olmayan denetim karakterleri atılır. */
        private fun kacir(s: String): String = buildString(s.length) {
            for (c in s) when {
                c == '&' -> append("&amp;")
                c == '<' -> append("&lt;")
                c == '>' -> append("&gt;")
                c == '\t' -> append(' ')
                c < ' ' || c == '\uFFFE' || c == '\uFFFF' -> Unit
                else -> append(c)
            }
        }

        private const val BAS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
        private const val W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
        private const val PAKET = "http://schemas.openxmlformats.org/package/2006/relationships"
        private const val BAG = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        private const val TUR = "application/vnd.openxmlformats-officedocument.wordprocessingml"
        private const val TURLER = """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="$TUR.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="$TUR.styles+xml"/></Types>"""

        private fun bicem(b: Bicem, ad: String, p: String = "", r: String = "", sonraki: Bicem = Bicem.METIN) =
            """<w:style w:type="paragraph" w:styleId="${b.kimlik}"${if (b == Bicem.METIN) " w:default=\"1\"" else ""}><w:name w:val="$ad"/>""" +
                (if (b == Bicem.METIN) "" else """<w:basedOn w:val="Normal"/><w:next w:val="${sonraki.kimlik}"/>""") + """<w:qFormat/><w:pPr>$p</w:pPr><w:rPr>$r</w:rPr></w:style>"""

        private val BICEMLER = """<w:styles xmlns:w="$W"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:eastAsia="Calibri" w:cs="Traditional Arabic"/><w:sz w:val="22"/><w:szCs w:val="30"/><w:lang w:val="tr-TR" w:bidi="ar-SA"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="120" w:line="276" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults>""" +
            bicem(Bicem.METIN, "Normal") +
            bicem(Bicem.AD, "Title", """<w:spacing w:after="40"/>""", """<w:b/><w:bCs/><w:sz w:val="40"/><w:szCs w:val="44"/>""") +
            bicem(Bicem.BILGI, "Bilgi", """<w:spacing w:after="240"/>""", """<w:color w:val="666666"/><w:sz w:val="20"/>""") +
            bicem(Bicem.BASLIK, "heading 1", """<w:keepNext/><w:spacing w:before="360" w:after="120"/><w:outlineLvl w:val="0"/>""", """<w:b/><w:bCs/><w:color w:val="1B4332"/><w:sz w:val="30"/><w:szCs w:val="36"/>""") +
            bicem(Bicem.ESER, "heading 2", """<w:keepNext/><w:spacing w:before="240" w:after="80"/><w:outlineLvl w:val="1"/>""", """<w:b/><w:bCs/><w:sz w:val="24"/><w:szCs w:val="32"/>""") +
            bicem(Bicem.ALINTI, "Quote", """<w:keepNext/><w:spacing w:after="60"/><w:ind w:left="340" w:right="340"/>""") +
            bicem(Bicem.KAYNAK, "Kaynak", """<w:spacing w:after="200"/><w:ind w:left="340" w:right="340"/>""", """<w:color w:val="666666"/><w:sz w:val="19"/><w:szCs w:val="26"/>""") +
            bicem(Bicem.KUNYE, "Bibliography", """<w:ind w:left="567" w:hanging="567"/>""", sonraki = Bicem.KUNYE) +
            "</w:styles>"
    }
}
