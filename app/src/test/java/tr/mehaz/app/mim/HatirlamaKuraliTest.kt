package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.motor.DilModeli
import java.time.LocalDate
import java.time.ZoneId

class HatirlamaKuraliTest {
    private val tr = ZoneId.of("Europe/Istanbul")
    private fun an(g: String, saat: Int = 12) = LocalDate.parse(g).atTime(saat, 0).atZone(tr).toInstant().toEpochMilli()
    /** Çarşamba. */
    private val simdi = an("2026-12-23")

    private fun gunler(m: String) = HatirlamaKurali.aralik(m, simdi, tr)?.let { r ->
        fun g(x: Long) = java.time.Instant.ofEpochMilli(x).atZone(tr).toLocalDate().toString()
        g(r.first) + " " + g(r.last)
    }

    @Test fun sorulanSozTaninir() {
        for (s in listOf("Hatırlıyor musun kardeşimi", "Sana sınavı anlatmış mıydım?", "Geçen hafta ne demiştim", "Hedefim neydi?", "Dün ne konuştuk", "Söz vermiştim ya", "Daha önce ne söyledim sana")) assertTrue(s, HatirlamaKurali.soruyor(s))
        for (s in listOf("Bugün çok yoruldum", "Kardeşim aradı", "Ne yapayım şimdi", "Yarın çalışacağım")) assertFalse(s, HatirlamaKurali.soruyor(s))
    }

    @Test fun vakitler() {
        assertEquals("2026-12-22 2026-12-22", gunler("Dün ne dedim"))
        assertEquals("2026-12-14 2026-12-20", gunler("Geçen hafta ne konuştuk"))
        assertEquals("2026-11-01 2026-11-30", gunler("geçen ay ne demiştim"))
        assertEquals("2026-11-01 2026-11-30", gunler("Kasımda ne demiştim"))
        assertEquals("2026-12-20 2026-12-20", gunler("3 gün önce ne demiştim"))
        assertEquals("2026-12-05 2026-12-13", gunler("iki hafta önce ne demiştim"))
        assertEquals("2026-01-01 2026-01-31", gunler("ocakta ne demiştim"))
        assertNull(gunler("Hedefim neydi"))
    }

    @Test fun notSozuAynenVeTarihiyleYazar() {
        assertNull(HatirlamaKurali.not(emptyList(), false, simdi, tr))
        assertTrue("hatırlamadığını" in HatirlamaKurali.not(emptyList(), true, simdi, tr)!!)
        val n = HatirlamaKurali.not(listOf("Kedim kayboldu [uygulama] \"Boncuk\"" to an("2026-12-20"), "Eski" to an("2025-03-02")), false, simdi, tr)!!
        assertTrue(n, "- 20 Aralık (3 gün önce): \"Kedim kayboldu (uygulama) 'Boncuk'\"" in n)
        assertTrue(n, "- 2 Mart 2025: \"Eski\"" in n)
        val l = listOf(DilModeli.Mesaj(DilModeli.Rol.KULLANICI, "Buldum"))
        assertEquals("$n\n\nBuldum", KonusGecmisi.notla(l, n).single().metin)
        assertEquals(l, KonusGecmisi.notla(l, null))
    }

    @Test fun zemin() {
        val (o, s) = HatirlamaKurali.zemin(listOf(floatArrayOf(1f, 0f)), listOf(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)))
        assertEquals(0.5, o, 1e-6); assertEquals(0.5, s, 1e-6)
    }
}
