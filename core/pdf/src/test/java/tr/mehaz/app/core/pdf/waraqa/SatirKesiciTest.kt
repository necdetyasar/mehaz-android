package tr.mehaz.app.core.pdf.waraqa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrSatiri
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

/** Satır kesme ve sayfa düzeltme (3.0.2, K79); sayfalar uydurmadır: her "kelime" bir gövde ve üstünde hareke lekeleri. */
class SatirKesiciTest {

    private class Sayfa(val w: Int = 1000, val h: Int = 1400, zemin: Int = 235) {
        val px = ByteArray(w * h) { zemin.toByte() }
        fun dolu(x0: Int, y0: Int, x1: Int, y1: Int) { for (y in y0 until y1) for (x in x0 until x1) px[y * w + x] = 20 }
        /** Tabanı [y] olan satır: gövde [boy], üstte harekeler. */
        fun satir(y: Int, x0: Int, x1: Int, boy: Int = 16) {
            var x = x0
            while (x < x1) {
                val s = minOf(x + 3 * boy, x1)
                dolu(x, y - boy, s, y)
                dolu(x + boy / 2, y - boy - boy / 2, x + boy, y - boy - boy / 4)
                x = s + boy / 2
            }
        }
        fun g() = GriGoruntu(px, w, h)
    }

    private fun donuk(g: GriGoruntu, derece: Double): GriGoruntu {
        val a = derece * PI / 180
        val w = g.genislik
        val h = g.yukseklik
        return GriGoruntu(ByteArray(w * h) { i ->
            val dx = i % w - w / 2.0
            val dy = i / w - h / 2.0
            val x = (w / 2.0 + cos(a) * dx - sin(a) * dy).roundToInt()
            val y = (h / 2.0 + sin(a) * dx + cos(a) * dy).roundToInt()
            if (x in 0 until w && y in 0 until h) g.piksel[y * w + x] else 235.toByte()
        }, w, h)
    }

    @Test
    fun satirlarHarekesiyleBirlikteKesilir() {
        val s = Sayfa()
        val tabanlar = (0 until 20).map { 150 + it * 50 }
        tabanlar.forEach { s.satir(it, 100, 900) }
        val k = SatirKesici.kes(SatirKesici.duzelt(s.g()))
        assertEquals(20, k.size)
        for ((t, b) in tabanlar.zip(k)) {
            assertTrue("$t: ${b.kutu}", b.kutu.y0 <= t - 23 && b.kutu.y1 >= t - 1)
            assertTrue("komşuya taşmaz: ${b.kutu}", b.kutu.yukseklik < 45)
            assertTrue(b.kutu.x0 <= 101 && b.kutu.x1 >= 895)
        }
    }

    @Test
    fun egikSayfaDuzelir() {
        val s = Sayfa()
        repeat(20) { s.satir(200 + it * 50, 150, 850) }
        for (aci in listOf(-3.0, 1.5)) {
            val egik = donuk(s.g(), aci)
            val k = SatirKesici.kes(SatirKesici.duzelt(egik))
            assertEquals("açı $aci", 20, k.size)
            assertTrue(k.all { it.kutu.yukseklik < 40 && it.kutu.genislik > 670 })
        }
    }

    @Test
    fun govdeVeDipnotKendiAraligiyla() {
        val s = Sayfa()
        repeat(10) { s.satir(150 + it * 60, 100, 900, boy = 18) }
        s.dolu(600, 735, 900, 737) // dipnot çizgisi
        repeat(8) { s.satir(780 + it * 30, 100, 900, boy = 10) }
        val k = SatirKesici.kes(SatirKesici.duzelt(s.g()))
        assertEquals(18, k.size)
        assertTrue(k.take(10).all { abs(it.aralik - 60) <= 3 })
        assertTrue(k.drop(10).map { it.aralik }.toString(), k.drop(10).all { abs(it.aralik - 30) <= 3 })
    }

    @Test
    fun baslikAltindaIkiSutunAyriKesilir() {
        val s = Sayfa()
        s.satir(120, 300, 700, boy = 24)
        repeat(15) { s.satir(220 + it * 50, 80, 470); s.satir(220 + it * 50, 530, 920) }
        val k = SatirKesici.kes(SatirKesici.duzelt(s.g()))
        assertEquals(31, k.size)
        assertEquals(15, k.count { it.kutu.x1 < 500 })
        assertEquals(15, k.count { it.kutu.x0 > 500 })
    }

