package tr.mehaz.app.llm

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class LlamaCppSurumTest {
    @Test
    fun sabitCommitAltModulleAyni() {
        val kok = System.getProperty("mehaz.llama.kok") ?: return
        // Depodaki kayıtlı alt modül commit'i (git ls-tree): checkout edilmemiş olsa da okunur.
        val p = runCatching {
            ProcessBuilder("git", "-C", kok, "ls-tree", "HEAD", "native/llm/llama.cpp").redirectErrorStream(true).start()
        }.getOrNull()
        assumeTrue("git yok", p != null)
        p!!.waitFor(30, TimeUnit.SECONDS)
        val cikti = p.inputStream.bufferedReader().readText().trim()
        assumeTrue("alt modül kaydı okunamadı: $cikti", cikti.contains(" commit "))
        val commit = cikti.split(Regex("\\s+"))[2]
        assertEquals(commit, LlamaCpp.COMMIT)
    }
}
