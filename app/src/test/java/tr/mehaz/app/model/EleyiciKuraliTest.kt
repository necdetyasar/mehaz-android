package tr.mehaz.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.Pasaj
import java.io.File

/** Sor'un son kararı ve grafik çipi kaydı (3.7.0, K94). Metinler uydurmadır. */
class EleyiciKuraliTest {
    private fun aday(sira: Int, puan: Double?, uzaklik: Double? = null) =
        EleyiciKurali.Aday(AnlamDizini.Yer(LafizArama.Bulgu("k", sira, sira + 1, null, Pasaj("metin", emptyList(), false, false, 0)), 0, 5, "metin", "tr", 0.3), uzaklik, puan)

    private fun sira(l: List<AnlamDizini.Yer>) = l.map { it.bulgu.sira }

    @Test
    fun siniriGecenYoksaBosDoner() {
        assertTrue(EleyiciKurali.sec(listOf(aday(1, 0.44), aday(2, 0.1), aday(3, 0.4)), 0.45, 0.08).isEmpty())
        assertTrue(EleyiciKurali.sec(emptyList(), 0.45, 0.08).isEmpty())
    }

    @Test
    fun gecenlerPuanSirasindaVeSayfaBirKez() {
        val l = EleyiciKurali.sec(listOf(aday(1, 0.5), aday(2, 0.9), aday(1, 0.7), aday(3, 0.02), aday(4, null)), 0.45, 0.08)
        assertEquals(listOf(2, 1), sira(l))
        assertEquals(0.7, l[1].puan!!, 0.0)
    }

    @Test
    fun siraAnlamIleEleyicininBirlesimidir() {
        // 4'ün puanı 3'ten yüksek ama uzaklığı bilinmiyor; anlamda birinci olan 3 önüne geçer.
        val l = listOf(aday(1, 0.9, 0.9), aday(2, 0.8, 0.2), aday(3, 0.1, 0.1), aday(4, 0.7))
        assertEquals(listOf(1, 2, 3, 4), sira(EleyiciKurali.sec(l, 0.45, 0.08)))
    }

    @Test
    fun bolumSecimiYalnizListedekiNumaralariAlir() {
        assertEquals(listOf(2, 0), Istemler.bolumSecimi("<think>9</think>\n3, 1, 3, 12", 5))
        assertEquals(emptyList<Int>(), Istemler.bolumSecimi("0", 5))
        assertEquals(emptyList<Int>(), Istemler.bolumSecimi("Bilmiyorum", 5))
    }

    @Test
    fun konuSatirlariOkunur() {
        assertEquals(listOf("Örnek konu", "موضوع المثال"), Istemler.konular("1. Örnek konu\n\nموضوع المثال\nfazla satır"))
        assertEquals(emptyList<String>(), Istemler.konular("YOK."))
    }

    @Test
    fun siralamaElemez() {
        assertEquals(listOf(3, 1), sira(EleyiciKurali.sirala(listOf(aday(1, 0.01), aday(2, null), aday(3, 0.2)))))
    }

    @Test
    fun eleyiciTarifiAdindanBulunur() {
        val json = File("src/main/assets/model/tarifler.json").readText()
        val t = ModelTarifi.sec(json, ModelRolu.ELEYICI, listOf("multilingual-reranker-small-v1.2-Q8_0"))
        assertEquals(0.45, t.esik, 0.0)
        assertEquals(0.05, t.altEsik, 0.0)
        assertEquals(t, ModelTarifi.oku(tr.mehaz.app.core.database.MiniJson.oku(tr.mehaz.app.core.database.MiniJson.yaz(t.harita())) as Map<*, *>))
    }

    @Test
    fun grafikCipiIkiCevapsizDenemedenSonraBirakilir() {
        val f = File.createTempFile("grafik", null).also { it.delete() }
        val k = tr.mehaz.app.motor.GrafikKaydi(f)
        assertTrue(k.denenebilir())
        k.deneniyor(); assertTrue(k.denenebilir())
        k.calisti(); k.deneniyor(); assertTrue(k.denenebilir())
        k.deneniyor(); assertTrue(!k.denenebilir())
        k.calisti(); k.kapat(); k.calisti(); assertTrue(!k.denenebilir())
        f.delete()
    }
}