    @Test
    fun cerceveVeCizgiSatirSanilmaz() {
        val s = Sayfa()
        s.dolu(40, 40, 960, 44); s.dolu(40, 1350, 960, 1354); s.dolu(40, 40, 44, 1354); s.dolu(956, 40, 960, 1354)
        repeat(20) { s.satir(150 + it * 50, 100, 900) }
        val k = SatirKesici.kes(SatirKesici.duzelt(s.g()))
        assertEquals(20, k.size)
        assertTrue(k.all { it.kutu.x0 > 90 && it.kutu.x1 < 910 })
    }

    @Test
    fun bosVeCokKucukSayfa() {
        assertTrue(SatirKesici.kes(SatirKesici.duzelt(Sayfa().g())).isEmpty())
        val kucuk = GriGoruntu(ByteArray(30 * 30), 30, 30)
        assertSame(kucuk, SatirKesici.duzelt(kucuk))
        assertTrue(SatirKesici.kes(kucuk).isEmpty())
    }

    @Test
    fun atlananYaDaBirlesenSatirUyusmaz() {
        fun kesilen(vararg y: IntRange) = y.map { SatirKesici.Satir(Kutu(100f, it.first.toFloat(), 900f, it.last.toFloat()), 50) }
        val dbnet = listOf(Kutu(110f, 105f, 890f, 140f), Kutu(110f, 155f, 890f, 190f))
        assertTrue(Waraqa.duzenUyuyor(kesilen(100..148, 150..198), dbnet))
        assertFalse("atlanan satır", Waraqa.duzenUyuyor(kesilen(100..148), dbnet))
        assertFalse("birleşen satır", Waraqa.duzenUyuyor(kesilen(100..198), dbnet))
    }

    // ------------------------------------------------------------ karışık sayfada dil

    private fun satir(m: String, guven: Float) = OcrSatiri(m, guven, 0, 0, 100, 20)

    @Test
    fun turkceSayfayaArapcaSanilanSatirKarismaz() {
        val turkce = List(5) { satir("Uydurma Turkce satir $it", 95f) }
        assertTrue(KarmaKarar.turkceSayfaMi(turkce))
        assertTrue("güvensiz Arapça satır sayfayı karışık yapmaz", KarmaKarar.turkceSayfaMi(turkce + satir("هه امه ناه", 55f)))
        assertFalse("gerçek Arapça satır korunur", KarmaKarar.turkceSayfaMi(turkce + satir("قال المصنف رحمه الله", 97f)))
        assertFalse(KarmaKarar.turkceSayfaMi(List(5) { satir("قال المصنف رحمه الله", 97f) }))
    }

    // ------------------------------------------------------------ anında durdurma

    private class YavasModel : WaraqaModelleri {
        @Volatile var durdu = false
        @Volatile var basladi = false
        override val alfabe = listOf("ا")
        override val satirBoyu = 64
        override val enGenis = 2048
        override val genislikAdimi = 4
        override fun satirHaritasi(veri: FloatArray, h: Int, w: Int): Triple<FloatArray, Int, Int> = Triple(FloatArray(h * w), h, w)
        override fun oku(veri: FloatArray, parti: Int, h: Int, w: Int, genislikler: LongArray): WaraqaModelleri.Okuma {
            basladi = true
            val son = System.nanoTime() + 20_000_000_000L
            while (!durdu && System.nanoTime() < son) Thread.sleep(5)
            if (durdu) throw IllegalStateException("model çalışması kesildi")
            return WaraqaModelleri.Okuma(FloatArray(parti * 4 * 2) { ln(0.5f) }, 4, 2, LongArray(parti) { 4L })
        }
        override fun durdur() { durdu = true }
        override fun close() {}
    }

    @Test
    fun durdurSurenModeliKeserVeKalicidir() {
        val s = Sayfa()
        repeat(20) { s.satir(150 + it * 50, 100, 900) }
        val m = YavasModel()
        val w = Waraqa(m, yonBul = false)
        var hata: Throwable? = null
        val t = thread { hata = runCatching { w.sayfa(s.g()) }.exceptionOrNull() }
        while (!m.basladi) Thread.sleep(2)
        val bas = System.nanoTime()
        w.durdur()
        t.join(5_000)
        assertFalse(t.isAlive)
        assertTrue("${hata}", hata is Waraqa.IptalEdildi)
        assertTrue((System.nanoTime() - bas) / 1_000_000 < 1_000)
        // Durdurma, okuma başlamadan gelse de kaybolmaz.
        try { w.sayfa(s.g()); fail("durdurulan motor okumamalı") } catch (e: Waraqa.IptalEdildi) { }
    }
}
