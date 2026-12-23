package tr.mehaz.app.ezber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.EzberNotu

class EzberMetniTest {
    private fun b(ad: String, ezber: Long?, son: Long?, vade: Long = 100, not: EzberNotu? = null, i: Int? = null, j: Int? = null) =
        Ezber.Bolum(ad, ad, null, i, j, ezber, null, son, vade, not, "")

    @Test fun durumHapi() {
        assertEquals("Yeni", EzberMetni.durum(b("a", null, null), 100))
        assertEquals("Zayıf", EzberMetni.durum(b("a", 50, 91, 93, EzberNotu.ZAYIF), 100))
        assertEquals("Gecikti", EzberMetni.durum(b("a", 50, 79, 90, EzberNotu.IYI), 100))
        assertNull(EzberMetni.durum(b("a", 50, null), 100))
    }

    @Test fun sureVeOzet() {
        assertEquals(15, EzberMetni.dakika(b("Mülk 1–5", null, null, i = 1, j = 5), 100))
        assertEquals(8, EzberMetni.dakika(b("Yâsîn 1–40", 50, 91, i = 1, j = 40), 100))
        assertEquals(30, EzberMetni.dakika(b("30. cüz", 50, 91), 100))
        val g = Ezber.Gun(listOf(b("Mülk 1–5", null, null, i = 1, j = 5), b("Yâsîn 1–40", 50, 91, i = 1, j = 40)), listOf(b("Kalem", 50, 100) to EzberNotu.IYI), 0)
        assertEquals("Bugün 3 işin var", EzberMetni.baslik(g))
        assertEquals("1 bitti · yaklaşık 25 dakika kaldı", EzberMetni.alt(g, 100))
        assertEquals("Bugünlük tamam", EzberMetni.baslik(g.copy(kalan = emptyList())))
        assertEquals("Bugün iş yok", EzberMetni.baslik(Ezber.Gun(emptyList(), emptyList(), 0)))
        assertNull(EzberMetni.alt(Ezber.Gun(emptyList(), emptyList(), 0), 100))
        assertEquals("yarın yine çıkar", EzberMetni.gelir(1))
        assertEquals(listOf("Bugün", "Dün", "9 gün önce"), listOf(100L, 99L, 91L).map { EzberMetni.once(it, 100) })
    }

    @Test fun haftaninOzeti() {
        assertNull(EzberMetni.hafta(0, 0))
        assertEquals("Son 7 günde 4 gün · yaklaşık 12 sayfa", EzberMetni.hafta(4, 12))
        assertEquals("Son 7 günde 1 gün", EzberMetni.hafta(1, 0))
    }
}
