package tr.mehaz.app.tercume

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.ag.AgKoprusu
import tr.mehaz.app.tercume.SohbetBicimi.Sonuc
import java.io.File

class TercumeMetniTest {
    private val baglam = KitapBaglami("كتاب الاختبار", "مؤلف", "Fıkıh › Hanefî", "باب الربا")

    @Test fun cevapParagraflaraDagilir() {
        val r = TercumeMetni.ayir("Tamam:\n[1] Birinci\nsatır\n\n**[3]** Üçüncü\n[3] yineleme\n[9] fazla", 3)
        assertEquals(listOf("Birinci\nsatır", null, "Üçüncü"), r)
        assertEquals(listOf("Numarasız"), TercumeMetni.ayir("Numarasız", 1))
        assertEquals(listOf(null, null), TercumeMetni.ayir("Numarasız", 2))
        // Metin içindeki köşeli ayraç ve rakam bölmez.
        assertEquals(listOf("Zeyd [2] geldi [caizdir]", "iki"), TercumeMetni.ayir("[1] Zeyd [2] geldi [caizdir]\n[2] iki", 2))
    }

    @Test fun ozetlenenVeTurkceOlmayanKabulEdilmez() {
        val asil = "كلمة طويلة ".repeat(40)
        assertFalse(TercumeMetni.akiciUygun(asil, "Kısa özet."))
        assertTrue(TercumeMetni.akiciUygun(asil, "uzun kelime ".repeat(30)))
        assertFalse(TercumeMetni.akiciUygun("كلمة", "كلمة"))
        assertTrue(TercumeMetni.akiciUygun("باب الربا", "Faiz babı"))
    }

    @Test fun istekYalnizKitapBilgisiTasir() {
        val p = TercumeMetni.cevrilecek(listOf(Paragraf(0, "نص أول"), Paragraf(1, "12"), Paragraf(2, "نص ثان")))
        assertEquals(listOf(0, 2), p.map { it.blok })
        val s = TercumeMetni.soru(baglam, "آخر الصفحة السابقة", TercumeMetni.istekler(p, Gorunus.AKICI).single())
        assertTrue("[1]\nنص أول" in s && "[2]\nنص ثان" in s && "Hanefî" in s && "باب الربا" in s && "çevirme" in s)
    }

    @Test fun uzunSayfaBolunurMetinKaybolmaz() {
        val p = List(30) { Paragraf(it, "كلمة ".repeat(120).trim()) }
        for (g in Gorunus.entries) {
            val i = TercumeMetni.istekler(p, g)
            assertTrue(i.size > 1)
            assertEquals(p.joinToString(" ") { it.metin }, i.flatten().joinToString(" ") { it.metin })
        }
    }

    @Test fun metinDegisinceOzetDegisir() {
        val a = listOf(Paragraf(0, "نص"))
        assertEquals(TercumeMetni.ozet(a), TercumeMetni.ozet(listOf(Paragraf(0, "نص"))))
        assertNotEquals(TercumeMetni.ozet(a), TercumeMetni.ozet(listOf(Paragraf(0, "نصا"))))
        assertNotEquals(TercumeMetni.ozet(a), TercumeMetni.ozet(listOf(Paragraf(1, "نص"))))
    }

    @Test fun saklananBicimDenetlenir() {
        val j = TercumeMetni.yaz(listOf(TercumeMetni.Sonuc(0, "a", null), TercumeMetni.Sonuc(2, null, listOf(KirikMana.Satir("ب", "b"), KirikMana.Satir("ت", null))), TercumeMetni.Sonuc(3, null, null)))
        assertEquals("[[0,\"a\"],[2,[[\"ب\",\"b\",null],[\"ت\",null,null]]],[3,null]]", j)
        assertTrue(TercumeMetni.gecerliMi(j))
        for (b in listOf("{}", "[[0]]", "[[\"a\",\"b\"]]", "[[0,[1]]]", "x")) assertFalse(b, TercumeMetni.gecerliMi(b))
    }

    @Test fun cevapKodlari() {
        assertEquals(Sonuc.Metin("m"), SohbetBicimi.coz(200, """{"choices":[{"message":{"content":"m"},"finish_reason":"stop"}]}"""))
        // Yarıda kesilen cevap tam sayılmaz.
        assertEquals(Sonuc.Gecici(), SohbetBicimi.coz(200, """{"choices":[{"message":{"content":"m"},"finish_reason":"length"}]}"""))
        assertEquals(Sonuc.Gecici(), SohbetBicimi.coz(200, "bozuk"))
        assertEquals(Sonuc.Gecici(), SohbetBicimi.coz(503, ""))
        assertEquals(Sonuc.Gecici(), SohbetBicimi.coz(AgKoprusu.ZAMAN_ASIMI, ""))
        assertEquals(Sonuc.Gecici(), SohbetBicimi.coz(429, "quota per minute"))
        assertEquals(Sonuc.Gecici(true), SohbetBicimi.coz(429, "GenerateRequestsPerDayPerProjectPerModel-FreeTier"))
        assertEquals(Sonuc.AnahtarGecersiz, SohbetBicimi.coz(400, "API key not valid. Please pass a valid API key."))
        assertEquals(Sonuc.AnahtarGecersiz, SohbetBicimi.coz(401, ""))
        assertEquals(Sonuc.Uymadi, SohbetBicimi.coz(400, "unknown field"))
        assertEquals(Sonuc.AgYok, SohbetBicimi.coz(AgKoprusu.AG_YOK, ""))
        assertEquals(listOf("gemini-x", "y"), SohbetBicimi.modeller("""{"data":[{"id":"models/gemini-x"},{"id":"y"},{}]}"""))
        assertNull(SohbetBicimi.modeller("[]"))
    }

    @Test fun adresler() {
        assertEquals("https://ornek.com/v1", SohbetBicimi.adresDuzelt(" ornek.com/v1/chat/completions/ "))
        for (k in listOf("http://ornek.com/v1", "", "a b", "https://u:p@ornek.com/v1", "ftp://x/v1")) assertNull(k, SohbetBicimi.adresDuzelt(k))
        val kitap = AgKoprusu.KITAP_KOKU + "main/a/pages.jsonl"
        assertTrue(AgKoprusu.izinli(AgKoprusu.KITAP, kitap))
        assertFalse(AgKoprusu.izinli(AgKoprusu.KITAP, AgKoprusu.KITAP_KOKU + "../../../baska"))
        assertFalse(AgKoprusu.izinli(AgKoprusu.KITAP, "https://huggingface.co/baska"))
        assertFalse(AgKoprusu.izinli(AgKoprusu.TERCUME, "https://ornek.com/yukle"))
        assertFalse(AgKoprusu.izinli(9, kitap))
    }

    @Test fun saglayiciTarifleri() {
        val l = SaglayiciTarifi.oku(File("src/main/assets/model/saglayicilar.json").readText())
        assertEquals("gemini", l.first().kimlik)
        assertTrue(l.first().modeller.size >= 3)
        for (s in l) if (s.kimlik != SaglayiciTarifi.OZEL) assertEquals(s.adres, SohbetBicimi.adresDuzelt(s.adres))
        assertEquals(l.size, l.map { it.kimlik }.toSet().size)
    }
}
