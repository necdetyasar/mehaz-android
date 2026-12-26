package tr.mehaz.app.sor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.arama.AramaNormu

/** Yapay zekânın cevabının denetimi (K101). Metinler uydurmadır. */
class SorIstemiTest {
    private val metinler = listOf(
        "Deneme kitabında mavi kapının anahtarı üç gün boyunca bahçede durur.",
        "وَالْبَابُ الْأَزْرَقُ يُفْتَحُ فِي يَوْمٍ وَلَيْلَةٍ لِلْمُقِيمِ",
    )
    private val sayfalar = metinler.map(AramaNormu::esle)
    private fun coz(c: String) = SorIstemi.cevapCoz(c, sayfalar)!!

    @Test fun alintisiGecenCumleKalirYeriBulunur() {
        val c = coz("""Tamam: {"y":[2,1],"c":[{"m":"Anahtar üç gün durur. [1]","n":1,"k":"anahtarı üç gün boyunca"},{"m":"Kapı açılır.","n":"2","k":"يفتح في يوم وليلة"}]}""")
        assertEquals(listOf(1, 0), c.sayfalar)
        assertEquals(listOf("Anahtar üç gün durur.", "Kapı açılır."), c.cumleler.map { it.metin })
        assertEquals("anahtarı üç gün boyunca", metinler[0].substring(c.cumleler[0].yer))
        assertEquals(0, c.atilan)
    }

    @Test fun uydurmaAlintiGosterilmez() {
        val c = coz("""{"y":[1],"c":[{"m":"Anahtar beş gün durur.","n":1,"k":"anahtarı beş gün boyunca"},{"m":"Kaynaksız.","n":1,"k":""},{"m":"Numarasız.","k":"olmayan bir alıntı metni"}]}""")
        assertTrue(c.cumleler.isEmpty())
        assertEquals(3, c.atilan)
        assertEquals(listOf(0), c.sayfalar)
    }

    @Test fun yanlisNumaraAlintininSayfasinaDuzelir() {
        val c = coz("""{"y":[],"c":[{"m":"Anahtar durur.","n":7,"k":"mavi kapının anahtarı üç gün"}]}""")
        assertEquals(0, c.cumleler.single().sayfa)
        assertEquals("250 adım.", coz("""{"y":[1],"c":[{"n":1,"k":"mavi kapının anahtarı", "m": 250 adım."}]}""").cumleler.single().metin)
        // Cevabın sayfası listede hep vardır; olmayan numara düşer.
        assertEquals(listOf(0), c.sayfalar)
        assertEquals(listOf(1), coz("""{"y":[0,2,99,"x"],"c":[]}""").sayfalar)
    }

    @Test fun oncesiAtilanCumleBaglaclaBaslamaz() {
        val c = coz("""{"y":[1],"c":[{"m":"Uydurma.","n":1,"k":"olmayan bir alıntı metni"},{"m":"Ayrıca ışık değil anahtar üç gün durur.","n":1,"k":"anahtarı üç gün boyunca"}]}""")
        assertEquals("Işık değil anahtar üç gün durur.", c.cumleler.single().metin)
    }

    @Test fun okunamayanCevap() {
        assertNull(SorIstemi.cevapCoz("bozuk", sayfalar))
        assertNull(SorIstemi.cevapCoz("{\"y\":[1", sayfalar))
        assertNull(SorIstemi.sorguCoz("""{"x":1}"""))
        assertNull(SorIstemi.hazirlikCoz("[]", 3))
    }

    @Test fun ifadelerVeHazirlik() {
        assertEquals(listOf("mavi kapı", "الباب الأزرق"), SorIstemi.sorguCoz("""```json {"g":["mavi kapı",""],"t":["mavi kapı"],"a":["الباب الأزرق",3]} ```"""))
        assertEquals(emptyList<String>(), SorIstemi.sorguCoz("""{"g":[],"t":[],"a":[]}"""))
        val h = SorIstemi.hazirlikCoz("""{"1":["Kapı ne renk?"],"2":[],"9":["fazla soru"]}""", 3)!!
        // Üçüncü sayfa cevapta yok: hazır sayılmaz, yeniden sorulur.
        assertEquals(mapOf(0 to listOf("Kapı ne renk?"), 1 to emptyList<String>()), h)
    }

    @Test fun istekSoruVeNumaraliSayfalardir() {
        assertEquals("Soru: Kapı ne renk?\n\n[1] (Kitap)\na\n\n[2] (Öteki)\nb", SorIstemi.cevapSorusu("Kapı ne renk?", listOf("Kitap" to "a", "Öteki" to "b")))
    }
}
