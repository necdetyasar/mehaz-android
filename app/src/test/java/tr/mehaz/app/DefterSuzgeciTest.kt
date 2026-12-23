package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.kitap.Defter
import java.util.TimeZone

class DefterSuzgeciTest {
    private val gun = 24L * 3600 * 1000
    private val tz = TimeZone.getTimeZone("Europe/Istanbul")
    // 11.12.2026 15:00 İstanbul
    private val simdi = 1796990400000L

    private fun k(id: String, kitap: String, renk: Int, zaman: Long) =
        Defter.Kayit(Defter.Tur.VURGU, id, kitap, "K$kitap", null, null, 1, null, renk, "a", "", zaman)

    private val liste = listOf(
        k("1", "x", 1, simdi - 1000),          // bugün
        k("2", "x", 2, simdi - 3 * gun),       // 3 gün önce
        k("3", "y", 2, simdi - 20 * gun),      // 20 gün önce
        k("4", "y", 3, simdi - 400 * gun),     // 400 gün önce
    )

    private fun ids(s: DefterSuzgeci, renkVar: Boolean = true) = s.uygula(liste, renkVar, simdi, tz).map { it.id }

    @Test fun bos() {
        assertTrue(DefterSuzgeci().bos(true))
        assertEquals(listOf("1", "2", "3", "4"), ids(DefterSuzgeci()))
        assertFalse(DefterSuzgeci(renkler = setOf(1)).bos(true))
        assertTrue(DefterSuzgeci(renkler = setOf(1)).bos(false))
    }

    @Test fun eserRenkTarihBirlikte() {
        assertEquals(listOf("3", "4"), ids(DefterSuzgeci(eserler = setOf("y"))))
        assertEquals(listOf("2", "3"), ids(DefterSuzgeci(renkler = setOf(2))))
        assertEquals(listOf("3"), ids(DefterSuzgeci(eserler = setOf("y"), renkler = setOf(2))))
        // renk olmayan bölümde renk yok sayılır
        assertEquals(listOf("3", "4"), ids(DefterSuzgeci(eserler = setOf("y"), renkler = setOf(2)), renkVar = false))
    }

    @Test fun etiketSuzgeci() {
        val l = listOf(liste[0].copy(etiketler = listOf("Işık", "ders")), liste[1].copy(etiketler = listOf("IŞIK")), liste[2])
        fun s(vararg e: String) = DefterSuzgeci(etiketler = e.toSet()).uygula(l, false, simdi, tz).map { it.id }
        assertEquals(listOf("1", "2"), s("ışık"))
        assertEquals(listOf("1", "2"), s("ders", "ışık"))
        assertEquals(emptyList<String>(), s("yok"))
        assertFalse(DefterSuzgeci(etiketler = setOf("ders")).bos(false))
        assertEquals(listOf(Triple("ders", "ders", 1), Triple("ışık", "Işık", 2)), DefterListesi.etiketler(l))
        assertEquals(listOf("1"), DefterListesi.ara(l, "#ders").map { it.id })
    }

    @Test fun hazirAraliklar() {
        assertEquals(listOf("1"), ids(DefterSuzgeci(tarih = DefterTarihi.BUGUN)))
        assertEquals(listOf("1", "2"), ids(DefterSuzgeci(tarih = DefterTarihi.HAFTA)))
        assertEquals(listOf("1", "2", "3"), ids(DefterSuzgeci(tarih = DefterTarihi.AY)))
        assertEquals(listOf("1", "2", "3"), ids(DefterSuzgeci(tarih = DefterTarihi.YIL)))
    }

    @Test fun elleAralik() {
        val s = DefterSuzgeci(tarih = DefterTarihi.ARALIK, bas = simdi - 25 * gun, son = simdi - 2 * gun)
        assertEquals(listOf("2", "3"), ids(s))
        // aralık eksikse süzmez
        assertEquals(4, ids(DefterSuzgeci(tarih = DefterTarihi.ARALIK)).size)
    }
}
