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
    }

    @Test fun kurulumTablolariOlusturur() {
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { vt ->
            assertEquals(1, vt.semaSurumu)
            val tablolar = vt.sorgu("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'page_fts%' ORDER BY name") { it.metin(0) }
            assertEquals(listOf("book", "bookmark", "highlight", "page", "position", "pref", "toc"), tablolar)
            assertEquals(1, vt.tek("SELECT count(*) FROM sqlite_master WHERE name='page_fts'") { it.int(0) })
        }
        // İkinci açılış: şema güncel, yedek gerekmez.
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { assertEquals(1, it.semaSurumu) }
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
