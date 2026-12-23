package tr.mehaz.app.ders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HazirDerslerTest {
    private val sade = Regex("[\\u064B-\\u065F\\u0670]")

    @Test
    fun onDersVeKimlikler() {
        assertEquals((1..10).toList(), HazirDersler.hepsi.map { it.no })
        for (d in HazirDersler.hepsi) for (i in d.adimlar.indices) assertNotNull(HazirDersler.soru(HazirDersler.kimlik(d.no, i)))
    }

    /** Sorulan her kelime daha önce bir örnekte ya da açıklamada geçmiştir; kullanıcı bilmediği kelimeyle karşılaşmaz. */
    @Test
    fun sorulanKelimelerOnceOgretilir() {
        val bilinen = HashSet<String>()
        fun ekle(s: String) = s.split(Regex("[^\\u0600-\\u06FF]+")).forEach { bilinen += kok(it) }
        for (d in HazirDersler.hepsi) for (a in d.adimlar) {
            ekle(a.metin); a.ornekler.forEach { ekle(it.yazi) }; ekle(a.soru.yonerge)
            for (k in a.soru.dogru.flatMap { it.split(' ') }) assertTrue("${d.no}: $k", kok(k) in bilinen || turemis(kok(k), bilinen))
        }
    }

    private fun kok(s: String) = DersKurali.harfler(s).let { if (it.length > 4 && it.startsWith("ال")) it.drop(2) else it }
    /** Dersin öğrettiği çekim: dişilik eki ve fiilin baş/son harfi. */
    private fun turemis(k: String, b: Set<String>) = k.removeSuffix("ه") in b || k.removeSuffix("ت") in b || listOf("ي", "ن", "ت", "ا").any { it + k.drop(1) in b }

    /** Harekesiz örnek ve cevap yoktur: sesli okuma ve denetim harekeye dayanır. */
    @Test
    fun orneklerHarekeli() {
        for (d in HazirDersler.hepsi) for (a in d.adimlar) for (m in a.ornekler.map { it.yazi } + a.soru.dogru) for (k in m.split(' ')) {
            val harf = k.count(DersKurali::arapcaHarf)
            assertTrue("${d.no}: $k", sade.findAll(k).count() * 2 >= harf - 2)
        }
    }

    @Test
    fun herCevapKendiniTutar() {
        for (d in HazirDersler.hepsi) for (a in d.adimlar) for (c in a.soru.dogru) {
            assertTrue(DersKurali.denetle(c, a.soru.dogru).dogru)
            assertTrue(DersKurali.denetle(c.replace(sade, ""), a.soru.dogru).dogru)
        }
    }
}
