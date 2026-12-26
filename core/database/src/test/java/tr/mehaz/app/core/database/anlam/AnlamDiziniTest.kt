package tr.mehaz.app.core.database.anlam

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import java.io.File

/** Uydurma model: her anlam bir eksen; Türkçe ve Arapça karşılıklar aynı eksende. */
private class Uydurma(override val ozet: String, override val boyut: Int = 4) : Gomucu {
    var cagri = 0
    val basliklar = ArrayList<String?>()
    override fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray> {
        cagri++
        return parcalar.map { (b, m) -> basliklar += b; vektor(m) }
    }
    fun vektor(m: String): FloatArray {
        val v = FloatArray(boyut) { 0.05f }
        listOf(listOf("su", "ماء"), listOf("oruç", "صوم"), listOf("zekât", "زكاة")).forEachIndexed { i, k -> if (k.any { it in m }) v[i] += 1f }
        return Vektor.normalize(v)!!
    }
}

class AnlamDiziniTest {
    @get:Rule val klasor = TemporaryFolder()
    private lateinit var vt: Veritabani
    private lateinit var dizin: AnlamDizini
    private val a = "a".repeat(64)
    private val b = "b".repeat(64)

    @Before fun ac() {
        vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        dizin = AnlamDizini(vt) { 1L }
    }

    @After fun kapat() = vt.close()

