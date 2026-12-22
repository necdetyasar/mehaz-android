package tr.mehaz.app.hatirlatma

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class DenemeKaydiTest {
    private val b = ZoneId.of("Europe/Istanbul")
    private fun an(gun: Int, saat: Int, dk: Int = 0) = ZonedDateTime.of(2026, 12, gun, saat, dk, 0, 0, b).toInstant().toEpochMilli()

    @Test fun anlarSiraliVeYarinSabahiKapsar() {
        val l = DenemeKaydi.anlar(an(23, 12), true, b)
        assertEquals(listOf(an(23, 12, 10), an(23, 13), an(23, 15), an(24, 8, 30)), l.map { it.plan })
        assertEquals(listOf(0, 1, 2, 3), l.map { it.no })
    }

    @Test fun sessizSaatSiniri() {
        assertFalse(DenemeKaydi.sessizMi(an(23, 21, 59), b))
        assertTrue(DenemeKaydi.sessizMi(an(23, 22), b))
        assertTrue(DenemeKaydi.sessizMi(an(23, 6, 59), b))
        assertFalse(DenemeKaydi.sessizMi(an(23, 7), b))
    }

    @Test fun ikiAlarmTekBildirimEskiAlarmHicbirSey() {
        val p = an(23, 12, 10)
        val l0 = listOf(DenemeAni(0, p, tamKuruldu = true))
        assertEquals(l0 to false, DenemeKaydi.vardi(l0, 0, p - 1, AlarmTuru.TAM, p, b))
        val (l1, g1) = DenemeKaydi.vardi(l0, 0, p, AlarmTuru.TAM, p + 1000, b)
        assertTrue(g1)
        assertFalse(DenemeKaydi.vardi(l1, 0, p, AlarmTuru.TAM, p + 2000, b).second)
        val (l2, g2) = DenemeKaydi.vardi(l1, 0, p, AlarmTuru.ESNEK, p + 9 * 60_000, b)
        assertFalse(g2)
        assertEquals("İzinsiz: 9 dk geç · Tam vakit: vaktinde", DenemeKaydi.sonuc(l2[0], p + 9 * 60_000))
        assertFalse(DenemeKaydi.sorunVar(l2, p + 9 * 60_000))
        assertTrue(DenemeKaydi.bittiMi(l2, p))
        // Gece varan alarm bildirim göstermez.
        val gece = listOf(DenemeAni(0, an(23, 23)))
        val (l3, g3) = DenemeKaydi.vardi(gece, 0, an(23, 23), AlarmTuru.ESNEK, an(23, 23), b)
        assertFalse(g3)
        assertTrue(l3[0].sessiz)
    }

    @Test fun gelmeyenSorunSayilirErtelemeEklenir() {
        val p = an(23, 12)
        val l = listOf(DenemeAni(0, p))
        assertEquals("İzinsiz: sırada", DenemeKaydi.sonuc(l[0], p - 1))
        assertEquals("İzinsiz: bekleniyor", DenemeKaydi.sonuc(l[0], p + 1))
        assertFalse(DenemeKaydi.sorunVar(l, p + DenemeKaydi.PAY))
        assertTrue(DenemeKaydi.sorunVar(l, p + DenemeKaydi.PAY + 1))
        assertEquals("İzinsiz: gelmedi", DenemeKaydi.sonuc(l[0], p + DenemeKaydi.PAY + 1))
        val (l2, yeni) = DenemeKaydi.ertele(l, 0, p, false)
        assertEquals(DenemeAni(1, an(23, 12, 10)), yeni)
        assertEquals("Ertelendi", l2[0].dugme)
        assertEquals(l2, DenemeKaydi.oku(DenemeKaydi.yaz(l2)))
        val dolu = listOf(DenemeAni(3, p, p + 5, true, p + 1, false, true, "Ertelendi"))
        assertEquals(dolu, DenemeKaydi.oku(DenemeKaydi.yaz(dolu)))
        assertEquals(emptyList<DenemeAni>(), DenemeKaydi.oku("bozuk"))
    }
}
