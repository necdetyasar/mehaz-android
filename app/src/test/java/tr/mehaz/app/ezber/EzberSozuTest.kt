package tr.mehaz.app.ezber

import org.junit.Assert.assertEquals
import org.junit.Test

class EzberSozuTest {
    private val defter = listOf(Triple("m", 67, "Mülk"), Triple("a", 3, "Âl-i İmrân 1–20"), Triple("f", 48, "Fetih"), Triple("c", null, "5. cüz"), Triple("n", 78, "Nebe'"), Triple("s", 38, "Sâd"), Triple("y", 36, "Yâsîn 1–40"))
    private fun bul(s: String) = EzberSozu.bul(s, defter)

    @Test
    fun soylenenYerBulunur() {
        assertEquals(listOf("m"), bul("Bugün Mülk'ü tekrar ettim"))
        assertEquals(listOf("m"), bul("mülk suresini tekrar ettim elhamdülillah"))
        assertEquals(listOf("a"), bul("Ali İmran'ı tekrar ettim"))
        assertEquals(listOf("n", "y"), bul("Nebe'yi ve Yasin'i hocaya okudum"))
        assertEquals(listOf("c"), bul("5. cüzü tekrar ettim"))
        assertEquals(listOf("f"), bul("Fetih'i ezberledim"))
    }

    @Test
    fun yapilmayanVeBaskaSozDugmeCikarmaz() {
        assertEquals(emptyList<String>(), bul("Mülk'ü tekrar edemedim"))
        assertEquals(emptyList<String>(), bul("Yarın Mülk'ü tekrar edeceğim"))
        assertEquals(emptyList<String>(), bul("Mülk'ü tekrar ettim mi?"))
        assertEquals(emptyList<String>(), bul("Bugün Mülk'ü dinledim"))
        assertEquals(emptyList<String>(), bul("15. cüzü tekrar ettim"))
        assertEquals(emptyList<String>(), bul("sadece dersimi tekrar ettim"))
    }
}
