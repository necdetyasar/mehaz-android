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

    /** 3.4.0 (K90): hoca günleri ve hatırlatma saatleri yedekte; eski yedekte yoksa bölüm hiç çıkmaz (şimdiki ayar kalır). */
    @Test
    fun hocaGunleriVeSaatler() {
        fun oku(j: String) = MiniJson.oku(AyarYedegi.normalize(j)) as Map<*, *>
        assertEquals(setOf("gorunum"), oku("""{"gorunum":{}}""").keys)
        val m = oku("""{"gorunum":{},"ezber":{"hoca":[5,1,9,1]},"hatirlatma":{"acik":true,"saatler":[1020,510,5000],"sessiz_bas":-3,"soz":false}}""")
        assertEquals(listOf(1.0, 5.0), (m["ezber"] as Map<*, *>)["hoca"])
        val h = m["hatirlatma"] as Map<*, *>
        assertEquals(listOf(510.0, 1020.0), h["saatler"])
        assertEquals(true, h["acik"])
        assertEquals(false, h["soz"])
        assertEquals(1320.0, h["sessiz_bas"])
    }

    /** 3.4.1 (K91): Mim'in sesi yedekte; eski yedekte yoksa şimdiki seçim kalır. */
    @Test
    fun mimSesi() {
        fun oku(j: String) = (MiniJson.oku(AyarYedegi.normalize(j)) as Map<*, *>)["mim"]
        assertEquals(mapOf("ses" to 2.0), oku("""{"mim":{"ses":2}}"""))
        assertEquals(null, oku("""{"gorunum":{}}"""))
        assertEquals(null, oku("""{"mim":{"ses":-4}}"""))
    }

    /** 3.5.0 (K92): bildirim sesi, pil ve okuma hızı yedekte; eski yedekte yoksa şimdiki ayar kalır. */
    @Test
    fun bildirimSesiVeCalisma() {
        fun oku(j: String) = MiniJson.oku(AyarYedegi.normalize(j)) as Map<*, *>
        assertEquals(setOf("gorunum"), oku("""{"bildirim":{"ses":"yok-boyle-ses"}}""").keys)
        val ses = tr.mehaz.app.hatirlatma.BildirimSesi.entries.last().ad
        assertEquals(mapOf("ses" to ses), oku("""{"bildirim":{"ses":"$ses"}}""")["bildirim"])
        val c = oku("""{"calisma":{"pil_tasarrufu":true,"okuma_hizi":"<b>"}}""")["calisma"] as Map<*, *>
        assertEquals(true, c["pil_tasarrufu"])
        assertEquals(false, c["tarama_sarjda"])
        assertEquals(tr.mehaz.app.ses.OkumaHizi.of(null).ad, c["okuma_hizi"])
    }
}
