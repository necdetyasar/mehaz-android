package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArayuzAyariTest {
    @Test
    fun hareketAyari() {
        assertTrue(HareketAyari.SISTEM.azalt(sistemAzaltiyor = true))
        assertFalse(HareketAyari.SISTEM.azalt(sistemAzaltiyor = false))
        assertTrue(HareketAyari.ACIK.azalt(false))
        assertFalse(HareketAyari.KAPALI.azalt(true))
        assertEquals(HareketAyari.SISTEM, HareketAyari.anahtardan(null))
        assertEquals(HareketAyari.SISTEM, HareketAyari.anahtardan("bilinmeyen"))
        HareketAyari.entries.forEach { assertEquals(it, HareketAyari.anahtardan(it.anahtar)) }
    }

    @Test
    fun yaziOlcegi() {
        assertEquals(100, YaziOlcegi.gecerli(null))
        assertEquals(100, YaziOlcegi.gecerli(500))
        assertEquals(130, YaziOlcegi.gecerli(130))
        assertEquals("Büyük", YaziOlcegi.ad(115))
        assertTrue(YaziOlcegi.SECENEKLER.any { it.first == YaziOlcegi.VARSAYILAN })
    }

    @Test
    fun ilkAcilisYalnizBosKurulumdaBirKez() {
        assertTrue(IlkAcilis.gosterilsinMi(bittiIsareti = false, kutuphaneVar = false))
        assertFalse(IlkAcilis.gosterilsinMi(bittiIsareti = true, kutuphaneVar = false))
        // Güncellemeyle gelen eski kurulum: kütüphane zaten var, gösterilmez.
        assertFalse(IlkAcilis.gosterilsinMi(bittiIsareti = false, kutuphaneVar = true))
    }
}
