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
import java.io.File

class DefterTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun vt(): Veritabani = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))

    /** Okuyucunun gerçekte gönderdiği kayıt (reader.js `flush`, tarayıcıda denenip alındı). */
    private val okuyucuKaydi = """{"prefs":{"theme":"auto","fsTr":18,"fsAr":28,"lh":1.75,"mx":"m","al":"start","wt":400,"swipe":true,"swap":false,"cite":true,"wake":false},
        "marks":[{"id":1796975725020,"bk":"kitap1","n":2,"ts":1796975725020}],
        "hls":[{"id":"h1796975721558","bk":"kitap1","n":1,"b":0,"s":0,"e":7,"c":2,"t":"Birinci","note":"not deneme","ts":1796975721558},
               {"id":"h1796975721999","bk":"kitap1","n":1,"b":1,"s":0,"e":6,"c":1,"t":"İkinci","note":"","ts":1796975721999}]}"""

    private fun hazirla(v: Veritabani) {
        v.calistir("INSERT INTO book(id,title,author,category,lang,source_sha256,added_at) VALUES('kitap1','Deneme Kitabı','Müellif','cat-04','tr','00',1)")
        v.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('kitap1',0,1,'Giriş',1),('kitap1',1,1,'Birinci Bölüm',2)")
        OkuyucuVerisi(v).yaz(okuyucuKaydi)
    }

    @Test fun okuyucudaEklenenlerDefterdeGorunur() {
        vt().use { v ->
            hazirla(v)
            val d = Defter(v)
            val y = d.yerImleri().single()
            assertEquals("1796975725020", y.id)
            assertEquals("Deneme Kitabı", y.kitapAdi)
            assertEquals("Birinci Bölüm", y.bolum)
            assertEquals(2, y.sayfa)
            assertEquals(listOf("h1796975721999", "h1796975721558"), d.vurgular().map { it.id }) // en yeni önce
            val n = d.notlar().single()
            assertEquals("not deneme", n.not)
            assertEquals("Birinci", n.alinti)
            assertEquals(2, n.renk)
            assertEquals("cat-04", n.dal)
        }
    }

    @Test fun tekTekSilinirVeOkuyucuyaDaYansir() {
        vt().use { v ->
            hazirla(v)
            val d = Defter(v)
            assertTrue(d.notSil("h1796975721558"))
            assertFalse(d.notSil("h1796975721558")) // notu yok artık
            assertTrue(d.notlar().isEmpty())
            assertEquals(2, d.vurgular().size) // vurgu kaldı
            assertTrue(d.vurguSil("h1796975721999"))
            assertTrue(d.yerImiSil("1796975725020"))
            assertTrue(d.yerImleri().isEmpty())
            // Okuyucu yeniden açılınca silinenler gelmez.
            val o = OkuyucuVerisi(v)
            assertTrue(o.yerImleri().isEmpty())
            assertEquals(listOf("h1796975721558"), o.vurgular().map { it.id })
            assertEquals("", o.vurgular().single().not)
        }
    }

    @Test fun tumunuSil() {
        vt().use { v ->
            hazirla(v)
            val d = Defter(v)
            assertEquals(1, d.tumNotlariSil())
            assertEquals(2, d.vurgular().size)
            assertEquals(1, d.tumYerImleriniSil())
            assertEquals(2, d.tumVurgulariSil())
            assertTrue(d.vurgular().isEmpty() && d.yerImleri().isEmpty())
            // Ayarlar dokunulmadan kalır.
            assertEquals("auto", OkuyucuVerisi(v).ayarlar()["theme"])
        }
    }

    @Test fun kitapYoksaKayitYineGorunur() {
        vt().use { v ->
            OkuyucuVerisi(v).yaz("""{"marks":[{"id":5,"bk":"silinmis","n":3,"ts":5}]}""")
            val y = Defter(v).yerImleri().single()
            assertNull(y.kitapAdi)
            assertNull(y.bolum)
        }
    }
}
