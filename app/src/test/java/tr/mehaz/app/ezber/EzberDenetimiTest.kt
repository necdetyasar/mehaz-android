package tr.mehaz.app.ezber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.ezber.EzberDenetimi.Hal

/** Metinler uydurma Arapça cümlelerdir; Kur'an metni testte yoktur. */
class EzberDenetimiTest {
    private val metin = listOf(
        1 to "ذَهَبَ الْوَلَدُ إِلَى الْمَدْرَسَةِ صَبَاحًا",
        2 to "وَجَلَسَ مَعَ صَدِيقِهِ تَحْتَ شَجَرَةٍ كَبِيرَةٍ",
        3 to "ثُمَّ رَجَعَ مُسْرِعًا قَبْلَ غُرُوبِ الشَّمْسِ",
    )
    private fun d() = EzberDenetimi(metin, fatiha = false)
    private fun EzberDenetimi.haller() = sonuc().map { it.hal }

    @Test fun dogruOkunanTutar() {
        val d = d()
        assertNull(d.ayet)
        assertTrue(d.ver("بسم الله الرحمن الرحيم ذهب الولد الى المدرسة صباحا"))
        assertEquals(1, d.ayet)
        assertTrue(d.ver("وجلس مع صديقه تحت شجرة كبيرة"))
        assertTrue(d.ver("ثم رجع مسرعا قبل غروب الشمس"))
        assertEquals(3, d.ayet)
        assertTrue(d.haller().all { it == Hal.TUTTU })
        // Yazılışı değişmeden döner.
        assertEquals("الْوَلَدُ", d.sonuc()[1].metin)
    }

    @Test fun atlananVeFarkliKelime() {
        val d = d()
        d.ver("ذهب الولد الى المدرسة صباحا")
        d.ver("وجلس مع تحت شجرة كبيرة")
        d.ver("ثم رجع مسرعا بعد طلوع الشمس")
        val s = d.sonuc()
        assertEquals(Hal.ATLANDI, s.single { it.metin == "صَدِيقِهِ" }.hal)
        assertTrue(s.single { it.metin == "غُرُوبِ" }.hal in setOf(Hal.FARKLI, Hal.ATLANDI))
        assertEquals(Hal.TUTTU, s.last().hal)
        assertTrue(s.count { it.hal != Hal.TUTTU } <= 3)
    }

    @Test fun geriDonmekHataDegilYarimBirakilanOkunmadi() {
        val d = d()
        d.ver("ذهب الولد الى المدرسة")
        d.ver("الى المدرسة صباحا وجلس مع صديقه")
        val h = d.haller()
        assertTrue(h.take(8).all { it == Hal.TUTTU })
        assertTrue(h.drop(8).all { it == Hal.OKUNMADI })
    }

    @Test fun baskaSozYerBulmaz() {
        val d = d()
        assertTrue(d.ver("اعوذ بالله من الشيطان الرجيم"))
        assertEquals(0, d.anlasilmayan)
        assertFalse(d.ver("خخخخ ظظظظ ضضضض خخخخ"))
        assertEquals(1, d.anlasilmayan)
        assertTrue(d.haller().all { it == Hal.OKUNMADI })
    }

    @Test fun ozetVeTakilinanYer() {
        fun k(a: Int, h: Hal) = EzberDenetimi.Kelime(a, "x", h)
        fun s(vararg l: Pair<Int, List<Hal>>) = EzberDinleme.Sonuc("b", l.map { (no, h) -> EzberDinleme.AyetSonucu(67, no, h.map { k(no, it) }) })
        val x = s(1 to listOf(Hal.TUTTU), 12 to listOf(Hal.ATLANDI, Hal.ATLANDI), 15 to listOf(Hal.FARKLI), 16 to listOf(Hal.OKUNMADI))
        assertEquals("2 kelime atlandı · 1 kelime farklı", x.ozet)
        assertEquals("12, 15. ayet", x.yerler)
        assertEquals(4, x.okunan)
        assertEquals("Takıldığın yer yok", s(1 to listOf(Hal.TUTTU)).ozet)
        assertEquals("Okuduğun yer bulunamadı", s(1 to listOf(Hal.OKUNMADI)).ozet)
        val iki = EzberDinleme.Sonuc("b", listOf(78 to 12, 79 to 3).map { (sure, no) -> EzberDinleme.AyetSonucu(sure, no, listOf(k(no, Hal.FARKLI))) })
        assertTrue(iki.yerler, iki.yerler.endsWith(" 3") && " 12, " in iki.yerler)
    }
}
