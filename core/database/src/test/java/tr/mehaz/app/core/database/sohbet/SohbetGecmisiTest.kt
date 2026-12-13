package tr.mehaz.app.core.database.sohbet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Durum
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import java.io.File

class SohbetGecmisiTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun vt() = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))

    @Test fun sohbetMesajSirasiVeZaman() {
        vt().use { v ->
            val g = SohbetGecmisi(v)
            val s = g.yeni("sohbet", "  Abdestin   farzları nelerdir? ", zaman = 10)
            assertEquals("Abdestin farzları nelerdir?", s.baslik)
            g.ekle(s.id, Rol.BEN, "sohbet", "Abdestin farzları nelerdir?", zaman = 11)
            g.ekle(s.id, Rol.MODEL, "sohbet", "Dörttür…", Durum.DURDURULDU, etiket = "Kütüphane kaynağı değil", model = "m.gguf", zaman = 12)
            val m = g.mesajlar(s.id)
            assertEquals(listOf(0, 1), m.map { it.sira })
            assertEquals(listOf(Rol.BEN, Rol.MODEL), m.map { it.rol })
            assertEquals(Durum.DURDURULDU, m[1].durum)
            assertEquals("Kütüphane kaynağı değil", m[1].etiket)
            assertEquals("m.gguf", m[1].model)
            assertEquals("[]", m[1].kaynaklar)
            val l = g.liste()
            assertEquals(1, l.size)
            assertEquals(12L, l[0].guncelleme)
            assertEquals(2, l[0].mesajSayisi)
        }
    }

    @Test fun siralamaSabitlenenUstte() {
        vt().use { v ->
            val g = SohbetGecmisi(v)
            val a = g.yeni("sohbet", "eski", zaman = 1)
            val b = g.yeni("sohbet", "yeni", zaman = 5)
            assertEquals(listOf(b.id, a.id), g.liste().map { it.id })
            g.sabitle(a.id, true)
            assertEquals(listOf(a.id, b.id), g.liste().map { it.id })
            assertTrue(g.liste()[0].sabit)
            g.sabitle(a.id, false)
            g.ekle(a.id, Rol.BEN, "sohbet", "devam", zaman = 9)
            assertEquals(listOf(a.id, b.id), g.liste().map { it.id })
        }
    }

    @Test fun aramaBaslikVeMesajdaTurkceHarfler() {
        vt().use { v ->
            val g = SohbetGecmisi(v)
            val a = g.yeni("sohbet", "İHLAS SURESİ", zaman = 1)
            val b = g.yeni("sohbet", "Başka", zaman = 2)
            g.ekle(b.id, Rol.MODEL, "sohbet", "Işık ve namaz vakitleri")
            assertEquals(listOf(a.id), g.liste("ihlas").map { it.id })
            assertEquals(listOf(b.id), g.liste("NAMAZ").map { it.id })
            assertEquals(listOf(b.id), g.liste("ışık").map { it.id })
            assertEquals(2, g.liste("  ").size)
            assertTrue(g.liste("yok böyle").isEmpty())
            // LIKE özel karakterleri sorun çıkarmaz.
            assertTrue(g.liste("%").isEmpty())
        }
    }

    @Test fun yenidenAdlandirVeSil() {
        vt().use { v ->
            val g = SohbetGecmisi(v)
            val s = g.yeni("sohbet", "x".repeat(200))
            assertEquals(SohbetGecmisi.BASLIK_UZUNLUGU, s.baslik.length)
            assertTrue(s.baslik.endsWith("…"))
            g.ekle(s.id, Rol.BEN, "sohbet", "soru")
            assertFalse(g.yenidenAdlandir(s.id, "   "))
            assertTrue(g.yenidenAdlandir(s.id, " Yeni  ad "))
            assertEquals("Yeni ad", g.sohbet(s.id)!!.baslik)
            assertTrue(g.sil(s.id))
            assertNull(g.sohbet(s.id))
            assertEquals(0, v.tek("SELECT count(*) FROM chat_message") { it.int(0) })
            assertFalse(g.sil(s.id))
        }
    }

    @Test fun bosSorudanBaslik() {
        assertEquals("Yeni sohbet", SohbetGecmisi.baslikYap("  \n "))
    }
}
