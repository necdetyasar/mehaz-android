package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.mim.MimMarkdown.Parca
import tr.mehaz.app.mim.MimMarkdown.Tur

class MimMarkdownTest {
    @Test fun kalinItalikKod() {
        assertEquals(
            listOf(Parca("Bu "), Parca("Tahkik", kalin = true), Parca(" kipidir.")),
            MimMarkdown.satirIci("Bu **Tahkik** kipidir."),
        )
        assertEquals(
            listOf(Parca("a "), Parca("eğik", italik = true), Parca(" ve "), Parca("kod", kod = true)),
            MimMarkdown.satirIci("a *eğik* ve `kod`"),
        )
        assertEquals(listOf(Parca("kalın eğik", kalin = true, italik = true)), MimMarkdown.satirIci("***kalın eğik***"))
        assertEquals(listOf(Parca("__x__ değil: ad_soyad_x")), MimMarkdown.satirIci("\\_\\_x\\_\\_ değil: ad_soyad_x"))
    }

    @Test fun kapanmamisIsaretDuzKalir() {
        // Cevap yazılırken: "**Tah" henüz kapanmadı.
        assertEquals(listOf(Parca("Bu **Tah")), MimMarkdown.satirIci("Bu **Tah"))
        assertEquals(listOf(Parca("2 * 3 = 6")), MimMarkdown.satirIci("2 * 3 = 6"))
        assertEquals(listOf(Parca("* yalnız")), MimMarkdown.satirIci("* yalnız"))
    }

    @Test fun satirlar() {
        val l = MimMarkdown.coz(
            """
            ## Mürabaha

            **Tanım:** bir satış.

            - Birinci
            * İkinci
              - alt madde
            1. Bir
            2) İki
            > Alıntı
            ---
            Son
            """.trimIndent(),
        )
        assertEquals(
            listOf(Tur.BASLIK, Tur.BOS, Tur.PARAGRAF, Tur.BOS, Tur.MADDE, Tur.MADDE, Tur.MADDE, Tur.NUMARA, Tur.NUMARA, Tur.PARAGRAF, Tur.BOS, Tur.PARAGRAF),
            l.map { it.tur },
        )
        assertEquals(2, l[0].duzey)
        assertEquals("Mürabaha", l[0].parcalar.single().metin)
        assertEquals(listOf(Parca("Tanım:", kalin = true), Parca(" bir satış.")), l[2].parcalar)
        assertEquals(1, l[6].duzey)
        assertEquals("2.", l[8].isaret)
    }

    @Test fun duzMetin() {
        assertEquals("Başlık\n\n• **değil** kalın: x\n1. bir", MimMarkdown.duzMetin("# Başlık\n\n- \\*\\*değil\\*\\* **kalın**: x\n1. bir"))
    }

    @Test fun akanMetindeYarimKalinGizlenir() {
        assertEquals("* Namaz: Belirlenen", MimMarkdown.akanMetin("* **Namaz: Belirlenen"))
        assertEquals("* **Namaz:** vakit", MimMarkdown.akanMetin("* **Namaz:** vakit"))
        assertEquals("a\n* Oruç", MimMarkdown.akanMetin("a\n* **Oruç"))
        assertEquals("**A** b ", MimMarkdown.akanMetin("**A** b *"))
        assertEquals("a\n*", MimMarkdown.akanMetin("a\n*"))
    }
}
