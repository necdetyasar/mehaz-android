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

    // --- ONNX dış veri adları (uydurma protobuf) ---
    private fun varint(v: Long): ByteArray {
        val o = java.io.ByteArrayOutputStream()
        var x = v
        while (x >= 0x80) { o.write(((x and 0x7F) or 0x80).toInt()); x = x ushr 7 }
        o.write(x.toInt())
        return o.toByteArray()
    }
    private fun alan(no: Int, tur: Int) = varint((no shl 3 or tur).toLong())
    private fun len(no: Int, b: ByteArray) = alan(no, 2) + varint(b.size.toLong()) + b
    private fun str(no: Int, t: String) = len(no, t.toByteArray())
    private fun vi(no: Int, v: Long) = alan(no, 0) + varint(v)
    private fun giris(k: String, v: String) = len(13, str(1, k) + str(2, v))
    private fun tensor(ad: String, konum: String?) =
        vi(1, 4) + vi(2, 1) + str(8, ad) +
            (if (konum == null) len(9, ByteArray(64) { it.toByte() }) else giris("location", konum) + giris("offset", "0") + giris("length", "16") + vi(14, 1))
    private fun model(vararg t: ByteArray): ByteArray {
        val graf = len(1, str(1, "x") + str(4, "Gather")) + str(2, "g") + t.fold(ByteArray(0)) { a, b -> a + len(5, b) } + len(11, str(1, "input_ids"))
        return vi(1, 10) + str(2, "uydurma") + len(7, graf) + len(8, str(1, "") + vi(2, 21)) + alan(5, 1) + ByteArray(8) + alan(6, 5) + ByteArray(4)
    }
    private fun adlar(b: ByteArray) = AnlamDosyalari.disVeriAdlari(b.inputStream(), b.size.toLong())

    @Test fun disVeriAdlariOkunur() {
        assertEquals(setOf("model_quantized.onnx_data"), adlar(model(tensor("a", "model_quantized.onnx_data"), tensor("b", "model_quantized.onnx_data"), tensor("c", null))))
        assertEquals(emptySet<String>(), adlar(model(tensor("a", null))))
    }

    @Test fun eksikVeriBulunurVeGuvenliOlmayanAdReddedilir() {
        val g = setOf("model_quantized.onnx_data")
        assertEquals(listOf("model_quantized.onnx_data"), AnlamDosyalari.eksikVeriler(g, listOf("model_quantized.onnx", "tokenizer.model")))
        assertTrue(AnlamDosyalari.eksikVeriler(g, listOf("model_quantized.onnx", "model_quantized.onnx_data")).isEmpty())
        assertTrue(runCatching { AnlamDosyalari.eksikVeriler(setOf("../x"), emptyList()) }.isFailure)
        assertTrue(runCatching { AnlamDosyalari.eksikVeriler(setOf(".."), emptyList()) }.isFailure)
    }

    @Test fun bozukOnnxHataVerir() {
        val m = model(tensor("a", "w.onnx_data"))
        assertTrue(runCatching { adlar(m.copyOf(m.size - 7)) }.isFailure)
        assertTrue(runCatching { adlar(byteArrayOf(0x0F, 1, 2)) }.isFailure)
    }

    // ── GGUF anlam modeli (1.13.0, K52) ──

    @Test fun ggufSecimiTekDosya() {
        assertEquals("embeddinggemma-300M-Q8_0.gguf", AnlamDosyalari.ggufSecimi(listOf(s("embeddinggemma-300M-Q8_0.gguf"))).getOrThrow()!!.ad)
        assertNull(AnlamDosyalari.ggufSecimi(listOf(s("model.onnx"), s("tokenizer.model"))).getOrThrow())
        assertTrue(AnlamDosyalari.ggufSecimi(listOf(s("a.gguf"), s("tokenizer.model"))).isFailure)
        assertTrue(AnlamDosyalari.ggufSecimi(listOf(s("a.gguf"), s("b.GGUF"))).isFailure)
    }

    private fun bilgi(mimari: String?, ad: String = "Embeddinggemma 300M"): GgufBilgisi {
        val y = GgufYazici()
        if (mimari != null) y.metin("general.architecture", mimari).metin("general.name", ad).u32("general.file_type", 7)
            .u32("$mimari.context_length", 2048)
        return GgufOkuyucu.oku(java.io.ByteArrayInputStream(y.bayt()))
    }

    @Test fun ggufYalnizEmbeddingGemma() {
        assertNull(AnlamDosyalari.ggufRedSebebi(bilgi("gemma-embedding")))
        assertTrue(AnlamDosyalari.ggufRedSebebi(bilgi("llama", "Llama 3"))!!.contains("EmbeddingGemma"))
        assertTrue(AnlamDosyalari.ggufRedSebebi(bilgi("bert"))!!.contains("bert"))
        assertTrue(AnlamDosyalari.ggufRedSebebi(bilgi(null))!!.contains("mimari"))
    }

    /** 1.25.0 (K68): Qwen3-Embedding kabul; aynı mimarideki sohbet modeli (Qwen3) reddedilir. */
    @Test fun ggufQwenEmbedding() {
        assertNull(AnlamDosyalari.ggufRedSebebi(bilgi("qwen3", "Qwen3 Embedding 0.6B")))
        assertNull(AnlamDosyalari.ggufRedSebebi(bilgi("qwen3", "Qwen3 0.6B"), "Qwen3-Embedding-0.6B-Q8_0.gguf"))
        assertTrue(AnlamDosyalari.ggufRedSebebi(bilgi("qwen3", "Qwen3 4B Instruct"), "Qwen3-4B-Q4_K_M.gguf")!!.contains("qwen3"))
        assertTrue(AnlamDosyalari.ggufAnlamMi("gemma-embedding", null, null))
        assertTrue(AnlamDosyalari.qwenMi("qwen3") && !AnlamDosyalari.qwenMi("gemma-embedding"))
    }

    @Test fun ggufManifestSemayaUygun() {
        val m = AnlamDosyalari.ggufManifest("embeddinggemma-300M-Q8_0.gguf", "c".repeat(64), 330_000_000, bilgi("gemma-embedding"), 768, Instant.parse("2026-12-13T10:00:00Z"))
        assertEquals("embedding", m.role)
        assertEquals("llama.cpp", m.engine)
        assertEquals(tr.mehaz.app.llm.LlamaCpp.COMMIT, m.engineVersion)
        assertEquals("GGUF", m.format)
        assertEquals("gemma-embedding", m.architecture)
        assertEquals("Q8_0", m.quantization)
        assertEquals(768, m.embeddingDimension)
        assertEquals(1, m.files.size)
        assertEquals(AnlamDosyalari.AMAC_MODEL, m.anaDosya.purpose)
        assertNull(m.license)
        assertEquals(m, ModelManifesti.coz(m.json()))
    }
}
