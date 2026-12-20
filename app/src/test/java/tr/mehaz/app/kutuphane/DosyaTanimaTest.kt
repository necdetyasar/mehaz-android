package tr.mehaz.app.kutuphane

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Görev 11.5: eklenen dosyanın türü içerikten, addan ve MIME'den tanınır (uydurma baytlar). */
class DosyaTanimaTest {
    private fun b(vararg x: Int) = ByteArray(x.size) { x[it].toByte() } + ByteArray(20)
    private fun s(t: String) = t.toByteArray(Charsets.ISO_8859_1)

    @Test fun imzalar() {
        assertEquals(DosyaTuru.PDF, DosyaTanima.bul(s("%PDF-1.7\n"), "a.bin", null))
        assertEquals(DosyaTuru.GORSEL, DosyaTanima.bul(b(0xFF, 0xD8, 0xFF, 0xE0), null, null))
        assertEquals(DosyaTuru.GORSEL, DosyaTanima.bul(b(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A), null, null))
        assertEquals(DosyaTuru.GORSEL, DosyaTanima.bul(s("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ") + ByteArray(8), null, null))
        assertEquals(DosyaTuru.GORSEL, DosyaTanima.bul(s("\u0000\u0000\u0000\u0018ftypheic") + ByteArray(8), null, null))
        assertEquals(DosyaTuru.EPUB, DosyaTanima.bul(s("PK\u0003\u0004\u0014\u0000\u0000\u0000\u0000\u0000mimetypeapplication/epub+zip"), "kitap.zip", null))
        assertEquals(DosyaTuru.DOCX, DosyaTanima.bul(s("PK\u0003\u0004\u0014\u0000\u0006\u0000"), "Risale.docx", null))
        assertNull(DosyaTanima.bul(s("PK\u0003\u0004\u0014\u0000\u0006\u0000"), "arsiv.zip", null))
        assertEquals(DosyaTuru.OPENITI, DosyaTanima.bul("######OpenITI#\n\n#META# x".toByteArray(), "0179MalikIbnAnas.Muwatta-ara1", null))
        assertEquals(DosyaTuru.OPENITI, DosyaTanima.bul("\uFEFF######OpenITI#\n".toByteArray(), null, null))
    }

    @Test fun uzantiVeMime() {
        assertEquals(DosyaTuru.MD, DosyaTanima.bul(s("# Başlık"), "not.md", null))
        assertEquals(DosyaTuru.TXT, DosyaTanima.bul(s("metin"), "a.txt", null))
        assertEquals(DosyaTuru.GORSEL, DosyaTanima.bul(s("xx"), "sayfa.jpeg", null))
        assertEquals(DosyaTuru.GORSEL, DosyaTanima.bul(s("xx"), null, "image/png"))
        assertEquals(DosyaTuru.MEHAZ, DosyaTanima.bul(s("<!DOCTYPE html><html>"), "Kutuphane.html", null))
        assertNull(DosyaTanima.bul(s("\u0000\u0001"), "x.bin", null))
    }
}
