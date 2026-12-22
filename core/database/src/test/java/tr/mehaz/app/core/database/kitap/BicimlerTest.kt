package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Görev 11.5: EPUB, DOCX, OpenITI çevirisi (uydurma dosyalarla). */
class BicimlerTest {

    private fun zip(dosyalar: Map<String, String>): File {
        val f = File.createTempFile("bicim", ".zip")
        f.deleteOnExit()
        ZipOutputStream(f.outputStream()).use { z ->
            for ((ad, icerik) in dosyalar) {
                z.putNextEntry(ZipEntry(ad))
                z.write(icerik.toByteArray())
                z.closeEntry()
            }
        }
        return f
    }

    @Test fun epubOkumaSirasiVeBasliklar() {
        val f = zip(
            mapOf(
                "mimetype" to "application/epub+zip",
                "META-INF/container.xml" to """<?xml version="1.0"?><container><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>""",
                "OEBPS/content.opf" to """<package><metadata><dc:title>Deneme Kitabı</dc:title></metadata>
                    <manifest><item id="b" href="Text/b.xhtml" media-type="application/xhtml+xml"/><item id="a" href="Text/a%20bir.xhtml" media-type="application/xhtml+xml"/>
                    <item id="css" href="s.css" media-type="text/css"/></manifest><spine><itemref idref="a"/><itemref idref="b"/></spine></package>""",
                "OEBPS/Text/a bir.xhtml" to """<html><head><title>x</title><style>p{}</style></head><body><h1>Birinci Bölüm</h1>
                    <p>İlk paragraf &amp; devamı, <b>kalın</b> söz.</p><p>Yıldızlı *metin* ve [köşeli].</p></body></html>""",
                "OEBPS/Text/b.xhtml" to """<html><body><h2>باب الطهارة</h2><p>قال المصنف رحمه الله تعالى</p><div>- liste sanılmasın</div></body></html>""",
            ),
        )
        val md = Bicimler.epubMd(f)
        assertTrue(md, md.indexOf("# Birinci Bölüm") < md.indexOf("## باب الطهارة"))
        val ic = BelgeMetni.md(md)
        val metin = ic.sayfalar.joinToString("\n") { s -> s.bloklar.joinToString("\n") { it.last() } }
        assertTrue(metin, metin.contains("İlk paragraf & devamı, kalın söz."))
        assertTrue(metin, metin.contains("Yıldızlı *metin* ve [köşeli]."))
        assertTrue(metin, metin.contains("- liste sanılmasın"))
        assertEquals(listOf("Birinci Bölüm", "باب الطهارة"), ic.icindekiler.map { it.baslik })
    }

    @Test fun epubTeknikBasligiMetneKarismaz() {
        val sayfa = """<?xml version="1.0" encoding="utf-8"?>
            <!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.1//EN" "http://www.w3.org/TR/xhtml11/DTD/xhtml11.dtd" [ <!ENTITY uydurma "<b>x</b>"> ]>
            <?xml-stylesheet href="s.css" type="text/css"?>
            <html xmlns="http://www.w3.org/1999/xhtml"><body><p>Uydurma ilk söz.</p><p><![CDATA[a < b & c]]></p><p>5 &lt; 7 ve soru?&gt; işareti</p></body></html>"""
        assertEquals("Uydurma ilk söz.\n\na < b & c\n\n5 < 7 ve soru?> işareti", Bicimler.htmlMd(sayfa).trim().replace("\\", ""))
        assertEquals("قال المصنف", Bicimler.htmlMd("<!DOCTYPE html><html><body><p>قال المصنف</p></body></html>").trim())
    }

    @Test fun drmliEpubReddedilir() {
        val f = zip(
            mapOf(
                "META-INF/container.xml" to """<container><rootfiles><rootfile full-path="c.opf"/></rootfiles></container>""",
                "META-INF/encryption.xml" to """<encryption><enc:EncryptedData><enc:EncryptionMethod Algorithm="http://www.w3.org/2001/04/xmlenc#aes128-cbc"/></enc:EncryptedData></encryption>""",
                "c.opf" to "<package/>",
            ),
        )
        try {
            Bicimler.epubMd(f)
            fail("DRM'li EPUB kabul edildi")
        } catch (e: KitapDosyasiHatasi) {
            assertTrue(e.message!!.contains("DRM"))
        }
    }

