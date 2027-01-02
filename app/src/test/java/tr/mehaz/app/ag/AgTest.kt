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

    @Test fun yalnizDortIsinAdresiGecer() {
        val kok = "https://huggingface.co/datasets/biri/depo/resolve/main/"
        val kitap = kok + "a/pages.jsonl"
        assertTrue(Ag.izinli(Ag.Is.DOSYA, kitap))
        assertTrue(Ag.izinli(Ag.Is.DOSYA, "https://huggingface.co/datasets/AuthenticIlm/Shamela4_Full_DB/resolve/07554bee/01__%D8%A7/pages.jsonl"))
        assertTrue(Ag.izinli(Ag.Is.DOSYA, "https://huggingface.co/biri/model/resolve/main/m.gguf"))
        assertFalse(Ag.izinli(Ag.Is.DOSYA, "$kok../../../../../baska"))
        assertFalse(Ag.izinli(Ag.Is.DOSYA, "https://huggingface.co/baska"))
        assertFalse(Ag.izinli(Ag.Is.DOSYA, "https://huggingface.co.ornek.com/datasets/biri/depo/resolve/main/a"))
        assertFalse(Ag.izinli(Ag.Is.DOSYA, "https://huggingface.co/api/datasets/biri/depo/commit/main"))
        assertTrue(Ag.izinli(Ag.Is.BILGI, "https://huggingface.co/api/whoami-v2"))
        assertTrue(Ag.izinli(Ag.Is.BILGI, "https://huggingface.co/api/datasets/biri/depo/tree/main/Kitaplarim?recursive=true"))
        assertFalse(Ag.izinli(Ag.Is.BILGI, "https://huggingface.co/api/repos/create"))
        assertFalse(Ag.izinli(Ag.Is.BILGI, "https://ornek.com/api/models"))
        assertTrue(Ag.izinli(Ag.Is.SOHBET, "https://ornek.com/v1/chat/completions"))
        assertFalse(Ag.izinli(Ag.Is.SOHBET, "http://ornek.com/v1/chat/completions"))
        assertFalse(Ag.izinli(Ag.Is.SOHBET, "https://ornek.com/yukle"))
        assertFalse(Ag.izinli(Ag.Is.MODELLER, kitap))
        assertEquals(Ag.IZINSIZ, Ag.gonder("https://ornek.com/yukle", emptyMap(), "{}", 1000).durum)
    }

    @Test fun inenDosyaYazilir() = hedef { f ->
        Ag.kaydet(ByteArrayInputStream(ByteArray(300_000) { 7 }), 300_000, f, 0, { false }) { _, _ -> }
        assertEquals(300_000L, f.length())
    }

    @Test fun yarimDosyaKaldigiYerdenSurer() = hedef { f ->
        assertThrows(Ag.AgSorunu::class.java) { Ag.kaydet(ByteArrayInputStream(ByteArray(10) { 1 }), 30, f, 0, { false }) { _, _ -> } }
        assertEquals(10L, f.length())
        val kopan = object : InputStream() { override fun read(): Int = throw IOException("koptu") }
        assertThrows(Ag.AgSorunu::class.java) { Ag.kaydet(kopan, 30, f, 10, { false }) { _, _ -> } }
        assertThrows(IptalEdildi::class.java) { Ag.kaydet(ByteArrayInputStream(ByteArray(10)), 30, f, 10, { true }) { _, _ -> } }
        Ag.kaydet(ByteArrayInputStream(ByteArray(20) { 2 }), 30, f, 10, { false }) { _, _ -> }
        assertEquals(List(10) { 1.toByte() } + List(20) { 2.toByte() }, f.readBytes().toList())
        // Baştan inen dosya eskisinin üstüne yazılır.
        Ag.kaydet(ByteArrayInputStream(ByteArray(5) { 3 }), 5, f, 0, { false }) { _, _ -> }
        assertEquals(5L, f.length())
    }

    @Test fun yalnizWifiAcikkenDosyaIstegiGitmez() = hedef { f ->
        val adres = "https://huggingface.co/datasets/biri/depo/resolve/main/a.jsonl"
        Ag.dosyaIzni = { false }
        try {
            assertEquals("Wi-Fi yok.", assertThrows(Ag.AgSorunu::class.java) { Ag.indir(adres, f, iptalMi = { false }) { _, _ -> } }.message)
            assertEquals("Wi-Fi yok.", assertThrows(Ag.AgSorunu::class.java) { Ag.parca(adres, 0, 10) }.message)
        } finally {
            Ag.dosyaIzni = { true }
        }
    }

    @Test fun sunucununIstedigiKadarBeklenir() {
        assertEquals(12, Ag.bekleme("12", null))
        assertEquals(91, Ag.bekleme(null, "\"api\";r=0;t=91"))
        assertEquals(300, Ag.bekleme("9999", null))
        assertEquals(0, Ag.bekleme(null, null))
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
