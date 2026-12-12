package tr.mehaz.app.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OlcumTest {
    @Test
    fun ozetCozulur() {
        val o = ModelOzeti.coz("gemma4 4B Q4_K - Medium\tgemma4\tGemma 4 E4B\t5000000000\t8000000000\t131072\t4096\t1", "g.gguf")
        assertEquals("gemma4", o.mimari)
        assertEquals("Gemma 4 E4B", o.ad)
        assertEquals(5_000_000_000L, o.bayt)
        assertEquals(4096, o.baglam)
        assertTrue(o.sablonVar)
    }

    @Test
    fun eksikOzetUydurulmaz() {
        val o = ModelOzeti.coz("x", "a.gguf")
        assertEquals("", o.mimari)
        assertEquals(0L, o.bayt)
        assertFalse(o.sablonVar)
    }

    @Test
    fun hizIlkBelirtectenSonraOlculur() {
        // 11 belirteç, ilk belirteçten sonuncuya 1 sn → 10 belirteç/sn
        val u = UretimOlcumu(20, 11, 400, 1400, "", false, uretimMs = 1000, soruIslemeMs = 200)
        assertEquals(10.0, u.belirtecSaniye!!, 1e-9)
        assertEquals(100.0, u.soruSaniye!!, 1e-9)
    }

    @Test
    fun tekBelirtecteHizYok() {
        assertNull(UretimOlcumu(5, 1, 100, 100, "a", false, uretimMs = 0).belirtecSaniye)
        assertNull(UretimOlcumu(0, 0, null, 10, "", true).belirtecSaniye)
    }

    @Test
    fun ggufBasligi() {
        val iyi = byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 3, 0, 0, 0)
        assertTrue(Gguf.basligiDogru(iyi))
        assertFalse(Gguf.basligiDogru(iyi.copyOf(4)))
        assertFalse(Gguf.basligiDogru(byteArrayOf(0x50, 0x4B, 3, 4, 0, 0, 0, 0)))
        val eski = iyi.copyOf().also { it[4] = 1 }
        assertFalse(Gguf.basligiDogru(eski))
    }

    @Test
    fun bellekPlani() {
        val gb = 1024L * BellekPlani.MB
        // 2.7 GB model, 4096 bağlam (~512 MB KV), 6 GB boş → sığar
        assertTrue(BellekPlani.sigar((27 * gb) / 10, 4096, 6 * gb, 300 * BellekPlani.MB))
        // 5.4 GB model, 4 GB boş → sığmaz
        assertFalse(BellekPlani.sigar((54 * gb) / 10, 4096, 4 * gb, 300 * BellekPlani.MB))
        // işletim sistemi eşiği güvenlik payından büyükse o kullanılır
        assertEquals(10 * gb - 2 * gb, BellekPlani.guvenliBos(10 * gb, 2 * gb))
    }

    @Test(expected = ArithmeticException::class)
    fun tasmaYakalanir() {
        BellekPlani.gereken(Long.MAX_VALUE, 4096)
    }
}
