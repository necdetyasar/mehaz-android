package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.designsystem.MehazTokens

class KutuphaneListesiTest {
    private fun k(
        id: String, baslik: String, muellif: String? = null, dal: String? = null, eklenme: Long = 0,
        konum: Int? = null, zaman: Long? = null,
    ) = KitapKaydi(
        id = id, baslik = baslik, arapcaBaslik = null, muellif = muellif, dil = "tr", birim = null, dal = dal, cilt = null,
        sayfaSayisi = 10, ilkSayfa = 1, sonSayfa = 10, eklenme = eklenme, konum = konum, konumSirasi = konum?.minus(1), konumZamani = zaman,
    )

    // Uydurma kitaplar (gerçek eser adı değil).
    private val e = listOf(
        k("a", "İbadet Notları", "Ali Rıza", "cat-04-07", eklenme = 3),
        k("b", "Ahlak Risalesi", "Ömer Ziya", "cat-08-02", eklenme = 1, konum = 4, zaman = 100),
        k("c", "Dalsız Kitap", null, null, eklenme = 2, konum = 9, zaman = 200),
        k("d", "Fıkıh Özeti", "Bekir", "cat-04", eklenme = 4),
    )

    @Test
    fun citationLeavesOutWhatIsUnknown() {
        assertEquals("Ali Rıza, İbadet Notları, 2. cilt, 1. baskı", KutuphaneListesi.kunye(e[0].copy(cilt = "2. cilt", baski = "1. baskı")))
        assertEquals("Dalsız Kitap", KutuphaneListesi.kunye(e[2].copy(baski = " ")))
    }

    @Test
    fun searchIsTurkishCaseInsensitiveOnTitleAndAuthor() {
        assertEquals(listOf("a"), KutuphaneListesi.ara(e, "İBADET").map { it.id })
        assertEquals(listOf("a"), KutuphaneListesi.ara(e, "ali rıza").map { it.id })
        assertEquals(e, KutuphaneListesi.ara(e, "  "))
    }

    @Test
    fun branchFilter() {
        assertEquals(e, KutuphaneListesi.dalaGore(e, emptySet()))
        assertEquals(listOf("b"), KutuphaneListesi.dalaGore(e, setOf("cat-08-02")).map { it.id })
        // Yalnız ana dalı seçili kitap, o dalın tamamı seçilince görünür; dalsız kitap süzmede görünmez.
        assertEquals(listOf("a"), KutuphaneListesi.dalaGore(e, setOf("cat-04-07")).map { it.id })
        val fikihTamami = IlimDallari.byId("cat-04").children.map { it.id }.toSet()
        assertEquals(listOf("a", "d"), KutuphaneListesi.dalaGore(e, fikihTamami).map { it.id })
    }

    @Test
    fun sorting() {
        assertEquals(listOf("b", "c", "a", "d"), KutuphaneListesi.sirala(e, KutuphaneSirasi.EKLENME).map { it.id })
        assertEquals("Ahlak Risalesi", KutuphaneListesi.sirala(e, KutuphaneSirasi.AD).first().baslik)
        // Müellifi olmayan sona.
        assertEquals(listOf("a", "d", "b", "c"), KutuphaneListesi.sirala(e, KutuphaneSirasi.MUELLIF).map { it.id })
    }

    @Test
    fun shelvesFollowTaxonomyOrderWithUnassignedLast() {
        val r = KutuphaneListesi.raflar(e)
        assertEquals(listOf("cat-04", "cat-08", KutuphaneListesi.DALSIZ_ID), r.map { it.id })
        assertEquals(listOf("a", "d"), r[0].kitaplar.map { it.id })
        assertEquals(KutuphaneListesi.DALSIZ, r.last().baslik)
    }

    @Test
    fun coverColorFollowsMainBranch() {
        assertEquals(MehazTokens.Cover.categoryColors["cat-04"], KutuphaneListesi.kapakRengi(e[0]))
        assertEquals(MehazTokens.Cover.categoryColors["cat-04"], KutuphaneListesi.kapakRengi(e[3]))
        assertEquals(MehazTokens.Cover.categoryColors["cat-12"], KutuphaneListesi.kapakRengi(e[2]))
        // Dal değişince renk değişir.
        assertEquals(MehazTokens.Cover.categoryColors["cat-02"], KutuphaneListesi.kapakRengi(e[0].copy(dal = "cat-02-01")))
        assertEquals("Fıkıh · İlmihal", KutuphaneListesi.dalAdi(e[0]))
        assertEquals("Fıkıh", KutuphaneListesi.dalAdi(e[3]))
        assertEquals(KutuphaneListesi.DALSIZ, KutuphaneListesi.dalAdi(e[2]))
    }

    @Test
    fun continueCardIsMostRecentlyRead() {
        assertEquals("c", KutuphaneListesi.devam(e)?.id)
        assertNull(KutuphaneListesi.devam(e.map { it.copy(konum = null, konumZamani = null) }))
    }

    @Test
    fun readerCoverHueFollowsBranch() {
        assertNull(KutuphaneListesi.okuyucuTonu(null))
        assertEquals(352, KutuphaneListesi.okuyucuTonu("cat-04-02")) // #652E35 Fıkıh
        assertEquals(KutuphaneListesi.okuyucuTonu("cat-04"), KutuphaneListesi.okuyucuTonu("cat-04-07"))
        assertEquals(212, KutuphaneListesi.okuyucuTonu("cat-03")) // #213B59 Hadis
    }

    @Test
    fun arabicDetection() {
        assertEquals(true, KutuphaneListesi.arapcaMi("المجموع شرح المهذب"))
        assertEquals(false, KutuphaneListesi.arapcaMi("el-Mecmû'"))
    }
}
