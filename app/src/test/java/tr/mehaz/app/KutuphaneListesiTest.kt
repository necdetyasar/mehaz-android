package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test

class KutuphaneListesiTest {
    private val e = OrnekVeri.eserler

    @Test
    fun searchIsTurkishCaseInsensitiveOnTitleAndAuthor() {
        assertEquals(listOf("e08"), KutuphaneListesi.ara(e, "İBADET").map { it.id })
        assertEquals(listOf("e02", "e10"), KutuphaneListesi.ara(e, "ali rıza").map { it.id })
        assertEquals(e, KutuphaneListesi.ara(e, "  "))
    }

    @Test
    fun branchFilter() {
        assertEquals(e, KutuphaneListesi.dalaGore(e, emptySet()))
        assertEquals(listOf("e11"), KutuphaneListesi.dalaGore(e, setOf("cat-08-02")).map { it.id })
        assertEquals(setOf("cat-08"), KutuphaneListesi.dalaGore(e, setOf("cat-08-01", "cat-08-02")).map { it.branchId }.toSet())
    }

    @Test
    fun sorting() {
        assertEquals("e04", KutuphaneListesi.sirala(e, KutuphaneSirasi.EKLENME).first().id)
        val byTitle = KutuphaneListesi.sirala(e, KutuphaneSirasi.AD).map { it.title }
        assertEquals("Ahlak Risâlesi", byTitle.first())
        val byAuthor = KutuphaneListesi.sirala(e, KutuphaneSirasi.MUELLIF).map { it.author }
        assertEquals("Abdullah Nâsıh", byAuthor.first())
    }
}
