package tr.mehaz.app.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.nio.charset.Charset

/** Çakının saf Kotlin parçaları (pdfium'suz). Yalnız uydurma metin. */
class CakiParcalariTest {

    private fun charset(ad: String): Charset? = runCatching { Charset.forName(ad) }.getOrNull()

    private fun cozul(b: Int, cs: Charset): Int? {
        val s = String(byteArrayOf(b.toByte()), cs)
        return s.codePointAt(0).takeIf { s.length == 1 && it != 0xFFFD }
    }

    /** Her bayt için: PDF'in bildirdiği Latin karakter → bizim tablomuz → Java'nın Arapça kod sayfası ile aynı harf. */
    private fun turTut(kaynak: KodCozucu.Kaynak, kaynakAdi: String, hedef: KodCozucu.Hedef, hedefAdi: String) {
        val k = charset(kaynakAdi)
        val h = charset(hedefAdi)
        assumeTrue("$kaynakAdi / $hedefAdi bu JVM'de yok", k != null && h != null)
        var sinanan = 0
        val farklar = ArrayList<String>()
        for (b in 0x80..0xFF) {
            val latin = cozul(b, k!!) ?: continue
            val beklenen = cozul(b, h!!)?.takeIf { it !in 0x80..0x9F } ?: continue // C1 denetim karakteri harf değildir
            if (latin == 0xA0) continue // boşluk yuvası ayrıca sınanır (bosYuva)
            val bulunan = KodCozucu.coz(latin, KodCozucu.Yol(kaynak, hedef))
            if (bulunan != beklenen) farklar += "%02X: %04X ≠ %04X".format(b, bulunan, beklenen)
            sinanan++
        }
        assertEquals("$hedefAdi farkları", emptyList<String>(), farklar)
        assertTrue("yalnız $sinanan bayt sınandı", sinanan >= 40)
    }

    @Test fun kodSayfasiTablolariJavaIleAyni() {
        turTut(KodCozucu.Kaynak.WIN1252, "windows-1252", KodCozucu.Hedef.WIN1256, "windows-1256")
        turTut(KodCozucu.Kaynak.WIN1252, "windows-1252", KodCozucu.Hedef.ISO8859_6, "ISO-8859-6")
        turTut(KodCozucu.Kaynak.MAC_ROMAN, "x-MacRoman", KodCozucu.Hedef.MAC_ARABIC, "x-MacArabic")
    }

    @Test fun sembolYuvasiVeBoslukYuvasi() {
        val yol = KodCozucu.Yol(KodCozucu.Kaynak.SEMBOL, KodCozucu.Hedef.WIN1256)
        assertEquals(0x0627, KodCozucu.coz(0xF0C7, yol)) // ا
        assertEquals(0x0627, KodCozucu.coz(0xC7, KodCozucu.Yol(KodCozucu.Kaynak.WIN1252, KodCozucu.Hedef.WIN1256)))
        assertEquals(0x062A, KodCozucu.bosYuva(KodCozucu.Yol(KodCozucu.Kaynak.MAC_ROMAN, KodCozucu.Hedef.MAC_ARABIC))) // ت
        assertEquals(-1, KodCozucu.bosYuva(KodCozucu.Yol(KodCozucu.Kaynak.WIN1252, KodCozucu.Hedef.WIN1256))) // 1256'da da boşluk
    }

    private val arapca = "قال المصنف رحمه الله تعالى في كتاب الطهارة إن الماء طهور لا ينجسه شيء إلا ما غلب على ريحه وطعمه ولونه " +
        "وهذا هو القول الذي عليه أكثر أهل العلم من الفقهاء والمحدثين في كل عصر ومصر"

    @Test fun dilOlcerYonuAyirir() {
        val duz = DilOlcer.arapca(arapca)
        assertTrue(duz.arapcaGibi)
        assertTrue("düz=${duz.duz} ters=${duz.ters}", duz.duz > duz.ters)
        val ters = DilOlcer.arapca(arapca.reversed())
        assertTrue("düz=${ters.duz} ters=${ters.ters}", ters.ters > ters.duz)
        // Eski kodlamanın Latin yuvalarından sızan metin çöp sayılır; düz Türkçe sayılmaz.
        val sizinti = String(arapca.toByteArray(Charset.forName("windows-1256")), Charset.forName("windows-1252"))
        assertTrue(DilOlcer.latin(sizinti).cop >= 0.08)
        val turkce = DilOlcer.latin("İmam bu duayı okur ve cemaat de âmin diyerek ona katılır; dua gizli ya da açık yapılabilir.")
        assertEquals(0.0, turkce.cop, 0.0)
        assertTrue(turkce.edat > 0.0)
    }

    @Test fun sonHalSunumBicimiVeTatvil() {
        assertEquals("بسم الله", Yazi.sonHal("\uFE91\uFEB4\uFEE2 \uFE8D\uFEDF\uFEE0\uFEEA"))
        assertEquals("كتاب", Yazi.sonHal("كـتـاب"))
        assertEquals("٤٥٠هـ", Yazi.sonHal("٤٥٠هـ")) // kısaltmadaki tatvil kalır
        assertEquals("ﷺ", Yazi.sonHal("ﷺ")) // kelime bağı korunur
        assertEquals("a b", Yazi.sonHal("a\u200F  b"))
        assertFalse(Yazi.sonHal("e\u0301").contains('\u0301')) // NFC
    }
}
