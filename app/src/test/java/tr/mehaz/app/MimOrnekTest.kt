package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class MimOrnekTest {
    @Test
    fun kipKayitAdlariVeCalisanKip() {
        // K59, K60 (1.19.0): Me'haz › Bul; Mim › Sor · Sohbet · Vird. Vird Önizleme etiketlidir.
        assertEquals(listOf("bul", "tahkik", "sohbet", "vird"), MimKip.entries.map { it.kayitAdi })
        // Denetim T.3: sohbet kaydı açan kiplerin adı şema v8'in CHECK listesinde olmalı (yoksa her soru hata verir).
        val semadakiKipler = setOf("tahkik", "mutalaa", "sohbet", "vird", "ayn")
        MimKip.entries.filter { it != MimKip.BUL }.forEach { assertTrue(it.kayitAdi in semadakiKipler) }
        assertEquals(listOf(MimKip.BUL, MimKip.SOR, MimKip.SOHBET), MimKip.entries.filter { it.calisiyor })
        assertEquals(listOf(MimKip.SOR, MimKip.SOHBET, MimKip.VIRD), MimKip.entries.filter { it.mimin })
        assertEquals(Surum.V2_5, MimKip.VIRD.surum)
        // Sohbet kaydı açan kipler kendi adıyla döner; Bul sohbet açmaz (kaydı yok, Sohbet'e düşer).
        listOf(MimKip.SOR, MimKip.SOHBET, MimKip.VIRD).forEach { assertEquals(it, MimKip.kayittan(it.kayitAdi)) }
        assertEquals(MimKip.SOHBET, MimKip.kayittan("bul"))
        assertEquals(MimKip.SOHBET, MimKip.kayittan("bilinmeyen"))
        // Eski kayıtlar: Tahkik ve Mütalaa Sor'a, Ayn Sohbet'e.
        assertEquals(MimKip.SOR, MimKip.kayittan("tahkik"))
        assertEquals(MimKip.SOR, MimKip.kayittan("mutalaa"))
        assertEquals(MimKip.SOHBET, MimKip.kayittan("ayn"))
        listOf("sohbet", "tahkik", "mutalaa", "ayn", "bilinmeyen").forEach { assertEquals(Asistan.MIM, Asistan.kayittan(it)) }
        assertEquals(Asistan.VIRD, Asistan.kayittan("vird"))
        assertEquals(listOf(Asistan.MIM, Asistan.VIRD), Asistan.entries.toList())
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
