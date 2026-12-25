package tr.mehaz.app.ezber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Benzeyen ayetler (3.8.0, K95); satırlar uydurma cümledir, ayet değildir. */
class BenzerAyetlerTest {
    private val dolgu = (1..60).map { Mushaf.Ayet(9, it, "كتاب$it قلم$it دفتر$it ورق$it") }
    private fun a(s: Int, n: Int, m: String) = Mushaf.Ayet(s, n, m)
    private val x = a(1, 1, "ذَهَبَ ٱلطِّفۡلُ ٱلصَّغِيرُ إِلَى ٱلسُّوقِ صَبَاحٗا")
    private val y = a(2, 5, "ذَهَبَ ٱلطِّفۡلُ ٱلصَّغِيرُ إِلَى ٱلۡبَيۡتِ صَبَاحٗا")
    private val z = a(2, 6, "جلس الرجل قرب النهر البعيد")

    private fun fark(t: BenzerAyetler.Taraf) = t.fark.sorted().map { t.kelimeler[it] }

    @Test fun farkliKelimeIsaretlenir() {
        val c = BenzerAyetler(dolgu + x + y + z).bul(listOf(x)).single()
        assertEquals(x, c.benim.ayet)
        assertEquals(y, c.obur.ayet)
        assertEquals(listOf("ٱلسُّوقِ"), fark(c.benim))
        assertEquals(listOf("ٱلۡبَيۡتِ"), fark(c.obur))
        // Metin değişmez.
        assertEquals(x.metin, c.benim.kelimeler.joinToString(" "))
    }

    @Test fun ikisiDeBolumdeyseBirKez() = assertEquals(1, BenzerAyetler(dolgu + x + y + z).bul(listOf(x, y, z)).size)

    @Test fun harekeFarkiDaFarktir() {
        val h = a(3, 1, x.metin.replace("ذَهَبَ", "ذُهِبَ"))
        assertEquals(listOf("ذَهَبَ"), fark(BenzerAyetler(dolgu + x + h).bul(listOf(x)).single().benim))
    }

    @Test fun ayniVeIlgisizCikmaz() {
        assertTrue(BenzerAyetler(dolgu + x + a(4, 1, x.metin) + z).bul(listOf(x, z)).isEmpty())
    }
}
