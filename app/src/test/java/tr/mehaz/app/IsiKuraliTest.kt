package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test

class IsiKuraliTest {
    @Test fun sinirlarVeGeriDonus() {
        assertEquals(IsiHizi.TAM, IsiHizi.sonraki(IsiHizi.TAM, 37))
        assertEquals(IsiHizi.YAVAS, IsiHizi.sonraki(IsiHizi.TAM, 38))
        assertEquals(IsiHizi.YAVAS, IsiHizi.sonraki(IsiHizi.TAM, 39))
        assertEquals(IsiHizi.BEKLE, IsiHizi.sonraki(IsiHizi.TAM, 40))
        // Durduysa 37'ye inmeden başlamaz; sınırda açılıp kapanmaz.
        assertEquals(IsiHizi.BEKLE, IsiHizi.sonraki(IsiHizi.BEKLE, 38))
        assertEquals(IsiHizi.TAM, IsiHizi.sonraki(IsiHizi.BEKLE, 37))
        assertEquals(IsiHizi.TAM, IsiHizi.sonraki(IsiHizi.BEKLE, null))
    }

    @Test fun bekciBeklerYavaslarSurer() {
        val dereceler = ArrayDeque(listOf(35, 39, 41, 39, 37, 38))
        var uyku = 0L
        val yazilar = ArrayList<String?>()
        val b = IsiBekcisi({ dereceler.removeFirst() }, { uyku += it })
        assertEquals(0L, b.nefes(800))
        assertEquals(800L, b.nefes(800))
        assertEquals(800L, uyku)
        assertEquals(0L, b.nefes(800) { yazilar += it })
        assertEquals(listOf("Soğuyor · 41°", "Soğuyor · 39°", null), yazilar)
        assertEquals(10_800L, uyku)
        assertEquals(5_000L, b.nefes(60_000))
    }

    @Test fun iptalBeklemeyiKeser() {
        var n = 0
        IsiBekcisi({ 45 }, { n++ }).nefes(1, { n >= 2 })
        assertEquals(2, n)
    }
}
