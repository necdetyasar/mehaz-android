package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class MimOrnekTest {
    @Test
    fun ornekKaynaklarUydurmaDegilYerTutucudur() {
        MimKip.entries.forEach { kip ->
            (MimOrnek.baslangic(kip) + MimOrnek.cevap(9, kip, "soru")).flatMap { it.kaynaklar }.forEach {
                assertTrue("Eser adı yer tutucu olmalı: ${it.eser}", it.eser.startsWith("[") && it.eser.endsWith("]"))
                assertTrue("Künye yer tutucu içermeli: ${it.kunye}", it.kunye.contains("[Müellif]"))
            }
        }
    }

    @Test
    fun sohbetCevabiKaynakDegilEtiketiTasir() {
        assertEquals(MimOrnek.KAYNAK_DEGIL, MimOrnek.cevap(1, MimKip.SOHBET, "x").etiket)
        assertTrue(MimOrnek.cevap(1, MimKip.SOHBET, "x").kaynaklar.isEmpty())
        assertTrue(MimOrnek.cevap(1, MimKip.VIRD, "x").kaynaklar.isEmpty())
    }

    @Test
    fun tahkikCevabiOrnekOldugunuSoylerVeOcrEtiketliKaynakIcerir() {
        val c = MimOrnek.cevap(1, MimKip.TAHKIK, "Niyet")
        assertTrue(c.metin.startsWith("Örnek"))
        assertTrue(c.metin.contains("Niyet"))
        assertTrue(c.kaynaklar.any { it.kunye.contains("OCR – kontrol edilmedi") })
    }

    @Test
    fun kaynakliKiplerIkiAsamaGosterir() {
        assertEquals(2, MimOrnek.asamalar(MimKip.TAHKIK).size)
        assertEquals(listOf("Yazıyor…"), MimOrnek.asamalar(MimKip.VIRD))
    }

    @Test
    fun gecmisSuzgeci() {
        assertEquals(MimOrnek.gecmis.size, MimOrnek.gecmisSuz("Tümü").size)
        assertTrue(MimOrnek.gecmisSuz("Vird").all { it.kip == MimKip.VIRD })
        assertTrue(MimOrnek.gecmisSuz("Mim").none { it.kip == MimKip.VIRD })
    }

    @Test
    fun hicbirModelYukluGosterilmezVeSurumMesajlari() {
        // Görev 6.3: "Anlamla arama modeli" önizlemeden çıktı (Model Merkezi › Anlam modeli).
        assertEquals(2, MimOrnek.digerModeller.size)
        assertEquals("Bu özellik v2.0'da gelir.", Surum.V2_0.gelirMesaji)
        assertEquals("Bu özellik v2.5'te gelir.", Surum.V2_5.gelirMesaji)
        assertEquals("Bu özellik v3.5'te gelir.", Surum.V3_5.gelirMesaji)
    }

    @Test
    fun k42TemizligiYalnizHifzDosyalariniSiler() {
        val kok = Files.createTempDirectory("k42").toFile()
        try {
            K42Temizligi.dosyalar.forEach { java.io.File(kok, it).writeText("x") }
            java.io.File(kok, "tilavet/kari").mkdirs()
            java.io.File(kok, "tilavet/kari/001001.mp3").writeText("x")
            java.io.File(kok, "library.db").writeText("kitaplar")
            java.io.File(kok, "yedek").mkdirs()
            K42Temizligi.sil(kok)
            K42Temizligi.dosyalar.forEach { assertFalse(java.io.File(kok, it).exists()) }
            assertFalse(java.io.File(kok, "tilavet").exists())
            assertEquals("kitaplar", java.io.File(kok, "library.db").readText())
            assertTrue(java.io.File(kok, "yedek").isDirectory)
        } finally {
            kok.deleteRecursively()
        }
    }
}
