package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class MimOrnekTest {
    @Test
    fun kipKayitAdlariVeCalisanKip() {
        // Görev 6.5a: örnek sohbetler kalktı; Sohbet, Ayn (1.15.0), Tahkik ve Mütalaa (6.5c) çalışır; Vird Önizleme etiketlidir.
        assertEquals(listOf("tahkik", "mutalaa", "sohbet", "vird", "ayn"), MimKip.entries.map { it.kayitAdi })
        MimKip.entries.forEach { assertEquals(it, MimKip.kayittan(it.kayitAdi)) }
        assertEquals(MimKip.SOHBET, MimKip.kayittan("bilinmeyen"))
        assertEquals(listOf(MimKip.TAHKIK, MimKip.MUTALAA, MimKip.SOHBET, MimKip.AYN), MimKip.entries.filter { it.calisiyor })
        assertEquals(Surum.V2_5, MimKip.VIRD.surum)
        assertEquals(Surum.V2_0, MimKip.TAHKIK.surum)
        // 1.15.0: eski kayıtlar Mim'e/Vird'e, "ayn" Ayn'a; Ayn kendi model yuvasında.
        listOf("tahkik", "mutalaa", "sohbet", "bilinmeyen").forEach { assertEquals(Asistan.MIM, Asistan.kayittan(it)) }
        assertEquals(Asistan.VIRD, Asistan.kayittan("vird"))
        assertEquals(Asistan.AYN, Asistan.kayittan("ayn"))
        assertTrue(Asistan.AYN.modelYuvasi != Asistan.MIM.modelYuvasi)
        assertEquals(Asistan.MIM.modelYuvasi, Asistan.VIRD.modelYuvasi)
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
