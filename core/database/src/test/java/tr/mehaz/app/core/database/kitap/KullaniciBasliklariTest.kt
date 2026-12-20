package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import java.io.File

/** 3.0.0 (K76): kullanıcının İçindekiler başlıkları — ekle, adlandır, sil, otomatik başlığı gizle, okuyucu meta birleşimi. Uydurma veri. */
class KullaniciBasliklariTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun hazir() = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).also { vt ->
        vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','ar','00',1)")
        for (n in 1..10) vt.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('k',?,?,'[[\"p\",\"x\"]]')", n - 1, n)
        vt.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('k',0,1,'كتاب الطهارة',1)")
        vt.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('k',1,2,'باب المياه',4)")
        vt.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('k',2,1,'كتاب الصلاة',8)")
    }

    @Test fun ekleSiraylaBirlesirAdlandirSil() {
        hazir().use { vt ->
            val b = KullaniciBasliklari(vt)
            val id = b.ekle("k", 6, "  فصل\nفي  الوضوء ", duzey = 2)
            val l = b.birlesik("k")
            assertEquals(listOf("كتاب الطهارة", "باب المياه", "فصل في الوضوء", "كتاب الصلاة"), l.map { it.baslik })
            assertEquals("u:$id", l[2].kimlik)
            assertEquals(2, l[2].duzey)
            assertTrue(b.yenidenAdlandir("k", id, "فصل في الغسل"))
            assertEquals("فصل في الغسل", b.birlesik("k")[2].baslik)
            assertTrue(b.sil("k", id))
            assertFalse(b.sil("k", id))
            assertEquals(3, b.birlesik("k").size)
        }
    }

    @Test fun otomatikBaslikGizlenirVeGeriGelir() {
        hazir().use { vt ->
            val b = KullaniciBasliklari(vt)
            b.gizle("k", 4, "باب المياه")
            b.gizle("k", 4, "باب المياه")
            assertEquals(listOf("كتاب الطهارة", "كتاب الصلاة"), b.birlesik("k").map { it.baslik })
            assertEquals(1, b.gizlenenleriGeriGetir("k"))
            assertEquals(3, b.birlesik("k").size)
        }
    }

    @Test fun olmayanSayfaVeBosBaslikReddedilir() {
        hazir().use { vt ->
            val b = KullaniciBasliklari(vt)
            assertTrue(runCatching { b.ekle("k", 99, "x") }.isFailure)
            assertTrue(runCatching { b.ekle("k", 2, " \u0001\u0002 ") }.isFailure)
            assertEquals(200, KullaniciBasliklari.temiz("a".repeat(500)).length)
        }
    }

    @Test fun okuyucuMetasiKullaniciKimliginiTasir() {
        hazir().use { vt ->
            val id = KullaniciBasliklari(vt).ekle("k", 9, "مسألة")
            val meta = MiniJson.oku(Kitaplik(vt).okuyucuMeta("k")!!) as List<*>
            val toc = (meta[0] as Map<*, *>)["toc"] as List<*>
            assertEquals(4, toc.size)
            assertEquals(listOf(1.0, "مسألة", 9.0, "u:$id"), toc[3])
            assertEquals(3, (toc[0] as List<*>).size)
        }
    }
}
