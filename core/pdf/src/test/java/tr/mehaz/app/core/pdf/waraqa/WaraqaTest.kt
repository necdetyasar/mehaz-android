package tr.mehaz.app.core.pdf.waraqa

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.pdf.GriGoruntu
import kotlin.math.ln

/** Waraqa uyarlamasının modelden bağımsız parçaları (3.0.0, K76): BiDi, CTC, satır kutuları, sıra, görüntü. */
class WaraqaTest {

    @Test
    fun bidiGorseldenMantiksala() {
        assertEquals("السلام عليكم", Bidi.mantiksal("مكيلع مالسلا"))
        // Arapça + rakam: rakamlar soldan sağa kalır.
        assertEquals("كتاب 12", Bidi.mantiksal("12 باتك"))
        // Parantez görselde ters yönde görünür, mantıksal sırada düzelir.
        assertEquals("قال (رحمه الله)", Bidi.mantiksal("(هللا همحر) لاق"))
        // Latin metne dokunulmaz.
        assertEquals("Mehaz 3.0", Bidi.mantiksal("Mehaz 3.0"))
    }

    @Test
    fun ctcTekrarlariBirlestirirTepeGuveniTutar() {
        val alfabe = listOf("ا", "ب")
        val p = listOf(
            floatArrayOf(0.1f, 0.5f, 0.1f), floatArrayOf(0.1f, 0.9f, 0.1f), floatArrayOf(0.95f, 0.02f, 0.02f),
            floatArrayOf(0.05f, 0.8f, 0.05f), floatArrayOf(0.05f, 0.05f, 0.7f),
        )
        val lp = p.flatMap { f -> f.map { ln(it) } }.toFloatArray()
        val (m, g) = Waraqa.ctcCoz(alfabe, lp, 0, p.size, 3)
        assertEquals("ااب", m)
        assertEquals(listOf(0.9f, 0.8f, 0.7f).map { "%.4f".format(it) }, g.map { "%.4f".format(it) })
    }

    @Test
    fun partilerGenislikSiraliVeSinirli() {
        val gen = listOf(900, 40, 300, 2000, 41, 299)
        val partiler = Waraqa.partiPlani(gen, 64, 4)
        assertEquals(gen.indices.toSet(), partiler.flatten().toSet())
        for (p in partiler) {
            assertTrue(p.size <= 16)
            val w = (p.maxOf { gen[it] } + 16 + 3) / 4 * 4
            assertTrue(p.size == 1 || p.size.toLong() * w * 64 <= 512 * 1024)
        }
        assertEquals(listOf(1, 4), partiler.first().take(2))
    }

    @Test
    fun olasilikHaritasindanSatirKutulari() {
        val pw = 200
        val ph = 100
        val p = FloatArray(pw * ph)
        fun dolu(x0: Int, y0: Int, x1: Int, y1: Int) { for (y in y0 until y1) for (x in x0 until x1) p[y * pw + x] = 0.9f }
        dolu(20, 10, 180, 20)
        dolu(20, 40, 120, 50)
        dolu(5, 80, 7, 81) // leke: çok küçük, atılır
        val k = SatirBulucu.kutular(p, pw, ph, 400, 200).sortedBy { it.y0 }
        assertEquals(2, k.size)
        // Harita yarı ölçekte: kutular iki katına çıkar ve DBNet "unclip" ile biraz genişler.
        assertTrue(k[0].x0 < 40f && k[0].x1 > 358f && k[0].y0 < 20f && k[0].y1 > 38f)
        assertTrue(k[0].yukseklik < 50f)
        assertTrue(k[1].y0 > k[0].y1)
    }

    @Test
    fun hedefBoyut32ninKatiVeUzunKenar960() {
        assertEquals(960 to 672, SatirBulucu.hedefBoyut(1400, 2000).let { it.first to it.second })
        assertEquals(32 to 32, SatirBulucu.hedefBoyut(10, 10))
    }

    @Test
    fun siraSagSutunOnceVeYukaridanAsagi() {
        val tek = listOf(Kutu(10f, 100f, 500f, 130f), Kutu(10f, 10f, 500f, 40f), Kutu(10f, 55f, 500f, 85f))
        assertEquals(listOf(1, 2, 0), Siralama.sirala(tek, 520f, 800f))
        // İki sütun: sağdaki sütun önce okunur.
        val iki = listOf(
            Kutu(10f, 10f, 240f, 40f), Kutu(10f, 50f, 240f, 80f), Kutu(10f, 90f, 240f, 120f),
            Kutu(280f, 10f, 510f, 40f), Kutu(280f, 50f, 510f, 80f), Kutu(280f, 90f, 510f, 120f),
        )
        assertEquals(listOf(3, 4, 5, 0, 1, 2), Siralama.sirala(iki, 520f, 800f))
    }

