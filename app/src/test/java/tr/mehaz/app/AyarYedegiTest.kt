package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.kutuphane.AyarYedegi

/** K72: yazı tipi ayarı yedekte korunur; eski yedekte yoksa Varsayılan alınır. */
class AyarYedegiTest {
    private fun gorunum(json: String) = (MiniJson.oku(AyarYedegi.normalize(json)) as Map<*, *>)["gorunum"] as Map<*, *>

    @Test
    fun eskiYedekteYaziTipiYoksaVarsayilan() {
        assertEquals("varsayilan", gorunum("""{"gorunum":{"tema":"koyu","cam":true}}""")["yazi_tipi"])
    }

    @Test
    fun sistemYaziTipiKorunur() {
        assertEquals("sistem", gorunum("""{"gorunum":{"tema":"koyu","cam":true,"yazi_tipi":"sistem"}}""")["yazi_tipi"])
    }

    @Test
    fun bilinmeyenYaziTipiVarsayilanaDuser() {
        assertEquals("varsayilan", gorunum("""{"gorunum":{"yazi_tipi":"<b>"}}""")["yazi_tipi"])
    }

    @Test
    fun normalizeIkiKezAyniSonucuVerir() {
        val bir = AyarYedegi.normalize("""{"gorunum":{"tema":"sepya","cam":false,"olcek":115,"hareket":"acik","yazi_tipi":"sistem"}}""")
        assertEquals(bir, AyarYedegi.normalize(bir))
    }

    /** 3.5.0 (K92): pil ve tarama seçimleri yedekte; eski yedekte yoksa şimdiki ayar kalır, tanınmayan bölüm atılır. */
    @Test
    fun calismaAyarlari() {
        fun oku(j: String) = MiniJson.oku(AyarYedegi.normalize(j)) as Map<*, *>
        assertEquals(setOf("gorunum"), oku("""{"ezber":{"hoca":[1]},"bildirim":{"ses":"x"}}""").keys)
        assertEquals(mapOf("pil_tasarrufu" to true, "tarama_sarjda" to false), oku("""{"calisma":{"pil_tasarrufu":true}}""")["calisma"])
    }
}
