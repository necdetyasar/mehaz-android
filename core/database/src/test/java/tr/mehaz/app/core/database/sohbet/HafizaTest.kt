package tr.mehaz.app.core.database.sohbet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.yedek.GeriYukleme
import tr.mehaz.app.core.database.yedek.Yedek
import tr.mehaz.app.core.database.yedek.YedekKapsami
import java.io.File

class HafizaTest {
    @get:Rule val klasor = TemporaryFolder()

    private fun ac(ad: String): Pair<File, Veritabani> = File(klasor.root, "$ad.db").let { it to KutuphaneSemasi.ac(it, File(klasor.root, "gecis-$ad")) }

    @Test fun ekleDuzeltDurumSil() {
        val (dosya, vt) = ac("a")
        vt.use {
            val h = Hafiza(vt)
            val k = h.ekle("promise", " Yarın çalışacağım ", "s1", 50, zaman = 10)
            assertEquals(k, h.ekle("promise", "Yarın çalışacağım", "s2", 60, zaman = 20))
            assertEquals(1, h.liste().size)
            assertFalse(h.duzelt(k.id, "  "))
            assertTrue(h.duzelt(k.id, "Sabah çalışacağım"))
            h.durumYaz(k.id, "failed")
            assertEquals(k.copy(metin = "Sabah çalışacağım", durum = "failed"), h.liste().single())
            h.ekle("goal", "GIZLIHEDEF bitirmek istiyorum", null, null)
            h.sil(h.liste().first { it.tur == "goal" }.id)
            assertEquals(1, h.liste().size)
            h.hepsiniSil()
            assertTrue(h.liste().isEmpty())
        }
        // Silinen söz dosyada da kalmaz.
        for (f in listOf(dosya, File(dosya.path + "-wal"))) if (f.exists()) assertFalse("GIZLIHEDEF" in String(f.readBytes(), Charsets.ISO_8859_1))
    }

    /** Hafıza yedeğe yalnız seçilince girer; geri yükleme cihazdaki hafızayı hiç silmez. */
    @Test fun yedegeSecilinceGirerVeGeriYuklemeSilmez() {
        val (dosya, a) = ac("a")
        a.use {
            Hafiza(a).ekle("like", "KOKULUCAY seviyorum", null, null)
            SohbetGecmisi(a).yeni("sohbet", "merhaba")
            for (kapsam in YedekKapsami.entries) for (secildi in listOf(false, true)) {
                val zip = File(klasor.root, "$kapsam-$secildi.zip")
                val m = Yedek.al(dosya, kapsam, "{}", "3.3.0", File(klasor.root, "calisma"), zip, hafiza = secildi)
                assertEquals(if (secildi) 1 else 0, m.sayilar.hafiza)
                val acik = Yedek.ac(zip, File(klasor.root, "calisma"), File(klasor.root, "acik-$kapsam-$secildi"))
                assertEquals(secildi, "KOKULUCAY" in String(acik.vt.readBytes(), Charsets.ISO_8859_1))
                val (_, b) = ac("b-$kapsam-$secildi")
                b.use {
                    Hafiza(b).ekle("goal", "Yerel hedef", null, null)
                    val g = GeriYukleme(b)
                    g.hazirla(acik.vt)
                    assertEquals(GeriYukleme.Degisim(if (secildi) 1 else 0, 0, 0), g.plan(acik.vt, kapsam).hafiza)
                    g.uygula(acik.vt, kapsam, File(klasor.root, "onceki/$kapsam-$secildi.db"))
                    assertEquals(if (secildi) 2 else 1, Hafiza(b).liste().size)
                    assertEquals(1, SohbetGecmisi(b).liste().size)
                }
            }
            assertEquals(1, Hafiza(a).liste().size)
        }
    }
}
