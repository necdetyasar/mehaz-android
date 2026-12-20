package tr.mehaz.app.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.6.0 telefon geri bildirimi (Arapça kitapta "الل□ه", "اله"; 2.433 sayfalık PDF'te "Bellek yetersiz") için
 * pdfium'suz testler. Glifler uydurmadır; belirli bir PDF'e göre ayar yoktur, Unicode ve geometri kuralı sınanır.
 */
class ArapcaGlifTest {
    private val SATIR = (System.getenv("SATIR") ?: "35").toInt()
    private val KELIME = (System.getenv("KELIME") ?: "16").toInt()

    /** Sağdan sola bir satır: [harfler] mantıksal sırayla; her glif [adim] genişliğinde, [ortusme] kadar iç içe. */
    private fun satir(
        harfler: List<Int>, y: Float = 700f, boyut: Float = 16f, adim: Float = 7f, ortusme: Float = 0f, siraBas: Int = 0,
        kutu: (Int) -> Float = { adim },
    ): List<Glif> {
        var sag = 500f
        return harfler.mapIndexed { i, k ->
            val w = kutu(k)
            val sol = sag - w
            val g = Glif(k, sol, sag, y - 2f, y + boyut * 0.7f, sag, y, boyut, 0f, 400, false, false, 0, siraBas + i, sol, sag)
            if (!Yazi.isaretMi(k)) sag = sol + ortusme
            g
        }
    }

    private fun cozucu(sayfalar: List<HamSayfa>) = PdfCozucu(object : PdfCozucu.Kaynak {
        override val sayfaSayisi get() = sayfalar.size
        override fun sayfa(no: Int) = sayfalar[no]
        override fun etiket(no: Int): String? = null
        override fun yerImleri(): List<YerImi> = emptyList()
    })

    private fun metin(glifler: List<Glif>): String {
        val s = HamSayfa(glifler, listOf("Amiri"), 600f, 800f)
        return cozucu(listOf(s)).coz().sayfalar[0].satirlar.joinToString("\n") { it.metin }
    }

    @Test fun haraketSunumBicimiBoslukBirakmaz() {
        // ﱣ (şedde + üstün elif) NFKC'de "boşluk + ّ + ٰ" olur; boşluk kelimeyi bölüp hareke yetim kalıyordu.
        assertEquals("اللّٰه", Yazi.sonHal("الل\uFC63ه"))
        assertEquals("مّ", Yazi.sonHal("م\uFE7C")) // ﹼ tek başına şedde
        assertEquals("مّن", Yazi.sonHal("م\uFE7Dن")) // ﹽ tatvilli şedde
        assertTrue(Yazi.isaretBicimi(0xFC63)!!.contentEquals(intArrayOf(0x0651, 0x0670)))
        assertNull(Yazi.isaretBicimi(0xFEFB)) // lam-elif harftir
        assertNull(Yazi.isaretBicimi(0xFDF2)) // ﷲ kelime bağı korunur
        assertNull(Yazi.isaretBicimi(0x0644))
    }

    @Test fun lafzatullahSatirdaBirArada() {
        // "رسول اللّٰه" sunum biçimleriyle; şedde+üstün elif ayrı glif (ﱣ), ikinci lamın üstünde.
        val g = ArrayList<Glif>()
        g += satir(listOf(0xFEAD, 0xFEB3, 0xFEEE, 0xFEDE), siraBas = 0) // رسول
        val ikinci = satir(listOf(0xFE8D, 0xFEDF, 0xFEE0, 0xFEEA), siraBas = 10).map {
            Glif(it.kod, it.sol - 40f, it.sag - 40f, it.alt, it.ust, it.x - 40f, it.y, it.boyut, 0f, 400, false, false, 0, it.sira, it.genisSol - 40f, it.genisSag - 40f)
        }
        g += ikinci
        val lam2 = ikinci[2]
        g += Glif(0xFC63, lam2.sol + 1f, lam2.sag - 1f, lam2.ust, lam2.ust + 5f, lam2.x, lam2.y, lam2.boyut, 0f, 400, false, false, 0, 14, lam2.sol + 1f, lam2.sag - 1f)
        val m = metin(g)
        assertEquals("رسول اللّٰه", m)
        assertFalse(m.contains('\uFC63'))
    }

    @Test fun bitisikIkiLamSilinmez() {
        // Sıkışık yazıda iki lamın kutusu yarıdan fazla örtüşür (Arapça yazı tiplerinde olağan); ikisi de kalmalı.
        val g = satir(listOf(0x0627, 0x0644, 0x0644, 0x0647), adim = 6f, ortusme = 3.5f)
        assertEquals("الله", metin(g))
    }

    @Test fun sahteKalinHaleAtilir() {
        // Aynı satır, aynı yere 0,3 nokta kaydırılarak ikinci kez çizilmiş (sahte kalın): tek kez okunur.
        val bir = satir(listOf(0x0643, 0x062A, 0x0627, 0x0628))
        val iki = bir.map { Glif(it.kod, it.sol + 0.3f, it.sag + 0.3f, it.alt, it.ust, it.x + 0.3f, it.y, it.boyut, 0f, 400, false, false, 0, it.sira + 100, it.genisSol + 0.3f, it.genisSag + 0.3f) }
        assertEquals("كتاب", metin(bir + iki))
    }

    @Test fun binlerceSayfaBellegiTuketmez() {
        // 2.500 sayfa × 35 satır × ~64 harf (2.433 sayfalık gerçek kitap boyunda): eskiden gövde boyutu için harf başına kutulu sayı tutuluyordu (yüz MB'larca).
        // Burada aynı uydurma sayfa tekrar kullanılır; ölçülen, çözücünün kendi tuttuğu bellek.
        val kelime = listOf(0x0643, 0x062A, 0x0627, 0x0628, 0x0020)
        val glifler = ArrayList<Glif>()
        for (r in 0 until SATIR) {
            val harfler = List(KELIME) { kelime }.flatten()
            satir(harfler, y = 780f - r * 21f, siraBas = r * 100).filter { it.kod != 0x20 }.forEach { glifler += it }
        }
        val sayfa = HamSayfa(glifler, listOf("Amiri"), 600f, 800f)
        val kaynak = object : PdfCozucu.Kaynak {
            override val sayfaSayisi get() = 2500
            override fun sayfa(no: Int) = sayfa
            override fun etiket(no: Int): String? = null
            override fun yerImleri(): List<YerImi> = emptyList()
        }
        val rt = Runtime.getRuntime()
        System.gc()
        val once = rt.totalMemory() - rt.freeMemory()
        val sonuc = PdfCozucu(kaynak).coz()
        System.gc()
        val sonra = rt.totalMemory() - rt.freeMemory()
        assertEquals(2500, sonuc.sayfalar.size)
        assertEquals(SATIR, sonuc.sayfalar[0].satirlar.size)
        val mb = (sonra - once) / (1024 * 1024)
        assertTrue("çözüm $mb MB tutuyor", mb < 120)
    }
}
