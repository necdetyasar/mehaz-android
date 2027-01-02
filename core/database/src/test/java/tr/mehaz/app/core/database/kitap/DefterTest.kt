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
        OkuyucuVerisi(v).yaz(okuyucuKaydi, "kitap1")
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

    @Test fun etiketVerilirDegisirVeKayitlaSilinir() {
        vt().use { v ->
            hazirla(v)
            val d = Defter(v)
            assertTrue(d.etiketle(Defter.Tur.VURGU, "h1796975721558", listOf(" #Işık ", "ışık", "", "vaaz  notu"), 5))
            assertEquals(listOf("Işık", "vaaz notu"), d.notlar().single().etiketler)
            // Başka kayıtta aynı etiket ilk yazılışıyla geçer.
            assertTrue(d.etiketle(Defter.Tur.YER_IMI, "1796975725020", listOf("IŞIK"), 6))
            assertEquals(listOf("Işık"), d.yerImleri().single().etiketler)
            // Çıkarılan gider, kalan sırasını korur.
            assertTrue(d.etiketle(Defter.Tur.VURGU, "h1796975721558", listOf("namaz", "vaaz notu"), 7))
            assertEquals(listOf("vaaz notu", "namaz"), d.notlar().single().etiketler)
            assertFalse(d.etiketle(Defter.Tur.PASAJ, "yok", listOf("a")))
            // Okuyucu aynı vurguyu yeniden kaydederse etiketi durur; kayıt silinince gider.
            OkuyucuVerisi(v).yaz(okuyucuKaydi.replace("not deneme", "yeni not"), "kitap1")
            assertEquals(listOf("vaaz notu", "namaz"), d.notlar().single().etiketler)
            d.notSil("h1796975721558")
            assertEquals(2, d.vurgular().first { it.id == "h1796975721558" }.etiketler.size)
            d.tumVurgulariSil(); d.yerImiSil("1796975725020")
            assertEquals(0, v.tek("SELECT count(*) FROM tag") { it.int(0) })
        }
    }

    @Test fun pasajlarTopluKaydedilirVeGeriAlinir() {
        vt().use { v ->
            hazirla(v)
            val d = Defter(v)
            fun p(s: Int, a: String) = Defter.YeniPasaj("kitap1", s, a, listOf(0..1), listOf("ab"))
            val eski = d.pasajKaydet("kitap1", 1, "abc", listOf(0..1), listOf("ab"))!!
            val yeni = d.pasajlariKaydet(listOf(p(1, "abc"), p(1, "abd"), p(2, "abc"), p(2, "abc"), p(3, " "), p(1, "x").copy(kitapId = "yok")))
            assertEquals(2, yeni.size)
            assertEquals(3, d.pasajlar().size)
            assertEquals(2, d.pasajlariSil(yeni))
            assertEquals(eski, d.pasajlar().single().id)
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
            OkuyucuVerisi(v).yaz("""{"marks":[{"id":5,"bk":"silinmis","n":3,"ts":5}]}""", "silinmis")
            val y = Defter(v).yerImleri().single()
            assertNull(y.kitapAdi)
            assertNull(y.bolum)
        }
    }

    private fun sayfalar(v: Veritabani) {
        v.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('kitap1',0,1,'[]'),('kitap1',1,2,'[]')")
    }

    @Test fun konumBelirsizSayfaYokVeyaMetinDegisti() {
        vt().use { v ->
            hazirla(v)
            sayfalar(v)
            val d = Defter(v)
            assertTrue(d.vurgular().none { it.konumBelirsiz })
            assertFalse(d.yerImleri().single().konumBelirsiz)
            // Kitabın metni değişti: vurgular belirsiz, yer imi (yalnız sayfa) değil.
            v.calistir("UPDATE book SET text_revision=2 WHERE id='kitap1'")
            assertTrue(d.vurgular().all { it.konumBelirsiz })
            assertFalse(d.yerImleri().single().konumBelirsiz)
            // Sayfa yok: yer imi de belirsiz; kayıtlar silinmez.
            v.calistir("DELETE FROM page WHERE no=2")
            assertTrue(d.yerImleri().single().konumBelirsiz)
            assertEquals(2, d.vurgular().size)
            // Kitap kütüphaneden kalktıysa "belirsiz" değil, "kütüphanede yok" (kitap adı boş).
            v.calistir("DELETE FROM book")
            assertTrue(d.vurgular().none { it.konumBelirsiz } && d.vurgular().all { it.kitapAdi == null })
        }
    }

    @Test fun pasajKaydetGosterSil() {
        vt().use { v ->
            hazirla(v)
            sayfalar(v)
            val d = Defter(v)
            val id = d.pasajKaydet("kitap1", 2, "… namaz kılınır …", listOf(2..6), listOf("namaz"), zaman = 10)
            assertTrue(id != null && id.startsWith("p"))
            // Aynı pasaj ikinci kez: kopya yok, aynı kimlik.
            assertEquals(id, d.pasajKaydet("kitap1", 2, "… namaz kılınır …", listOf(2..6), listOf("namaz"), zaman = 20))
            val p = d.pasajlar().single()
            assertEquals(Defter.Tur.PASAJ, p.tur)
            assertEquals("Deneme Kitabı", p.kitapAdi)
            assertEquals("Birinci Bölüm", p.bolum)
            assertEquals(2, p.sayfa)
            assertEquals(listOf(2..6), p.isaretler)
            assertEquals(listOf("namaz"), p.terimler)
            assertEquals(10L, p.zaman)
            assertFalse(p.konumBelirsiz)
            v.calistir("UPDATE book SET text_revision=3")
            assertTrue(d.pasajlar().single().konumBelirsiz)
            assertTrue(d.pasajSil(id!!))
            assertFalse(d.pasajSil(id))
            assertTrue(d.pasajlar().isEmpty())
        }
    }

    @Test fun pasajGecersizseYazilmaz() {
        vt().use { v ->
            hazirla(v)
            val d = Defter(v)
            assertNull(d.pasajKaydet("yok", 1, "metin", emptyList(), listOf("met"))) // kitap yok
            assertNull(d.pasajKaydet("kitap1", 1, " ", emptyList(), listOf("met")))
            assertNull(d.pasajKaydet("kitap1", 1, "x".repeat(2001), emptyList(), listOf("met")))
            assertNull(d.pasajKaydet("kitap1", 1, "metin", emptyList(), listOf("<script>", "a\nb", ""))) // terim yok
            // Taşan veya ters işaret atılır; geçersiz terim atılır.
            val id = d.pasajKaydet("kitap1", 1, "metin", listOf(0..2, 3..9, 4..1), listOf("met", "a\"b"))
            val p = d.pasajlar().single { it.id == id }
            assertEquals(listOf(0..2), p.isaretler)
            assertEquals(listOf("met"), p.terimler)
            assertEquals(listOf(0..2), Defter.isaretleriOku("0-3,x-2,5-4,1-99,-1-2", 5))
            assertEquals(2, d.tumPasajlariSil() + 1)
        }
    }

    @Test fun pasajKitapSilinseDeKalir() {
        vt().use { v ->
            hazirla(v)
            val d = Defter(v)
            d.pasajKaydet("kitap1", 1, "metin", emptyList(), listOf("met"))
            v.calistir("DELETE FROM book")
            val p = d.pasajlar().single()
            assertNull(p.kitapAdi)
            assertFalse(p.konumBelirsiz)
        }
    }

    /** 3.0.3: bölüm adında kullanıcının eklediği başlık geçerlidir, gizlediği başlık geçmez. */
    @Test fun bolumAdiKullaniciBasliginiKullanir() {
        KutuphaneSemasi.ac(File(klasor.root, "baslik.db"), File(klasor.root, "y")).use { v ->
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k','K','tr','00',1)")
            for (i in 1..9) v.calistir("INSERT INTO page(book_id,idx,no,blocks) VALUES('k',?,?,'[]')", i - 1, i)
            v.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('k',0,1,'Birinci',1),('k',1,1,'Yanlış',5)")
            v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b','k',6,1)")
            val a = tr.mehaz.app.core.database.arama.LafizArama(v)
            assertEquals("Yanlış", Defter(v).yerImleri().single().bolum)
            KullaniciBasliklari(v).gizle("k", 5, "Yanlış")
            assertEquals("Birinci", Defter(v).yerImleri().single().bolum)
            assertEquals("Birinci", a.bolum("k", 6))
            KullaniciBasliklari(v).ekle("k", 3, "Benim başlığım")
            assertEquals("Benim başlığım", Defter(v).yerImleri().single().bolum)
            assertEquals("Benim başlığım", a.bolum("k", 6))
            assertEquals("Birinci", a.bolum("k", 2))
        }
    }
}
