package tr.mehaz.app.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class LlamaMimarileriTest {
    @Test
    fun listeAltModulleAyni() {
        val kok = System.getProperty("mehaz.llama.kok") ?: return
        val kaynak = File(kok, "native/llm/llama.cpp/src/llama-arch.cpp")
        assumeTrue("alt modül checkout edilmemiş", kaynak.isFile)
        val metin = kaynak.readText()
        val blok = metin.substringAfter("LLM_ARCH_NAMES = {").substringBefore("};")
        val adlar = Regex("\"([^\"]+)\"").findAll(blok).map { it.groupValues[1] }
            .filter { it != "clip" && it != "(unknown)" }.toSet()
        assertEquals(adlar, LlamaMimarileri.hepsi)
    }

    @Test
    fun secilenModellerDestekli() {
        assertTrue(LlamaMimarileri.destekli("gemma4"))
        assertTrue(LlamaMimarileri.destekli("qwen35"))
        assertFalse(LlamaMimarileri.destekli("clip"))
        assertFalse(LlamaMimarileri.destekli(null))
        assertFalse(LlamaMimarileri.destekli("bilinmeyen-mimari"))
    }
}
