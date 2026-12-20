package tr.mehaz.app.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * OCR satır düzeni (Paket B). Girdiler uydurma deneme sayfalarının (src/test/pdf) görüntüsünden yerel Tesseract ile
 * alınmış satırlardır (src/test/ocr; güven, kutu, paragraf, metin). Kitap verisi yoktur.
 */
class OcrDuzeniTest {

    private val klasor = File(System.getProperty("mehaz.ocr.ornekler") ?: "src/test/ocr")

    private fun oku(ad: String): List<OcrSatiri> = File(klasor, "$ad.txt").readLines().filter { it.isNotBlank() }.map { l ->
        val p = l.split('\t', limit = 7)
        OcrSatiri(p[6], p[0].toFloat(), p[1].toInt(), p[2].toInt(), p[3].toInt(), p[4].toInt(), p[5] == "1")
    }

    @Test fun harekeGurultusuAtilir() {
        val s = OcrDuzeni.duzenle(oku("harekeli_ara"))
        val metin = s.satirlar.joinToString("\n") { it.metin }
        // Harekelerden doğan kısa, düşük güvenli "satırlar" atılır.
        assertFalse(metin, metin.contains("سم >< م2"))
        assertFalse(metin, metin.contains("عرنر"))
        assertFalse(metin, metin.contains("نك سس"))
        // Gövde satırları kalır.
        assertTrue(metin, metin.contains("لا يجوز رفع الحدث إلا بالماء المطلق"))
        assertTrue(metin, metin.contains("والصلاة والسلام"))
        assertTrue(metin, metin.contains("رواه أبو داود عنه"))
        assertTrue(s.atilanSatir >= 4)
        assertTrue("${s.guven}", s.guven in 50..90)
    }

    @Test fun turkceSatirlarVeParagraflar() {
        val s = OcrDuzeni.duzenle(oku("turkce_tur"))
        assertEquals(4, s.satirlar.size)
        assertTrue(s.satirlar[0].paragrafBasi)
        assertFalse(s.satirlar[1].paragrafBasi)
        assertTrue(s.satirlar[2].paragrafBasi)
        assertTrue(s.guven >= 90)
        assertTrue(s.satirlar.none { it.baslik })
    }

    @Test fun karmaSayfa() {
        val s = OcrDuzeni.duzenle(oku("karma_tur_ara"))
        val metin = s.satirlar.joinToString("\n") { it.metin }
        assertTrue(metin, metin.any { Yazi.arapHarfMi(it.code) })
        assertTrue(metin, metin.any { Yazi.latinHarfMi(it.code) })
        // Yön işaretleri temizlenir.
        assertFalse(metin.any { it == '\u200F' || it == '\u200E' })
    }

    @Test fun bosVeGurultuluSayfa() {
        assertEquals(0, OcrDuzeni.duzenle(emptyList()).satirlar.size)
        val s = OcrDuzeni.duzenle(listOf(OcrSatiri("2 ... |", 80f, 0, 0, 100, 30), OcrSatiri("abc def", 10f, 0, 40, 100, 70)))
        assertEquals(0, s.satirlar.size)
        assertEquals(0, s.guven)
    }

    @Test fun baslikBoyundanAnlasilir() {
        val l = listOf(
            OcrSatiri("Birinci Bölüm", 90f, 100, 0, 600, 80),
            OcrSatiri("Bu satır gövde metnidir ve uzunca bir cümle taşır.", 92f, 50, 150, 1500, 195, true),
            OcrSatiri("İkinci gövde satırı da burada devam eder efendim.", 91f, 50, 210, 1500, 255),
            OcrSatiri("Üçüncü gövde satırı da burada devam eder efendim.", 93f, 50, 270, 1500, 315),
        )
        val s = OcrDuzeni.duzenle(l)
        assertTrue(s.satirlar[0].baslik)
        assertTrue(s.satirlar.drop(1).none { it.baslik })
    }

    @Test fun ikiSutunMotorSirasiylaKalir() {
        // Motor (PSM_AUTO) blok blok verir: önce sağ sütun, sonra sol sütun. Satırlar üst kenara göre dizilmez.
        val sag = (0 until 4).map { OcrSatiri("قال المصنف رحمه الله سطر $it", 90f, 800, 100 + it * 60, 1500, 145 + it * 60, it == 0) }
        val sol = (0 until 4).map { OcrSatiri("وهذا هو القول الذي عليه سطر $it", 90f, 50, 100 + it * 60, 750, 145 + it * 60, it == 0) }
        val s = OcrDuzeni.duzenle(sag + sol)
        assertEquals((sag + sol).map { it.metin }, s.satirlar.map { it.metin })
        assertTrue(s.satirlar[4].paragrafBasi) // ikinci sütun yeni paragrafla başlar
    }

    @Test fun dilSecimi() {
        assertEquals(OcrDuzeni.TURKCE, OcrDuzeni.dilSec("Temizlik bahsinde önce suyun kısımları anlatılır."))
        assertEquals(OcrDuzeni.ARAPCA, OcrDuzeni.dilSec("قال المصنف رحمه الله لا يجوز رفع الحدث"))
        assertEquals(OcrDuzeni.TURKCE_ARAPCA, OcrDuzeni.dilSec("İmam şu duayı okur: ربنا آتنا في الدنيا حسنة ve cemaat âmin der."))
        assertEquals(OcrDuzeni.TURKCE_ARAPCA, OcrDuzeni.dilSec(""))
    }
}
