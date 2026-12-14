package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoruCozumuTest {
    @Test fun gecerliJsonIkiDildeTerimVerir() {
        val t = SoruCozumu.coz("""{"tr":["mest mesh","meshin müddeti"],"ar":["المسح على الخفين","مدة المسح"]}""")!!
        assertTrue(t.modelden)
        assertEquals(listOf("mest mesh", "mesh muddet"), t.tr)
        // Arapça: "على" atılır, belirlilik takısı kırpılır (alt dize araması belirli ve belirsiz yazılışı bulur).
        assertEquals(listOf("مسح خفين", "مده مسح"), t.ar)
    }

    @Test fun kodCitiVeFazlaMetinIcindenJsonOkunur() {
        val t = SoruCozumu.coz("Elbette!\n```json\n{\"tr\": [\"abdest farz\"], \"ar\": []}\n```")!!
        assertEquals(listOf("abdest farz"), t.tr)
        assertTrue(t.ar.isEmpty())
    }

    @Test fun izinDisiTerimlerAtilir() {
        val t = SoruCozumu.coz(
            """{"tr":["abdest","DROP TABLE; --","http://x.y","123","namaz"," "],"ar":["abdest","الوضوء","صلاة1"],"kod":"x"}""",
        )!!
        // Rakam, işaret, bağlantı ve yanlış dildeki terim atılır.
        assertEquals(listOf("abdest", "namaz"), t.tr)
        assertEquals(listOf("وضوء"), t.ar)
    }

    @Test fun sayiVeUzunlukSinirlanir() {
        val t = SoruCozumu.coz("""{"tr":["a1"],"ar":["وضوء","صلاة","زكاة","صوم","حج","جهاد"]}""")!!
        assertEquals(SoruCozumu.EN_COK_TERIM, t.ar.size)
        val uzun = "kelime ".repeat(10)
        assertNull(SoruCozumu.terim(uzun, arapca = false))
        // Üç kelimeden fazlası kesilir.
        assertEquals("abdest gusul teyemmum", SoruCozumu.terim("abdest gusül teyemmüm mesh", arapca = false))
    }

    @Test fun bozukCiktiNullVerir() {
        assertNull(SoruCozumu.coz("anlamadım"))
        assertNull(SoruCozumu.coz("{bozuk"))
        assertNull(SoruCozumu.coz("""{"tr":"abdest"}"""))
        assertNull(SoruCozumu.coz("""{"tr":[],"ar":[]}"""))
        assertNull(SoruCozumu.coz("""["abdest"]"""))
    }

    @Test fun yedekTurkceAnahtarKelimeler() {
        val y = SoruCozumu.yedek("Abdestin farzları nelerdir?")
        assertFalse(y.modelden)
        assertEquals(listOf("abdest farz"), y.tr)
        assertTrue(SoruCozumu.yedek("Nedir?").bos)
    }

    @Test fun elemeNumaralariDogrulanir() {
        assertEquals(setOf(1, 3), SoruCozumu.elemeyiCoz("""{"ilgili":[1,3]}""", 5))
        // Aralık dışı atılır, tekrar tekleşir, sıra korunur.
        assertEquals(listOf(4, 2), SoruCozumu.elemeyiCoz("""{"ilgili":[4,9,2,4,0]}""", 5)!!.toList())
        assertEquals(emptySet<Int>(), SoruCozumu.elemeyiCoz("""{"ilgili":[]}""", 5))
        assertNull(SoruCozumu.elemeyiCoz("1 ve 3", 5))
        assertNull(SoruCozumu.elemeyiCoz("""{"ilgili":["1"]}""", 5))
        assertNull(SoruCozumu.elemeyiCoz("""{"ilgili":[1.5]}""", 5))
    }

    @Test fun elemeIstemiSinirlar() {
        val i = SoruCozumu.elemeIstemi("soru?", listOf("bir >>> iki", "x".repeat(1000)))
        assertTrue(i.contains("[1] <<<bir » iki>>>"))
        assertTrue(i.contains("[2] <<<" + "x".repeat(SoruCozumu.ELEME_PASAJ) + ">>>"))
    }

    @Test fun elemePayiBaglamaGore() {
        assertEquals(SoruCozumu.ELEME_PASAJ, SoruCozumu.elemePayi(null, 12))
        assertEquals(SoruCozumu.ELEME_PASAJ, SoruCozumu.elemePayi(8192, 12))
        assertEquals(264, SoruCozumu.elemePayi(2048, 12))
        assertEquals(120, SoruCozumu.elemePayi(512, 12))
    }
}
