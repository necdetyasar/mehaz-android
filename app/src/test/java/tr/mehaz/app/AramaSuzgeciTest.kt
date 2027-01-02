package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.kitap.KitapKaydi

class AramaSuzgeciTest {
    private fun k(id: String, muellif: String?, dil: String) =
        KitapKaydi(id, "Kitap $id", null, muellif, dil, null, null, null, 10, 1, 10, 0, null, null, null)

    private val kitaplar = listOf(
        k("a", "Gazâlî", "ar"), k("b", "Gazâlî", "tr"), k("c", "Çelebi", "tr"), k("d", null, "ar"), k("e", "  ", "tr"),
    )

    @Test fun bosSuzgecHepsini() {
        assertTrue(AramaSuzgeci().bos)
        assertEquals(kitaplar, AramaSuzgeci().uygula(kitaplar))
        assertNull(AramaSuzgeci().ozet(kitaplar))
    }

    @Test fun basliklarArasiVe_baslikIciVeya() {
        assertEquals(listOf("a", "b"), AramaSuzgeci(muellifler = setOf("Gazâlî")).uygula(kitaplar).map { it.id })
        assertEquals(listOf("a"), AramaSuzgeci(muellifler = setOf("Gazâlî"), diller = setOf("ar")).uygula(kitaplar).map { it.id })
        assertEquals(listOf("a", "c"), AramaSuzgeci(muellifler = setOf("Gazâlî", "Çelebi"), diller = setOf("ar", "tr"), eserler = setOf("a", "c")).uygula(kitaplar).map { it.id })
        assertEquals(listOf("a", "d"), AramaSuzgeci(diller = setOf("ar")).uygula(kitaplar).map { it.id })
        // müellifi boş ve yalnız boşluk olan kitaplar tek grupta
        assertEquals(listOf("d", "e"), AramaSuzgeci(muellifler = setOf("")).uygula(kitaplar).map { it.id })
        assertTrue(AramaSuzgeci(muellifler = setOf("Çelebi"), diller = setOf("ar")).uygula(kitaplar).isEmpty())
    }

    @Test fun kurtceAyriDildir() {
        val l = kitaplar + listOf(k("f", "X", "tr").copy(kurtce = true), k("g", "X", "ar").copy(kurtce = true))
        assertEquals(listOf("f", "g"), AramaSuzgeci(diller = DilSecimi.KURTCE.diller).uygula(l).map { it.id })
        assertEquals(listOf("b", "c", "e"), AramaSuzgeci(diller = DilSecimi.TURKCE.diller).uygula(l).map { it.id })
        assertEquals("Kürtçe", AramaSuzgeci(diller = setOf("ku")).ozet(l))
    }

    @Test fun muellifListesiTurkceSirali() {
        assertEquals(listOf("Çelebi" to 1, "Gazâlî" to 2, "" to 2), AramaSuzgeci.muellifler(kitaplar))
    }

    @Test fun ozetVeTemizle() {
        assertEquals("Müellif: Gazâlî · Arapça", AramaSuzgeci(muellifler = setOf("Gazâlî"), diller = setOf("ar")).ozet(kitaplar))
        assertEquals("2 müellif · Eser: Kitap c", AramaSuzgeci(muellifler = setOf("Gazâlî", ""), eserler = setOf("c")).ozet(kitaplar))
        assertEquals("Müellif: Müellif belirtilmemiş", AramaSuzgeci(muellifler = setOf("")).ozet(kitaplar))
        assertEquals("Türkçe, Arapça", AramaSuzgeci(diller = setOf("tr", "ar")).ozet(kitaplar))
        val t = AramaSuzgeci(muellifler = setOf("Yok", "Çelebi"), eserler = setOf("z", "a")).temizle(kitaplar)
        assertEquals(setOf("Çelebi"), t.muellifler)
        assertEquals(setOf("a"), t.eserler)
    }
}
