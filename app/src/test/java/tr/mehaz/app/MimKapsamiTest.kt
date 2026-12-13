package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MimKapsamiTest {
    private val adlar = mapOf("k1" to "Mülteka", "k2" to "Kudûrî", "k3" to "Hidâye")

    @Test fun yalnizTahkikVeMutalaaKapsamTasir() {
        assertTrue(MimKapsami.kapsamli(MimKip.TAHKIK))
        assertTrue(MimKapsami.kapsamli(MimKip.MUTALAA))
        listOf(MimKip.SOHBET, MimKip.VIRD, MimKip.AYN).forEach {
            assertFalse(MimKapsami.kapsamli(it))
            assertNull(MimKapsami.ozet(it, MimKapsami(kitaplar = setOf("k1")), adlar::get))
        }
    }

    @Test fun ozetler() {
        assertEquals("Tüm kütüphane", MimKapsami.ozet(MimKip.TAHKIK, MimKapsami(), adlar::get))
        val dal = IlimDallari.all.first()
        assertEquals(dal.title, MimKapsami.ozet(MimKip.TAHKIK, MimKapsami(dallar = KapsamSecimi.anaDal(dal)), adlar::get))
        assertEquals("Kitap seç", MimKapsami.ozet(MimKip.MUTALAA, MimKapsami(), adlar::get))
        assertEquals("Mülteka", MimKapsami.ozet(MimKip.MUTALAA, MimKapsami(kitaplar = setOf("k1")), adlar::get))
        // Sıralı ilk ad + kalan sayısı; kütüphanede olmayan kimlik sayılmaz.
        assertEquals("Hidâye +2", MimKapsami.ozet(MimKip.MUTALAA, MimKapsami(kitaplar = setOf("k1", "k2", "k3", "yok")), adlar::get))
    }

    @Test fun silinenKitapKapsamdanDuser() {
        val k = MimKapsami(dallar = setOf("x"), kitaplar = setOf("k1", "k2"))
        assertEquals(MimKapsami(dallar = setOf("x"), kitaplar = setOf("k1")), k.temizle(setOf("k1", "k3")))
        assertSame(k, k.temizle(setOf("k1", "k2", "k3")))
    }
}
