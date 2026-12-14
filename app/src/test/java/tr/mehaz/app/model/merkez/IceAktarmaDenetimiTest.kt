package tr.mehaz.app.model.merkez

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.llm.LlamaCpp
import java.io.ByteArrayInputStream
import java.time.Instant

class IceAktarmaDenetimiTest {
    private fun bilgi(y: GgufYazici) = GgufOkuyucu.oku(ByteArrayInputStream(y.bayt()))

    @Test
    fun uygunModelKabulEdilir() = assertNull(IceAktarmaDenetimi.redSebebi(bilgi(GgufYazici.gemmaBenzeri())))

    @Test
    fun sablonsuzModelReddedilir() {
        val s = IceAktarmaDenetimi.redSebebi(bilgi(GgufYazici.gemmaBenzeri(sablon = false)))
        assertNotNull(s)
        assertTrue(s!!.contains("şablon"))
    }

    @Test
    fun desteklenmeyenMimariReddedilir() {
        val s = IceAktarmaDenetimi.redSebebi(bilgi(GgufYazici.gemmaBenzeri(mimari = "yeni-mimari-9")))
        assertTrue(s!!.contains("yeni-mimari-9"))
    }

    @Test
    fun gommeModeliReddedilir() {
        val s = IceAktarmaDenetimi.redSebebi(bilgi(GgufYazici.gemmaBenzeri(mimari = "gemma-embedding")))
        assertTrue(s!!.contains("gömme"))
    }

    @Test
    fun mimarisizReddedilir() = assertNotNull(IceAktarmaDenetimi.redSebebi(bilgi(GgufYazici().metin("general.name", "x"))))

    @Test
    fun manifestDosyadanUretilir() {
        val sha = "b".repeat(64)
        val m = IceAktarmaDenetimi.manifest("Deneme_Q4.gguf", 999, sha, bilgi(GgufYazici.gemmaBenzeri()), Instant.parse("2026-12-12T10:00:00.123Z"))
        assertEquals("deneme_q4-bbbbbbbb", m.modelId)
        assertEquals("Deneme Model", m.name)
        assertEquals("Q4_K_M", m.quantization)
        assertEquals("apache-2.0", m.license)
        assertEquals(131072, m.contextCapacity)
        assertEquals(LlamaCpp.COMMIT, m.engineVersion)
        assertEquals("2026-12-12T10:00:00Z", m.importedAt)
        assertEquals(ModelManifesti.Dosya("Deneme_Q4.gguf", sha, 999, "weights"), m.anaDosya)
    }

    @Test
    fun lisansYoksaUydurulmaz() {
        val b = bilgi(GgufYazici().metin("general.architecture", "llama").metin("tokenizer.chat_template", "t").u32("llama.block_count", 2))
        val m = IceAktarmaDenetimi.manifest("x.gguf", 1, "c".repeat(64), b)
        assertNull(m.license)
        assertNull(m.quantization)
        assertEquals("x", m.name)
    }

    @Test
    fun guvenliAd() {
        assertEquals("gemma_4_E4B.gguf", IceAktarmaDenetimi.guvenliAd("gemma 4 E4B.GGUF"))
        assertEquals("model.gguf", IceAktarmaDenetimi.guvenliAd("../..gguf"))
    }

    @Test
    fun gecersizKatmanReddedilir() {
        val b = bilgi(GgufYazici().metin("general.architecture", "llama").metin("tokenizer.chat_template", "t").u32("llama.block_count", 0x7FFFFFFF))
        assertTrue(IceAktarmaDenetimi.redSebebi(b)!!.contains("katman"))
    }

    @Test
    fun liteRtImzasiTaninir() {
        assertTrue(IceAktarmaDenetimi.liteRtImzasi(ByteArrayInputStream("LITERTLM\u0001\u0000rest".toByteArray())))
        assertFalse(IceAktarmaDenetimi.liteRtImzasi(ByteArrayInputStream(GgufYazici.gemmaBenzeri().bayt())))
        assertFalse(IceAktarmaDenetimi.liteRtImzasi(ByteArrayInputStream("LITE".toByteArray())))
    }

    @Test
    fun liteRtAdVeManifest() {
        assertEquals("gemma-4-E4B-it.litertlm", IceAktarmaDenetimi.guvenliAd("gemma-4-E4B-it.litertlm", IceAktarmaDenetimi.LITERT_UZANTI))
        val m = IceAktarmaDenetimi.liteRtManifest("gemma-4-E4B-it.litertlm", 1000L, "a".repeat(64))
        assertEquals("litert-lm", m.engine)
        assertEquals("other", m.format)
        assertEquals("llm", m.role)
        assertEquals("gemma-4-E4B-it", m.name)
        // Uydurma bilgi yok: lisans ve mimari dosyadan okunmadı.
        assertNull(m.license)
        assertNull(m.architecture)
    }
}
