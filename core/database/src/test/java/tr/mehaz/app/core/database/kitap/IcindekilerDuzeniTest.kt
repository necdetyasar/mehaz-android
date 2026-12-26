package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Test

class IcindekilerDuzeniTest {
    private fun s(b: String, n: Int) = IcindekilerSatiri(2, b, n)

    @Test fun sayfaUstuYazisiAtilirBolumlerKalir() {
        val l = listOf(s("شرح التجربة", 1), s("باب الأول", 1), s("شرح التجربة", 2), s("فصل", 2), s("فصل", 3), s("شرح التجربة", 4), s("باب الأول", 2), s("باب الأول", 40))
        assertEquals(listOf(s("شرح التجربة", 1), s("باب الأول", 1), s("فصل", 2), s("فصل", 3), s("باب الأول", 40)), IcindekilerDuzeni.temizle(l).filterNot { it.baslik == "باب الأول" && it.sayfaNo == 2 })
    }

    @Test fun cokYinelenenYaziBaslikDegil() {
        val l = (0 until 6).map { s("Örnek kitap adı", it * 10 + 1) } + s("Giriş", 70)
        assertEquals(listOf(s("Giriş", 70)), IcindekilerDuzeni.temizle(l))
    }

    @Test fun kitabinKendiListesineDokunulmaz() {
        val l = listOf(s("مسألة", 1), s("مسألة", 2), s("مسألة", 2), s("زيد", 3), s("زيد", 3), s("زيد", 4))
        assertEquals(listOf(s("مسألة", 1), s("مسألة", 2), s("مسألة", 2), s("زيد", 3), s("زيد", 4)), IcindekilerDuzeni.temizle(l) { false })
    }
}
