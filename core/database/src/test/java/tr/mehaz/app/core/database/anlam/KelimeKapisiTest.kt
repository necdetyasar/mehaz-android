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
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.Pasaj
import java.io.File

class KelimeKapisiTest {
    @get:Rule val klasor = TemporaryFolder()
    private lateinit var vt: Veritabani
    private lateinit var kapi: KelimeKapisi

    @Before fun ac() {
        vt = KutuphaneSemasi.ac(File(klasor.root, "library.db"), File(klasor.root, "yedek"))
        kapi = KelimeKapisi(vt)
    }

    @After fun kapat() = vt.close()

    private fun kitap(id: String, metin: String, dizinli: Boolean = true) {
        vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,'tr','00',1)", id, id)
        vt.calistir("INSERT INTO page(book_id,idx,no,blocks,searchable) VALUES(?,0,1,?,1)", id, MiniJson.yaz(listOf(listOf("p", metin))))
        val sayfa = vt.sonEklenenId
        vt.calistir("INSERT INTO page_fts(rowid,text) VALUES(?,?)", sayfa, " ${AramaNormu.normallestir(metin)} ")
        if (dizinli) {
            vt.calistir(
                "INSERT INTO search_index(book_id,text_revision,norm_version,next_idx,indexed_pages,total_pages,done,updated_at) SELECT id,text_revision,?,1,1,1,1,1 FROM book WHERE id=?",
                AramaNormu.SURUM, id,
            )
        }
    }

    private fun n(s: String) = AramaNormu.normallestir(s)
    private fun ayni(a: String, b: String) = KelimeEsi.ayni(n(a), n(b))

    @Test fun olmayanKelimeGecmez() {
        kitap("a", "Yolcu namazını kısaltır. İstimta kelimesi burada geçer.")
        kitap("b", "وتجب الزكاة على المسلم")
        assertFalse(kapi.bak("istimna", null, null)!!.gecti)
        assertFalse(kapi.bak("istimna", "ما هو الاستمناء؟", null)!!.gecti)
        assertEquals(listOf("istimna"), kapi.bak("istimna", null, null)!!.eksik)
        assertFalse(kapi.bak("makarna", "ما هو تعريف المكرونة؟", null)!!.gecti)
        assertTrue(kapi.bak("namaz", null, null)!!.gecti)
        assertTrue(kapi.bak("yolcunun namazı", null, null)!!.gecti)
        // İki kelimeden biri yoksa kısa yazı geçmez.
        assertFalse(kapi.bak("yolcu bileti", null, null)!!.gecti)
    }

    @Test fun arapcasiVarsaGecer() {
        kitap("b", "وتجب الزكاة على المسلم")
        assertFalse(kapi.bak("zekât", null, null)!!.gecti)
        val k = kapi.bak("zekât", "ما هي الزكاة؟", null)!!
        assertTrue(k.gecti)
        assertTrue(k.kisa)
        // Çevirinin dolgu kelimeleri ("terim, tanım") tek başına geçmiş sayılmaz.
        kitap("c", "تعريف المصطلح")
        assertFalse(kapi.bak("qwerty", "ما هو تعريف مصطلح \"qwerty\"؟", null)!!.gecti)
    }

    @Test fun uzunSorudaYarisiYeter() {
        kitap("a", "Oruçlu kimse unutarak yerse orucu bozulmaz.")
        assertTrue(kapi.bak("Unutarak yemek orucu bozar mı?", null, null)!!.gecti)
        assertFalse(kapi.bak("Galatasaray maçı kaç kaç bitti?", null, null)!!.gecti)
    }

    @Test fun kapsamArsivVeEksikDizin() {
        kitap("a", "Abdestin farzları")
        kitap("b", "Orucun şartları")
        assertFalse(kapi.bak("oruç", null, listOf("a"))!!.gecti)
        assertTrue(kapi.bak("oruç", null, listOf("b"))!!.gecti)
        vt.calistir("UPDATE book SET archived_at=1 WHERE id='b'")
        assertFalse(kapi.bak("oruç", null, null)!!.gecti)
        kitap("c", "Hac", dizinli = false)
        // Kelime dizini bitmemişken "bulunamadı" denemez.
        assertNull(kapi.bak("oruç", null, null))
        assertNull(kapi.bak("bu nedir", null, listOf("a")))
    }

    @Test fun ekliYazilisTaninirBenzeriTaninmaz() {
        for ((a, b) in listOf("oruç" to "orucun", "namazın" to "namaz", "kitabı" to "kitap", "kitap" to "kitabın", "zekât" to "zekatı", "hac" to "haccın", "sabır" to "sabırla")) assertTrue("$a $b", ayni(a, b))
        for ((a, b) in listOf("istimna" to "istimta", "deneme" to "deniz", "masa" to "masal", "bilgisayar" to "bilgi", "makarna" to "mak", "hac" to "hacet")) assertFalse("$a $b", ayni(a, b))
        assertTrue(ayni("الصلاة", "صلاتهم") || ayni("الصلاة", "وَالصَّلَاةُ"))
        assertTrue(ayni("التوبة", "توبته") || ayni("التوبة", "للتوبة"))
        assertFalse(ayni("الاستمناء", "الاستنجاء"))
    }

    @Test fun gectigiYerlerOzgunMetinde() {
        val m = "Kim ORUÇ tutarsa… Orucun sevabı"
        assertEquals(listOf("ORUÇ", "Orucun"), KelimeEsi.yerler(listOf("oruc"), m).map { m.substring(it) })
    }

    @Test fun kopyalarTekSatirOlur() {
        fun yer(k: String, m: String) = AnlamDizini.Yer(LafizArama.Bulgu(k, 0, 1, null, Pasaj(m, emptyList(), false, false, 0), 0), 0, m.length, m, "tr", 0.1)
        val m = "Bir kimse yolda giderken yağmura tutulsa ve bir ağacın altında beklese"
        val r = AyniMetin.birlestir(listOf(yer("a", m), yer("b", "$m."), yer("c", "Bambaşka bir konudan söz eden, ötekine hiç benzemeyen uzunca cümle"), yer("d", m), yer("a", m)))
        assertEquals(listOf("a", "c", "a"), r.map { it.first.bulgu.kitap })
        assertEquals(listOf("b", "d"), r[0].second.map { it.bulgu.kitap })
        assertFalse(AyniMetin.mi("kısa metin", "kısa metin"))
    }
}
