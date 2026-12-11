package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecenekListesiTest {
    private val fikih = IlimDallari.byId("cat-04")
    private val hanefi = fikih.children.first { it.id == "cat-04-01" }

    @Test
    fun kapsamTekSecimDurumlari() {
        assertEquals(KapsamSecimi.Durum.Tum, KapsamSecimi.durum(emptySet()))
        assertEquals(KapsamSecimi.Durum.Ana(fikih), KapsamSecimi.durum(KapsamSecimi.anaDal(fikih)))
        assertEquals(KapsamSecimi.Durum.Alt(fikih, hanefi), KapsamSecimi.durum(KapsamSecimi.altDal(hanefi)))
        val eski = setOf("cat-04-01", "cat-02-01")
        assertEquals(KapsamSecimi.Durum.Karisik(eski), KapsamSecimi.durum(eski))
    }

    @Test
    fun anaDalSecimiBirAltDalliDaldaAnaSayilir() {
        // Tek alt dalı olan ana dal yok; yine de ana dal seçimi alt dal seçiminden önce tanınır.
        IlimDallari.all.forEach { d ->
            assertEquals(KapsamSecimi.Durum.Ana(d), KapsamSecimi.durum(KapsamSecimi.anaDal(d)))
        }
    }

    @Test
    fun kapsamOzeti() {
        assertEquals("Tüm kütüphane", KapsamSecimi.ozet(emptySet()))
        assertEquals("Fıkıh", KapsamSecimi.ozet(KapsamSecimi.anaDal(fikih)))
        assertEquals("Fıkıh › Hanefî", KapsamSecimi.ozet(KapsamSecimi.altDal(hanefi)))
        assertEquals(IlimDallari.ozet(setOf("cat-04-01", "cat-02-01")), KapsamSecimi.ozet(setOf("cat-04-01", "cat-02-01")))
    }

    @Test
    fun tekSecimDalaGoreSuzmeyleAyniAnlamda() {
        // Ana dal seçimi = bütün alt dallar: dalaGore ana dalı TAMAMI sayar.
        assertEquals(IlimDallari.Secim.TAMAMI, IlimDallari.secim(fikih, KapsamSecimi.anaDal(fikih)))
        assertEquals(IlimDallari.Secim.KISMEN, IlimDallari.secim(fikih, KapsamSecimi.altDal(hanefi)))
    }

    @Test
    fun dalAramasiHarfFarkiGozetmez() {
        val (analar, altlar) = KapsamSecimi.ara("fikih")
        assertEquals(listOf("cat-04"), analar.map { it.id })
        assertTrue(altlar.any { it.second.id == "cat-04-08" }) // Fıkıh Usulü
        val (_, hanefiler) = KapsamSecimi.ara("hanefi")
        assertEquals(listOf("cat-04-01"), hanefiler.map { it.second.id })
        val (tum, bos) = KapsamSecimi.ara("  ")
        assertEquals(IlimDallari.all, tum)
        assertTrue(bos.isEmpty())
    }

    @Test
    fun listeAramasi() {
        assertTrue(ListeArama.uyar("İbn Âbidîn", "ibn abidin"))
        assertTrue(ListeArama.uyar("Şerhu'l-Akâid", "serhul"))
        assertFalse(ListeArama.uyar("Buhârî", "müslim"))
        assertEquals(listOf("Buhârî"), ListeArama.suz(listOf("Buhârî", "Müslim"), "buhari") { it })
        assertEquals(2, ListeArama.suz(listOf("Buhârî", "Müslim"), "") { it }.size)
    }

    @Test
    fun gelecekSeceneklerEtiketli() {
        assertEquals(listOf("Hibrit", "Nakil"), GelecekSecenekler.aramaTurleri.map { it.ad })
        assertEquals(listOf("Tahkik", "Mütalaa", "Sohbet"), GelecekSecenekler.mimModlari.map { it.ad })
        (GelecekSecenekler.aramaTurleri + GelecekSecenekler.mimModlari).forEach { assertEquals("v2.0'da", it.etiket) }
        GelecekSecenekler.kaynakKalitesi.forEach { assertEquals("v3.0'da", it.etiket) }
        assertEquals("Bu seçenek v2.0 ile gelecek.", GelecekSecenekler.mesaj(GelecekSecenekler.V2))
        assertEquals("Bu seçenek sonraki sürümlerde gelecek.", GelecekSecenekler.mesaj(GelecekSecenekler.SONRA))
    }
}
