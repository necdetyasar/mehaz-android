package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaDizini
import java.io.File
import java.security.MessageDigest

class KitapSilmeTest {
    @get:Rule val klasor = TemporaryFolder()

    private val kitaplar = listOf(
        UydurmaKutuphane.Kitap(id = "bir", baslik = "Birinci", nums = (1..120).toList(), ch = 40),
        UydurmaKutuphane.Kitap(id = "iki", baslik = "İkinci", nums = (1..30).toList(), ch = 4),
    )

    private lateinit var kaynak: File
    private lateinit var ozetSha: String

    private fun hazir(): Veritabani {
        kaynak = klasor.newFile().also { it.writeText(UydurmaKutuphane.html(kitaplar)) }
        ozetSha = MessageDigest.getInstance("SHA-256").digest(kaynak.readBytes()).joinToString("") { "%02x".format(it) }
        val vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        IceAktarici(vt).aktar(kaynak, ozetSha)
        AramaDizini(vt).calis()
        vt.calistir("INSERT INTO position(book_id,page_no,updated_at) VALUES('bir',5,1),('iki',2,1)")
        vt.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b1','bir',3,1),('b2','iki',3,1)")
        vt.calistir("INSERT INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES('h1','bir',2,0,0,5,2,'Sayfa','not',1,5)")
        Defter(vt).pasajKaydet("bir", 7, "… Sayfa …", listOf(2..7), listOf("sayfa"), 9)
        return vt
    }

    private fun n(vt: Veritabani, sql: String, vararg d: Any?) = vt.tek(sql, *d) { it.int(0) } ?: 0

    @Test fun ozetSayilar() {
        hazir().use { vt ->
            val o = KitapSilme(vt).ozet("bir")!!
            assertEquals(KitapSilme.Ozet("Birinci", 120, 1, 1, 1, 1), o)
            assertTrue(o.kisiselVar)
            assertNull(KitapSilme(vt).ozet("yok"))
        }
    }

    @Test fun notlarSaklanarakSilinirVeYenidenEkleninceGeriGelir() {
        hazir().use { vt ->
            val ftsOnce = n(vt, "SELECT count(*) FROM page_fts")
            assertTrue(KitapSilme(vt).sil("bir", kisiselDeSil = false))
            assertEquals(0, n(vt, "SELECT count(*) FROM book WHERE id='bir'"))
            for (t in listOf("page", "toc", "position", "search_index")) assertEquals(t, 0, n(vt, "SELECT count(*) FROM $t WHERE book_id='bir'"))
            assertEquals(ftsOnce - 120, n(vt, "SELECT count(*) FROM page_fts"))
            assertEquals(0, n(vt, "SELECT count(*) FROM page_fts WHERE rowid NOT IN (SELECT id FROM page)"))
            // Öteki kitap ve kişisel kayıtlar yerinde.
            assertEquals(30, n(vt, "SELECT count(*) FROM page WHERE book_id='iki'"))
            assertEquals(1, n(vt, "SELECT count(*) FROM position WHERE book_id='iki'"))
            assertEquals(1, n(vt, "SELECT count(*) FROM bookmark WHERE book_id='bir'"))
            assertEquals(1, n(vt, "SELECT count(*) FROM highlight WHERE book_id='bir'"))
            assertEquals(1, n(vt, "SELECT count(*) FROM saved_passage WHERE book_id='bir'"))
            assertTrue(AramaDizini(vt).butunlukDenetle())
            assertTrue(vt.sorgu("PRAGMA foreign_key_check") { it.metin(0) }.isEmpty())
            assertFalse(KitapSilme(vt).sil("bir", false))
            // Aynı dosyadan yeniden eklenince kitap gelir, notları ona bağlanır.
            IceAktarici(vt).aktar(kaynak, ozetSha)
            assertEquals(120, n(vt, "SELECT count(*) FROM page WHERE book_id='bir'"))
            assertEquals(1, n(vt, "SELECT count(*) FROM highlight h JOIN book b ON b.id=h.book_id WHERE b.id='bir'"))
        }
    }

    @Test fun kisiselleBirlikteSilinirVeYerAcilir() {
        hazir().use { vt ->
            val once = vt.dosya!!.let { it.length() + File(it.path + "-wal").length() }
            assertTrue(KitapSilme(vt).sil("bir", kisiselDeSil = true))
            for (t in listOf("bookmark", "highlight", "saved_passage")) assertEquals(t, 0, n(vt, "SELECT count(*) FROM $t WHERE book_id='bir'"))
            assertEquals(1, n(vt, "SELECT count(*) FROM bookmark WHERE book_id='iki'"))
            assertFalse(KitapSilme(vt).kucult(bosYer = 10))
            assertTrue(KitapSilme(vt).kucult(bosYer = Long.MAX_VALUE))
            vt.calistir("PRAGMA wal_checkpoint(TRUNCATE)")
            val sonra = vt.dosya!!.length()
            assertTrue("$sonra < $once", sonra < once)
            assertEquals("ok", vt.tek("PRAGMA integrity_check") { it.metin(0) })
        }
    }
}
