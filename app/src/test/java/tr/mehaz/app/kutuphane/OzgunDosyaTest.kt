package tr.mehaz.app.kutuphane

import android.content.Context
import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Saklanan orijinallerin dizini klasörle hep aynı kalır (4.3.0). */
class OzgunDosyaTest {
    @get:Rule val klasor = TemporaryFolder()

    private val app: Context by lazy {
        object : ContextWrapper(null) {
            override fun getFilesDir(): File = klasor.root
        }
    }
    private fun sha(n: Int) = "%064x".format(n)
    private fun dosya(metin: String) = klasor.newFile().apply { writeText(metin) }

    @Test fun dizinKlasorleAyniKalir() {
        OzgunDosya.yedektenGeldi(emptyMap())
        assertEquals(0, OzgunDosya.hepsi(app).size)
        assertEquals(OzgunDosya.Sonuc.SAKLANDI, OzgunDosya.sakla(app, sha(1), listOf(dosya("metin")), DosyaTuru.TXT, "a.txt"))
        assertEquals(OzgunDosya.Sonuc.SAKLANDI, OzgunDosya.sakla(app, sha(2), listOf(dosya("1"), dosya("2")), DosyaTuru.GORSEL, null))
        assertEquals(OzgunDosya.Sonuc.SAKLANDI, OzgunDosya.sikistirSakla(app, sha(3), dosya("{}"), "kitap", 42, null))
        assertEquals("a.txt", OzgunDosya.bul(app, sha(1))!!.ad)
        assertEquals(2, OzgunDosya.bul(app, sha(2))!!.dosyalar.size)
        assertEquals(sha(3), OzgunDosya.samile(app, 42)!!.sha)
        assertEquals(OzgunDosya.Sonuc.ZATEN, OzgunDosya.sikistirSakla(app, sha(3), dosya("{}"), "kitap", 42, null))

        OzgunDosya.kitapSilindi(app, sha(3), "Silinen", "cat-01")
        assertEquals("Silinen", OzgunDosya.samile(app, 42)!!.silinenBaslik)
        // Dizin baştan okununca da aynısı.
        fun ozet() = OzgunDosya.hepsi(app).map { listOf(it.sha, it.dosyalar, it.fotograf, it.ad, it.silinenBaslik, it.silinenDal, it.samile) }.toSet()
        val once = ozet()
        OzgunDosya.yedektenGeldi(emptyMap())
        assertEquals(once, ozet())

        OzgunDosya.sil(app, sha(3))
        assertNull(OzgunDosya.samile(app, 42))
        assertNull(OzgunDosya.bul(app, sha(3)))
        assertFalse(File(klasor.root, "ozgun").list()!!.any { it.startsWith(sha(3)) })
        assertNull(OzgunDosya.bul(app, null))
        assertEquals(2, OzgunDosya.hepsi(app).size)
    }

    /** Aynı Şamile kitabının iki dosyası varsa biri silinince öteki bulunur. */
    @Test fun samileIkiDosya() {
        OzgunDosya.yedektenGeldi(emptyMap())
        OzgunDosya.sikistirSakla(app, sha(4), dosya("a"), "x", 7, null)
        OzgunDosya.sikistirSakla(app, sha(5), dosya("b"), "x", 7, null)
        OzgunDosya.sil(app, OzgunDosya.samile(app, 7)!!.sha)
        assertTrue(OzgunDosya.samile(app, 7) != null)
    }
}
