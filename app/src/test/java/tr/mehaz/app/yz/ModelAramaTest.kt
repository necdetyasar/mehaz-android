package tr.mehaz.app.yz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.yz.ModelArama.Uygunluk
import java.io.File
import java.security.MessageDigest

/** Telefon modeli arama, uygunluk ve onarma (4.3.0, K106). Örnek cevaplar uydurmadır. */
class ModelAramaTest {
    private val telefon = ModelArama.Telefon(bellek = 12_000_000_000, yer = 50_000_000_000)

    @Test fun uygunlukBellegeVeYereGore() {
        assertEquals(listOf(Uygunluk.UYGUN, Uygunluk.YAVAS, Uygunluk.SIGMAZ), listOf(5_100_000_000, 7_000_000_000, 11_000_000_000).map(telefon::uygunluk))
        assertEquals(Uygunluk.YER_YOK, ModelArama.Telefon(12_000_000_000, 1_000_000_000).uygunluk(2_000_000_000))
    }

    /** Listede yalnız bu telefonda çalışacak modeller durur (4.3.1, K107): sığmayan, açılmayan ve tekrar eden görünmez. */
    @Test fun aramaCevabi() {
        fun m(ad: String, ek: String) = """{"id":"$ad",$ek}"""
        val gguf = """"gguf":{"total":4000000000,"architecture":"abc","chat_template":"{{ m }}"}"""
        val json = listOf(
            m("a/Model-GGUF", """"gated":false,"pipeline_tag":"translation",$gguf"""),
            m("a/Kapali-GGUF", """"gated":"manual",$gguf"""),
            m("a/Ses-GGUF", """"gated":false,"pipeline_tag":"automatic-speech-recognition",$gguf"""),
            m("b/Sablonsuz.i1-GGUF", """"gated":false,"gguf":{"total":4000000000,"architecture":"abc"}"""),
            m("b/Ek-LoRA-GGUF", """"gated":false,"gguf":{"total":27000000,"architecture":"abc","chat_template":"{{ m }}"}"""),
            m("b/Dosyasiz", """"gated":false"""),
            m("c/MODEL.i1-GGUF", """"gated":false,$gguf"""),
            m("d/model-Q4_K_M-GGUF", """"gated":false,$gguf"""),
            m("c/Buyuk-GGUF", """"gated":false,"gguf":{"total":30000000000,"architecture":"abc","chat_template":"{{ m }}"}"""),
            m("c/Model-Uncensored-GGUF", """"gated":false,$gguf"""),
        ).joinToString(",", "[", "]")
        val l = ModelArama.bulunanlar(json, telefon, degismisler = false) { _, sablon -> sablon.isNotEmpty() }
        assertEquals(listOf("a/Model-GGUF" to Uygunluk.UYGUN), l.map { it.depo to it.uygunluk })
        // Adıyla arayan, değiştirilmiş olanı da bulur.
        assertEquals(2, ModelArama.bulunanlar(json, telefon, degismisler = true) { _, sablon -> sablon.isNotEmpty() }.size)
        assertEquals(2_600_000_000, l[0].bayt)
    }

    private fun depo(vararg dosya: Pair<String, Long>) =
        """{"siblings":[{"rfilename":"README.md","size":5},${dosya.joinToString(",") { (ad, boy) -> """{"rfilename":"$ad","lfs":{"sha256":"${"a".repeat(64)}","size":$boy}}""" }}]}"""

    @Test fun depodanUygunDosyaSecilir() {
        fun ilk(vararg d: Pair<String, Long>) = ModelArama.secenekler("x/M-GGUF", depo(*d), telefon).first().let { it.dosya.dosya to it.uygunluk }
        assertEquals("M-Q4_K_M.gguf" to Uygunluk.UYGUN, ilk("M-Q8_0.gguf" to 5_000_000_000, "M-Q4_K_M.gguf" to 3_000_000_000, "mmproj-M.gguf" to 9, "M-F16-00001-of-00002.gguf" to 9))
        // Q4 sığmıyorsa sığanların en büyüğü; hiçbiri sığmıyorsa en küçüğü gösterilir.
        assertEquals("M-Q3_K_S.gguf" to Uygunluk.YAVAS, ilk("M-Q4_K_M.gguf" to 11_000_000_000, "M-Q3_K_S.gguf" to 9_000_000_000, "M-Q2_K.gguf" to 7_000_000_000))
        assertEquals("M-Q2_K.gguf" to Uygunluk.SIGMAZ, ilk("M-Q4_K_M.gguf" to 20_000_000_000, "M-Q2_K.gguf" to 15_000_000_000))
        assertEquals(emptyList<Any>(), ModelArama.secenekler("x/M", depo("mmproj-M.gguf" to 9, "M-Repair-LoRA.gguf" to 9, "adapter.gguf" to 9), telefon))
    }

    @Test fun telefonModelininTarifi() {
        val t = TelefonTarifi.oku(File("src/main/assets/model/telefon.json").readText())
        val o = t.oneri
        assertTrue(o.bayt > 1_000_000_000 && Regex("[0-9a-f]{64}").matches(o.ozet) && o.dosya.endsWith(".gguf") && !o.tamam)
        assertEquals(o, TelefonDosyasi.oku(o.yaz()))
        assertTrue(tr.mehaz.app.ag.Ag.izinli(tr.mehaz.app.ag.Ag.Is.DOSYA, "https://huggingface.co/${o.depo}/resolve/main/${o.dosya}"))
        assertTrue(t.istem("نص", "tr").let { "Turkish" in it && it.endsWith("نص") && "{" !in it })
        assertTrue("Arabic" in t.istem("soru", "ar"))
    }

    /** Kullanıcının elindeki bozuk dosyanın yalnız bozuk yerleri yeniden iner. */
    @Test fun bozukParcalarBulunur() {
        val veri = ByteArray(25) { it.toByte() }
        val ozetler = veri.toList().chunked(10).map { TelefonTarifi.onalti(MessageDigest.getInstance("SHA-256").digest(it.toByteArray())).take(16) }
        val t = TelefonTarifi(TelefonDosyasi("M", "x/M", "M.gguf", 25, "o"), 10, ozetler, "", emptyMap(), "")
        val f = File.createTempFile("model", null)
        try {
            f.writeBytes(veri)
            assertEquals(emptyList<Any>(), t.bozukParcalar(f) {})
            veri[3] = 99; veri[24] = 99
            f.writeBytes(veri)
            assertEquals(listOf(0L to 10, 20L to 5), t.bozukParcalar(f) {})
        } finally {
            f.delete()
        }
    }

    @Test fun denemeCevirisi() {
        assertTrue(TelefonModeli.ceviriMi("İlim nurdur, cehalet karanlıktır."))
        assertFalse(TelefonModeli.ceviriMi("العلم نور والجهل ظلام."))
        assertFalse(TelefonModeli.ceviriMi(""))
        assertFalse(TelefonModeli.ceviriMi("Translate ".repeat(40)))
    }
}
