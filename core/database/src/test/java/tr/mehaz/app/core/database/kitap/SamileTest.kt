package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import java.io.File

/** Şamile dosyası ve listesi (3.8.0, K95). Kitap metni uydurmadır; liste uygulamadaki gerçek listedir. */
class SamileTest {
    @get:Rule val klasor = TemporaryFolder()

    private class S(val id: Int, val sayfa: Int?, val metin: String, val cilt: Any? = null, val dipnot: String? = null)

    private fun dosya(satirlar: List<S>, sonunda: String = "\n"): File = File(klasor.root, "pages.jsonl").apply {
        writeText(
            satirlar.joinToString("\n") {
                MiniJson.yaz(linkedMapOf("page_id" to it.id, "book_id" to 77, "part" to it.cilt, "page_num" to it.sayfa, "body" to it.metin, "footnotes" to it.dipnot))
            } + sonunda,
        )
    }

    @Test fun dosyaTaninir() {
        assertTrue(SamileDosyasi.samileMi("{\"page_id\":2134196,\"book_id\":2138,\"shamela_page_id\":1"))
        assertFalse(SamileDosyasi.samileMi("{\"id\":1}"))
    }

    @Test fun ayniSayfaBirlesirBaslikVeDipnotAyrilir() {
        val d = SamileDosyasi.tara(
            dosya(
                listOf(
                    S(3, 6, "ثالث (¬١)", dipnot = "(¬١) حاشية <x>"),
                    S(1, 5, "<span data-type=\"title\" id=toc-1>(باب المياه)</span>\r\rأول"),
                    S(2, 5, "<a href=\"inr://man-1\">ثان</a>\rسطر &amp; آخر"),
                ),
            ),
        )
        assertEquals(77, d.kitapNo)
        val c = d.ciltler.single()
        assertNull(c.ad)
        val i = d.icerik(c)
        assertEquals(listOf(5, 6), i.sayfalar.map { it.no })
        assertEquals(listOf(listOf("h2", "(باب المياه)"), listOf("p", "أول"), listOf("p", "ثان"), listOf("p", "سطر & آخر")), i.sayfalar[0].bloklar)
        assertEquals(listOf("p", "ثالث (١)"), i.sayfalar[1].bloklar[0])
        assertEquals(listOf("F", "<div class=\"fns\"><ol><li>(١) حاشية</li></ol></div>"), i.sayfalar[1].bloklar[1])
        assertEquals(listOf(IcindekilerSatiri(2, "(باب المياه)", 5)), i.icindekiler)
    }

    @Test fun kalinYaziKorunur() {
        fun p(s: String) = SamileDosyasi.govde(s)
        assertEquals(listOf(listOf("p", "• \u0001sure\u0002 ve \u0001ayet\u0002lerin")), p("• <b>sure</b> ve <strong>ayet</strong>lerin"))
        // Satır aşan kalın her satırda kapanır; boş ve iç içe kalın iz bırakmaz; başlıkta kalın imi olmaz.
        assertEquals(listOf(listOf("p", "\u0001bir\u0002"), listOf("p", "\u0001iki\u0002 üç")), p("<b>bir\riki</b> üç"))
        assertEquals(listOf(listOf("p", "a b")), p("a <b> </b>b"))
        assertEquals(listOf(listOf("p", "\u0001a b\u0002")), p("<b>a <b>b</b></b>"))
        assertEquals(listOf(listOf("h2", "Bab")), p("<span data-type=\"title\" id=toc-1><b>Bab</b></span>"))
    }

    @Test fun ciltlerAyriKitapOlur() {
        val d = SamileDosyasi.tara(dosya(listOf(S(1, 3, "م", "المقدمة"), S(2, 1, "ا", "1"), S(3, 2, "ب", 1), S(4, 1, "ج", "2"))))
        assertEquals(listOf("Mukaddime", "1. cilt", "2. cilt"), d.ciltler.map { it.ad })
        assertEquals(listOf(1, 2), d.icerik(d.ciltler[1]).sayfalar.map { it.no })
    }

    @Test fun ciltYazilmamisAmaNumaraBastanBasliyorsaAyrilir() {
        val l = (1..60).map { S(it, it + 9, "x$it") } + (1..60).map { S(100 + it, it + 9, "y$it") }
        val c = SamileDosyasi.tara(dosya(l)).ciltler
        assertEquals(listOf("1. cilt", "2. cilt"), c.map { it.ad })
        assertEquals(listOf(60, 60), c.map { it.sayfaSayisi })
    }

    @Test fun duzensizNumaradaSiraKullanilirTekTukYanlisSayfayaKatilir() {
        val karisik = SamileDosyasi.tara(dosya((0 until 90).map { S(it, 100 + (it % 30), "x") })).ciltler.single()
        assertTrue(karisik.sirali)
        assertEquals(90, karisik.sayfaSayisi)
        val tek = SamileDosyasi.tara(dosya((1..200).map { S(it, if (it == 50) 7 else if (it == 1) null else it, "x$it") })).ciltler.single()
        assertFalse(tek.sirali)
        assertEquals(198, tek.sayfaSayisi)
        assertEquals(2, tek.sayfalar.first().second.size)
        // Baştaki takdimin kendi numarası var: ilk sayfaya katılır, kitabın numaraları korunur.
        val takdim = SamileDosyasi.tara(dosya((1..200).map { S(it, if (it <= 10) 20 + it else it - 10, "x$it", "1") })).ciltler.single()
        assertFalse(takdim.sirali)
        assertEquals(1, takdim.sayfalar.first().first)
        assertEquals(11, takdim.sayfalar.first().second.size)
    }