    /** Denetçi (11.6): yazı tipi gizlemesiyle gerçek şifreleme aynı dosyada; EPUB 3 içindekiler gezinmesi metne girmez. */
    @Test fun drmKarisikVeNavAtilir() {
        val gizleme = """<EncryptedData xmlns="http://www.w3.org/2001/04/xmlenc#"><EncryptionMethod Algorithm="http://www.idpf.org/2008/embedding"/><CipherData><CipherReference URI="f.otf"/></CipherData></EncryptedData>"""
        val gercek = """<EncryptedData xmlns="http://www.w3.org/2001/04/xmlenc#"><EncryptionMethod Algorithm="http://www.w3.org/2001/04/xmlenc#aes128-cbc"/><CipherData><CipherReference URI="b.xhtml"/></CipherData></EncryptedData>"""
        assertFalse(Bicimler.drmVar("<encryption>$gizleme</encryption>"))
        assertTrue(Bicimler.drmVar("<encryption>$gizleme$gercek</encryption>"))
        val md = Bicimler.htmlMd("""<html><body><nav epub:type="toc"><ol><li>Bölüm listesi</li></ol></nav><p>Asıl metin</p></body></html>""")
        assertFalse(md, md.contains("Bölüm listesi"))
        assertTrue(md, md.contains("Asıl metin"))
    }

    @Test fun docxBaslikVeParagraf() {
        val f = zip(
            mapOf(
                "word/styles.xml" to """<w:styles><w:style w:type="paragraph" w:styleId="Balk1"><w:name w:val="heading 1"/></w:style>
                    <w:style w:type="paragraph" w:styleId="Ozel"><w:name w:val="Bölüm"/><w:pPr><w:outlineLvl w:val="1"/></w:pPr></w:style></w:styles>""",
                "word/document.xml" to """<w:document><w:body>
                    <w:p><w:pPr><w:pStyle w:val="Balk1"/></w:pPr><w:r><w:t>Giriş</w:t></w:r></w:p>
                    <w:p><w:r><w:t xml:space="preserve">Birinci </w:t></w:r><w:r><w:t>cümle</w:t><w:tab/><w:t>&amp; ikinci.</w:t></w:r><w:del><w:r><w:delText>silinen</w:delText></w:r></w:del></w:p>
                    <w:p/>
                    <w:p><w:pPr><w:pStyle w:val="Ozel"/></w:pPr><w:r><w:t>Alt Bölüm</w:t></w:r></w:p>
                    <w:p><w:r><w:t>1. madde gibi görünen satır</w:t></w:r></w:p>
                    </w:body></w:document>""",
            ),
        )
        val md = Bicimler.docxMd(f)
        val ic = BelgeMetni.md(md)
        assertEquals(listOf("Giriş", "Alt Bölüm"), ic.icindekiler.map { it.baslik })
        val metin = ic.sayfalar.joinToString("\n") { s -> s.bloklar.joinToString("\n") { it.last() } }
        assertTrue(metin, metin.contains("Birinci cümle & ikinci."))
        assertFalse(metin, metin.contains("silinen"))
        assertTrue(metin, metin.contains("1. madde gibi görünen satır"))
    }

    @Test fun openIti() {
        val t = """######OpenITI#

#META# 000.SortField	:: Shamela_0001
#META# 999.MiscINFO	:: NODATA
#META#Header#End#

PageV01P001
### | كتاب الطهارة
# قال المصنف رحمه الله ms0001 تعالى:
~~ باب المياه PageV01P002 لا يجوز رفع الحدث إلا بالماء المطلق.
### || باب التيمم
# وهو القصد إلى %~% الصعيد الطيب
"""
        assertTrue(Bicimler.openItiMi(t))
        val ic = BelgeMetni.md(Bicimler.openItiMd(t))
        assertEquals(listOf("كتاب الطهارة", "باب التيمم"), ic.icindekiler.map { it.baslik })
        val metin = ic.sayfalar.joinToString("\n") { s -> s.bloklar.joinToString("\n") { it.last() } }
        assertTrue(metin, metin.contains("قال المصنف رحمه الله تعالى: باب المياه لا يجوز رفع الحدث إلا بالماء المطلق."))
        assertFalse(metin, metin.contains("Page") || metin.contains("META") || metin.contains("ms0"))
    }
}
