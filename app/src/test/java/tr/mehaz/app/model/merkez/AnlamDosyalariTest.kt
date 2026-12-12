package tr.mehaz.app.model.merkez

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AnlamDosyalariTest {
    private fun s(ad: String, b: Long? = 100) = AnlamDosyalari.Secilen(ad, b)

    @Test fun tekDosyaliModel() {
        val p = AnlamDosyalari.planla(listOf(s("tokenizer.model"), s("model_quantized.onnx"))).getOrThrow()
        assertEquals("model_quantized.onnx", p.model.second)
        assertEquals("tokenizer.model", p.belirtecleyici.second)
        assertTrue(p.veri.isEmpty())
        assertEquals(200L, p.toplam)
    }

    @Test fun ayriVeriDosyasi() {
        val p = AnlamDosyalari.planla(listOf(s("model.onnx"), s("model.onnx_data"), s("tokenizer.model"))).getOrThrow()
        assertEquals(listOf("model.onnx_data"), p.veri.map { it.second })
        assertEquals(listOf("model.onnx", "model.onnx_data", "tokenizer.model"), p.hepsi.map { it.second })
        assertNull(AnlamDosyalari.planla(listOf(s("model.onnx"), s("model.onnx_data"), s("tokenizer.model", null))).getOrThrow().toplam)
    }

    @Test fun eksikVeFazlaReddedilir() {
        fun sebep(vararg l: AnlamDosyalari.Secilen) = AnlamDosyalari.planla(l.toList()).exceptionOrNull()!!.message!!
        assertTrue(sebep(s("model.onnx")).contains("tokenizer.model"))
        assertTrue(sebep(s("tokenizer.model")).contains(".onnx"))
        assertTrue(sebep(s("a.onnx"), s("b.onnx"), s("tokenizer.model")).contains("Birden çok"))
        assertTrue(sebep(s("model.onnx"), s("tokenizer.model"), s("tokenizer.json")).contains("Tanınmayan"))
        assertTrue(sebep(s("model.onnx"), s("tokenizer.model", 100L * 1024 * 1024)).contains("büyük"))
        assertTrue(sebep(s("model.onnx", 5L shl 30), s("tokenizer.model")).contains("4 GB"))
        assertTrue(sebep(s("model.onnx"), s("model ağırlık.onnx_data"), s("tokenizer.model")).contains("adı"))
        assertTrue(AnlamDosyalari.planla(emptyList()).isFailure)
    }

    @Test fun manifestSemayaUygun() {
        val dosyalar = listOf(
            ModelManifesti.Dosya("model_q4.onnx", "a".repeat(64), 10, AnlamDosyalari.AMAC_MODEL),
            ModelManifesti.Dosya("tokenizer.model", "b".repeat(64), 5, AnlamDosyalari.AMAC_BELIRTECLEYICI),
        )
        val m = AnlamDosyalari.manifest(dosyalar, 768, Instant.parse("2026-12-12T10:00:00.5Z"))
        assertEquals("embedding", m.role)
        assertEquals("onnxruntime", m.engine)
        assertEquals("ONNX", m.format)
        assertEquals(768, m.embeddingDimension)
        assertEquals("q4", m.quantization)
        assertNull(m.license) // uydurulmaz
        assertEquals("model_q4-aaaaaaaa", m.modelId)
        assertEquals(m, ModelManifesti.coz(m.json()))
        assertEquals("2026-12-12T10:00:00Z", m.importedAt)
    }

    @Test fun nicelemeIpucu() {
        assertEquals("int8", AnlamDosyalari.niceleme("model_quantized.onnx"))
        assertEquals("q4f16", AnlamDosyalari.niceleme("model_q4f16.onnx"))
        assertNull(AnlamDosyalari.niceleme("model.onnx"))
    }
}
