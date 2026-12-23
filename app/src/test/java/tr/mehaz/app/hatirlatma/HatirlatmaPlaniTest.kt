package tr.mehaz.app.hatirlatma

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class HatirlatmaPlaniTest {
    private val b = ZoneId.of("Europe/Istanbul")
    private fun z(gun: Int, saat: Int, dk: Int = 0) = ZonedDateTime.of(2026, 12, gun, saat, dk, 0, 0, b)
    private fun an(gun: Int, saat: Int, dk: Int = 0) = z(gun, saat, dk).toInstant().toEpochMilli()
    private fun gun(g: Int) = z(g, 0).toLocalDate().toEpochDay()
    private val acik = HatirlatmaAyari(acik = true)

    @Test fun kapaliBaslarSiradakiSaatiBulur() {
        assertNull(HatirlatmaPlani.sonraki(an(23, 6), HatirlatmaAyari(), null, b))
        assertEquals(an(23, 8, 30), HatirlatmaPlani.sonraki(an(23, 6), acik, null, b))
        assertEquals(an(23, 17), HatirlatmaPlani.sonraki(an(23, 8, 30), acik, null, b))
        assertEquals(an(24, 8, 30), HatirlatmaPlani.sonraki(an(23, 17), acik, null, b))
        // "Tamamlandı" denen gün susar.
        assertEquals(an(24, 8, 30), HatirlatmaPlani.sonraki(an(23, 9), acik, gun(23), b))
        // Sessiz saatteki saat atlanır; hepsi sessizse alarm yok.
        assertNull(HatirlatmaPlani.sonraki(an(23, 9), acik.copy(saatler = listOf(23 * 60)), null, b))
    }

    @Test fun hangiAlarmGosterilir() {
        val p = an(23, 17)
        fun g(simdi: Long = p, kurulu: Long? = p, a: HatirlatmaAyari = acik, sus: Long? = null, kalan: Int = 2) = HatirlatmaPlani.goster(p, kurulu, simdi, a, sus, kalan, b)
        assertTrue(g())
        assertTrue(g(simdi = an(23, 18, 40)))
        assertFalse(g(kurulu = p + 1))
        assertFalse(g(kalan = 0))
        assertFalse(g(sus = gun(23)))
        assertFalse(g(simdi = an(23, 22, 10)))
        assertFalse(g(simdi = an(24, 8)))
        assertFalse(g(a = acik.copy(acik = false)))
    }

    @Test fun erteleVeSaatKurallari() {
        assertEquals(an(23, 17, 30), HatirlatmaPlani.ertele(an(23, 17), acik, b))
        assertNull(HatirlatmaPlani.ertele(an(23, 21, 45), acik, b))
        assertNull(HatirlatmaPlani.engel(acik, 12 * 60))
        assertNotNull(HatirlatmaPlani.engel(acik, 8 * 60 + 45))
        assertNull(HatirlatmaPlani.engel(acik, 8 * 60 + 45, haric = 8 * 60 + 30))
        assertNotNull(HatirlatmaPlani.engel(acik, 23 * 60))
        assertNotNull(HatirlatmaPlani.engel(acik.copy(saatler = listOf(480, 720, 1020)), 900))
        assertFalse(HatirlatmaPlani.sessizMi(0, acik.copy(sessizBas = 0, sessizSon = 0)))
        assertEquals("08.30", HatirlatmaPlani.saat(510))
        assertEquals("Yarın hocaya ders var." to "20 dakikan var mı?", HatirlatmaPlani.metin(true, true, true, 20))
        assertEquals("Bugünün tekrarı duruyor.", HatirlatmaPlani.metin(false, true, true, 20).first)
    }

    /** 09.55'i 09.55'te seçen ertesi günü beklemez; eskiden duran saat ayar değişince yeniden çalmaz (3.3.3). */
    @Test fun secilenSaatSuAnsaHemenGelir() {
        val yeni = acik.copy(saatler = listOf(9 * 60 + 55, 17 * 60))
        val simdi = an(23, 9, 55) + 40_000
        assertEquals(an(23, 9, 55), HatirlatmaPlani.hemen(simdi, acik, yeni, b))
        assertEquals(an(23, 9, 55), HatirlatmaPlani.hemen(simdi, yeni.copy(acik = false), yeni, b))
        assertNull(HatirlatmaPlani.hemen(simdi, yeni, yeni.copy(sessizBas = 21 * 60), b))
        assertNull(HatirlatmaPlani.hemen(an(23, 9, 58), acik, yeni, b))
        assertNull(HatirlatmaPlani.hemen(an(23, 9, 54), acik, yeni, b))
        assertNull(HatirlatmaPlani.hemen(simdi, acik, yeni.copy(acik = false), b))
    }

    @Test fun siradakiYazisiNedeniSoyler() {
        fun y(simdi: Long, sus: Long? = null, bolum: Int = 2, kalan: Int = 1, a: HatirlatmaAyari = acik) = HatirlatmaPlani.siradaki(simdi, a, sus, bolum, kalan, b)
        assertEquals("Sıradaki: bugün 17.00", y(an(23, 10)))
        assertEquals("Sıradaki: yarın 08.30", y(an(23, 18)))
        assertEquals("Sıradaki: yarın 08.30", y(an(23, 10), sus = gun(23)))
        assertEquals("Bugünün işi bitti, bildirim gelmez", y(an(23, 10), kalan = 0))
        assertEquals("Defter boş, bildirim gelmez", y(an(23, 10), bolum = 0, kalan = 0))
        assertEquals("Saatler sessizde, bildirim gelmez", y(an(23, 10), a = acik.copy(saatler = listOf(23 * 60))))
    }
}
