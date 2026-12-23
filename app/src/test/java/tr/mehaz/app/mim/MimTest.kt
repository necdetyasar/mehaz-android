package tr.mehaz.app.mim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.SorDuzeni
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.Pasaj
import java.io.File

class MimTest {
    private val hazir = File("src/main/assets/mim/tarifler.json").readText()

    @Test
    fun butunHazirTariflerOkunur() {
        val l = (MiniJson.oku(hazir) as Map<*, *>)["tarifler"] as List<*>
        assertTrue(l.size >= 5)
        l.forEach { t ->
            val m = t as Map<*, *>
            assertNotNull(ModelRolu.of(m["rol"]))
            ModelTarifi.oku(m)
        }
    }

    @Test
    fun modelDosyaAdindanVeyaKunyesindenTaninir() {
        val a = ModelTarifi.sec(hazir, ModelRolu.ANLAM, listOf("embeddinggemma-300M-Q8_0", "Embeddinggemma 300m", "gemma-embedding"))
        assertEquals("task: search result | query: Oruç nedir?", a.soruMetni("Oruç nedir?"))
        assertEquals("title: none | text: metin", a.belgeMetni(null, "metin"))
        assertEquals("title: Oruç bahsi | text: metin", a.belgeMetni("Oruç bahsi", "metin"))
        // Dosya adı değişmiş olsa da künyedeki mimariden.
        assertEquals(a, ModelTarifi.sec(hazir, ModelRolu.ANLAM, listOf("model", "", "gemma-embedding")))
        assertEquals(ModelTarifi.Havuz.SON, ModelTarifi.sec(hazir, ModelRolu.ANLAM, listOf("Qwen3-Embedding-0.6B-Q8_0")).havuz)
    }

    @Test
    fun listedeOlmayanModelGenelAyarlaCalisir() {
        val t = ModelTarifi.sec(hazir, ModelRolu.ANLAM, listOf("yepyeni-model", "bert"))
        assertEquals(ModelTarifi(), t)
        assertEquals("Oruç nedir?", t.soruMetni("Oruç nedir?"))
        assertEquals("metin", t.belgeMetni(null, "metin"))
        assertEquals("Oruç: metin", t.belgeMetni("Oruç", "metin"))
        // Anlam tarifi Dil modeline uygulanmaz.
        assertEquals(ModelTarifi(), ModelTarifi.sec(hazir, ModelRolu.DIL, listOf("embeddinggemma")))
    }

    @Test
    fun metindekiYerTutucuBaslikSayilmaz() {
        assertEquals("A: {baslik} yazısı", ModelTarifi().belgeMetni("A", "{baslik} yazısı"))
    }

    @Test
    fun bozukTarifReddedilir() {
        for (j in listOf("""{"soru":"sabit"}""", """{"havuz":"x"}""", """{"enCok":5}""", """{"belge":3}""")) {
            assertThrows(IllegalArgumentException::class.java) { ModelTarifi.oku(MiniJson.oku(j) as Map<*, *>) }
        }
    }

    @Test
    fun modelKaydiYazilipOkunur() {
        val k = ModelKaydi("ab".repeat(32), ModelRolu.ANLAM, "ad", "ad.gguf", 5_000_000_000, "bert", "bert 0.3B", 768, ModelTarifi(basliksiz = "none", havuz = ModelTarifi.Havuz.CLS, ceviri = "x"), "uyarı")
        assertEquals(k, ModelKaydi.oku(k.json()))
        assertThrows(IllegalArgumentException::class.java) { ModelKaydi.oku(k.copy(id = "../x").json()) }
        // 3.4.0 (K90): dinleme ve ses modeli birkaç dosyadır; dosya adı klasör dışını gösteremez.
        val s = ModelKaydi("cd".repeat(32), ModelRolu.DINLEME, "ad", "encoder.onnx", 30, "onnx", "", 1, ModelTarifi(), dosyalar = listOf("encoder.onnx" to 10L, "tokens.txt" to 20L))
        assertEquals(s, ModelKaydi.oku(s.json()))
        assertThrows(IllegalArgumentException::class.java) { ModelKaydi.oku(s.copy(dosyalar = listOf("../../x" to 1L)).json()) }
    }

    @Test
    fun ceviriDenetlenir() {
        assertEquals("ما حكم سؤر الهرة؟", MimIstemleri.ceviriyiDenetle("\n1. \"ما حكم سؤر الهرة؟\"\nAçıklama: kedi"))
        assertEquals("ما هو الصوم؟", MimIstemleri.ceviriyiDenetle("<think>düşün</think>\nما هو الصوم؟"))
        assertNull(MimIstemleri.ceviriyiDenetle("Kedinin artığı temizdir."))
        assertNull(MimIstemleri.ceviriyiDenetle("Arapçası şudur ve şöyle yazılır: ما هو"))
        assertNull(MimIstemleri.ceviriyiDenetle(""))
        assertNull(MimIstemleri.ceviriyiDenetle("كلام ".repeat(100)))
    }

    private fun yer(kitap: String, sira: Int, dil: String) =
        AnlamDizini.Yer(LafizArama.Bulgu(kitap, sira, sira + 1, null, Pasaj("m", emptyList(), false, false, 0), 0), 0, 1, "m", dil, 0.1)

    @Test
    fun ikiDilSiraylaBirlesirAyniSayfaTekrarlanmaz() {
        val l = SorDuzeni.birlestir(listOf(yer("t", 1, "tr"), yer("k", 5, "tr"), yer("t", 2, "tr")), listOf(yer("k", 5, "ar"), yer("a", 1, "ar")))
        assertEquals(listOf("t" to 1, "k" to 5, "a" to 1, "t" to 2), l.map { it.bulgu.kitap to it.bulgu.sira })
    }

    @Test
    fun isaretlerYazilipOkunur() {
        val m = mapOf(SonucIsaretleri.Anahtar("m", "soru \"a\"", "k", 3) to true, SonucIsaretleri.Anahtar("m", "b", "k", 4) to false)
        assertEquals(m, IsaretBicimi.coz(IsaretBicimi.yaz(m)))
    }

    @Test
    fun taramaIsidaVePildeBekler() {
        val yer = 10L shl 30
        assertNull(TaramaKurali.beklemeSebebi(0, 80, false, false, yer))
        assertNotNull(TaramaKurali.beklemeSebebi(3, 80, true, false, yer))
        assertNotNull(TaramaKurali.beklemeSebebi(0, 30, false, false, yer))
        assertNull(TaramaKurali.beklemeSebebi(0, 31, false, false, yer))
        assertNull(TaramaKurali.beklemeSebebi(0, 10, true, true, yer))
        assertNotNull(TaramaKurali.beklemeSebebi(0, 80, false, true, yer))
        assertNotNull(TaramaKurali.beklemeSebebi(0, 80, true, false, 1L shl 20))
        // Yalnız şarjda (3.5.0, K92): şarjda sürer, şarjda değilken bekler.
        assertNotNull(TaramaKurali.beklemeSebebi(0, 90, false, false, yer, yalnizSarj = true))
        assertNull(TaramaKurali.beklemeSebebi(0, 90, true, false, yer, yalnizSarj = true))
        assertNull(TaramaKurali.kalanDakika(5_000, 100, 1000))
        assertEquals(11, TaramaKurali.kalanDakika(60_000, 100, 1000))
    }
}
