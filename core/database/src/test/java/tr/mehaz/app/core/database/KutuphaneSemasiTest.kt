package tr.mehaz.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class KutuphaneSemasiTest {
    @get:Rule val klasor = TemporaryFolder()

    @Test fun semaBelgeyleBirebirAyni() {
        val belge = File(System.getProperty("mehaz.semalar"), "v1-reader.sql").readText()
        assertEquals(belge, KutuphaneSemasi.V1)
        val belge2 = File(System.getProperty("mehaz.semalar"), "v2-kitap-bilgisi.sql").readText()
        assertEquals(belge2, KutuphaneSemasi.V2)
    }

    /** Görev 2.2'de kurulmuş (v1) ve kitap eklenmiş veritabanı: yükseltmeden önce yedek, veri aynen kalır. */
    @Test fun v1denV2yeYedekliGecisVeriKorunur() {
        val dosya = File(klasor.root, "library.db")
        Veritabani.ac(dosya).use { vt ->
            GecisYoneticisi.uygula(vt, KutuphaneSemasi.GECISLER.take(1))
            vt.calistir(
                "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                "ornek", "Örnek Kitap", "tr", "00", 1L,
            )
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES(?,?,?,?)", "ornek", 0, 1, "[]")
            vt.calistir("INSERT INTO position(book_id,page_no,updated_at) VALUES(?,?,?)", "ornek", 1, 5L)
            assertEquals(1, vt.semaSurumu)
        }
        KutuphaneSemasi.ac(dosya, File(klasor.root, "yedek")).use { vt ->
            assertEquals(2, vt.semaSurumu)
            assertEquals("Örnek Kitap", vt.tek("SELECT title FROM book WHERE id='ornek'") { it.metin(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(1, vt.tek("SELECT page_no FROM position") { it.int(0) })
            assertEquals(true, vt.tek("SELECT category IS NULL AND volume IS NULL FROM book") { it.int(0) == 1 })
        }
        val yedekler = File(klasor.root, "yedek").listFiles().orEmpty()
        assertEquals(1, yedekler.size)
        Veritabani.ac(yedekler[0]).use { y ->
            assertEquals(1, y.semaSurumu)
            assertEquals(1, y.tek("SELECT count(*) FROM book") { it.int(0) })
        }
    }

    @Test fun dalVeCiltKisitlari() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            vt.calistir(
                "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                "k", "K", "tr", "00", 1L,
            )
            vt.calistir("UPDATE book SET category=?, volume=? WHERE id='k'", "cat-04", "3. cilt")
            vt.calistir("UPDATE book SET category=? WHERE id='k'", "cat-04-02")
            for ((dal, cilt) in listOf("fıkıh" to null, "cat-4" to null, "cat-04-02; DROP" to null, null to "", null to "x".repeat(41))) {
                try {
                    vt.calistir("UPDATE book SET category=?, volume=? WHERE id='k'", dal, cilt)
                    fail("kabul edilmemeliydi: $dal / $cilt")
                } catch (e: SqliteHatasi) {
                    assertEquals(19, e.birincilKod)
                }
            }
            assertEquals("cat-04-02", vt.tek("SELECT category FROM book") { it.metin(0) })
        }
    }

    @Test fun kurulumTablolariOlusturur() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            assertEquals(2, vt.semaSurumu)
            val tablolar = vt.sorgu("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'page_fts%' ORDER BY name") { it.metin(0) }
            assertEquals(listOf("book", "bookmark", "highlight", "page", "position", "pref", "toc"), tablolar)
            assertEquals(1, vt.tek("SELECT count(*) FROM sqlite_master WHERE name='page_fts'") { it.int(0) })
        }
        // İkinci açılış: şema güncel, yedek gerekmez.
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { assertEquals(2, it.semaSurumu) }
        assertEquals(false, File(klasor.root, "yedek").exists())
    }

    @Test fun kitapSilininceSayfalarGiderKisiselVeriKalir() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            vt.calistir(
                "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                "ornek", "Örnek Kitap", "tr", "00", 1L,
            )
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES(?,?,?,?)", "ornek", 0, 1, "[]")
            vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES(?,?,?,?)", "b1", "ornek", 1, 1L)
            vt.calistir("DELETE FROM book WHERE id=?", "ornek")
            assertEquals(0, vt.tek("SELECT count(*) FROM page") { it.int(0) })
            assertEquals(1, vt.tek("SELECT count(*) FROM bookmark") { it.int(0) })
        }
    }

    @Test fun kisitlarCalisir() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            try {
                vt.calistir(
                    "INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)",
                    "x", "X", "fr", "00", 1L,
                )
                fail()
            } catch (e: SqliteHatasi) {
                assertEquals(19, e.birincilKod)
            }
            try {
                vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES(?,?,?,?)", "yok", 0, 1, "[]")
                fail()
            } catch (e: SqliteHatasi) {
                assertEquals(19, e.birincilKod) // yabancı anahtar
            }
        }
    }
}
