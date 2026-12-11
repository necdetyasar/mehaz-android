package tr.mehaz.app.core.database.arama

import org.junit.Assert.assertEquals
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson
import java.io.File

class AramaNormuTest {
    /** ARAMA.md 1: Kotlin karşılığı `normalization-tests.json`'daki bütün örnekleri aynı sonuçla geçer. */
    @Test fun butunOrneklerGecer() {
        val veri = MiniJson.oku(File(System.getProperty("mehaz.arama.veri"), "normalization-tests.json").readText()) as Map<*, *>
        val ornekler = veri["cases"] as List<*>
        assertEquals(20, ornekler.size)
        for (o in ornekler) {
            val c = o as Map<*, *>
            val kip = if (c["mode"] == "all") AramaNormu.Kip.TUM_KELIMELER else AramaNormu.Kip.TAM_IFADE
            val sonuc = AramaNormu.eslesir(c["indexed"] as String, c["query"] as String, kip)
            assertEquals("$c → '${AramaNormu.normallestir(c["indexed"] as String)}' / '${AramaNormu.normallestir(c["query"] as String)}'", c["match"], sonuc)
        }
    }

    /** Beklenen değerler normalize_reference.py'nin çıktısıdır (python3 ile alındı). */
    @Test fun baslangicUygulamasiylaAyniCikti() {
        val ornekler = mapOf(
            "Kur'an-ı Kerîm’de “İMAN” ve IŞIK; ğüşiöç ÂLİM" to "kuran i kerimde iman ve isik gusioc alim",
            "  كِتَابُ الصَّلاةِ  ـــ ١٢٣ " to "كتاب الصلاه 123",
            "ﻛﺘﺎﺏ ﷲ" to "كتاب الله",
            "a´lâ ʿİlm ʾ" to "ala ilm",
            "Straße ǅ ﬁ ½ ²" to "straße dz fi 1 2 2",
            "x\u0001kalın\u0002y" to "xkaliny",
            "" to "",
            " ;; " to "",
        )
        for ((girdi, beklenen) in ornekler) assertEquals(girdi, beklenen, AramaNormu.normallestir(girdi))
    }

    /**
     * 3.000 rastgele metin (Türkçe, Arapça, hareke, sunum biçimleri, Yunanca, işaretler): her biri başvuru
     * uygulamasıyla aynı çıktıyı verir. Vakalar `araclar/arama/normalizasyon_vakalari.py` ile üretildi.
     */
    @Test fun rastgeleMetinlerdeAyniCikti() {
        val vakalar = MiniJson.oku(File(System.getProperty("mehaz.arama.vakalar")).readText()) as List<*>
        assertEquals(3000, vakalar.size)
        val farklar = vakalar.map { it as List<*> }.filter { AramaNormu.normallestir(it[0] as String) != it[1] }
        assertEquals(farklar.take(3).toString(), 0, farklar.size)
    }
}
