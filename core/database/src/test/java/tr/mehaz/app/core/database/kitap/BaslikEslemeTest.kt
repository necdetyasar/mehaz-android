package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BaslikEslemeTest {
    private fun l(vararg s: Pair<String, Int>) = s.map { KullaniciBasliklari.Satir(1, it.first, it.second) }
    private val metin = l("كتاب الطهارة" to 5, "باب التيمم" to 9, "فصل" to 11, "كتاب الصلاة" to 20, "باب الإمامة" to 25, "كتاب البيوع" to 80)
    private val serh = l("[كِتَابُ الطَّهَارَةِ]" to 10, "[بَاب التَّيَمُّم]" to 60, "كتاب الصلاة" to 200, "كتاب البيوع" to 900)

    @Test fun ayniBahisBulunur() {
        assertEquals(10, BaslikEsleme.esle(metin, 6, serh))
        assertEquals(60, BaslikEsleme.esle(metin, 9, serh))
        // "فصل" geneldir: içinde bulunduğu bâba bakılır.
        assertEquals(60, BaslikEsleme.esle(metin, 15, serh))
        // Şerhte olmayan bâb: kitaba (üst bahse) gidilir.
        assertEquals(200, BaslikEsleme.esle(metin, 26, serh))
    }

    @Test fun tutmazsaTahminYok() {
        assertNull(BaslikEsleme.esle(metin, 1, serh))
        assertNull(BaslikEsleme.esle(metin, 6, emptyList()))
        assertNull(BaslikEsleme.esle(l("Uydurma bahis" to 1), 3, serh))
    }

    @Test fun ayniAdBirkacYerdeyseOranYakinOlan() {
        val b = l("باب النية" to 10, "x" to 50, "باب النية" to 90, "y" to 100)
        assertEquals(90, BaslikEsleme.esle(l("a" to 1, "باب النية" to 85, "z" to 100), 86, b))
    }
}
