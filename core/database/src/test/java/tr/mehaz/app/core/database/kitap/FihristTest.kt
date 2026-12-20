package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 3.0.0 (K76): Arapça başlık kalıpları ve basılı fihristten İçindekiler. Bütün metinler uydurmadır. */
class FihristTest {
    @Test fun arapcaBaslikHarekeliVeParantezli() {
        assertEquals(1, BelgeMetni.arapcaBaslikDuzeyi("كِتَابُ الطَّهَارَةِ"))
        assertEquals(2, BelgeMetni.arapcaBaslikDuzeyi("بَابُ الْمِيَاهِ"))
        assertEquals(3, BelgeMetni.arapcaBaslikDuzeyi("(فَصْلٌ) فِي الْوُضُوءِ"))
        assertEquals(3, BelgeMetni.arapcaBaslikDuzeyi("فرع:"))
        assertEquals(3, BelgeMetni.arapcaBaslikDuzeyi("مَسْأَلَةٌ"))
        assertNull(BelgeMetni.arapcaBaslikDuzeyi("فرعون وقومه"))
        assertNull(BelgeMetni.arapcaBaslikDuzeyi("كتابه الذي ألفه"))
        assertTrue(BelgeMetni.baslikMi("بَابُ الْمِيَاهِ"))
        assertTrue(BelgeMetni.baslikMi("فصل:"))
        assertEquals(3, BelgeMetni.baslikDuzeyi("Birinci Fasıl"))
    }

    private fun kitap(kayma: Int, etiketli: Boolean): Pair<List<List<String>>, List<String>?> {
        // 40 sayfalık kitap: basılı sayfa n = PDF sayfası (n + kayma). Fihrist son iki sayfada.
        val basliklar = listOf("كتاب الطهارة" to 1, "باب المياه" to 3, "باب الآنية" to 6, "فصل في السواك" to 9,
            "باب الوضوء" to 12, "باب المسح على الخفين" to 15, "كتاب الصلاة" to 20, "باب الأذان" to 24, "باب صفة الصلاة" to 27)
        val sayfalar = ArrayList<List<String>>()
        val etiket = ArrayList<String>()
        for (pdf in 1..38) {
            val basili = pdf - kayma
            val b = basliklar.firstOrNull { it.second == basili }?.first
            sayfalar += listOfNotNull(b, "نص الصفحة $basili وفيه كلام في الفقه", "(1) انظر المغني", "(2) وفي رواية أخرى", "(3) قاله النووي", "(4) ينظر", "(5) كذا", "(6) هنا", "$basili")
            etiket += if (basili >= 1) "$basili" else "i"
        }
        sayfalar += listOf("الفهرس") + basliklar.take(7).map { "${it.first} ........ ${it.second}" }
        sayfalar += basliklar.drop(7).map { "${it.first} ........ ${it.second}" } +
            listOf("باب الإمامة .... 28", "باب الجمعة .... 29", "المسألة الأخيرة .... ٣٠", "باب العيدين .... 31", "باب الكسوف .... 32")
        etiket += listOf("x", "y")
        return sayfalar to if (etiketli) etiket else null
    }

    @Test fun etiketsizKitaptaKaymaBulunur() {
        val (sayfalar, _) = kitap(kayma = 2, etiketli = false)
        val t = Fihrist.coz(sayfalar, null)
        assertEquals("كتاب الطهارة", t.first().baslik)
        assertEquals(3, t.first().sayfaNo)
        assertEquals(1, t.first().duzey)
        assertEquals(2, t.first { it.baslik == "باب المياه" }.duzey)
        assertEquals(17, t.first { it.baslik == "باب المسح على الخفين" }.sayfaNo)
    }

    @Test fun etiketliKitaptaEtiketKullanilir() {
        val (sayfalar, etiket) = kitap(kayma = 4, etiketli = true)
        val t = Fihrist.coz(sayfalar, etiket)
        assertEquals(5, t.first { it.baslik == "كتاب الطهارة" }.sayfaNo)
        assertEquals(34, t.first { it.baslik == "المسألة الأخيرة" }.sayfaNo)
    }

    @Test fun dipnotluSayfalarFihristSayilmaz() {
        val sayfalar = (1..30).map { n -> listOf("متن $n") + (1..8).map { "($it) حاشية رقم $it" } }
        assertTrue(Fihrist.coz(sayfalar, null).isEmpty())
    }
}