    @Test
    fun goruntuIslemleri() {
        val g = GriGoruntu(ByteArray(6) { it.toByte() }, 3, 2)
        val r = GriIslem.sola90(g)
        assertEquals(2, r.genislik)
        assertEquals(3, r.yukseklik)
        // Sağ üst köşe (2,0) sola dönünce sol üste gelir.
        assertEquals(2, r.piksel[0].toInt())
        val (w, v) = GriIslem.boyaOlcekle(GriGoruntu(ByteArray(32 * 320) { 255.toByte() }, 320, 32), 64, 2048)
        assertEquals(640, w)
        assertTrue(v.all { it < 0.01f })
        // Koyu zeminli satır ters çevrilir (yazı siyah, zemin beyaz olur).
        val koyu = GriGoruntu(ByteArray(20 * 100) { i -> if ((i % 100) in 40..60 && (i / 100) in 8..12) 230.toByte() else 20.toByte() }, 100, 20)
        val d = GriIslem.karsitlikDuzelt(koyu)
        assertTrue(GriIslem.deger(d, 0) > 200)
        assertTrue(GriIslem.deger(d, 10 * 100 + 50) < 60)
    }

    @Test
    fun jsonAlfabe() {
        assertEquals(listOf("ا", "\"", "\\", "ب", " "), JsonDizi.metinler("""["ا","\"","\\","\u0628"," "]"""))
    }

    /** Uydurma modelle uçtan uca: satırlar bulunur, sağdan sola sıralanır, her satır okunur. */
    @Test
    fun uydurmaModelleSayfa() {
        val w = 400
        val h = 300
        val px = ByteArray(w * h) { 255.toByte() }
        fun murekkep(x0: Int, y0: Int, x1: Int, y1: Int) { for (y in y0 until y1) for (x in x0 until x1) px[y * w + x] = 0 }
        murekkep(40, 40, 360, 70)
        murekkep(40, 120, 300, 150)
        murekkep(40, 200, 200, 230)
        val model = object : WaraqaModelleri {
            override val alfabe = listOf("ا", "ب")
            override val satirBoyu = 64
            override val enGenis = 2048
            override val genislikAdimi = 4
            override fun satirHaritasi(veri: FloatArray, h: Int, w: Int): Triple<FloatArray, Int, Int> {
                // Mürekkep (karanlık) → yüksek olasılık; harita girdiyle aynı boyda.
                val p = FloatArray(h * w) { i -> if (veri[i] < -1f) 0.95f else 0f }
                return Triple(p, h, w)
            }
            override fun oku(veri: FloatArray, parti: Int, h: Int, w: Int, genislikler: LongArray): WaraqaModelleri.Okuma {
                val adim = w / 4
                val lp = FloatArray(parti * adim * 3) { ln(0.01f) }
                for (b in 0 until parti) {
                    // Satır genişliğine göre harf sayısı: her 100 piksel bir "ب" (araya boşluk sınıfı).
                    val n = (genislikler[b] / 100).toInt()
                    for (t in 0 until adim) {
                        val o = (b * adim + t) * 3
                        val k = if (t % 2 == 1 && t / 2 < n) 2 else 0
                        lp[o + k] = ln(0.9f)
                    }
                }
                return WaraqaModelleri.Okuma(lp, adim, 3, LongArray(parti) { adim.toLong() })
            }
            override fun close() {}
        }
        val s = Waraqa(model).sayfa(GriGoruntu(px, w, h))
        assertEquals(3, s.satirlar.size)
        assertTrue(s.satirlar.zipWithNext().all { (a, b) -> a.kutu.y0 < b.kutu.y0 })
        val n = s.satirlar.map { it.tanima.metin.length }
        assertTrue("uzun satır daha çok harf: $n", n[0] >= n[1] && n[1] >= n[2] && n[0] > n[2])
        assertTrue(s.satirlar.all { it.tanima.guven > 0.85f })
    }
}

class KarmaKararTest {
    @Test
    fun latinSatirTesseractaGider() {
        assertTrue(KarmaKarar.latinSatirMi("Bu kitab ilim ehline faydali olsun"))
        assertTrue(!KarmaKarar.latinSatirMi("قال الإمام الشافعي رحمه الله"))
        // Arapça satırda tek tük Latin (sayfa no, kısaltma) satırı Tesseract'a göndermez.
        assertTrue(!KarmaKarar.latinSatirMi("انظر ص 12 من الجزء الأول A"))
        assertTrue(!KarmaKarar.latinSatirMi("١٢٣"))
    }
}
