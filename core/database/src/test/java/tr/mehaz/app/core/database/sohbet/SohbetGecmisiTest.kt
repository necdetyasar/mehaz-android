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

    @Test fun devamGuncelleVeKes() {
        vt().use { v ->
            val g = SohbetGecmisi(v)
            val s = g.yeni("sohbet", "soru", zaman = 1)
            g.ekle(s.id, Rol.BEN, "sohbet", "bir", zaman = 2)
            val c = g.ekle(s.id, Rol.MODEL, "sohbet", "yarım", Durum.DURDURULDU, zaman = 3)
            g.ekle(s.id, Rol.BEN, "sohbet", "iki", zaman = 4)
            g.ekle(s.id, Rol.MODEL, "sohbet", "cevap", zaman = 5)
            // Devam et: metin büyür, durum değişir, sohbet öne gelir.
            assertTrue(g.guncelle(c.id, "yarım ve tamam", Durum.BITTI, zaman = 9))
            val m = g.mesajlar(s.id)
            assertEquals("yarım ve tamam", m[1].metin)
            assertEquals(Durum.BITTI, m[1].durum)
            assertEquals(9L, g.sohbet(s.id)!!.guncelleme)
            assertFalse(g.guncelle("yok", "x", Durum.BITTI))
            // Düzenle: 2. soru ve sonrası silinir; yeni mesaj sırayı sürdürür.
            assertEquals(2, g.kes(s.id, 2))
            assertEquals(listOf(0, 1), g.mesajlar(s.id).map { it.sira })
            assertEquals(2, g.ekle(s.id, Rol.BEN, "sohbet", "iki (düzeltildi)").sira)
            // Uzun bas › Sil: yalnız o mesajlar gider, kalanın sırası değişmez.
            assertEquals(1, g.mesajSil(listOf(c.id, "yok")))
            assertEquals(listOf(0, 2), g.mesajlar(s.id).map { it.sira })
            assertEquals(3, g.ekle(s.id, Rol.BEN, "sohbet", "üç").sira)
            // Başka sohbete dokunmaz.
            val t = g.yeni("sohbet", "öteki")
            g.ekle(t.id, Rol.BEN, "sohbet", "x")
            assertEquals(0, g.kes(s.id, 99))
            assertEquals(1, g.mesajlar(t.id).size)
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
            // 1.15.1: mesajda bulunan sohbet eşleşen parçayı taşır; başlıkta bulunanda parça yok.
            assertEquals("Işık ve namaz vakitleri", g.liste("namaz").single().eslesme)
            assertNull(g.liste("Başka").single().eslesme)
            val uzun = "a ".repeat(40) + "aranan kelime " + "b ".repeat(60)
            assertEquals("…a a a a a a a a a a a aranan kelime b b b b b b b b b b b b b b b b b b b b b b b b b b…",
                SohbetGecmisi.parca(uzun, uzun.indexOf("aranan"), 6))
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

    /** K60: yeni düzen temizliği yalnız sohbetleri siler; kitap, okuma yeri, işaret, vurgu ve ayar kalır. */
    @Test fun hepsiniSilYalnizSohbetleri() {
        vt().use { v ->
            v.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('k1','Kitap','tr','00',1)")
            v.calistir("INSERT INTO saved_passage(id,book_id,page_no,quote,terms,text_revision,created_at) VALUES('p1','k1',3,'alıntı','',1,1)")
            v.calistir("INSERT INTO position(book_id,page_no,updated_at) VALUES('k1',3,1)")
            v.calistir("INSERT INTO bookmark(id,book_id,page_no,created_at) VALUES('b1','k1',3,1)")
            v.calistir("INSERT INTO pref(key,value) VALUES('tema','sepya')")
            val g = SohbetGecmisi(v)
            repeat(3) { i ->
                val s = g.yeni(listOf("tahkik", "ayn", "sohbet")[i], "soru $i")
                g.ekle(s.id, Rol.BEN, "sohbet", "soru $i")
            }
            assertEquals(3, g.hepsiniSil())
            assertTrue(g.liste().isEmpty())
            assertEquals(0, v.tek("SELECT count(*) FROM chat_message") { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM book") { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM position") { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM bookmark") { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM pref") { it.int(0) })
            assertEquals(1, v.tek("SELECT count(*) FROM saved_passage") { it.int(0) })
            assertEquals(0, g.hepsiniSil())
        }
    }

    @Test fun bosSorudanBaslik() {
        assertEquals("Yeni sohbet", SohbetGecmisi.baslikYap("  \n "))
    }
}
