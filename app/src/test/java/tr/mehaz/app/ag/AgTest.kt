package tr.mehaz.app.ag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.kitap.IptalEdildi
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

class AgTest {
    private fun hedef(blok: (File) -> Unit) = File.createTempFile("ag-test", ".bin").let { f -> try { blok(f) } finally { f.delete() } }

    @Test fun yalnizUcIsinAdresiGecer() {
        val kitap = Ag.KITAP_KOKU + "main/a/pages.jsonl"
        assertTrue(Ag.izinli(Ag.Is.KITAP, kitap))
        assertFalse(Ag.izinli(Ag.Is.KITAP, Ag.KITAP_KOKU + "../../../baska"))
        assertFalse(Ag.izinli(Ag.Is.KITAP, "https://huggingface.co/baska"))
        assertTrue(Ag.izinli(Ag.Is.SOHBET, "https://ornek.com/v1/chat/completions"))
        assertFalse(Ag.izinli(Ag.Is.SOHBET, "http://ornek.com/v1/chat/completions"))
        assertFalse(Ag.izinli(Ag.Is.SOHBET, "https://ornek.com/yukle"))
        assertFalse(Ag.izinli(Ag.Is.MODELLER, kitap))
        assertEquals(Ag.IZINSIZ, Ag.gonder("https://ornek.com/yukle", "x", "{}", 1000).durum)
    }

    @Test fun inenDosyaYazilir() = hedef { f ->
        Ag.kaydet(ByteArrayInputStream(ByteArray(300_000) { 7 }), 300_000, f, { false }) { _, _ -> }
        assertEquals(300_000L, f.length())
    }

    @Test fun yarimInenDosyaSilinir() {
        hedef { f ->
            assertThrows(Ag.AgSorunu::class.java) { Ag.kaydet(ByteArrayInputStream(ByteArray(10)), 20, f, { false }) { _, _ -> } }
            assertFalse(f.exists())
        }
        hedef { f ->
            val kopan = object : InputStream() { override fun read(): Int = throw IOException("koptu") }
            assertThrows(Ag.AgSorunu::class.java) { Ag.kaydet(kopan, null, f, { false }) { _, _ -> } }
            assertFalse(f.exists())
        }
        hedef { f ->
            assertThrows(IptalEdildi::class.java) { Ag.kaydet(ByteArrayInputStream(ByteArray(10)), 10, f, { true }) { _, _ -> } }
            assertFalse(f.exists())
        }
    }

    @Test fun bosluklaAcikTutulanCevapSuresindeKesilir() {
        assertEquals("abc", String(Ag.oku(ByteArrayInputStream("abc".toByteArray()), System.nanoTime() + 60_000_000_000)))
        val bitmeyen = object : InputStream() {
            override fun read(): Int = ' '.code
            override fun read(b: ByteArray, o: Int, n: Int): Int { Thread.sleep(5); b[o] = ' '.code.toByte(); return 1 }
        }
        assertThrows(java.net.SocketTimeoutException::class.java) { Ag.oku(bitmeyen, System.nanoTime() + 50_000_000) }
    }

    @Test fun kopanIstekYenidenGonderilir() {
        fun dene(vararg durumlar: Int): Pair<Int, Int> { var n = 0; return Ag.tekrarla(longArrayOf(0, 0)) { Ag.Cevap(durumlar[n++], "") }.durum to n }
        assertEquals(200 to 1, dene(200))
        assertEquals(200 to 3, dene(Ag.KOPTU, Ag.AG_YOK, 200))
        assertEquals(Ag.KOPTU to 3, dene(Ag.KOPTU, Ag.KOPTU, Ag.KOPTU))
        assertEquals(Ag.ZAMAN_ASIMI to 1, dene(Ag.ZAMAN_ASIMI))
        assertEquals(429 to 2, dene(Ag.KOPTU, 429))
    }

    /** İnternete çıkan tek dosya Ag.kt'dir (K100); okuyucuda ağ kapalı kalır. */
    @Test fun baskaYerdeAgKoduYok() {
        val kok = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
        val yasak = Regex("""HttpURLConnection|URLConnection|openConnection|\.openStream\(|java\.net\.(URL\b|\w*Socket|http)|android\.net\.http|DownloadManager|okhttp|io\.ktor""")
        val bulunan = listOf("app/src/main", "core", "native/nuqta/src/main").flatMap { d ->
            File(kok, d).walkTopDown().onEnter { it.name != "build" && it.name != "test" }.filter { it.extension == "kt" || it.extension == "java" }
        }.filter { yasak.containsMatchIn(it.readText()) }.map { it.name }
        assertEquals(listOf("Ag.kt"), bulunan)
        assertTrue(File(kok, "app/src/main/java/tr/mehaz/app/okuyucu/OkuyucuWebView.kt").readText().contains("blockNetworkLoads = true"))
    }
}
