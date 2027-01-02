package tr.mehaz.app.core.database.arama

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import java.io.File

class SorAramaTest {
    @get:Rule val klasor = TemporaryFolder()
    private lateinit var vt: Veritabani

    @Before fun ac() { vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek")) }
    @After fun kapat() = vt.close()

    private fun kitap(id: String, vararg sayfalar: List<Pair<String, String>>) {
        vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,'tr','00',1)", id, id)
        sayfalar.forEachIndexed { i, b ->
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks,searchable) VALUES(?,?,?,?,1)", id, i, i + 1, MiniJson.yaz(b.map { listOf(it.first, it.second) }))
        }
    }
    private fun p(m: String) = listOf("p" to m)
    private fun ara(soru: String, vararg ifade: String, kitaplar: List<String>? = null) =
        SorArama(vt).ara(soru, ifade.toList(), kitaplar, 10).map { it.kitap to it.sayfaNo }

    @Test fun kokler() {
        assertEquals(KabaKok.kok("صلاه"), KabaKok.kok("الصلاه"))
        assertEquals(KabaKok.kok("كتاب"), KabaKok.kok("والكتاب"))
        assertEquals("namaz", KabaKok.kok("namazlarini"))
        assertEquals("su", KabaKok.kok("su"))
        assertEquals(listOf("mest", "gun"), Kelimeler.kokler("Mest kaç gün olur?"))
    }

    @Test fun ekliVeArapcaIfadeBulunur() {
        kitap("a", p("Namazını kılan kimse"), p("Oruçla ilgili bahis"), p("باب الصَّلاةِ والوضوء"))
        AramaDizini(vt).calis()
        assertEquals(listOf("a" to 1), ara("namaz nedir"))
        assertEquals(setOf("a" to 1, "a" to 3), ara("namaz nedir", "أركان الصلاة").toSet())
        assertTrue(ara("nedir").isEmpty())
        assertTrue(ara("uçak").isEmpty())
    }

    @Test fun kapsamArsivVeKopya() {
        val uzun = "Zekât malın belli bir kısmını hak sahibine vermektir ve şartları şunlardır"
        kitap("a", p(uzun), p("zekât ve oruç"))
        kitap("b", p(uzun))
        AramaDizini(vt).calis()
        // Aynı metnin öteki kitaptaki kopyası atlanır; yalnız o kitap aranırsa gelir.
        assertEquals(setOf("a" to 1, "a" to 2), ara("zekât").toSet())
        assertEquals(listOf("b" to 1), ara("zekât", kitaplar = listOf("b")))
        assertTrue(ara("zekât", kitaplar = emptyList()).isEmpty())
        vt.calistir("UPDATE book SET archived_at=1 WHERE id='a'")
        assertEquals(listOf("b" to 1), ara("zekât"))
    }

    /** Dağınık kapsam (40 aralıktan az ve çok) ve ardışık kitaplar: yalnız seçilen kitaplardan, puan sırasıyla. */
    @Test fun genisKapsam() {
        val n = 130
        for (i in 0 until n) kitap("k%03d".format(i), p("namaz ".repeat(1 + i % 7) + "ders $i ${"kelime$i ".repeat(3)}"), p("oruç bahsi $i"))
        AramaDizini(vt).calis()
        for (secili in listOf((0 until n step 10), (0 until n step 2), (20..59))) {
            val l = secili.map { "k%03d".format(it) }
            val bulunan = SorArama(vt).ara("namaz", emptyList(), l, 10)
            assertEquals(10, bulunan.size)
            assertTrue(bulunan.all { it.kitap in l && it.sayfaNo == 1 })
            // En çok geçen sayfalar önce.
            assertEquals(bulunan.map { -it.metin.split("namaz").size }.sorted(), bulunan.map { -it.metin.split("namaz").size })
        }
        vt.calistir("UPDATE book SET archived_at=1 WHERE id='k020'")
        assertTrue(ara("namaz", kitaplar = listOf("k020")).isEmpty())
    }

    /** Metinde geçmeyen günlük dilli soru, hazırlık sorusundan bulunur; metin değişince hazırlık gider. */
    @Test fun hazirlikSorusuBulunurMetinDegisinceGider() {
        kitap("a", p("Mukim için bir gün bir gece, misafir için üç gündür."), p("Başka bahis"))
        AramaDizini(vt).calis()
        val h = Hazirlik(vt)
        assertEquals(Hazirlik.Durum(0, 2), h.durum())
        assertTrue(ara("çorabın üstüne giydiğim deriyi yıkamam şart mı").isEmpty())
        val s = h.bekleyen("a", 0, 8)
        assertEquals(listOf(1, 2), s.map { it.no })
        h.yaz(s[0], listOf("Çorap üstüne giyilen deri kaç gün çıkarılmaz?", "Mest süresi ne kadar?"))
        h.yaz(s[1], emptyList())
        AramaDizini(vt).kokleriTamamla()
        assertEquals(Hazirlik.Durum(2, 2), h.durum())
        assertTrue(h.bekleyen("a", 0, 8).isEmpty())
        assertEquals(listOf("a" to 1), ara("çorabın üstüne giydiğim deriyi yıkamam şart mı"))
        // Dizin baştan kurulunca hazırlık da kurulur.
        AramaDizini(vt).yenidenKur()
        AramaDizini(vt).calis()
        assertEquals(listOf("a" to 1), ara("çorabın üstüne"))
        // Başlık eklemek metni değiştirmez; hazırlık kalır.
        vt.calistir("INSERT INTO toc_user(id,book_id,page_no,title,created_at) VALUES('t','a',1,'Bölüm',1)")
        AramaDizini(vt).calis()
        assertEquals(2, h.durum().hazir)
        vt.calistir("UPDATE page SET blocks=? WHERE no=1", MiniJson.yaz(listOf(listOf("p", "hac"))))
        AramaDizini(vt).calis()
        assertTrue(ara("çorabın üstüne").isEmpty())
        assertEquals(listOf(1), h.bekleyen("a", 0, 8).map { it.no })
        // Kitap silinip yeniden eklenirse aynı metnin hazırlığı yeniden istenmez.
        h.yaz(h.bekleyen("a", 0, 8).single(), listOf("Kâbe yolculuğu"))
        vt.calistir("DELETE FROM book")
        for (t in listOf("page_word", "ask_page", "ask_one", "word_todo")) assertEquals(t, 0, vt.tek("SELECT count(*) FROM $t") { it.int(0) })
        kitap("a", p("hac"), p("yeni metin"))
        AramaDizini(vt).calis()
        assertEquals(listOf("a" to 1), ara("Kâbe"))
        assertEquals(listOf(2), h.bekleyen("a", 0, 8).map { it.no })
    }

    @Test fun kesitSoruyaBakanYeriVeKelimeleriGosterir() {
        val dolgu = List(200) { "kelime$it" }.joinToString(" ")
        kitap("a", p("zekât $dolgu burada zekâtın nisabı seksen gramdır $dolgu"))
        AramaDizini(vt).calis()
        val y = SorArama(vt).ara("zekât nisabı", emptyList(), null, 5).single()
        val b = y.bulgu(Kelimeler.kokler("zekât nisabı").toSet())
        assertTrue(b.pasaj.metin, "zekâtın nisabı seksen" in b.pasaj.metin && b.pasaj.metin.length <= 300)
        assertEquals(listOf("zekâtın", "nisabı"), b.pasaj.vurgular.map { b.pasaj.metin.substring(it) })
        assertTrue(b.pasaj.basKesik && b.pasaj.sonKesik)
        val r = Alinti.yer(y.esli, "NİSABI seksen gramdır")!!
        assertEquals("nisabı seksen gramdır", y.metin.substring(r))
        assertEquals(listOf("nisabı seksen gramdır"), y.bulgu(emptySet(), r).pasaj.let { p -> p.vurgular.map { p.metin.substring(it) } })
    }

    @Test fun uydurmaAlintiYakalanir() {
        val s = AramaNormu.esle("ويمسحُ المقيمُ يومًا وليلةً، والمسافرُ ثلاثةَ أيام")
        assertEquals("المقيمُ يومًا وليلةً", s.let { e -> Alinti.yer(e, "المقيم يوما وليلة")!!.let { "ويمسحُ المقيمُ يومًا وليلةً، والمسافرُ ثلاثةَ أيام".substring(it) } })
        assertTrue(Alinti.yer(s, "ويمسح المقيم ... ثلاثة أيام") != null)
        assertNull(Alinti.yer(s, "ويمسح المقيم ... خمسة أيام"))
        assertNull(Alinti.yer(s, "Mukim bir gün bir gece mesheder"))
        assertNull(Alinti.yer(s, "مقيم يوما وليلة"))
        assertNull(Alinti.yer(s, "أيام"))
    }

    @Test fun alintidaYalnizBagHarfiVeTekHarfFarkiHosGorulur() {
        val m = "ولا يزال على حكم السفر حتى ينوي. Hakim onun yemininden ekildiğine hükmeder. Bu iş ona helal olmaz denildi"
        val s = AramaNormu.esle(m)
        assertEquals("ولا يزال على حكم السفر", m.substring(Alinti.yer(s, "لا يزال على حكم السفر")!!))
        assertEquals("onun yemininden ekildiğine hükmeder", m.substring(Alinti.yer(s, "onun yemininden çekildiğine hükmeder")!!))
        AramaNormu.esle("Veya dün boşadığmı kasteder de").let { e -> assertTrue(Alinti.yer(e, "veya dün boşadığını kasteder") != null) }
        AramaNormu.esle("bu durumda kefaret gerektirmez denildi").let { e -> assertNull(Alinti.yer(e, "bu durumda kefaret gerektirir denildi")) }
        assertNull(Alinti.yer(s, "bu iş ona helal olur denildi"))
        assertNull(Alinti.yer(s, "bu iş ona helal denildi"))
        assertNull(Alinti.yer(s, "يزال حكم السفر حتى ينوي"))
    }

    @Test fun alintidaAtlananBolumOlumsuzlukTasimaz() {
        val m = "Davacı şahitlik talep ederse, en sahih kavle göre onların şahitlik yapmaları farzdır. ومن غصب شيئا مما له مثل فهلك في يده فعليه ضمان مثله"
        val s = AramaNormu.esle(m)
        assertEquals("Davacı şahitlik talep ederse, en sahih kavle göre onların şahitlik yapmaları farzdır", m.substring(Alinti.yer(s, "Davacı şahitlik talep ederse, onların şahitlik yapmaları farzdır")!!))
        assertTrue(Alinti.yer(s, "ومن غصب شيئا مما له مثل فعليه ضمان مثله") != null)
        assertNull(Alinti.yer(s, "Davacı şahitlik yapmaları farzdır denilir burada"))
        AramaNormu.esle("Bu malı satmak ona caiz olmaz, fakat hibe etmesi caiz olur").let { e -> assertNull(Alinti.yer(e, "bu malı satmak ona hibe etmesi caiz olur")) }
        AramaNormu.esle("ويجوز بيع الثوب ولا يجوز بيع الخمر في السوق").let { e -> assertNull(Alinti.yer(e, "ويجوز بيع الثوب بيع الخمر في السوق")) }
    }

    @Test fun sayfaSilinincePartiVeBozukDizin() {
        kitap("a", p("oruç"), p("zekât"))
        AramaDizini(vt).calis()
        assertFalse(AramaDizini(vt).kokBekleyen())
        vt.calistir("UPDATE page SET blocks=? WHERE no=1", MiniJson.yaz(listOf(listOf("p", "hac"))))
        AramaDizini(vt).calis()
        assertTrue(ara("oruç").isEmpty())
        assertEquals(listOf("a" to 1), ara("hac"))
    }

    /** Gerçek kitaplı sınav (docs/07_KALITE/SOR_SINAVI.md); klasör verilmezse atlanır. */
    @Test fun sinav() {
        val k = System.getenv("MEHAZ_SINAV")?.let(::File)
        assumeTrue(k != null)
        val db = File(k, "sinav21.db")
        if (!db.exists()) File(k, "library.db").copyTo(db)
        KutuphaneSemasi.ac(db, File(klasor.root, "y2")).use { v ->
            val b = listOf("minhac", "fikih", "riyaz", "akaid")
            v.calistir("DELETE FROM book WHERE id NOT IN ('minhac','fikih','riyaz','akaid')")
            val h = Hazirlik(v)
            val soru = File(k, "kunye.jsonl").readLines().map { MiniJson.oku(it) as Map<*, *> }.associate { it["y"] as String to (it["s"] as List<*>).map { s -> s.toString() } }
            for (id in b) h.bekleyen(id, 0, 9999).forEach { s -> soru["$id:${s.no}"]?.let { h.yaz(s, it) } }
            AramaDizini(v).calis()
            println("SINAV hazırlık ${h.durum()}")
            val sorgu = MiniJson.oku(File(k, "sorgu.json").readText()) as Map<*, *>
            val sorular = (MiniJson.oku(File(k, "ters.json").readText()) as List<*>).map { it as Map<*, *> }.filter { it["s"] in sorgu }
            for (hazir in listOf(true, false)) {
                if (!hazir) v.betik("DELETE FROM page_ask; DELETE FROM ask_page; DELETE FROM ask_one;")
                val yer = IntArray(5)
                val t = System.nanoTime()
                for (s in sorular) {
                    val g = sorgu[s["s"]] as Map<*, *>
                    val ifade = listOf("g", "t", "a").flatMap { (g[it] as? List<*>).orEmpty().map { x -> x.toString() } }
                    val l = SorArama(v).ara(s["s"] as String, ifade, null, 50).map { "${it.kitap}:${it.sayfaNo}" }
                    listOf(1, 3, 10, 30, 50).forEachIndexed { i, n -> if (l.take(n).any { it in (s["dogru"] as List<*>) }) yer[i]++ }
                }
                println("SINAV hazır=$hazir ${sorular.size} soru, ilk 1/3/10/30/50: ${yer.toList()}, soru başına ${(System.nanoTime() - t) / 1_000_000 / sorular.size} ms")
            }
        }
    }
}
