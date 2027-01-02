package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.kitap.Defter
import java.util.TimeZone

class DefterAktarimiTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val gun = 1796947200000L // 11 Aralık 2026 00:00 UTC

    private fun vurgu(id: String, sayfa: Int, alinti: String, not: String = "", renk: Int = 1, belirsiz: Boolean = false) =
        Defter.Kayit(Defter.Tur.VURGU, id, "k1", "Fetvalar", "Müellif", null, sayfa, null, renk, alinti, not, gun, konumBelirsiz = belirsiz)

    private val yerImi = Defter.Kayit(Defter.Tur.YER_IMI, "y", "k2", "Minhâc", null, null, 7, "Namaz Bahsi", 0, "", "", gun)
    private val pasaj = Defter.Kayit(
        Defter.Tur.PASAJ, "p", "k1", "Fetvalar", "Müellif", null, 3, "Taharet", 0, "… abdest *alınır* …", "", gun,
        isaretler = listOf(2..7), terimler = listOf("abdest"),
    )

    private val bolumler = listOf(
        DefterAktarimi.Bolum("Vurgular ve notlar", listOf(vurgu("a", 12, "İlim ehli", not = "Delillere bak", renk = 2), vurgu("b", 2, "İkinci", belirsiz = true))),
        DefterAktarimi.Bolum("Yer İmleri", listOf(yerImi)),
        DefterAktarimi.Bolum("Pasajlar", listOf(pasaj)),
        DefterAktarimi.Bolum("Boş", emptyList()),
    )

    @Test fun markdown() {
        val md = DefterAktarimi.yaz(bolumler, DefterAktarimi.Bicim.MARKDOWN, gun, utc)
        assertEquals(
            """# Defterim

Me'haz · 11 Aralık 2026 · 4 kayıt

## Vurgular ve notlar

### Fetvalar — Müellif

> İkinci

*s. 2 · sarı vurgu · 11 Ara 2026 · konum belirsiz*

> İlim ehli

**Not:** Delillere bak

*s. 12 · yeşil vurgu · 11 Ara 2026*

## Yer İmleri

### Minhâc

- Namaz Bahsi
  *s. 7 · 11 Ara 2026*

## Pasajlar

### Fetvalar — Müellif

> … abdest *alınır* …

*s. 3 · Taharet · 11 Ara 2026*
""",
            md,
        )
    }

    @Test fun metin() {
        val t = DefterAktarimi.yaz(bolumler, DefterAktarimi.Bicim.METIN, gun, utc)
        assertTrue(t.startsWith("DEFTERİM\n\nMe'haz · 11 Aralık 2026 · 4 kayıt\n\nVURGULAR VE NOTLAR\n"))
        assertTrue("“İlim ehli”\nNot: Delillere bak\n  (s. 12 · yeşil vurgu · 11 Ara 2026)\n" in t)
        assertTrue("• Namaz Bahsi\n  (s. 7 · 11 Ara 2026)\n" in t)
        assertTrue("(s. 2 · sarı vurgu · 11 Ara 2026 · konum belirsiz)" in t)
        assertTrue("Boş" !in t && "BOŞ" !in t)
    }

    private fun oku(dosya: ByteArray): Map<String, org.w3c.dom.Document> {
        val m = LinkedHashMap<String, org.w3c.dom.Document>()
        java.util.zip.ZipInputStream(dosya.inputStream()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                m[e.name] = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(z.readBytes().inputStream())
            }
        }
        return m
    }

    private fun org.w3c.dom.Element.hepsi(ad: String) = getElementsByTagName(ad).let { l -> (0 until l.length).map { l.item(it) as org.w3c.dom.Element } }

    @Test fun wordKaynakcayla() {
        val arapca = vurgu("c", 5, "قال <b> & \u0001الماء طهور\niki")
        val dosya = DefterAktarimi.word(bolumler + DefterAktarimi.Bolum("Arapça", listOf(arapca)), gun, { if (it.kitapId == "k1") "Müellif, Fetvalar, 2. cilt" else "Minhâc" }, utc)
        val m = oku(dosya)
        assertEquals(setOf("[Content_Types].xml", "_rels/.rels", "word/_rels/document.xml.rels", "word/styles.xml", "word/document.xml"), m.keys)
        val p = m.getValue("word/document.xml").documentElement.hepsi("w:p")
        val satirlar = p.map { e -> e.hepsi("w:pStyle").single().getAttribute("w:val") to e.textContent }
        assertEquals("Title" to "Defterim", satirlar[0])
        assertEquals("Bilgi" to "Me'haz · 11 Aralık 2026 · 5 kayıt", satirlar[1])
        assertTrue(("Quote" to "“İlim ehli”") in satirlar && ("Quote" to "Not: Delillere bak") in satirlar && ("Quote" to "Namaz Bahsi") in satirlar)
        assertTrue(("Kaynak" to "s. 2 · sarı vurgu · 11 Ara 2026 · konum belirsiz") in satirlar)
        // Kaynakça en sonda, her kitap bir kez, ada göre sıralı.
        assertEquals(listOf("Heading1" to "Kaynakça", "Bibliography" to "Minhâc", "Bibliography" to "Müellif, Fetvalar, 2. cilt"), satirlar.takeLast(3))
        // Arapça alıntı sağdan başlar; yalnız Arapça parçalar sağdan sola işaretlidir, XML'e uymayan karakter atılır.
        val a = p.single { "الماء" in it.textContent }
        assertEquals(1, a.hepsi("w:bidi").size)
        assertEquals("“قال <b> & الماء طهور" + "iki”", a.textContent)
        assertEquals(listOf("قال", "الماء طهور"), a.hepsi("w:r").filter { it.hepsi("w:rtl").isNotEmpty() }.map { it.textContent })
        assertEquals(1, a.hepsi("w:br").size)
        // Kullanılan her biçem tanımlı.
        assertTrue(satirlar.map { it.first }.toSet().minus(m.getValue("word/styles.xml").documentElement.hepsi("w:style").map { it.getAttribute("w:styleId") }.toSet()).isEmpty())
        System.getenv("MEHAZ_WORD")?.let { java.io.File(it).writeBytes(dosya) }
    }

    @Test fun dosyaAdi() {
        assertEquals("Defterim-2026-12-11.md", DefterAktarimi.dosyaAdi(DefterAktarimi.Bicim.MARKDOWN, gun, utc))
        assertEquals("Defterim-2026-12-11.docx", DefterAktarimi.dosyaAdi(DefterAktarimi.Bicim.WORD, gun, utc))
        assertEquals("Defterim-2026-12-11.txt", DefterAktarimi.dosyaAdi(DefterAktarimi.Bicim.METIN, gun, utc))
    }
}
