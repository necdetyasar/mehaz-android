package tr.mehaz.app.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Uydurma PDF deneme seti (src/test/pdf, uret.py): her dosya farklı bir üretim biçimidir. Gerçek pdfium ile açılır,
 * [PdfCozucu] çıktısı beklenen metinle kelime sırası korunarak ölçülür (en uzun ortak alt dizi / beklenen kelime).
 * Eşikler bütün set için aynıdır; dosyaya özel ayar yoktur.
 */
class PdfDenemeSetiTest {

    private val klasor = File(System.getProperty("mehaz.pdf.ornekler") ?: "src/test/pdf")

    private fun coz(ad: String): PdfCozucu.Sonuc = PdfBelgesi.ac(File(klasor, "$ad.pdf")).use { PdfCozucu(PdfCozucu.kaynak(it)).coz() }

    private fun metin(s: PdfCozucu.Sonuc) = s.sayfalar.joinToString("\n") { p -> p.satirlar.joinToString("\n") { it.metin } }

    private fun beklenen(ad: String) = File(klasor, "$ad.txt").readText()

    private fun kelimeler(s: String): List<String> = s.split(Regex("[\\s\\p{P}\\p{S}]+")).map { w ->
        if (w.any { Yazi.arapHarfMi(it.code) }) DilOlcer.katla(w) else w.lowercase(Locale.forLanguageTag("tr"))
    }.filter { it.isNotEmpty() }

