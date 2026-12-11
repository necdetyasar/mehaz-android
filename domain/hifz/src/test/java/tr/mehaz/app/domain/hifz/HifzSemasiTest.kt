package tr.mehaz.app.domain.hifz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HifzSemasiTest {
    @get:Rule val klasor = TemporaryFolder()

    @Test fun semaBelgeyleBirebirAyni() {
        assertEquals(File(System.getProperty("mehaz.semalar"), "hifz.sql").readText(), HifzSemasi.V1)
    }

    @Test fun yeniVeritabaniKurulurVeYenidenAcilir() {
        val dosya = File(klasor.root, HifzSemasi.DOSYA_ADI)
        HifzSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(1, vt.semaSurumu)
            val tablolar = vt.sorgu("SELECT name FROM sqlite_master WHERE type='table' ORDER BY name") { it.metin(0)!! }
            for (t in listOf("quran_edition", "verse", "passage", "review_card", "review_log", "plan", "task", "memory", "preference")) {
                assertTrue("$t yok", t in tablolar)
            }
            assertEquals(1, vt.tek("PRAGMA foreign_keys") { it.int(0) })
        }
        // ikinci açılışta geçiş yok, yedek yok
        HifzSemasi.ac(dosya, File(klasor.root, "yedek")).use { assertEquals(1, it.semaSurumu) }
        assertTrue(File(klasor.root, "yedek").listFiles().isNullOrEmpty())
    }

    @Test fun ayetSayisiKisitiVeritabanindaDa() {
        HifzSemasi.ac(File(klasor.root, "h.db"), klasor.root).use { vt ->
            try {
                vt.calistir(
                    "INSERT INTO quran_edition(id,title,variant,source,license_notice,package_sha256,verse_count,imported_at) VALUES('x','x','uthmani','s','l',?,6235,1)",
                    "0".repeat(64),
                )
                fail("6235 ayetli baskı kabul edilmemeli")
            } catch (_: Exception) {
            }
        }
    }
}
