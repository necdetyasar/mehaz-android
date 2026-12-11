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
        assertTrue(MimOrnek.cevap(1, MimKip.NIDA, "x").kaynaklar.isEmpty())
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
        assertEquals(listOf("Yazıyor…"), MimOrnek.asamalar(MimKip.NIDA))
    }

    @Test
    fun gecmisSuzgeci() {
        assertEquals(MimOrnek.gecmis.size, MimOrnek.gecmisSuz("Hepsi").size)
        assertTrue(MimOrnek.gecmisSuz("Nida").all { it.kip == MimKip.NIDA })
        assertTrue(MimOrnek.gecmisSuz("MİM").none { it.kip == MimKip.NIDA })
    }

    @Test
    fun hicbirModelYukluGosterilmezVeSurumMesajlari() {
        assertEquals(4, MimOrnek.modeller.size)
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
