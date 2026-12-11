package tr.mehaz.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GecisTest {
    @get:Rule val klasor = TemporaryFolder()

    private val g1 = Gecis(1, "tablo") { it.betik("CREATE TABLE not_(id INTEGER PRIMARY KEY, metin TEXT NOT NULL)") }
    private val g2 = Gecis(2, "sütun") { it.betik("ALTER TABLE not_ ADD COLUMN renk INTEGER NOT NULL DEFAULT 1") }
    private val bozuk = Gecis(2, "yarıda kalan") {
        it.betik("ALTER TABLE not_ ADD COLUMN renk INTEGER")
        error("geçiş ortasında hata")
    }

    private fun dosya() = File(klasor.root, "k.db")
    private val yedekler get() = File(klasor.root, "yedek")

    @Test fun bosVeritabaniYedeksizKurulur() {
        Veritabani.ac(dosya()).use { vt ->
            val s = GecisYoneticisi.uygula(vt, listOf(g1, g2), yedekler)
            assertEquals(0, s.onceki)
            assertEquals(2, s.sonraki)
            assertNull(s.yedek)
            assertEquals(2, vt.semaSurumu)
        }
    }

    @Test fun yukseltmedenOnceYedekVeVeriKorunur() {
        Veritabani.ac(dosya()).use { vt ->
            GecisYoneticisi.uygula(vt, listOf(g1), yedekler)
            vt.calistir("INSERT INTO not_(metin) VALUES(?)", "kullanıcı notu")
        }
        Veritabani.ac(dosya()).use { vt ->
            val s = GecisYoneticisi.uygula(vt, listOf(g1, g2), yedekler, saat = { 0L })
            assertNotNull(s.yedek)
            assertEquals("k-v1-19700101-000000.db", s.yedek!!.name)
            assertEquals("kullanıcı notu", vt.tek("SELECT metin FROM not_") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT renk FROM not_") { it.int(0) })
            Veritabani.ac(s.yedek!!).use { y ->
                assertEquals(1, y.semaSurumu)
                assertEquals("kullanıcı notu", y.tek("SELECT metin FROM not_") { it.metin(0) })
            }
        }
    }

    @Test fun hataliGecisGeriAlinirSurumDegismez() {
        Veritabani.ac(dosya()).use { vt ->
            GecisYoneticisi.uygula(vt, listOf(g1), yedekler)
            vt.calistir("INSERT INTO not_(metin) VALUES('a')")
            try {
                GecisYoneticisi.uygula(vt, listOf(g1, bozuk), yedekler)
                fail()
            } catch (e: IllegalStateException) {
                assertEquals("geçiş ortasında hata", e.message)
            }
            assertEquals(1, vt.semaSurumu)
            val sutunlar = vt.sorgu("SELECT name FROM pragma_table_info('not_')") { it.metin(0) }
            assertEquals(listOf("id", "metin"), sutunlar)
            assertEquals(1, vt.tek("SELECT count(*) FROM not_") { it.int(0) })
        }
        assertTrue(yedekler.listFiles()!!.isNotEmpty()) // yedek yine de alınmıştı
    }

    @Test fun yeniSemayaDokunulmaz() {
        Veritabani.ac(dosya()).use { vt ->
            GecisYoneticisi.uygula(vt, listOf(g1, g2), yedekler)
            try {
                GecisYoneticisi.uygula(vt, listOf(g1), yedekler)
                fail()
            } catch (e: SemaYeniHatasi) {
                assertEquals(2, e.dosyadaki)
            }
            assertEquals(2, vt.semaSurumu)
        }
    }

    @Test fun yedekKlasoruOlmadanVeriliVeritabaniYukseltilmez() {
        Veritabani.ac(dosya()).use { vt ->
            GecisYoneticisi.uygula(vt, listOf(g1), null)
            try {
                GecisYoneticisi.uygula(vt, listOf(g1, g2), null)
                fail()
            } catch (e: IllegalArgumentException) {
                // beklenen
            }
            assertEquals(1, vt.semaSurumu)
        }
    }

    @Test fun siraBosluguReddedilir() {
        Veritabani.bellekte().use { vt ->
            try {
                GecisYoneticisi.uygula(vt, listOf(g2), null)
                fail()
            } catch (e: IllegalArgumentException) {
                // beklenen
            }
            assertEquals(0, vt.semaSurumu)
        }
    }
}
