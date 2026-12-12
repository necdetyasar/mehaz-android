package tr.mehaz.app.model.merkez

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelManifestiTest {
    private val sha = "a".repeat(64)

    private fun ornek(lisans: String? = null) = ModelManifesti(
        modelId = "deneme-model-aaaaaaaa", role = "llm", engine = "llama.cpp", engineVersion = "8b80239",
        name = "Deneme \"Model\"", format = "GGUF", architecture = "gemma4", quantization = null, contextCapacity = 4096,
        files = listOf(ModelManifesti.Dosya("deneme.gguf", sha, 1234, "weights")), license = lisans, licenseNotes = null,
        origin = null, importedAt = "2026-12-12T10:00:00Z",
    )

    @Test
    fun gidipGelir() {
        val m = ornek()
        assertEquals(m, ModelManifesti.coz(m.json()))
        assertTrue(m.json().contains("\"schemaVersion\":1"))
        assertTrue(m.json().contains("\"license\":null"))
        assertNull(ModelManifesti.coz(m.json()).license)
    }

    private fun bozuk(metin: String) {
        try {
            ModelManifesti.coz(metin)
            throw AssertionError("reddedilmeliydi: $metin")
        } catch (e: IllegalArgumentException) {
            // beklenen
        }
    }

    @Test
    fun semayaUymayanReddedilir() {
        val j = ornek().json()
        bozuk(j.replace("\"schemaVersion\":1", "\"schemaVersion\":2"))
        bozuk(j.replace(sha, "XYZ"))
        bozuk(j.replace("deneme.gguf", "../disari.gguf"))
        bozuk(j.replace("\"role\":\"llm\"", "\"role\":\"kod\""))
        bozuk(j.replace("{\"schemaVersion\"", "{\"izin\":\"INTERNET\",\"schemaVersion\""))
        bozuk(j.replace("\"bytes\":1234", "\"bytes\":0"))
        bozuk("[]")
        bozuk("{bozuk")
    }

    @Test
    fun kimlikKurala_uyar() {
        val k = ModelManifesti.kimlikUret("Gemma-4-E4B-it Q4_K_M.gguf", "0123456789abcdef" + "0".repeat(48))
        assertEquals("gemma-4-e4b-it-q4_k_m-01234567", k)
        assertTrue(ModelManifesti.KIMLIK.matches(k))
        assertTrue(ModelManifesti.KIMLIK.matches(ModelManifesti.kimlikUret("___.gguf", sha)))
        assertTrue(ModelManifesti.KIMLIK.matches(ModelManifesti.kimlikUret("Şeyh İbn.gguf", sha)))
    }

    @Test
    fun yolDenetimi() {
        assertTrue(ModelManifesti.guvenliYol("model.gguf"))
        assertFalse(ModelManifesti.guvenliYol("a/b.gguf"))
        assertFalse(ModelManifesti.guvenliYol(".gizli"))
        assertFalse(ModelManifesti.guvenliYol(""))
    }
}
