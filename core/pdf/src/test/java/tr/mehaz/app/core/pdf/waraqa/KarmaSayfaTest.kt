package tr.mehaz.app.core.pdf.waraqa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.pdf.GriGoruntu

/** Türkçe ve Arapçanın aynı sayfada, aynı satırda geçmesi (3.0.3, K80). Görüntüler ve metinler uydurmadır. */
class KarmaSayfaTest {

    /** Her karakteri 10 piksel genişliğinde bir leke olan satır; boşluk karakteri boş sütundur. */
    private fun satir(gorsel: String, guven: (Int) -> Float = { 0.95f }): Pair<Waraqa.Tanima, GriGoruntu> {
        val w = gorsel.length * 10
        val px = ByteArray(w * 40) { 235.toByte() }
        for ((i, c) in gorsel.withIndex()) if (c != ' ') for (y in 10 until 30) for (x in i * 10 + 1 until i * 10 + 9) px[y * w + x] = 20
        val t = Waraqa.Tanima(gorsel, gorsel, 0.95f, FloatArray(gorsel.length) { (it + 0.5f) / gorsel.length }, FloatArray(gorsel.length, guven))
        return t to GriGoruntu(px, w, 40)
    }

    @Test
    fun ikiYaziliSatirBosluktanBolunur() {
        val (t, g) = satir("Agac;  ةرجشلا  buyuktur")
        val p = KarmaKarar.parcala(t, g)
        assertNotNull(p)
        assertEquals(listOf(false, true, false), p!!.map { it.arap })
        assertEquals(0, p.first().x0)
        assertEquals(g.genislik, p.last().x1)
        assertTrue("ilk kesim boşlukta: ${p[1].x0}", p[1].x0 in 50..70)
        assertTrue("ikinci kesim boşlukta: ${p[1].x1}", p[1].x1 in 130..150)
    }

    @Test
    fun tekHarflikHataSatiriBolmez() {
        val (t, g) = satir("Agac ا buyuktur")
        assertNull(KarmaKarar.parcala(t, g))
        // Güvensiz okunan dizi de bölmez.
        val (t2, g2) = satir("Agac  ةرجش") { if (it > 5) 0.4f else 0.95f }
        assertNull(KarmaKarar.parcala(t2, g2))
        // İki yazı arasında boş sütun yoksa bölünmez.
        val (t3, g3) = satir("Agacةرجش")
        g3.piksel.fill(20, 20 * g3.genislik, 21 * g3.genislik)
        assertNull(KarmaKarar.parcala(t3, g3))
    }

    @Test
    fun okumaSirasiSatirinYonuneGore() {
        fun p(vararg arap: Boolean) = arap.mapIndexed { i, a -> KarmaKarar.Parca(a, i * 10, i * 10 + 10) to i }
        assertEquals(listOf(0, 1, 2), KarmaKarar.okumaSirasi(p(false, true, false), turkceAkis = true))
        assertEquals(listOf(2, 1, 0), KarmaKarar.okumaSirasi(p(true, false, true), turkceAkis = true))
        assertEquals(listOf(0, 1), KarmaKarar.okumaSirasi(p(false, true), turkceAkis = true))
        assertEquals(listOf(1, 0), KarmaKarar.okumaSirasi(p(false, true), turkceAkis = false))
    }

    @Test
    fun maddeIsaretiYazidanAyrilir() {
        val (t, g) = satir("•  Gunes")
        assertTrue(KarmaKarar.maddeSonu(t, g)!! in 10..30)
        val (t2, g2) = satir("Gunes")
        assertNull(KarmaKarar.maddeSonu(t2, g2))
    }

    private fun s(y0: Int, y1: Int, x0: Int = 100, x1: Int = 900) =
        SatirKesici.Satir(Kutu(x0.toFloat(), y0.toFloat(), x1.toFloat(), y1.toFloat()), 40)

    @Test
    fun harekeSeridiGovdesineKatilir() {
        val k = SatirKesici.harekeKat(listOf(s(75, 88), s(87, 121), s(120, 127), s(160, 185)), 64f)
        assertEquals(2, k.size)
        assertEquals(75f, k[0].kutu.y0)
        assertEquals(127f, k[0].kutu.y1)
        assertEquals("geri alınabilsin", 3, k[0].parcalar.size)
        assertTrue(k[1].parcalar.isEmpty())
    }

    @Test
    fun uzaktakiVeSigmayanSeritAyriKalir() {
        // Kısa son satır (boşlukla ayrık) komşusuna katılmaz.
        assertEquals(2, SatirKesici.harekeKat(listOf(s(100, 140), s(150, 165)), 64f).size)
        // Birleşince satır aralığını çok aşacaksa katılmaz.
        assertEquals(2, SatirKesici.harekeKat(listOf(s(100, 160), s(160, 185)), 64f).size)
        // Yatayda örtüşmeyen (yan sütun) katılmaz.
        assertEquals(2, SatirKesici.harekeKat(listOf(s(100, 140, 100, 400), s(140, 150, 500, 900)), 64f).size)
    }
}
