package tr.mehaz.app.core.database.anlam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IlgililikTest {
    private val s = Ilgililik.Sinir(sikiKisa = 0.60, sikiUzun = 0.70, gevsek = 0.80)

    @Test fun sinirSondalardanBulunur() {
        val u = listOf(0.50, 0.60, 0.90, 0.40, 0.70, 0.80)
        val k = listOf(true, true, true, false, false, false)
        // En yakın sonda rastlantı sayılır; ikinci en yakın sınırdır.
        val r = Ilgililik.sinir(u, k)!!
        assertEquals(0.60, r.sikiKisa, 1e-9)
        assertEquals(0.70, r.sikiUzun, 1e-9)
        assertTrue(r.gevsek >= r.sikiUzun)
        assertNull(Ilgililik.sinir(listOf(0.5, 0.6), listOf(true, false)))
    }

    @Test fun kelimeGeciyorsaSinirGevser() {
        assertTrue(Ilgililik.uygun(0.65, kelimeGeciyor = false, kisa = false, s))
        assertFalse(Ilgililik.uygun(0.65, kelimeGeciyor = false, kisa = true, s))
        assertFalse(Ilgililik.uygun(0.75, kelimeGeciyor = false, kisa = false, s))
        assertTrue(Ilgililik.uygun(0.75, kelimeGeciyor = true, kisa = true, s))
        assertFalse(Ilgililik.uygun(0.85, kelimeGeciyor = true, kisa = false, s))
    }

    @Test fun soruKelimeleriAyrilir() {
        assertEquals(listOf("oruc", "bozan", "seyler"), Ilgililik.kelimeler("Orucu bozan şeyler nelerdir?").map { if (it.startsWith("oruc")) "oruc" else it })
        assertEquals(emptyList<String>(), Ilgililik.kelimeler("Bu nedir?"))
        assertTrue(Ilgililik.kisaMi("deneme"))
        assertFalse(Ilgililik.kisaMi("Orucu bozan şeyler nelerdir?"))
    }

    @Test fun ekliVeTakiliKelimeTaninir() {
        fun g(soru: String, metin: String) = Ilgililik.geciyor(Ilgililik.kelimeler(soru), metin)
        assertTrue(g("namaz", "Güneş doğarken namazın kılınması mekruhtur."))
        assertTrue(g("orucu bozan", "Oruç, unutarak yemekle bozulmaz."))
        assertTrue(g("ما هي الصلاة", "وَلَا تَجُوزُ صَلَاةُ الْجُنُبِ"))
        assertFalse(g("deneme", "Denizde yolculuk eden kimse"))
        assertFalse(g("deneme", "Mestler üzerine mesh"))
        assertFalse(g("", "Mestler üzerine mesh"))
    }
}
