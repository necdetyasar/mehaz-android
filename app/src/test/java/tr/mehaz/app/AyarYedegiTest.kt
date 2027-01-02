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
    fun eskiBolumlerAlinmaz() {
        fun oku(j: String) = MiniJson.oku(AyarYedegi.normalize(j)) as Map<*, *>
        assertEquals(setOf("gorunum"), oku("""{"ezber":{"hoca":[1]},"bildirim":{"ses":"x"}}""").keys)
        // K101: telefondaki modellerin ayarları kalktı.
        assertEquals(setOf("gorunum"), oku("""{"calisma":{"pil_tasarrufu":true}}""").keys)
    }

    @Test
    fun yalnizWifiAyariAlinir() {
        fun oku(j: String) = (MiniJson.oku(AyarYedegi.normalize(j)) as Map<*, *>)["indirme"]
        assertEquals(mapOf("wifi" to true), oku("""{"indirme":{"wifi":true,"x":1}}"""))
        assertEquals(null, oku("""{"indirme":{"wifi":"evet"}}"""))
    }

    /** 4.3.0: yapay zekâ ayarları yedekte, anahtar değil; eski yedekte bölüm yoksa eklenmez. */
    @Test
    fun yapayZekaAyariAnahtarsizAlinir() {
        val m = MiniJson.oku(AyarYedegi.normalize("""{"yapay_zeka":{"sira":"claude,gemini","anahtar-claude":"gizli","kapali-grok":true}}""")) as Map<*, *>
        assertEquals(mapOf("sira" to "claude,gemini", "kapali-grok" to true), m["yapay_zeka"])
    }
}
