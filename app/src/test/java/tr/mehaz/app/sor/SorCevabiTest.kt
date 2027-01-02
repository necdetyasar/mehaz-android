package tr.mehaz.app.sor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.arama.SorArama
import tr.mehaz.app.yz.YapayZeka

/** Sor'un akışı: yapay zekâya ulaşılamayınca da bulunan yerler görünür (4.1.1'de ekran boş kalıyordu, K103). */
class SorCevabiTest {
    private fun yer(id: Long, metin: String) = SorArama.Yer(id, "k$id", "Kitap $id", id.toInt(), 10 + id.toInt(), null, 0, metin)
    private val sayfalar = listOf(yer(1, "Birinci sayfada abdestin farzları dörttür denir."), yer(2, "İkinci sayfada niyet müstehaptır denir ve yüz yıkamak farzdır denir."), yer(3, "Üçüncü sayfa başka şeyden söz eder."))
    private val aranan = ArrayList<List<String>>()
    private fun sor(telefon: (() -> String?)? = null, yz: (String) -> String) =
        SorServisi.cevapla("abdestin farzları", { true }, {}, { sistem, _, _ -> yz(sistem) }, { aranan += it; sayfalar }, telefon)
    private fun yok(): Nothing = throw YapayZeka.Durdu(YapayZeka.Sebep.AG, "İnternet yok.")

    @Test fun ilkIstekteUlasilamazsaYerlerGorunur() {
        val r = sor { yok() }
        assertEquals(listOf("k1", "k2", "k3"), r.gosterilecek.map { it.bulgu.kitap })
        assertEquals("İnternet yok.", r.not!!.message)
        assertEquals(listOf(emptyList<String>()), aranan)
    }

    @Test fun cevaptaUlasilamazsaYadaOkunamazsaYerlerGorunur() {
        assertEquals(3, sor { if (it == SorIstemi.SORGU) """{"g":["farz"],"t":[],"a":[]}""" else yok() }.gosterilecek.size)
        val r = sor { if (it == SorIstemi.SORGU) """{"g":["farz"],"t":[],"a":[]}""" else "bozuk" }
        assertEquals(3, r.gosterilecek.size)
        assertEquals(YapayZeka.Sebep.YOGUN, r.not!!.sebep)
    }

    @Test fun telefondakiModelSoruyuCevirir() {
        assertEquals(3, sor(telefon = { "فروض الوضوء" }) { yok() }.gosterilecek.size)
        assertEquals(listOf(emptyList(), listOf("فروض الوضوء")), aranan)
        // Telefondaki model de çeviremezse sorunun kelimeleriyle aranır.
        assertEquals(3, sor(telefon = { null }) { yok() }.gosterilecek.size)
        assertEquals(emptyList<String>(), aranan.last())
    }

    @Test fun cumlelerKendiYerindeGorunur() {
        val r = sor { if (it == SorIstemi.SORGU) """{"g":["farz"],"t":[],"a":[]}""" else """{"y":[1,2],"c":[{"n":2,"k":"niyet müstehaptır denir","m":"Niyet müstehaptır."},{"n":2,"k":"yüz yıkamak farzdır denir","m":"Yüzü yıkamak farzdır."}]}""" }
        assertEquals(listOf("k2", "k1"), r.gosterilecek.map { it.bulgu.kitap })
        assertEquals(listOf("Niyet müstehaptır.", "Yüzü yıkamak farzdır."), r.yerler[0].cumleler)
        assertTrue(r.yerler[0].terimler.size >= 2 && r.yerler[1].cumleler.isEmpty())
    }

    @Test fun devamSorusuOncekiyleBirlesir() {
        var giden = ""
        assertEquals("Seferî olan kimse orucu nasıl tutar?", SorServisi.birlestir("Oruç nasıl tutulur?", "peki seferî olan?") { sistem, istek ->
            assertEquals(SorIstemi.DEVAM, sistem); giden = istek
            """{"s":"Seferî olan kimse orucu nasıl tutar?"}"""
        })
        assertEquals("Önceki soru: Oruç nasıl tutulur?\nDevamı: peki seferî olan?", giden)
        // Ulaşılamazsa ya da okunamazsa iki soru birlikte aranır.
        assertEquals("Oruç nasıl tutulur? peki seferî olan?", SorServisi.birlestir("Oruç nasıl tutulur?", "peki seferî olan?") { _, _ -> yok() })
        assertEquals("a? b?", SorServisi.birlestir("a?", "b?") { _, _ -> """{"s":""}""" })
    }

    @Test fun cevapYoksaYakinYerlerIstenince() {
        val r = sor { if (it == SorIstemi.SORGU) """{"g":["farz"],"t":[],"a":[]}""" else """{"y":[],"c":[]}""" }
        assertEquals(0, r.gosterilecek.size)
        assertEquals(3, r.yakin.size)
    }
}
