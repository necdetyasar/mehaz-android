package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/** Bozuk ya da kötü niyetli dosya (4.2.0, K104): uygulama çökmez, takılmaz; en kötü ihtimalle "eklenemedi" der. */
class BozukDosyaTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun zip(parcalar: Map<String, String>): File = File(klasor.root, "d.zip").also { f ->
        ZipOutputStream(f.outputStream()).use { z -> parcalar.forEach { (ad, m) -> z.putNextEntry(ZipEntry(ad)); z.write(m.toByteArray()); z.closeEntry() } }
    }
    private fun epub(govde: String, opf: String = OPF) = zip(mapOf("META-INF/container.xml" to """<rootfile full-path="o/c.opf"/>""", "o/c.opf" to opf, "o/b.xhtml" to govde))
    private fun docx(govde: String) = zip(mapOf("word/document.xml" to govde, "word/styles.xml" to """<w:style w:styleId="B1"><w:name w:val="heading 1"/></w:style>"""))

    /** Beklenen hata dışında bir şey çıkmaz; tek dosya [sn] saniyeden uzun sürmez. */
    private fun dene(ad: String, sn: Int = 10, is_: () -> Unit) {
        val t = System.nanoTime()
        try { is_() } catch (e: KitapDosyasiHatasi) { }
        val gecen = (System.nanoTime() - t) / 1_000_000
        assertEquals("$ad: $gecen ms", true, gecen < sn * 1000)
    }

    @Test fun kapanmayanEtiketlerTakmaz() {
        val n = 400_000
        for (p in listOf("<!--", "<![CDATA[", "<?", "<a ", "<style>", "<p", "<!DOCTYPE [", "<nav epub:type=\"toc\">", "&#", "<h1>")) {
            dene("epub $p") { Bicimler.epubMd(epub("<body><p>Uydurma</p>" + p.repeat(n))) }
        }
        for (p in listOf("<w:p>", "<w:p ", "<w:t>", "<w:p><w:t>", "<w:pPr>")) dene("docx $p") { Bicimler.docxMd(docx("<w:body>" + p.repeat(n))) }
        dene("uzun DOCTYPE") { Bicimler.epubMd(epub("<!DOCTYPE html [" + "<!ENTITY a \"b\">".repeat(100_000) + "]><p>Uydurma</p>")) }
        dene("derin iç içe") { Bicimler.epubMd(epub("<div>".repeat(n) + "Uydurma")) }
    }

    @Test fun ayniParcaBinlerceKez() = dene("sıra", 30) {
        Bicimler.epubMd(epub("<br/>".repeat(1_000_000), OPF.replace("<itemref idref=\"b\"/>", "<itemref idref=\"b\"/>".repeat(100_000))))
    }

    @Test fun rastgeleBozulanDosyalar() {
        val r = Random(42)
        val epub = "<?xml version=\"1.0\"?><html><body><h1>Uydurma bölüm</h1><p>Metin &amp; <b>kalın</b> &#1575;</p><!-- y --></body></html>"
        val docx = "<w:body><w:p><w:pPr><w:pStyle w:val=\"B1\"/></w:pPr><w:r><w:t>Uydurma</w:t></w:r></w:p><w:p><w:t>Metin</w:t><w:br/></w:p></w:body>"
        val samile = "{\"book_id\":1,\"page_id\":1,\"part\":\"1\",\"page\":1,\"body\":\"<span data-type='title' id=toc-1>كتاب</span> نص\",\"foot\":\"\"}\n".repeat(3)
        val md = "# Başlık\n\nMetin **kalın** [a](b)\n\n| a | b |\n\n1. madde\n"
        fun boz(s: String): String {
            val b = StringBuilder(s)
            repeat(r.nextInt(1, 6)) {
                val i = r.nextInt(b.length)
                when (r.nextInt(4)) {
                    0 -> b.setCharAt(i, "<>&\"'{}[]\\\u0000\uD800#|é".random(r))
                    1 -> b.delete(i, minOf(b.length, i + r.nextInt(1, 30))).also { x -> if (x.isEmpty()) x.append(' ') }
                    2 -> b.insert(i, b.substring(i, minOf(b.length, i + 40)).repeat(r.nextInt(1, 200)))
                    else -> b.insert(i, listOf("&#99999999999;", "&#xD800;", "%zz", "\u202E", "-9999999999999", "1e999", "</w:p>", "<!--", "]]>").random(r))
                }
            }
            return b.toString()
        }
        val f = File(klasor.root, "p.jsonl")
        repeat(400) { n ->
            dene("epub $n") { BelgeMetni.md(Bicimler.epubMd(epub(boz(epub), if (n % 3 == 0) boz(OPF) else OPF))) }
            dene("docx $n") { BelgeMetni.md(Bicimler.docxMd(docx(boz(docx)))) }
            dene("md $n") { BelgeMetni.md(boz(md)); BelgeMetni.txt(boz(md)) }
            dene("temizle $n") {
                // Temizlenen HTML'de çalışabilen hiçbir şey kalmaz.
                val c = HtmlTemizleyici.temizle(boz("<p onclick='x()'>a<img src=x onerror=alert(1)><a href='javascript:x'>b</a><script>s()</script><svg/onload=x></p>"))
                val etiketler = Regex("<[^>]*>").findAll(c).map { it.value.lowercase() }.toList()
                assertEquals(c, true, etiketler.none { t -> "<script" in t || "<svg" in t || Regex("""\son\w+\s*=(?=([^"]*"[^"]*")*[^"]*$)""").containsMatchIn(t) || "href=\"javascript" in t })
            }
            dene("şamile $n") { f.writeText(boz(samile)); SamileDosyasi.tara(f).let { d -> d.ciltler.forEach { c -> d.icerik(c) } } }
        }
        // Rastgele baytlar: zip bile değil.
        repeat(100) { n -> f.writeBytes(r.nextBytes(r.nextInt(1, 5000))); dene("bayt $n") { Bicimler.epubMd(f) }; dene("bayt $n") { BelgeMetni.txt(BelgeMetni.coz(f.readBytes()).metin) } }
    }

    private companion object {
        const val OPF = """<package><metadata><dc:title>Uydurma</dc:title></metadata><manifest><item id="b" href="b.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="b"/></spine></package>"""
    }
}
