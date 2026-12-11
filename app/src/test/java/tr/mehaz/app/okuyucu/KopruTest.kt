package tr.mehaz.app.okuyucu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson

class KopruTest {
    @Test
    fun parsesEveryKnownRequest() {
        assertEquals(KopruIstegi.Baslat(1), Kopru.cozumle("""{"t":"init","id":1}"""))
        assertEquals(KopruIstegi.Sayfa(7, "ornektr", 2), Kopru.cozumle("""{"t":"page","bk":"ornektr","pi":2,"id":7}"""))
        assertEquals(KopruIstegi.Geri, Kopru.cozumle("""{"t":"back"}"""))
        assertEquals(KopruIstegi.GeriAlindi, Kopru.cozumle("""{"t":"ack"}"""))
        assertEquals("navBack", (MiniJson.oku(Kopru.GERI_TUSU) as Map<*, *>)["t"])
        assertEquals(KopruIstegi.KitaptaAra("ornekar"), Kopru.cozumle("""{"t":"search","bk":"ornekar"}"""))
        assertEquals(KopruIstegi.Kopyala("metin\n— Kitap, s. 3"), Kopru.cozumle("""{"t":"copy","text":"metin\n— Kitap, s. 3"}"""))
        assertEquals(KopruIstegi.SifirlamaOnayi, Kopru.cozumle("""{"t":"confirmReset"}"""))
        assertEquals(KopruIstegi.EkranAcik(true), Kopru.cozumle("""{"t":"wake","on":true}"""))
        assertEquals(KopruIstegi.Tema(false), Kopru.cozumle("""{"t":"theme","dark":false}"""))
        assertEquals(KopruIstegi.Panel(true), Kopru.cozumle("""{"t":"sheet","open":true}"""))
        assertEquals(KopruIstegi.Hata("x is not defined"), Kopru.cozumle("""{"t":"error","msg":"x is not defined"}"""))
    }

    @Test
    fun rejectsInvalidRequests() {
        val gecersizler = listOf(
            null, "", "değil json", "[]", """{"t":"bilinmeyen"}""",
            """{"t":"page","bk":"ornektr","pi":-1,"id":1}""",
            """{"t":"page","bk":"ornektr","pi":1.5,"id":1}""",
            """{"t":"page","bk":"../etc","pi":1,"id":1}""",
            """{"t":"page","bk":"ornektr","pi":"1","id":1}""",
            """{"t":"init"}""",
            """{"t":"wake","on":"evet"}""",
            """{"t":"copy","text":""}""",
            """{"t":"save","state":{"prefs":{},"kod":"x"}}""",
            """{"t":"save","state":{"pos":{"a":"1"}}}""",
            """{"t":"save","state":{"marks":[1]}}""",
            """{"t":"save","state":[]}""",
        )
        for (g in gecersizler) assertNull("kabul edilmemeliydi: $g", Kopru.cozumle(g))
        assertNull(Kopru.cozumle("""{"t":"copy","text":"${"a".repeat(Kopru.EN_BUYUK_KOPYA + 1)}"}"""))
    }

    @Test
    fun savedStateIsValidatedAndRewritten() {
        val istek = Kopru.cozumle(
            """{"t":"save","state":{"prefs":{"theme":"sepia","fsTr":20},"pos":{"ornektr":2},"last":"ornektr","marks":[{"id":1,"bk":"ornektr","n":2}],"hls":[]}}""",
        ) as KopruIstegi.Kaydet
        assertEquals(
            """{"prefs":{"theme":"sepia","fsTr":20},"pos":{"ornektr":2},"last":"ornektr","marks":[{"id":1,"bk":"ornektr","n":2}],"hls":[]}""",
            istek.durumJson,
        )
        assertEquals(istek.durumJson, Kopru.kayitliDurum(istek.durumJson))
        assertNull(Kopru.kayitliDurum("bozuk"))
        assertNull(Kopru.kayitliDurum("""{"bilinmeyen":1}"""))
    }

    @Test
    fun initReplyIsValidJsonWithEscapedBookId() {
        val yanit = Kopru.baslatYaniti(3, """[{"id":"a"}]""", null, "a", null, 24, 16, false)
        val m = MiniJson.oku(yanit) as Map<*, *>
        assertEquals(3.0, m["id"])
        assertEquals(true, m["ok"])
        assertEquals(mapOf("bk" to "a", "n" to null), m["open"])
        assertEquals(mapOf("top" to 24.0, "bottom" to 16.0), m["sa"])
        assertEquals(mapOf("search" to false), m["features"])
        assertNull(m["state"])
    }
}
