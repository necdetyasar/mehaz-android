package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.Pasaj
import tr.mehaz.app.core.database.kitap.KitapKaydi

/** Görev 3.2: ana dal → eser kartı düzeni, ilk üç / devamı, kapsam, geçmiş. Kitaplar uydurmadır. */
class SonucDuzeniTest {
    private fun k(id: String, baslik: String, dal: String?) = KitapKaydi(
        id = id, baslik = baslik, arapcaBaslik = null, muellif = null, dil = "tr", birim = null, dal = dal, cilt = null,
        sayfaSayisi = 100, ilkSayfa = 1, sonSayfa = 100, eklenme = 0, konum = null, konumSirasi = null, konumZamani = null,
    )

    private val kitaplar = listOf(
        k("safii1", "Şafiî Eseri", "cat-04-02"),
        k("safii2", "Başka Şafiî", "cat-04-02"),
        k("hanefi", "Hanefî Eseri", "cat-04-01"),
        k("fikih", "Genel Fıkıh", "cat-04"),
        k("meal", "Meal", "cat-01-02"),
        k("dalsiz", "Dalsız", null),
        k("sonucsuz", "Sonuçsuz", "cat-08-01"),
    )

    private fun s(id: String, n: Int) = LafizArama.KitapSayisi(id, n)

    private val sayilar = listOf(s("safii1", 5), s("safii2", 40), s("hanefi", 2), s("fikih", 1), s("meal", 3), s("dalsiz", 7))

    @Test
    fun anaDalTaksonomiSirasindaKuranOnceDalsizSonda() {
        val g = SonucDuzeni.grupla(kitaplar, sayilar)
        assertEquals(listOf("cat-01", "cat-04", KutuphaneListesi.DALSIZ_ID), g.map { it.id })
        assertEquals(KutuphaneListesi.DALSIZ, g.last().baslik)
    }

    @Test
    fun eserlerCoktanAzaSorDaIlgiSirasiyla() {
        val fikih = SonucDuzeni.grupla(kitaplar, sayilar).first { it.id == "cat-04" }
        assertEquals(listOf("safii2", "safii1", "hanefi", "fikih"), fikih.eserler.map { it.kitap.id })
        assertEquals(48, fikih.toplam)
        assertEquals(listOf("safii1", "safii2", "hanefi", "fikih"), SonucDuzeni.grupla(kitaplar, sayilar, sirali = true).first { it.id == "cat-04" }.eserler.map { it.kitap.id })
    }

    @Test
    fun ayniEserinArapcasiVeTurkcesiPesPese() {
        val g = SonucDuzeni.grupla(kitaplar.map { if (it.id == "hanefi") it.copy(dil = "ar") else it }, sayilar, ayniEser = mapOf("hanefi" to "x", "safii2" to "x"))
        assertEquals(listOf("hanefi", "safii2", "safii1", "fikih"), g.first { it.id == "cat-04" }.eserler.map { it.kitap.id })
    }

    @Test
    fun kuranVeMealHerZamanUstte() {
        val l = listOf(k("tecvid", "Tecvid", "cat-01-04"), k("genel", "Genel", "cat-01"), k("meal", "Meal", "cat-01-02"), k("mushaf", "Mushaf", "cat-01-01"), k("tefsir", "Tefsir", "cat-02-01"))
        val g = SonucDuzeni.grupla(l, listOf(s("tefsir", 90), s("tecvid", 50), s("genel", 40), s("meal", 3), s("mushaf", 1)), sirali = true)
        assertEquals(listOf("mushaf", "meal", "tecvid", "genel", "tefsir"), g.flatMap { it.eserler }.map { it.kitap.id })
    }

    @Test
    fun herEserBirKezSonucuOlmayanGorunmez() {
        val g = SonucDuzeni.grupla(kitaplar, sayilar + s("yok", 3) + s("sonucsuz", 0))
        val eserler = g.flatMap { it.eserler }.map { it.kitap.id }
        assertEquals(sayilar.map { it.kitap }.toSet(), eserler.toSet())
        assertEquals(eserler.size, eserler.toSet().size)
    }

    private fun bulgu(kitap: String, sira: Int) = LafizArama.Bulgu(kitap, sira, sira + 1, null, Pasaj("metin", emptyList(), false, false, 1))

    @Test
    fun satirlarIlkUcVeDevami() {
        val g = SonucDuzeni.grupla(kitaplar, listOf(s("safii1", 5), s("safii2", 2)))
        val satirlar = SonucDuzeni.satirlar(
            g,
            mapOf("safii1" to (0..2).map { bulgu("safii1", it) }, "safii2" to (0..1).map { bulgu("safii2", it) }),
            yukleniyor = setOf("safii1"),
        )
        assertEquals(
            // Her eser kendi kartında.
            listOf("a:cat-04", "e:safii1", "p:safii1:0", "p:safii1:1", "p:safii1:2", "d:safii1", "s:safii1", "e:safii2", "p:safii2:0", "p:safii2:1", "s:safii2"),
            satirlar.map { it.anahtar },
        )
        // Tek kitapta da dal başlığı görünür (K103).
        assertEquals("a:cat-04", SonucDuzeni.satirlar(SonucDuzeni.grupla(kitaplar, listOf(s("safii1", 5))), emptyMap(), emptySet()).first().anahtar)
        val d = satirlar.filterIsInstance<SonucDuzeni.Satir.Devami>().single()
        assertEquals(2, d.kalan)
        assertTrue(d.yukleniyor)
        // Anahtarlar tekrarsız (LazyColumn şartı).
        assertEquals(satirlar.size, satirlar.map { it.anahtar }.toSet().size)
    }

    @Test
    fun kapsamKitapVeDalSecimi() {
        assertNull(SonucDuzeni.kapsam(kitaplar, emptySet(), emptySet()))
        assertNull(SonucDuzeni.kapsam(kitaplar, kitaplar.map { it.id }.toSet(), emptySet()))
        assertEquals(listOf("meal"), SonucDuzeni.kapsam(kitaplar, setOf("meal"), emptySet())!!.map { it.id })
        assertEquals(listOf("safii1", "safii2"), SonucDuzeni.kapsam(kitaplar, emptySet(), setOf("cat-04-02"))!!.map { it.id })
        assertEquals(emptyList<String>(), SonucDuzeni.kapsam(kitaplar, setOf("meal"), setOf("cat-04-02"))!!.map { it.id })
    }
}
