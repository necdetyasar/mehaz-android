package tr.mehaz.app.ezber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tr.mehaz.app.core.database.ezber.Sureler

class MushafTest {
    @Test fun satirlarCozulur() {
        val l = Mushaf.coz(sequenceOf("1|1|ا ب", "", "2|10|ج|د"))
        assertEquals(listOf(Mushaf.Ayet(1, 1, "ا ب"), Mushaf.Ayet(2, 10, "ج|د")), l)
    }

    @Test fun bolumunYeri() {
        assertEquals((67 to 1) to (67 to 5), Mushaf.yer("Mülk 1–5", 67, 1, 5))
        assertEquals((1 to 1) to (2 to 141), Mushaf.yer("1. cüz", null, null, null))
        assertEquals((78 to 1) to (114 to 6), Mushaf.yer("30. cüz", null, null, null))
        // Sure başında biten cüz, önceki surenin son ayetine kadardır.
        assertEquals((12 to 53) to (14 to 52), Mushaf.yer("13. cüz", null, null, null))
        assertNull(Mushaf.yer("31. cüz", null, null, null))
        assertNull(Mushaf.yer("Tecvid", null, null, null))
    }

    @Test fun cuzlerBitisikVeSurelerIcinde() {
        val l = (1..30).map { Mushaf.yer("$it. cüz", null, null, null)!! }
        val sira = Sureler.hepsi.flatMapIndexed { i, s -> (1..s.ayet).map { i + 1 to it } }.withIndex().associate { it.value to it.index }
        assertEquals(0, sira[l.first().first])
        assertEquals(6235, sira[l.last().second])
        l.zipWithNext { a, b -> assertEquals(sira.getValue(a.second) + 1, sira.getValue(b.first)) }
    }

    @Test fun araliktakiAyetlerVeSayfa() {
        val l = Mushaf.coz(sequenceOf("1|1|اب", "1|2|جد", "2|1|هو", "2|2|زح"))
        assertEquals(listOf("جد", "هو"), Mushaf.ayetler(l, (1 to 2) to (2 to 1)).map { it.metin })
        assertEquals(302.0, Mushaf.sayfa(l, l.take(2)), 1e-9)
    }
}