    @Test fun kesikDosyaEklenmez() {
        val f = dosya(listOf(S(1, 1, "أول"), S(2, 2, "ثان")))
        f.writeText(f.readText().dropLast(12))
        try { SamileDosyasi.tara(f); fail() } catch (e: KitapDosyasiHatasi) { assertTrue(e.message!!.contains("yeniden indir")) }
    }

    @Test fun artanDizi() = assertArrayEquals(booleanArrayOf(true, false, true, true), SamileDosyasi.artanDizi(listOf(1, 9, 2, 2)))

    @Test fun kitapBilgileriyleYazilir() {
        val d = SamileDosyasi.tara(dosya(listOf(S(1, 1, "نص", "1"), S(2, 1, "نص", "2"))))
        KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")).use { v ->
            val r = BelgeYazici(v).yaz(
                BelgeKitabi("Uydurma", "Yazar", "ar", "cat-04-01", false, "md", SamileListesi.kaynakAdi(77), d.icerik(d.ciltler[1]), arapcaBaslik = "عنوان", cilt = "2. cilt", baski = "دار", birim = "sıra"),
                "b".repeat(64),
            )
            val k = Kitaplik(v).kitap(r.id)!!
            assertEquals(listOf("عنوان", "2. cilt", "دار", "sıra"), listOf(k.arapcaBaslik, k.cilt, k.baski, k.birim))
            assertEquals(77, SamileListesi.kaynakNo(v.tek("SELECT source_name FROM book") { it.metin(0) }))
        }
    }

    // ---------------------------------------------------------------- liste

    private val liste by lazy { File("../../app/src/main/assets/samile/liste.tsv").inputStream().use(SamileListesi::oku) }

    @Test fun listeOkunur() {
        assertEquals(8589, liste.kitaplar.size)
        val k = liste.bul(2138)!!
        assertEquals("14__الفقه-الحنفي/2138__ملتقى-الأبحر/pages.jsonl", k.yol)
        assertEquals("Mülteka'l-Ebhur", k.turkceAd)
        assertEquals(956, k.vefat)
        assertNotNull(k.baski)
        assertTrue(SamileListesi.adres(k).startsWith("https://huggingface.co/datasets/AuthenticIlm/Shamela4_Full_DB/resolve/${SamileListesi.SURUM}/14__%D8%A7"))
        assertTrue(liste.kitaplar.all { it.dal in SamileListesi.DALLAR })
    }

    @Test fun turkceHarfleBulunur() {
        for ((q, no) in listOf(
            "mülteka" to 2138, "Mültekal Ebhur" to 2138, "kuduri" to 8220, "hidaye" to 4404, "nurul izah" to 4505, "Nûru'l-Îzâh" to 4505, "ibni abidin" to 5775,
            "serahsi mebsut" to 1852, "ihya" to 3404, "gazali ihya" to 3404, "riyazüs salihin" to 1637, "buhari sahih" to 1458, "kurtubi" to 5614, "celaleyn" to 4718,
            "keşşaf" to 6111, "tahtavi" to 4414, "bedaius sanai" to 2874, "كنز الدقائق" to 5080, "الهداية" to 4404, "kasani" to 2874, "şemail" to 6124, "nesefi" to 5080,
        )) {
            val l = liste.ara(q).map { it.no }
            assertTrue("$q: ${l.take(12)}", l.indexOf(no) in 0 until 12)
        }
        // Türkçe adı listede yazmayan kitaplar yalnız harf eşlemesiyle.
        for ((q, parca) in listOf("nureddin" to "نور الدين", "abdurrahman" to "عبد الرحمن", "suyuti" to "السيوطي", "beyhaki" to "البيهقي", "zehebi" to "الذهبي", "ibni hacer" to "ابن حجر", "abdulkadir" to "عبد القادر", "irşad" to "إرشاد", "taberani" to "الطبراني")) {
            val l = liste.ara(q)
            assertTrue("$q: ${l.size}", l.isNotEmpty() && l.take(5).any { parca in it.ad || parca in it.muellif.orEmpty() })
        }
        assertEquals(emptyList<Int>(), liste.ara("televizyon").map { it.no })
    }

    @Test fun suzmeVeSiralama() {
        val hanefi = liste.ara("", dal = 14, sira = SamileListesi.Sira.VEFAT)
        assertEquals(87, hanefi.size)
        val v = hanefi.map { it.vefat }.filter { it > 0 }
        assertEquals(v.sorted(), v)
        assertTrue(liste.ara("").first().turkceAd != null)
        val boy = liste.ara("", dal = 14, sira = SamileListesi.Sira.BOY).map { it.boy }.filter { it > 0 }
        assertEquals(boy.sorted(), boy)
    }
}
