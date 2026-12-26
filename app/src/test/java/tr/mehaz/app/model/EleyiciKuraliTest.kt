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
    private fun aday(sira: Int, puan: Double?, baslik: Boolean = false, uzaklik: Double = 0.3) =
        EleyiciKurali.Aday(AnlamDizini.Yer(LafizArama.Bulgu("k", sira, sira + 1, null, Pasaj("metin", emptyList(), false, false, 0)), 0, 5, "metin", "tr", uzaklik), baslik, puan)

    private fun sira(l: List<AnlamDizini.Yer>) = l.map { it.bulgu.sira }

    @Test
    fun siniriGecenYoksaBosDoner() {
        assertTrue(EleyiciKurali.sec(listOf(aday(1, 0.44), aday(2, 0.1), aday(3, 0.4, baslik = true)), 0.45, 0.08).isEmpty())
        assertTrue(EleyiciKurali.sec(emptyList(), 0.45, 0.08).isEmpty())
    }

    @Test
    fun gecenlerPuanSirasindaVeSayfaBirKez() {
        val l = EleyiciKurali.sec(listOf(aday(1, 0.5), aday(2, 0.9), aday(1, 0.7), aday(3, 0.2), aday(4, null)), 0.45, 0.08)
        assertEquals(listOf(2, 1), sira(l))
        assertEquals(0.7, l[1].puan!!, 0.0)
    }

    @Test
    fun basligiTutanSayfaYalnizKesinCevapVarkenEklenir() {
        val l = listOf(aday(1, 0.8)) + (2..6).map { aday(it, 0.1 + it / 100.0, baslik = true) } + aday(7, 0.05, baslik = true) + aday(8, 0.3)
        assertEquals(listOf(1, 6, 5, 4), sira(EleyiciKurali.sec(l, 0.45, 0.08)))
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
        assertEquals(0.08, t.baslikEsik, 0.0)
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
