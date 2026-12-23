package tr.mehaz.app.core.database.ders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.yedek.GeriYukleme
import tr.mehaz.app.core.database.yedek.Yedek
import tr.mehaz.app.core.database.yedek.YedekKapsami
import java.io.File

class DersDefteriTest {
    @get:Rule val klasor = TemporaryFolder()

    @Test fun yerVeTekrar() {
        KutuphaneSemasi.ac(File(klasor.root, "a.db"), File(klasor.root, "g")).use { vt ->
            val d = DersDefteri(vt)
            d.yaz("hazir:1", 3, false, 1)
            d.yaz("hazir:1", 9, true, 2)
            d.yaz("hazir:1", 2, false, 3)
            assertEquals(listOf(DersDefteri.Yer("hazir:1", 2, true, 3)), d.yerler())
            d.cevap("1-4", true, 10)
            assertTrue(d.tekrarlar(99, 9).isEmpty())
            d.cevap("1-4", false, 10)
            assertTrue(d.tekrarlar(10, 9).isEmpty())
            assertEquals(listOf("1-4"), d.tekrarlar(11, 9))
            d.cevap("1-4", true, 11)
            // Aynı gün ikinci doğru sayılmaz.
            d.cevap("1-4", true, 11)
            assertTrue(d.tekrarlar(13, 9).isEmpty())
            assertEquals(listOf("1-4"), d.tekrarlar(14, 9))
            d.cevap("1-4", false, 14)
            d.cevap("1-4", true, 15); d.cevap("1-4", true, 18)
            assertTrue(d.tekrarlar(99, 9).isEmpty())
        }
    }

    @Test fun yedekleTasinir() {
        val dosya = File(klasor.root, "a.db")
        val zip = File(klasor.root, "y.zip")
        KutuphaneSemasi.ac(dosya, File(klasor.root, "ga")).use { vt ->
            DersDefteri(vt).apply { yaz("hazir:2", 4, false, 1); cevap("2-1", false, 5) }
            Yedek.al(dosya, YedekKapsami.KISISEL, "{}", "3.4.0", File(klasor.root, "c"), zip)
        }
        KutuphaneSemasi.ac(File(klasor.root, "b.db"), File(klasor.root, "gb")).use { vt ->
            val acik = Yedek.ac(zip, File(klasor.root, "c"), File(klasor.root, "acik"))
            GeriYukleme(vt).apply { hazirla(acik.vt); uygula(acik.vt, YedekKapsami.KISISEL, File(klasor.root, "onceki.db")) }
            assertEquals(4, DersDefteri(vt).yerler().single().yer)
            assertEquals(listOf("2-1"), DersDefteri(vt).tekrarlar(6, 9))
        }
    }

    /** Kitabı kaldırılmış sorunun kaydı silinir, ötekine dokunulmaz. */
    @Test fun sorusuKalmayanYanlisSilinir() {
        KutuphaneSemasi.ac(File(klasor.root, "s.db"), File(klasor.root, "gs")).use { vt ->
            val d = DersDefteri(vt)
            d.cevap("k:x:3", false, 10); d.cevap("e1.2", false, 10)
            d.yanlisSil("k:x:3")
            assertEquals(listOf("e1.2"), d.tekrarlar(11, 9))
        }
    }
}
