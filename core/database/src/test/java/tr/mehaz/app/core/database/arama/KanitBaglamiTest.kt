package tr.mehaz.app.core.database.arama

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KanitBaglamiTest {
    private val bolumler = listOf(
        SayfaMetni.Bolum("h2", "MESTLER ÜZERİNE MESH"),
        SayfaMetni.Bolum("p", "Birinci paragraf. Mukim bir gün bir gece mesh eder. Misafir üç gün üç gece."),
        SayfaMetni.Bolum("p", "İkinci paragraf başka konu."),
    )
    private val metin = bolumler.joinToString(" ") { it.metin }

    @Test fun alintininParagrafiDoner() {
        val a = "Mukim bir gün bir gece mesh eder."
        val b = metin.indexOf(a)
        assertEquals(bolumler[1].metin, KanitBaglami.paragrafBul(bolumler, b, b + a.length, a))
    }

    @Test fun ikiParagrafaYayilanAlintidaIkisiDeGelir() {
        val a = "Misafir üç gün üç gece. İkinci paragraf"
        val b = metin.indexOf(a)
        assertEquals(bolumler[1].metin + " " + bolumler[2].metin, KanitBaglami.paragrafBul(bolumler, b, b + a.length, a))
    }

    @Test fun baslikAtlanirAlintiYoksaNull() {
        val a = "Birinci paragraf."
        val b = metin.indexOf(a)
        assertEquals(bolumler[1].metin, KanitBaglami.paragrafBul(bolumler, 0, b + a.length, a))
        assertNull(KanitBaglami.paragrafBul(bolumler, b, b + a.length, "metinde olmayan"))
    }

    @Test fun cevreSayfaninButunMetnidir() {
        val a = "İkinci paragraf başka konu."
        assertEquals(metin, KanitBaglami.cevreBul(bolumler, a))
        assertNull(KanitBaglami.cevreBul(bolumler, "sayfada olmayan cümle"))
    }
}
