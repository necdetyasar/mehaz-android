package tr.mehaz.app.core.database.arama

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import java.io.File

class KelimeAramaTest {
    @get:Rule val klasor = TemporaryFolder()
    private lateinit var vt: Veritabani
    private val iki = setOf("tr", "ar")

    @Before fun ac() { vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")) }
    @After fun kapat() = vt.close()

    private fun kitap(id: String, vararg sayfalar: List<Pair<String, String>>) {
        vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,'tr','00',1)", id, id)
        sayfalar.forEachIndexed { i, b ->
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks,searchable) VALUES(?,?,?,?,1)", id, i, i + 1, MiniJson.yaz(b.map { listOf(it.first, it.second) }))
        }
    }
    private fun p(m: String) = listOf("p" to m)
    private fun ara(vararg m: String, kitaplar: List<String>? = null, diller: Set<String> = iki, baslikta: Boolean = false) =
        KelimeArama(vt).ara(m.toList(), diller, kitaplar, 10, baslikta).map { it.bulgu.kitap to it.bulgu.sayfaNo }

    @Test fun kokler() {
        assertEquals(KabaKok.kok("صلاه"), KabaKok.kok("الصلاه"))
        assertEquals(KabaKok.kok("كتاب"), KabaKok.kok("والكتاب"))
        assertEquals("namaz", KabaKok.kok("namazlarini"))
        assertEquals("su", KabaKok.kok("su"))
    }

    @Test fun ekliVeArapcaKelimeBulunur() {
        kitap("a", p("Namazını kılan kimse"), p("Oruçla ilgili bahis"), p("باب الصَّلاةِ والوضوء"))
        AramaDizini(vt).calis()
        assertEquals(listOf("a" to 1), ara("namaz nedir"))
        assertEquals(setOf("a" to 1, "a" to 3), ara("namaz nedir", "ما هي صلاة").toSet())
        assertEquals(listOf("a" to 1), ara("namaz", "صلاة", diller = setOf("tr")))
        assertTrue(ara("nedir").isEmpty())
        assertTrue(ara("uçak").isEmpty())
    }

    @Test fun kapsamArsivVeUzunSayfadaDogruPencere() {
        val dolgu = List(150) { "kelime$it" }.joinToString(" ")
        kitap("a", p("$dolgu burada zekât geçer"))
        kitap("b", p("zekât"))
        AramaDizini(vt).calis()
        val y = KelimeArama(vt).ara(listOf("zekât"), iki, listOf("a"), 5).single()
        assertTrue(y.metin.endsWith("zekât geçer"))
        vt.calistir("UPDATE book SET archived_at=1 WHERE id='b'")
        assertEquals(listOf("a" to 1), ara("zekât"))
        assertTrue(ara("zekât", kitaplar = emptyList()).isEmpty())
    }

    @Test fun baslikVeKullaniciBasligi() {
        kitap("a", listOf("h2" to "حضرت صديقك صلاتى", "p" to "اللهم صل على محمد"), p("صديق lafzı metinde"), p("başka"))
        AramaDizini(vt).calis()
        assertEquals(listOf("a" to 1), ara("الصديق", baslikta = true))
        vt.calistir("INSERT INTO toc_user(id,book_id,page_no,title,created_at) VALUES('t','a',3,'Salavat bölümü',1)")
        assertTrue(AramaDizini(vt).kokBekleyen())
        AramaDizini(vt).calis()
        assertEquals(listOf("a" to 3), ara("salavat", baslikta = true))
        vt.calistir("DELETE FROM toc_user")
        AramaDizini(vt).calis()
        assertTrue(ara("salavat", baslikta = true).isEmpty())
    }

    @Test fun sayfaDegisinceVeSilininceKokYenilenir() {
        kitap("a", p("oruç"), p("zekât"))
        AramaDizini(vt).calis()
        assertFalse(AramaDizini(vt).kokBekleyen())
        vt.calistir("UPDATE page SET blocks=? WHERE no=1", MiniJson.yaz(listOf(listOf("p", "hac"))))
        AramaDizini(vt).calis()
        assertTrue(ara("oruç").isEmpty())
        assertEquals(listOf("a" to 1), ara("hac"))
        vt.calistir("DELETE FROM book")
        assertEquals(0, vt.tek("SELECT count(*) FROM page_word") { it.int(0) })
        // Dizin baştan kurulunca kökler de kurulur.
        kitap("b", p("kurban"))
        AramaDizini(vt).calis()
        AramaDizini(vt).yenidenKur()
        assertTrue(ara("kurban").isEmpty())
        AramaDizini(vt).calis()
        assertEquals(listOf("b" to 1), ara("kurban"))
    }
}