    private fun kitap(id: String, dil: String, vararg sayfalar: String) {
        vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,'00',1)", id, id, dil)
        sayfalar.forEachIndexed { i, m ->
            vt.calistir("INSERT INTO page(book_id,idx,no,blocks,searchable,title) VALUES(?,?,?,?,1,?)", id, i, i + 10, MiniJson.yaz(listOf(listOf("p", m))), "Bölüm $i")
        }
    }

    private fun soru(g: Uydurma, m: String) = g.vektor(m)

    @Test fun turkceVeArapcaAyriSiralanir() {
        kitap("tr1", "tr", "Artan su temizdir.", "Oruç niyetle tutulur.")
        kitap("ar1", "ar", "باب المَاءِ الطهور", "كتاب الصَّوْم والنية")
        val g = Uydurma(a)
        assertEquals(AnlamDizini.Sonuc.HAZIR, dizin.calis(g))
        val tr = dizin.ara(a, soru(g, "su"), "tr", null, 5)
        val ar = dizin.ara(a, soru(g, "su"), "ar", null, 5)
        assertEquals(listOf(10, 11), tr.map { it.bulgu.sayfaNo })
        assertEquals("tr1", tr[0].bulgu.kitap)
        assertEquals("ar1", ar[0].bulgu.kitap)
        assertEquals(10, ar[0].bulgu.sayfaNo)
        // Gösterilen metin kitabın kendisidir (hareke durur); modele giden kopyada hareke yoktur.
        assertEquals("باب المَاءِ الطهور", ar[0].metin)
        assertEquals("Bölüm 0", ar[0].bulgu.bolum)
        assertTrue("Bölüm 1" in g.basliklar)
        assertTrue(tr[0].uzaklik < tr[1].uzaklik)
    }

    @Test fun sayfadaEnYakinParcaBirKezGorunur() {
        val dolgu = List(100) { "kelime$it" }.joinToString(" ")
        kitap("k", "tr", "$dolgu burada su geçer")
        val g = Uydurma(a)
        dizin.calis(g)
        val s = dizin.ara(a, soru(g, "su"), "tr", null, 5)
        assertEquals(1, s.size)
        assertTrue("su geçer" in s[0].metin)
        assertTrue(s[0].bulgu.pasaj.basKesik)
        assertFalse(s[0].bulgu.pasaj.sonKesik)
    }

    @Test fun kesilenIsKaldigiYerdenSurer() {
        kitap("k", "tr", *Array(30) { "su sayfası $it" })
        val g = Uydurma(a)
        var izin = 12
        assertEquals(AnlamDizini.Sonuc.KESILDI, dizin.calis(g, devamMi = { izin-- > 0 }))
        val d = dizin.durum(a)
        assertTrue(d.hazirSayfa in 1..29)
        assertFalse(d.hazir)
        val once = g.cagri
        assertEquals(AnlamDizini.Sonuc.HAZIR, dizin.calis(g))
        assertEquals(30, g.cagri) // hiçbir sayfa iki kez hesaplanmadı
        assertTrue(once < 30)
        assertTrue(dizin.durum(a).hazir)
        assertEquals(30, vt.tek("SELECT count(*) FROM sem_chunk") { it.int(0) })
        dizin.calis(g)
        assertEquals(30, g.cagri)
    }

    @Test fun yeniModelEskisiniSilmez() {
        kitap("k", "tr", "su")
        val g1 = Uydurma(a); val g2 = Uydurma(b, 8)
        dizin.calis(g1)
        assertTrue(dizin.durum(a).hazir)
        assertFalse(dizin.durum(b).hazir)
        dizin.calis(g2)
        assertEquals(1, dizin.ara(a, soru(g1, "su"), "tr", null, 3).size)
        assertEquals(1, dizin.ara(b, soru(g2, "su"), "tr", null, 3).size)
        // Boyutu tutmayan soru hata değil, boş sonuçtur.
        assertEquals(0, dizin.ara(b, soru(g1, "su"), "tr", null, 3).size)
        dizin.sil(a)
        assertEquals(0, dizin.ara(a, soru(g1, "su"), "tr", null, 3).size)
        assertTrue(dizin.durum(b).hazir)
        dizin.kalanlariSil(emptyList())
        assertEquals(0, vt.tek("SELECT count(*) FROM sem_chunk") { it.int(0) })
        assertEquals(1, vt.tek("SELECT count(*) FROM page") { it.int(0) })
    }

    @Test fun secilenKitaplarVeKapsam() {
        kitap("k1", "tr", "su bir"); kitap("k2", "tr", "su iki"); kitap("k3", "tr", "su üç")
        val g = Uydurma(a)
        dizin.calis(g, listOf("k3", "yok", "k1"))
        assertEquals(setOf("k1", "k3"), dizin.hazirKitaplar(a))
        assertTrue(dizin.durum(a, listOf("k1", "k3")).hazir)
        assertFalse(dizin.durum(a).hazir)
        assertEquals(listOf("k3"), dizin.ara(a, soru(g, "su"), "tr", listOf("k2", "k3"), 5).map { it.bulgu.kitap })
        vt.calistir("UPDATE book SET archived_at=5 WHERE id='k3'")
        assertEquals(listOf("k1"), dizin.ara(a, soru(g, "su"), "tr", null, 5).map { it.bulgu.kitap })
        assertEquals(0, dizin.ara(a, soru(g, "su"), "tr", emptyList(), 5).size)
    }

    /** İz yalnız aday seçer: bin parçadan çoğunda da sonuç tam vektör sırasıyla aynıdır (benzer vektörlerde). */
    @Test fun izleSecilenSiraTamTaramaylaAyni() {
        val r = java.util.Random(7)
        fun kume() = FloatArray(256) { r.nextGaussian().toFloat() }
        val merkez = List(20) { kume() }
        val vektorler = List(3000) { i -> Vektor.normalize(merkez[i % 20].map { it + 0.8f * r.nextGaussian().toFloat() }.toFloatArray())!! }
        kitap("k", "tr", *Array(3000) { "sayfa n$it" })
        val g = object : Gomucu {
            override val ozet = a
            override val boyut = 256
            override fun belgeler(parcalar: List<Pair<String?, String>>) = parcalar.map { (_, m) -> vektorler[m.substringAfter("n").toInt()] }
        }
        dizin.calis(g)
        assertEquals(3000, vt.tek("SELECT sum(length(ids))/8 FROM sem_sketch") { it.int(0) })
        for (q in merkez.take(5)) {
            val soru = Vektor.normalize(q)!!
            fun nokta(v: FloatArray) = v.indices.sumOf { (v[it] * soru[it]).toDouble() }
            val tam = vektorler.indices.sortedByDescending { nokta(vektorler[it]) }.take(10).toSet()
            val bulunan = dizin.ara(a, soru, "tr", null, 10).map { it.bulgu.sira }.toSet()
            assertTrue("$tam $bulunan", (tam intersect bulunan).size >= 9)
        }
        // Kitap silinince izleri de gider.
        vt.calistir("DELETE FROM book")
        assertEquals(0, vt.tek("SELECT count(*) FROM sem_sketch") { it.int(0) })
    }

    @Test fun degisenKitapYenidenTaranir() {
        kitap("k", "tr", "su")
        val g = Uydurma(a)
        dizin.calis(g)
        vt.calistir("UPDATE page SET blocks=?", MiniJson.yaz(listOf(listOf("p", "oruç"))))
        vt.calistir("UPDATE book SET text_revision=text_revision+1")
        assertFalse(dizin.durum(a).hazir)
        dizin.calis(g)
        assertEquals("oruç", dizin.ara(a, soru(g, "oruç"), "tr", null, 1).single().metin)
        assertEquals(1, vt.tek("SELECT count(*) FROM sem_chunk") { it.int(0) })
        // Metinsiz kitap da biter, sonsuza dek beklemez.
        vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('bos','b','tr','00',2)")
        dizin.calis(g)
        assertTrue(dizin.durum(a).hazir)
    }

    @Test fun enYakinlarHerSoruIcinAyriOlculur() {
        kitap("k1", "tr", "su bir", "oruç iki"); kitap("k2", "tr", "zekât üç")
        val g = Uydurma(a)
        assertEquals(null, dizin.enYakinlar(a, listOf(soru(g, "su")), "tr"))
        dizin.calis(g)
        // 12'den çok soru birkaç okumaya bölünür; sıra korunur.
        val l = List(15) { soru(g, if (it % 2 == 0) "su" else "zekât") }
        val r = dizin.enYakinlar(a, l, "tr")!!
        assertEquals(15, r.size)
        assertTrue(r.all { it < 0.01 })
        assertEquals(dizin.ara(a, soru(g, "su"), "tr", null, 1).single().uzaklik, r[0], 1e-6)
        vt.calistir("UPDATE book SET archived_at=5 WHERE id='k2'")
        assertTrue(dizin.enYakinlar(a, listOf(soru(g, "zekât")), "tr")!!.single() > 0.5)
        assertEquals(null, dizin.enYakinlar(a, listOf(soru(g, "su")), "ar"))
    }

    @Test fun parcalamaButunKelimeleriKapsar() {
        val metin = List(195) { "k$it" }.joinToString("  ")
        val p = Parcalayici.parcala("\u0001$metin\u0002 ")
        assertEquals(3, p.size)
        assertEquals("k0", metin.take(p[0].son).substringBefore(' '))
        val t = "\u0001$metin\u0002 "
        assertTrue(t.substring(p[1].bas, p[1].son).startsWith("k70") && t.substring(p[1].bas, p[1].son).endsWith("k149"))
        assertTrue(t.substring(p[2].bas, p[2].son).endsWith("k194"))
        assertEquals(1, Parcalayici.parcala("tek kelime").size)
        assertEquals(0, Parcalayici.parcala(" \n ").size)
        assertEquals(0, Parcalayici.parcala("12 34 — 5").size)
    }

    @Test fun dilVeModelMetni() {
        assertEquals("ar", Parcalayici.dil("قال المصنف 12 (s. 5)"))
        assertEquals("tr", Parcalayici.dil("Bu bölümde الماء kelimesi geçer"))
        assertNull(Parcalayici.dil("123"))
        assertEquals("كتاب الصوم", Parcalayici.modelMetni("كِتَابُ الصَّـوْمِ"))
        assertEquals("kâtip", Parcalayici.modelMetni("\u0001kâtip\u0002"))
    }

    @Test fun boyamaTerimleriNormalizeVeKisa() {
        val t = Parcalayici.boyamaTerimleri("Kelimeler, burada; DEVAM ediyor ve altıncı yedinci. sekizinci")
        assertEquals(2, t.size)
        assertTrue(t.all { x -> x.all { it == ' ' || it.isLetterOrDigit() } && x.length <= 200 })
    }

    @Test fun kucultulmusVektorSirayiBozmaz() {
        assertNull(Vektor.normalize(FloatArray(3)))
        assertNull(Vektor.normalize(floatArrayOf(1f, Float.NaN)))
        assertEquals(listOf<Byte>(127, -32, 0), Vektor.blob(floatArrayOf(0.4f, -0.1f, 0f)).toList())
        assertEquals(listOf(3f, 5f), Vektor.topla(listOf(floatArrayOf(1f, 2f), floatArrayOf(2f, 3f))).toList())
    }

    /** İçindekiler başlıkları ayrı aranır (K98): aynı başlık kitapta bir kez; sayfa aramasına karışmaz. */
    @Test fun basliklarTaranirVeAranir() {
        kitap("k", "ar", "نص الأول", "نص الثاني", "نص الثالث")
        listOf(Triple(0, "باب الماء", 10), Triple(1, "باب الصوم", 11), Triple(2, "باب الصَّوم", 12)).forEach { (o, t, n) ->
            vt.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('k',?,1,?,?)", o, t, n)
        }
        val g = Uydurma(a)
        var izin = 2
        assertEquals(AnlamDizini.Sonuc.KESILDI, dizin.calis(g, devamMi = { izin-- > 0 }))
        assertEquals(AnlamDizini.Sonuc.HAZIR, dizin.calis(g))
        val b = dizin.basliklar(a, soru(g, "oruç"), null, 5)
        assertEquals(listOf("باب الصوم" to 11, "باب الماء" to 10), b.map { it.baslik to it.sayfa })
        assertEquals(3, dizin.ara(a, soru(g, "su"), "ar", null, 9).size)
        assertEquals(0, dizin.basliklar(a, soru(g, "su"), listOf("yok"), 5).size)
        // Kitap metni yenilenince başlıklar da yeniden taranır.
        vt.calistir("UPDATE toc SET title='باب الزكاة' WHERE ord=0")
        vt.calistir("UPDATE book SET text_revision=2")
        dizin.calis(g)
        assertEquals("باب زكاة".take(3), dizin.basliklar(a, soru(g, "zekât"), null, 1).single().baslik.take(3))
        assertEquals(2, vt.tek("SELECT count(*) FROM sem_head") { it.int(0) })
    }

    /** Milyonlarca parçada bellekte yalnız en yakınlar durur; en yakın yine bulunur (K97). */
    @Test fun cokParcadaTamponSabitEnYakinKaybolmaz() {
        kitap("k", "tr", "su")
        val g = Uydurma(a, 64)
        dizin.calis(g)
        val gen = vt.tek("SELECT id FROM sem_gen") { it.long(0) }!!
        val r = java.util.Random(3)
        // 120 bin uydurma iz: parçası olmayan kimlikler; asıl parça en sonda.
        vt.islem {
            val once = vt.tek("SELECT ids FROM sem_sketch") { it.blob(0) }!!
            val bit = vt.tek("SELECT bits FROM sem_sketch") { it.blob(0) }!!
            vt.calistir("DELETE FROM sem_sketch")
            repeat(120) { k ->
                val ids = java.nio.ByteBuffer.allocate(8000).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                repeat(1000) { ids.putLong(1_000_000L + k * 1000 + it) }
                vt.calistir("INSERT INTO sem_sketch(gen,book_id,lang,ids,bits) VALUES(?,'k','tr',?,?)", gen, ids.array(), ByteArray(8000).also(r::nextBytes))
            }
            vt.calistir("INSERT INTO sem_sketch(gen,book_id,lang,ids,bits) VALUES(?,'k','tr',?,?)", gen, once, bit)
        }
        assertEquals(10, dizin.ara(a, soru(g, "su"), "tr", null, 5).single().bulgu.sayfaNo)
    }
}
