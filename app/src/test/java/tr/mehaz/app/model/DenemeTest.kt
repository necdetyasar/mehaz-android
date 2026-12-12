package tr.mehaz.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.llm.ModelOzeti
import tr.mehaz.app.llm.UretimOlcumu

class DenemeTest {
    private val arapHarfi = Regex("[\\u0600-\\u06FF]")

    @Test
    fun onTurkceOnArapcaSoru() {
        assertEquals(10, DenemeSorulari.dil(DenemeSorulari.Dil.TURKCE).size)
        assertEquals(10, DenemeSorulari.dil(DenemeSorulari.Dil.ARAPCA).size)
        assertEquals((1..20).toList(), DenemeSorulari.hepsi.map { it.no })
        DenemeSorulari.dil(DenemeSorulari.Dil.ARAPCA).forEach { assertTrue(it.metin, arapHarfi.containsMatchIn(it.metin)) }
        DenemeSorulari.dil(DenemeSorulari.Dil.TURKCE).forEach { assertFalse(it.metin, arapHarfi.containsMatchIn(it.metin)) }
        assertEquals(20, DenemeSorulari.hepsi.map { it.metin }.toSet().size)
    }

    @Test
    fun medyan() {
        assertNull(DenemeRaporu.medyan(emptyList()))
        assertEquals(2.0, DenemeRaporu.medyan(listOf(3.0, 1.0, 2.0))!!, 0.0)
        assertEquals(2.5, DenemeRaporu.medyan(listOf(4.0, 1.0, 2.0, 3.0))!!, 0.0)
    }

    @Test
    fun procSatiriOkunur() {
        val s = "Name:\tx\nVmHWM:\t  204800 kB\nVmRSS:\t  102400 kB\n"
        assertEquals(102400L * 1024, CihazOlcumu.procKb(s, "VmRSS"))
        assertEquals(204800L * 1024, CihazOlcumu.procKb(s, "VmHWM"))
        assertNull(CihazOlcumu.procKb(s, "VmSwap"))
    }

    @Test
    fun raporOlcumleriVeKaynakUyarisiniTasir() {
        val c = CihazOlcumu(6L shl 30, 12L shl 30, 300L shl 20, false, 1L shl 30, 2L shl 30, 31.5, 80, 0, 0.3f)
        val o = ModelOzeti.coz("qwen 4B Q4_K\tqwen3\tQwen\t2900000000\t4000000000\t32768\t4096\t1", "q.gguf")
        val tr = DenemeSorulari.hepsi[0]
        val ar = DenemeSorulari.hepsi[10]
        val k = DenemeKaydi(
            cihaz = "Xiaomi 14", uygulamaSurumu = "1.6.0 (42)", motor = "llama.cpp abc", ozet = o,
            baglam = 4096, isParcacigi = 4, enCok = 256, yuklemeMs = 4200,
            yuklemeOncesi = c, yuklemeSonrasi = c, son = c,
            sonuclar = listOf(
                SoruSonucu(tr, UretimOlcumu(30, 11, 500, 1500, "cevap | çizgi", false, uretimMs = 1000, soruIslemeMs = 300)),
                SoruSonucu(ar, null, "Soru bağlama sığmadı."),
            ),
        )
        val r = DenemeRaporu.markdown(k)
        assertTrue(r.contains("Kütüphane kaynağı değil"))
        assertTrue(r.contains("| 1 | Türkçe | 30 | 0.50 sn | 10.0 | 11 | 1.50 sn |  |"))
        assertTrue(r.contains("| 11 | Arapça | ? | ? | ? | ? | ? | Soru bağlama sığmadı. |"))
        assertTrue(r.contains("Yükleme: 4.20 sn"))
        assertTrue(r.contains("Türkçe: 1 cevap · üretim 10.0 belirteç/sn"))
        assertTrue(r.contains("Arapça: 0 cevap"))
    }
}

class GuvenliAdTest {
    @Test
    fun dosyaAdiTemizlenir() {
        assertEquals("gemma-4-E4B-it-Q4_K_M.gguf", ModelDenemesi.guvenliAd("gemma-4-E4B-it-Q4_K_M.gguf"))
        assertEquals("a_b_c.gguf", ModelDenemesi.guvenliAd("a b c"))
        assertEquals("model.gguf", ModelDenemesi.guvenliAd("../..gguf"))
        assertEquals("Qwen3.5-4B.gguf", ModelDenemesi.guvenliAd("Qwen3.5-4B.GGUF"))
        assertEquals("x.gguf", ModelDenemesi.guvenliAd("dir/x"))
    }
}
