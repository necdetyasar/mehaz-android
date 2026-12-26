package tr.mehaz.app.yz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** Not, vurgu ve Defterim yapay zekâya gitmez (K101): istek yazan dosyalar kişisel kayıtlara hiç dokunmaz. */
class YzGizlilikTest {
    private val kok = File("src/main/java")
    private val kodlar = kok.walkTopDown().filter { it.extension == "kt" }.associate { it.name to it.readText() }
    private fun gecenler(r: Regex) = kodlar.filterValues { r.containsMatchIn(it) }.keys

    @Test fun istekYalnizUcYerdenYazilir() {
        assertEquals(setOf("SorServisi.kt", "Hazirlayici.kt", "TercumeServisi.kt"), gecenler(Regex("""YapayZeka\.sor\(""")))
        assertEquals(setOf("YapayZeka.kt"), gecenler(Regex("""Ag\.gonder\(""")))
    }

    @Test fun istekYazanDosyaKisiselKaydaDokunmaz() {
        val kisisel = Regex("""Defter|highlight|saved_passage|bookmark|\bnote\b|\bpref\b|OkuyucuVerisi|OkuyucuDurum|Vurgu\b""")
        for (d in listOf("sor", "yz", "tercume")) for (f in File(kok, "tr/mehaz/app/$d").listFiles()!!) {
            // Açıklamalar "not gitmez" diyebilir; yalnız koda bakılır.
            val kod = f.readLines().filterNot { it.trimStart().startsWith("*") || it.trimStart().startsWith("/") }.joinToString("\n")
            assertFalse("${f.name}: ${kisisel.find(kod)?.value}", kisisel.containsMatchIn(kod))
        }
    }
}
