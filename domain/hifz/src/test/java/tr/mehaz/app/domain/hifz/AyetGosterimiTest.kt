package tr.mehaz.app.domain.hifz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AyetGosterimiTest {
    private val b = UydurmaTanzil.BESMELE

    @Test fun besmeleIlkAyettenAyrilir() {
        val ham = UydurmaTanzil.metin(2, 1)
        assertTrue(ham.startsWith(b))
        assertEquals(ham.removePrefix("$b "), AyetGosterimi.metin(2, 1, ham, b))
    }

    @Test fun fatihaTevbeVeDigerAyetlerDegismez() {
        assertEquals(b, AyetGosterimi.metin(1, 1, b, b))
        val tevbe = UydurmaTanzil.metin(9, 1)
        assertEquals(tevbe, AyetGosterimi.metin(9, 1, tevbe, b))
        val ikinci = "$b ikinci"
        assertEquals(ikinci, AyetGosterimi.metin(2, 2, ikinci, b))
        // XML'deki gibi besmelesiz ilk ayet
        assertEquals("نص", AyetGosterimi.metin(2, 1, "نص", b))
        // Yalnız besmeleden ibaret metin boşaltılmaz
        assertEquals("$b ", AyetGosterimi.metin(2, 1, "$b ", b))
        assertEquals("x", AyetGosterimi.metin(2, 1, "x", null))
        assertFalse(AyetGosterimi.besmeleSatiri(1))
        assertFalse(AyetGosterimi.besmeleSatiri(9))
        assertTrue(AyetGosterimi.besmeleSatiri(2))
    }

    @Test fun besmeleIkiKezGorunmez() {
        assertTrue(AyetGosterimi.besmeleSatiriGoster(2, "$b نص", b))
        assertTrue(AyetGosterimi.besmeleSatiriGoster(2, "نص", b))
        // ön ek 1:1'den farklı (ör. bir hareke): ayrılamaz → ayrı satır yok
        assertFalse(AyetGosterimi.besmeleSatiriGoster(2, "بِّسم تجريبي نص", b))
        assertFalse(AyetGosterimi.besmeleSatiriGoster(9, "نص", b))
        assertFalse(AyetGosterimi.besmeleSatiriGoster(2, "نص", null))
    }

    @Test fun rakamlar() {
        assertEquals("٢٥٥", AyetGosterimi.arapRakam(255))
        assertEquals("٠", AyetGosterimi.arapRakam(0))
        assertEquals("﴿٧﴾", AyetGosterimi.ayetSonu(7))
    }

    @Test fun ilkKelimeMetindenAlinir() {
        assertEquals("قُلْ", AyetGosterimi.ilkKelime("قُلْ هُوَ ٱللَّهُ أَحَدٌ"))
        // Harfsiz parça (durak işareti) ve fazla boşluk atlanır.
        assertEquals("نص", AyetGosterimi.ilkKelime("  ۚ نص ثان"))
        assertEquals("", AyetGosterimi.ilkKelime(""))
    }
}
