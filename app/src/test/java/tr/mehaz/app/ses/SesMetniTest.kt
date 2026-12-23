package tr.mehaz.app.ses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SesMetniTest {
    @Test
    fun sozKutudakiYaziyaEklenir() {
        assertEquals("İyiyim", SesMetni.birlestir("", "iyiyim "))
        assertEquals("Bugün iyiyim", SesMetni.birlestir("Bugün ", "iyiyim"))
        assertEquals("Bugün", SesMetni.birlestir("Bugün", " "))
    }

    /** Ayet sentetik sesle okunmasın: Arap harfli hiçbir şey Mim'in sesine verilmez. */
    @Test
    fun arapcaVeIsaretOkunmaz() {
        assertEquals("Buna denir.", SesMetni.sade("Buna «قُلْ هُوَ» denir."))
        assertEquals("Merhaba", SesMetni.sade("**Merhaba** 🙂"))
        assertEquals(emptyList<String>(), SesMetni.cumleler("بِسْمِ اللّٰهِ", 0, true).first)
    }

    @Test
    fun akanMetinCumleCumleVerilir() {
        val a = "Merhaba! Bugün nas"
        val (l, y) = SesMetni.cumleler(a, 0, false)
        assertEquals(listOf("Merhaba!"), l)
        val (l2, y2) = SesMetni.cumleler("Merhaba! Bugün nasılsın? İyi misin", y, false)
        assertEquals(listOf("Bugün nasılsın?"), l2)
        assertEquals(listOf("İyi misin"), SesMetni.cumleler("Merhaba! Bugün nasılsın? İyi misin", y2, true).first)
    }

    @Test
    fun sayidakiNoktaCumleyiBolmez() {
        assertEquals(listOf("Saat 17.30'da otur."), SesMetni.cumleler("Saat 17.30'da otur.", 0, true).first)
        assertEquals(listOf("Bugün 3. gün oldu."), SesMetni.cumleler("Bugün 3. gün oldu.", 0, true).first)
        assertEquals(listOf("Yıl 2026.", "Yeni bir yıl."), SesMetni.cumleler("Yıl 2026. Yeni bir yıl.", 0, true).first)
    }

    @Test
    fun kapatSozu() {
        assertTrue(SesMetni.bitirMi("Görüşürüz."))
        assertFalse(SesMetni.bitirMi("Televizyonu kapat dedim"))
    }
}
