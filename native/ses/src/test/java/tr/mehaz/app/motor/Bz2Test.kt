package tr.mehaz.app.motor

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

/** Uydurma dosyalardan yapılmış küçük arşiv: tekrarlı, karışık, boş ve Türkçe harfli. */
class Bz2Test {
    private val ham = requireNotNull(javaClass.classLoader?.getResourceAsStream("ornek.tar.bz2")).use { it.readBytes() }

    private fun ac(b: ByteArray): Map<String, ByteArray> {
        val m = LinkedHashMap<String, ByteArray>()
        Tar.gez(Bz2Girdisi(ByteArrayInputStream(b))) { ad, boy, g -> m[ad] = g.readBytes().also { assertEquals(boy, it.size.toLong()) } }
        return m
    }

    @Test
    fun dosyalarAynenCikar() {
        val m = ac(ham)
        assertEquals(listOf("tokens.txt", "bos.bin", "tekrar.bin", "karisik.bin"), m.keys.toList())
        assertEquals("ğüşıöç\n".repeat(3), String(m.getValue("tokens.txt"), Charsets.UTF_8))
        assertArrayEquals(ByteArray(120_000) { 'a'.code.toByte() } + "bbbcccc".toByteArray() + ByteArray(260) { 'd'.code.toByte() }, m.getValue("tekrar.bin"))
        assertEquals(5000, m.getValue("karisik.bin").size)
    }

    @Test
    fun yarimVeBozukDosyaHataVerir() {
        fun hata(b: ByteArray) = assertTrue(runCatching { ac(b) }.exceptionOrNull() is IOException)
        hata(ham.copyOf(ham.size / 2))
        hata(ham.copyOf().also { it[ham.size / 2] = (it[ham.size / 2] + 1).toByte() })
        hata("düz yazı".toByteArray())
    }

    @Test
    fun eksikParcaninAdiYazar() {
        val h = runCatching { SesDenetimi.dinleme(listOf("encoder.int8.onnx", "joiner.int8.onnx", "tokens.txt")) }.exceptionOrNull()
        assertTrue(h is ModelHatasi && "decoder" in h.message!!)
        assertEquals(listOf("encoder.int8.onnx", "decoder (1).onnx", "joiner.onnx", "tokens.txt"), SesDenetimi.dinleme(listOf("tokens.txt", "joiner.onnx", "decoder (1).onnx", "encoder.int8.onnx")))
    }

    @Test
    fun ezberModelininIkiParcasi() {
        assertEquals(listOf("model.int8.onnx", "tokens (1).txt"), SesDenetimi.ezber(listOf("tokens (1).txt", "model.int8.onnx")))
        val h = runCatching { SesDenetimi.ezber(listOf("model.int8.onnx")) }.exceptionOrNull()
        assertTrue(h is ModelHatasi && "tokens" in h.message!!)
    }
}
