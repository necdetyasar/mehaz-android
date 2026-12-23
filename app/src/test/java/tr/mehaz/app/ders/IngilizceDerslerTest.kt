package tr.mehaz.app.ders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IngilizceDerslerTest {
    private val dersler = IngilizceDersleri.hepsi

    @Test
    fun yirmiDersVeKimlikler() {
        assertEquals((1..20).toList(), dersler.map { it.no })
        for (d in dersler) for (i in d.adimlar.indices) assertNotNull(IngilizceDersleri.soru(IngilizceDersleri.kimlik(d.no, i)))
        // İki dizinin kimlikleri karışmaz.
        assertNull(HazirDersler.soru("e1.1"))
        assertNull(IngilizceDersleri.soru("h1.1"))
        assertNull(IngilizceDersleri.soru("e99.1"))
        assertEquals(DersDizisi.hepsi.size, DersDizisi.hepsi.map { it.on }.distinct().size)
        assertEquals(DersDizisi.hepsi.size, DersDizisi.hepsi.map { it.anahtar }.distinct().size)
    }

    /** Sorulan her kelime daha önce bir örnekte ya da açıklamada geçmiştir; kullanıcı bilmediği kelimeyle karşılaşmaz. */
    @Test
    fun sorulanKelimelerOnceOgretilir() {
        val bilinen = HashSet<String>()
        val eksik = ArrayList<String>()
        fun ekle(s: String) { bilinen += IngilizceKurali.kelimeler(s) }
        for (d in dersler) for (a in d.adimlar) {
            ekle(a.metin); a.ornekler.forEach { ekle(it.yazi) }; ekle(a.soru.yonerge); ekle(a.soru.aciklama)
            // İlk cevap öğretilendir, ötekiler de kabul edilen söyleyişlerdir.
            for (k in IngilizceKurali.kelimeler(a.soru.dogru.first())) if (k !in bilinen && listOf("s", "es", "ed", "ing").none { k.removeSuffix(it) in bilinen && k.endsWith(it) }) eksik += "${d.no}: $k"
        }
        assertEquals(emptyList<String>(), eksik)
    }

    @Test
    fun herCevapKendiniTutar() {
        for (d in dersler) for (a in d.adimlar) for (c in a.soru.dogru) {
            assertTrue(c, IngilizceKurali.denetle(c, a.soru.dogru).dogru)
            assertTrue(c, IngilizceKurali.denetle(c.lowercase().trimEnd('.', '?'), a.soru.dogru).dogru)
        }
    }

    @Test
    fun yazilisFarkiHataSayilmaz() {
        fun tut(cevap: String, dogru: String) = IngilizceKurali.denetle(cevap, listOf(dogru)).dogru
        assertTrue(tut("I'm a student", "I am a student."))
        assertTrue(tut("ı am a student", "I am a student."))
        assertTrue(tut("İ don’t know", "I do not know."))
        assertTrue(tut("What's this", "What is this?"))
        assertTrue(tut("I can't swim", "I cannot swim."))
        assertTrue(tut("it is 5 oclock", "It is five o'clock."))
        assertTrue(tut("in sha allah i will come", "Inshallah I will come."))
        assertFalse(tut("I a student", "I am a student."))
        assertFalse(tut("She read a book", "She reads a book."))
    }

    @Test
    fun yanlisKelimeGosterilir() {
        val r = IngilizceKurali.denetle("He work here", listOf("He works here."))
        assertFalse(r.dogru)
        assertTrue(r.harfler)
        assertEquals(listOf("He" to true, "works" to false, "here." to true), r.kelimeler)
        assertFalse(IngilizceKurali.denetle("no idea", listOf("He works here.")).harfler)
        assertFalse(IngilizceKurali.denetle("?", listOf("He works here.")).dogru)
    }
}
