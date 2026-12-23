package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.core.database.kitap.Defter

class DefterListesiTest {
    private fun k(id: String, kitap: String, sayfa: Int, zaman: Long, alinti: String = "", not: String = "", ad: String? = "Kitap $kitap") =
        Defter.Kayit(Defter.Tur.VURGU, id, kitap, ad, "Müellif", null, sayfa, null, 1, alinti, not, zaman)

    private val liste = listOf(
        k("a", "k1", 30, 100, alinti = "İLİM ehli"),
        k("b", "k2", 5, 300, not = "Delillere bak"),
        k("c", "k1", 2, 200),
        k("d", "silinmis", 1, 50, ad = null),
    )

    @Test fun aramaTurkceHarfDuyarsizVeKitapAdinda() {
        assertEquals(listOf("a"), DefterListesi.ara(liste, "ilim").map { it.id })
        assertEquals(listOf("b"), DefterListesi.ara(liste, "  delil ").map { it.id })
        assertEquals(listOf("a", "c"), DefterListesi.ara(liste, "kitap k1").map { it.id })
        assertEquals(listOf("d"), DefterListesi.ara(liste, "kütüphanede olmayan").map { it.id })
        assertEquals(4, DefterListesi.ara(liste, "").size)
    }

    @Test fun enYeniOnce() {
        assertEquals(listOf("b", "c", "a", "d"), DefterListesi.enYeni(liste).map { it.id })
    }

    @Test fun esereGoreSonKayitaGoreGrupIcindeSayfaSirasi() {
        val g = DefterListesi.esereGore(liste)
        assertEquals(listOf("k2", "k1", "silinmis"), g.map { it.first })
        assertEquals(listOf("c", "a"), g[1].second.map { it.id })
    }

    @Test fun altSatir() {
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val x = k("x", "k1", 12, 1796860800000L) // 2026-12-10T00:00Z
        assertEquals("s. 12 · 10 Ara 2026", DefterListesi.altSatir(x, eserAdiyla = false, zamanDilimi = utc))
        assertEquals("Kitap k1 · s. 12 · 10 Ara 2026", DefterListesi.altSatir(x, eserAdiyla = true, zamanDilimi = utc))
    }

    @Test fun pasajAlintisiEkrandakiyleAyniVeKayitliMi() {
        val p = tr.mehaz.app.core.database.arama.Pasaj("abdest alınır", listOf(0..5), basKesik = true, sonKesik = true, gecis = 1)
        val (metin, isaret) = DefterListesi.pasajAlintisi(p)
        assertEquals("… abdest alınır …", metin)
        assertEquals(listOf(2..7), isaret)
        assertEquals("abdest", metin.substring(2, 8))
        val tam = tr.mehaz.app.core.database.arama.Pasaj("abdest", listOf(0..5), basKesik = false, sonKesik = false, gecis = 1)
        assertEquals("abdest" to listOf(0..5), DefterListesi.pasajAlintisi(tam))
        val kayit = Defter.Kayit(Defter.Tur.PASAJ, "p1", "k1", "K", null, null, 3, null, 0, metin, "", 1)
        assertEquals("p1", DefterListesi.kayitliPasaj(listOf(kayit), "k1", 3, metin))
        assertEquals(null, DefterListesi.kayitliPasaj(listOf(kayit), "k1", 4, metin))
    }

    /** 3.5.0 (K92): arama bütün bölümlerde; notlu vurgu yalnız Notlar'da çıkar. */
    @Test fun heryerdeArama() {
        val im = k("i", "k1", 7, 10, alinti = "delil bahsi")
        val r = DefterListesi.heryerde(liste, listOf(im), emptyList(), "delil")
        assertEquals(listOf(DefterBolumu.NOTLAR to listOf("b"), DefterBolumu.YER_IMLERI to listOf("i")), r.map { (b, l) -> b to l.map { it.id } })
        assertEquals(listOf("a"), DefterListesi.heryerde(liste, listOf(im), emptyList(), "ilim").single().second.map { it.id })
        assertEquals(emptyList<Any>(), DefterListesi.heryerde(liste, listOf(im), emptyList(), "zzz"))
    }
}
