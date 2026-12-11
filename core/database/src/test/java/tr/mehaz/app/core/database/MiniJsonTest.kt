package tr.mehaz.app.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MiniJsonTest {
    @Test
    fun readsAllValueKinds() {
        val v = MiniJson.oku("""{"a":[1,2.5,-3e2],"b":"x\"y\\zç","c":true,"d":null,"e":{}}""") as Map<*, *>
        assertEquals(listOf(1.0, 2.5, -300.0), v["a"])
        assertEquals("x\"y\\zç", v["b"])
        assertEquals(true, v["c"])
        assertNull(v["d"])
        assertEquals(emptyMap<String, Any?>(), v["e"])
    }

    @Test
    fun writeThenReadRoundTrips() {
        val asil = linkedMapOf(
            "s" to "satır\nsonu \u2028 \u0001 \"tırnak\"",
            "n" to 42.0,
            "f" to 1.75,
            "l" to listOf(true, false, null),
        )
        val yazilan = MiniJson.yaz(asil)
        assertEquals("""{"s":"satır\nsonu \u2028 \u0001 \"tırnak\"","n":42,"f":1.75,"l":[true,false,null]}""", yazilan)
        assertEquals(asil, MiniJson.oku(yazilan))
    }

    @Test
    fun rejectsMalformedInput() {
        val bozuklar = listOf("", "{", "[1,]", "{\"a\" 1}", "tru", "\"kapanmamış", "[1] fazla", "{\"a\":01x}", "NaN", "[\"\u0001\"]")
        for (b in bozuklar) {
            try {
                MiniJson.oku(b)
                throw AssertionError("kabul edilmemeliydi: $b")
            } catch (e: MiniJson.JsonHatasi) {
                // beklenen
            }
        }
    }

    @Test(expected = MiniJson.JsonHatasi::class)
    fun rejectsTooDeepNesting() {
        MiniJson.oku("[".repeat(200) + "]".repeat(200))
    }

    @Test
    fun splitsTopLevelArrayWithoutTouchingElements() {
        val parca = """ [ [1,[["p","a, [b] \"c\" ]"]]] , [2,[["h","}{"]]],[3,[]] ] """
        assertEquals(
            listOf("""[1,[["p","a, [b] \"c\" ]"]]]""", """[2,[["h","}{"]]]""", "[3,[]]"),
            MiniJson.ustDuzeyOgeler(parca),
        )
        assertEquals(emptyList<String>(), MiniJson.ustDuzeyOgeler("[ ]"))
    }

    @Test(expected = MiniJson.JsonHatasi::class)
    fun splitRejectsUnclosedArray() {
        MiniJson.ustDuzeyOgeler("[[1,2]")
    }
}
