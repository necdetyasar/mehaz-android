package tr.mehaz.app.llm

import org.junit.Assert.assertEquals
import org.junit.Test

/** Çok turlu sohbette modele gidecek turların sıralanması (Görev 6.5a). */
class SohbetTurlariTest {
    private fun b(m: String) = DilModeli.Tur(true, m)
    private fun m(m: String) = DilModeli.Tur(false, m)

    @Test fun bosTurlarAtilirAyniRolBirlesir() {
        // Cevapsız kalan soru (hata ya da Durdur) ile yeni soru tek kullanıcı turunda birleşir.
        val l = DilModeli.sirala(listOf(b("bir"), m("  "), b("iki"), m("cevap"), b("üç")))
        assertEquals(listOf(b("bir\n\niki"), m("cevap"), b("üç")), l)
    }

    @Test fun bastakiModelTuruAtilir() {
        assertEquals(listOf(b("soru")), DilModeli.sirala(listOf(m("selam"), b("soru"))))
    }

    @Test fun bosListe() {
        assertEquals(emptyList<DilModeli.Tur>(), DilModeli.sirala(listOf(m("x"), b(" "))))
    }
}
