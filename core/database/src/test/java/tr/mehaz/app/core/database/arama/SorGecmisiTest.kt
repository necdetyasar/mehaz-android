package tr.mehaz.app.core.database.arama

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import java.io.File

class SorGecmisiTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun kur(is_: (Veritabani, SorGecmisi) -> Unit) = KutuphaneSemasi.ac(File(klasor.root, "l.db"), File(klasor.root, "y")).use { v ->
        for (k in listOf("a", "b")) {
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,?,?)", k, "Uydurma $k", "tr", "00", 1L)
            v.calistir("INSERT INTO page(book_id,idx,no,title,blocks) VALUES(?,?,?,?,?)", k, 0, 7, "Bölüm", """[["p","Baş tarafı. Uydurma \u0001sayfanın\u0002 ortası burada $k. Son tarafı."]]""")
        }
        is_(v, SorGecmisi(v))
    }
    private fun yer(kitap: String, cumleler: List<String> = listOf("Cevap cümlesi.")) =
        SorGecmisi.Yer(LafizArama.Bulgu(kitap, 0, 7, "Bölüm", Pasaj("Uydurma sayfanın ortası burada $kitap", listOf(0..6), true, true, 0)), listOf("uydurma"), cumleler)

    @Test fun cevapKitaptanGeriGelir() = kur { _, g ->
        g.yaz("Sabır nedir?", null, listOf(yer("a"), yer("b", emptyList())), 5)
        val c = g.oku("sabir nedir", null)!!
        assertEquals(5L, c.zaman)
        assertEquals(listOf("a", "b"), c.yerler.map { it.bulgu.kitap })
        assertEquals(yer("a").bulgu, c.yerler[0].bulgu)
        assertEquals(listOf("Cevap cümlesi."), c.yerler[0].cumleler)
        assertEquals(listOf("uydurma"), c.yerler[0].terimler)
        // Zıt soru ve başka kapsam ayrı sorudur.
        assertNull(g.oku("Sabır nedir değil", null))
        assertNull(g.oku("Sabır nedir?", listOf("a")))
    }

    @Test fun sayfasiDegisenYerGosterilmez() = kur { v, g ->
        g.yaz("Sabır nedir?", null, listOf(yer("a"), yer("b", emptyList())), 5)
        v.calistir("""UPDATE page SET blocks='[["p","Başka metin."]]' WHERE book_id='b'""")
        assertEquals(listOf("a"), g.oku("Sabır nedir?", null)!!.yerler.map { it.bulgu.kitap })
        v.calistir("UPDATE book SET archived_at=1 WHERE id='a'")
        assertNull(g.oku("Sabır nedir?", null))
    }

    @Test fun cevapsizSoruEskiCevabiSilmez() = kur { _, g ->
        g.yaz("Sabır nedir?", null, listOf(yer("a")), 5)
        g.yaz("Sabır nedir?", null, emptyList(), 6)
        assertEquals(5L, g.oku("Sabır nedir?", null)!!.zaman)
        g.yaz("İhlas nedir?", null, emptyList(), 7)
        assertNull(g.oku("İhlas nedir?", null))
        g.yaz("Sabır nedir?", listOf("a"), listOf(yer("a")), 8)
        assertEquals(listOf("Sabır nedir?", "İhlas nedir?"), g.liste().map { it.yazi })
        g.sil(g.liste()[0].anahtar)
        assertEquals(listOf("İhlas nedir?"), g.liste().map { it.yazi })
        g.hepsiniSil()
        assertEquals(0, g.liste().size)
    }

    @Test fun benzerlerOnceYazilaninDevami() {
        fun s(y: String) = SorGecmisi.Soru(SorGecmisi.anahtar(y), y, 0)
        val l = listOf(s("Zekât kimlere verilir?"), s("Namazı bozan şeyler nelerdir?"), s("Namaz kaç rekâttır?"))
        assertEquals(listOf("Namaz kaç rekâttır?", "Namazı bozan şeyler nelerdir?"), SorGecmisi.benzer(l, "namaz k", 3).map { it.yazi })
        assertEquals(2, SorGecmisi.benzer(l, "", 2).size)
        assertEquals(0, SorGecmisi.benzer(l, "hicret", 3).size)
    }
}
