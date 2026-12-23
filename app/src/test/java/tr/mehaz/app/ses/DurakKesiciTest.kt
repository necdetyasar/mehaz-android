package tr.mehaz.app.ses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import kotlin.random.Random

class DurakKesiciTest {
    private val hiz = 16000
    private val r = Random(7)
    private fun ses(sn: Double) = FloatArray((sn * hiz).toInt()) { 0.2f * sin(it * 0.3).toFloat() + gurultu() }
    private fun durak(sn: Double) = FloatArray((sn * hiz).toInt()) { gurultu() }
    private fun gurultu() = (r.nextFloat() - 0.5f) * 0.01f
    private fun kes(ses: FloatArray): Pair<List<FloatArray>, FloatArray?> {
        val k = DurakKesici(hiz)
        // Mikrofondan küçük, kareye denk gelmeyen parçalar gelir.
        val l = ses.asList().chunked(1111).flatMap { k.ver(it.toFloatArray()) }
        return l to k.bitir()
    }

    @Test fun duraktaBolunur() {
        val (l, son) = kes(durak(1.0) + ses(3.0) + durak(1.0) + ses(2.0) + durak(1.0) + ses(2.0))
        assertEquals(2, l.size)
        assertEquals(3.0, l[0].size / hiz.toDouble(), 0.5)
        assertEquals(2.0, son!!.size / hiz.toDouble(), 0.5)
    }

    @Test fun sessizlikParcaVermez() {
        val (l, son) = kes(durak(20.0))
        assertTrue(l.isEmpty())
        assertNull(son)
    }

    @Test fun durulmazsaYineKesilir() {
        val (l, son) = kes(durak(1.0) + ses(60.0))
        assertTrue(l.size >= 2)
        assertTrue(l.all { it.size <= 25 * hiz })
        // Hiçbir ses kaybolmaz.
        assertEquals(60.0, (l.sumOf { it.size } + (son?.size ?: 0)) / hiz.toDouble(), 0.6)
    }
}