    /** Beklenen kelimelerin, sırası korunarak çıktıda bulunma oranı. */
    private fun sirali(beklenen: String, cikti: String): Double {
        val a = kelimeler(beklenen.replace("<okunamadi>", ""))
        val b = kelimeler(cikti)
        if (a.isEmpty()) return 1.0
        val d = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in 1..a.size) for (j in 1..b.size) d[i][j] = if (a[i - 1] == b[j - 1]) d[i - 1][j - 1] + 1 else maxOf(d[i - 1][j], d[i][j - 1])
        return d[a.size][b.size].toDouble() / a.size
    }

    private fun olc(ad: String, esik: Double = 0.97): String {
        val c = metin(coz(ad))
        val oran = sirali(beklenen(ad), c)
        assertTrue("$ad: sıralı kelime oranı ${"%.3f".format(oran)} < $esik\n--- çıktı ---\n$c", oran >= esik)
        // Çöp karakter (eski kodlama sızıntısı) kalmamalı.
        assertFalse("$ad: bozuk karakter kaldı\n$c", c.any { DilOlcer.copMu(it.code) })
        // Okunabilir belgede "okunamadı" işareti olmamalı (çözülemeyen noktalama, rakam da sayılır).
        if ("<okunamadi>" !in beklenen(ad)) assertFalse("$ad: okunamadı işareti var\n$c", c.contains(Yazi.OKUNAMADI))
        return c
    }

    @Test fun harekeliMantiksalSira() {
        // Chromium/skia çok harfli glifin kutusunu harflere böler; böyle kümelerde kelime aralığı ancak yaklaşık
        // ölçülür (hattat yazı tipinde ~%6 kelime sınırı şaşar). Harf ve sıra hatası kabul edilmez (aşağıdaki denetimler).
        val c = olc("chromium_harekeli", 0.93)
        // Hareke kendi kelimesi olmamalı: kelime başında hareke yok.
        assertFalse(c, Regex("(^|\\s)[\\u064B-\\u0652]").containsMatchIn(c))
        assertTrue(c, c.contains("İmam şu duayı okur"))
    }

    @Test fun harekeliYerImleri() {
        val s = coz("chromium_harekeli")
        val b = s.icindekiler.map { it.baslik }
        assertTrue(b.toString(), b.any { DilOlcer.katla(it) == DilOlcer.katla("بَابُ الْمِيَاهِ") })
        assertTrue(b.toString(), b.contains("Yağmur namazı"))
    }

    @Test fun gorselSiraVeSunumBicimleri() {
        val c = olc("gorsel_sira")
        assertTrue(c, c.contains("(أي ١٥٦٩م)") || c.contains("١٥٦٩"))
        assertFalse("sunum biçimi kaldı", c.any { it.code in 0xFE70..0xFEFF })
    }

    @Test fun eskiWindows1256() {
        val s = coz("eski_cp1256")
        olc("eski_cp1256")
        assertTrue(s.rapor.cozulenYaziTipleri.toString(), s.rapor.cozulenYaziTipleri.isNotEmpty())
    }

    @Test fun eskiWindows1256Ters() { olc("eski_cp1256_ters") }

    @Test fun eskiMacArabic() { olc("eski_mac") }

    /** Yazı boyu metin matrisinde (/F 1 Tf + 12 0 0 12 Tm): boyut ve aralık eşikleri yine doğru ölçülmeli. */
    @Test fun olcekliMetinMatrisi() { olc("eski_mac_olcekli") }

    /** Arapça harfli Türkçe (Osmanlıca): Arapça edat listesi tutmasa da metin okunamaz sayılmaz. */
    @Test fun osmanlicaOkunamazSayilmaz() {
        val s = coz("osmanlica")
        olc("osmanlica")
        assertTrue(s.rapor.okunamazYaziTipleri.toString(), s.rapor.okunamazYaziTipleri.isEmpty())
    }

    @Test fun bilinmeyenYaziTipiOkunamazIsaretlenir() {
        val s = coz("eski_bilinmeyen")
        val c = olc("eski_bilinmeyen")
        assertTrue(c, c.contains(Yazi.OKUNAMADI))
        assertTrue(s.rapor.okunamazYaziTipleri.toString(), s.rapor.okunamazYaziTipleri.isNotEmpty())
        // Türkçe gövde bozulmadan kalır.
        assertTrue(c, c.contains("İmam şu duayı okur, cemaat de âmin diyerek ona katılır"))
    }

    @Test fun ikiSutun() { olc("iki_sutun") }

    @Test fun sahteKalinTekYazilir() {
        val c = olc("sahte_kalin")
        assertEquals(c, 1, Regex("Abdestin Farzları").findAll(c).count())
        val s = coz("sahte_kalin")
        assertTrue(s.sayfalar[0].satirlar.first().baslik)
    }

    @Test fun etiketlerVeIcIceYerImleri() {
        val s = coz("etiketli")
        olc("etiketli")
        assertEquals(listOf("i", "ii", "1", "2", "3"), s.etiketler)
        assertEquals(
            listOf(YerImi(1, "Önsöz", 0), YerImi(1, "Birinci Bölüm", 2), YerImi(2, "Abdest", 3), YerImi(1, "İkinci Bölüm", 4)),
            s.icindekiler,
        )
    }

    @Test fun turkceGerilemeYok() {
        val s = coz("turkce_duz")
        olc("turkce_duz")
        val satirlar = s.sayfalar[0].satirlar
        // Boş satırla ayrılmış ikinci paragraf yeni paragraf olarak işaretlenir.
        assertTrue(satirlar.toString(), satirlar.single { it.metin.startsWith("Müellif") }.paragrafBasi)
        assertTrue(satirlar.none { it.baslik })
    }

    /** 3.0.1: boşluk karakteriyle kaydırmayı karışık kullanan üretici ve satır sonu tiresi (pdfium U+0002 verir). */
    @Test fun karmaBoslukVeSatirSonuTiresi() {
        val satirlar = coz("karma_bosluk").sayfalar[0].satirlar.map { it.metin }
        assertEquals(
            listOf(
                "Bu denemede kelimelerin arası bazen boşlukla, bazen de ar-",
                "kasından gelen kaydırma ile açılır; ikisi de aynı okunur.",
                "1) Birinci madde kısa yazıldı, ikincisi ondan uzundur.",
                "B Ö L Ü M sözü harfleri aralıklı dizilmiş olsa da bozulmaz.",
            ),
            satirlar,
        )
    }

    /** Sayfa görüntüsü (OCR ve özgün sayfa görünümü): boyut ölçeğe uyar, mürekkep vardır, kırpma doğru yeri verir. */
    @Test fun sayfaGoruntusuVeKirpma() {
        PdfBelgesi.ac(File(klasor, "turkce_duz.pdf")).use { b ->
            val (g, y) = b.boyut(0)!!
            val tam = b.goruntu(0, 2f)!!
            assertEquals(Math.round(g * 2), tam.genislik)
            assertEquals(Math.round(y * 2), tam.yukseklik)
            assertEquals(tam.genislik * tam.yukseklik, tam.piksel.size)
            val koyu = tam.piksel.count { (it.toInt() and 0xFF) < 100 }
            assertTrue("$koyu", koyu > 1000)
            // Kırpma: aynı bölge tam görüntüden alınanla aynı pikselleri verir.
            val k = b.goruntu(0, 2f, intArrayOf(40, 60, 300, 120))!!
            assertEquals(300, k.genislik)
            assertEquals(120, k.yukseklik)
            var fark = 0
            for (yy in 0 until 120) for (xx in 0 until 300) {
                val a = tam.piksel[(60 + yy) * tam.genislik + 40 + xx].toInt() and 0xFF
                val c = k.piksel[yy * 300 + xx].toInt() and 0xFF
                if (kotlin.math.abs(a - c) > 8) fark++
            }
            assertTrue("$fark", fark < 300 * 120 / 100)
        }
    }

    /** Okunamayan yazı tipinin satırı kutusuyla gelir (OCR o bölgeyi okur); düzgün satırda kutu yoktur. */
    @Test fun okunamayanSatirKutusu() {
        val s = coz("eski_bilinmeyen")
        val kutulu = s.sayfalar.flatMap { it.satirlar }.filter { it.okunamazKutu != null }
        assertTrue(kutulu.isNotEmpty())
        assertTrue(kutulu.all { it.metin.contains(Yazi.OKUNAMADI) })
        val p = s.sayfalar[0]
        assertTrue(p.genislik > 0 && p.yukseklik > 0)
        for (k in kutulu.map { it.okunamazKutu!! }) assertTrue(k.sol < k.sag && k.alt < k.ust && k.ust <= p.yukseklik + 1)
        assertTrue(coz("turkce_duz").sayfalar.flatMap { it.satirlar }.none { it.okunamazKutu != null })
    }

    @Test fun parolasizBozukDosya() {
        val f = File.createTempFile("bozuk", ".pdf").apply { writeText("%PDF-1.4 bozuk") }
        var hata: Exception? = null
        try { PdfBelgesi.ac(f).close() } catch (e: PdfAcilamadi) { hata = e }
        assertNotNull(hata)
        f.delete()
    }

    /**
     * 3.0.0 (11.6): döndürülmüş (/Rotate 90, içerik yan yatık) ve kırpma kutusu kaydırılmış sayfa, görünen sayfayla
     * aynı metni ve aynı glif kutularını verir: satırlar doğru kurulur, OCR kırpması doğru yeri keser.
     */
    @Test fun donukVeKaydirilmisSayfa() {
        val duz = PdfBelgesi.ac(File(klasor, "turkce_duz.pdf")).use { it.sayfa(0) }
        for (ad in listOf("donuk", "kaydirilmis")) {
            olc(ad)
            val h = PdfBelgesi.ac(File(klasor, "$ad.pdf")).use { it.sayfa(0) }
            assertEquals(ad, duz.genislik, h.genislik, 0.01f)
            assertEquals(ad, duz.yukseklik, h.yukseklik, 0.01f)
            assertEquals(ad, duz.glifler.size, h.glifler.size)
            duz.glifler.zip(h.glifler).forEach { (a, b) ->
                assertEquals(ad, a.kod, b.kod)
                // pdfium'un kendi eklediği boşluk ve satır sonunun kutusu ölçü değildir.
                if (a.uretilmis) return@forEach
                listOf(a.sol to b.sol, a.sag to b.sag, a.alt to b.alt, a.ust to b.ust, a.x to b.x, a.y to b.y,
                    a.genisSol to b.genisSol, a.genisSag to b.genisSag).forEachIndexed { k, (x, y) ->
                    assertEquals("$ad ${a.kod.toChar()} alan $k", x, y, 0.05f)
                }
                assertEquals(ad, 0.0, kotlin.math.sin(b.aci.toDouble()), 0.01)
            }
        }
    }
}
