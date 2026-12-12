package tr.mehaz.app.model.merkez

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class GgufOkuyucuTest {
    private fun oku(b: ByteArray) = GgufOkuyucu.oku(ByteArrayInputStream(b))

    @Test
    fun alanlarDosyadanOkunur() {
        val g = oku(GgufYazici.gemmaBenzeri().bayt())
        assertEquals(3, g.surum)
        assertEquals(123L, g.tensorSayisi)
        assertEquals("gemma4", g.mimari)
        assertEquals("Deneme Model", g.ad)
        assertEquals("apache-2.0", g.lisans)
        assertEquals("Q4_K_M", g.niceleme)
        assertEquals(131072, g.baglamKapasitesi)
        assertEquals(6, g.katman)
        assertEquals(2048, g.gomme)
        assertEquals(8, g.basSayisi)
        assertEquals(listOf(2, 2, 2, 2, 2, 2), g.kvBas)
        assertEquals(512, g.anahtarBoyu)
        assertEquals(256, g.anahtarBoyuSwa)
        assertEquals(listOf(true, true, false, true, true, false), g.swaDeseni)
        assertEquals(2, g.paylasimliKvKatman)
        assertEquals(1000, g.sozlukBoyu)
        assertTrue(g.sohbetSablonuVar)
    }

    @Test
    fun bilinmeyenAlanBosKalir() {
        val g = oku(GgufYazici().metin("general.architecture", "llama").u32("llama.attention.head_count_kv", 4).bayt())
        assertEquals("llama", g.mimari)
        assertNull(g.ad)
        assertNull(g.lisans)
        assertNull(g.niceleme)
        assertNull(g.baglamKapasitesi)
        assertEquals(listOf(4), g.kvBas)
        assertFalse(g.sohbetSablonuVar)
    }

    @Test
    fun tahminBitiNicelemeyiBozmaz() {
        val g = oku(GgufYazici().metin("general.architecture", "llama").u32("general.file_type", 1024L + 7).bayt())
        assertEquals("Q8_0", g.niceleme)
        val bilinmeyen = oku(GgufYazici().metin("general.architecture", "llama").u32("general.file_type", 99).bayt())
        assertNull(bilinmeyen.niceleme)
    }

    private fun hata(b: ByteArray) {
        try {
            oku(b)
            throw AssertionError("hata bekleniyordu")
        } catch (e: GgufHatasi) {
            assertTrue(e.message!!.isNotEmpty())
        }
    }

    @Test
    fun ggufOlmayanReddedilir() = hata("PK\u0003\u0004 bir zip dosyası".toByteArray())

    @Test
    fun eskiSurumReddedilir() = hata(GgufYazici(surum = 1).metin("general.architecture", "llama").bayt())

    @Test
    fun eksikDosyaReddedilir() {
        val b = GgufYazici.gemmaBenzeri().bayt()
        hata(b.copyOf(200))
    }

    @Test
    fun asiriBuyukDiziReddedilir() = hata(GgufYazici().hamDizi("x", 8, 1L shl 40).bayt())

    @Test
    fun asiriAnahtarSayisiReddedilir() = hata(GgufYazici().apply { anahtarSayisiniBoz = 10_000_000 }.bayt())

    @Test
    fun boyuTasanDiziReddedilir() = hata(GgufYazici().hamDizi("x", 10, 1L shl 61).bayt())

    @Test
    fun gereksizDizilerSaklanmaz() {
        val y = GgufYazici().metin("general.architecture", "llama")
        repeat(50) { y.i32Dizi("llama.gereksiz$it", List(4000) { 1 }) }
        y.i32Dizi("llama.attention.head_count_kv", listOf(8, 8))
        assertEquals(listOf(8, 8), oku(y.bayt()).kvBas)
    }
}
