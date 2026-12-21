package tr.mehaz.app.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** 3.0.0 (11.6): satırda tek okunamayan parça varsa OCR yalnız onu okur; birden çok parçada satırın tamamı. */
class OkunamazParcaTest {

    /** Soldan sağa Latin satırı: "?" okunamayan glif, ' ' kelime arası. Her glif 6 nokta genişliğinde. */
    private fun satir(desen: String): SatirKurucu.Satir {
        val glifler = ArrayList<SatirKurucu.G>()
        var x = 50f
        desen.forEachIndexed { i, c ->
            if (c == ' ') {
                glifler += SatirKurucu.G(' '.code, x, x + 3f, 500f, 510f, x, 500f, 10f, i, false, false, bosluk = true)
                x += 3f
            } else {
                val kod = if (c == '?') 0xE000 + i else c.code
                glifler += SatirKurucu.G(kod, x, x + 6f, 500f, 510f, x, 500f, 10f, i, false, c == '?')
                x += 6f
            }
        }
        return SatirKurucu().kur(glifler).single()
    }

    @Test fun tekParcaninAraligiBulunur() {
        val s = satir("abc ??? def")
        assertEquals(1, s.metin.count { it == Yazi.OKUNAMADI })
        val p = s.okunamazParca
        assertNotNull(p)
        p!!
        // "abc " = 3*6 + 3 = 21 nokta; parça 71..89.
        assertEquals(71f, p.first, 0.01f)
        assertEquals(89f, p.second, 0.01f)
    }

    @Test fun ikiParcadaSatirinTamami() {
        assertNull(satir("ab ?? cd ?? ef").okunamazParca)
    }

    @Test fun tamamiOkunamazsaParcaYok() {
        assertNull(satir("????").okunamazParca)
    }
}
