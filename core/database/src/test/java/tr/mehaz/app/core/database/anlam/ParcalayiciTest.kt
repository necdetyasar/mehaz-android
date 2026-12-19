package tr.mehaz.app.core.database.anlam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.SayfaMetni

class ParcalayiciTest {
    private val say: (String) -> Int = { m -> m.split(' ').count { it.isNotBlank() } }
    private fun bloklar(vararg b: Pair<String, String>) = MiniJson.yaz(b.map { listOf(it.first, it.second) })
    private fun kelimeler(n: Int, on: String) = (1..n).joinToString(" ") { "$on$it" }

    @Test fun kisaSayfaTekParca() {
        val j = bloklar("h2" to "Namaz Bahsi", "p" to "Namaz dinin direğidir.")
        val p = Parcalayici.parcala(j, say)
        assertEquals(1, p.size)
        assertEquals(SayfaMetni.cikar(j), p[0].metin)
    }

    @Test fun bosVeAranmayanSayfaParcasiz() {
        assertEquals(0, Parcalayici.parcala(bloklar("M" to "künye", "x" to "gizli"), say).size)
        assertEquals(0, Parcalayici.parcala("bozuk", say).size)
    }

    /** Her parça sınırın içinde, sayfa metnindeki yeri kesin, ardışık parçalar örtüşür, hiçbir yer atlanmaz. */
    @Test fun uzunSayfaOrtusmeliParcalar() {
        val j = bloklar(*(1..12).map { "p" to kelimeler(90, "k$it.") + "." }.toTypedArray())
        val metin = SayfaMetni.cikar(j)
        val p = Parcalayici.parcala(j, say, enCok = 200, ortusme = 20)
        assertTrue(p.size >= 6)
        for (x in p) {
            assertTrue("${say(x.metin)}", say(x.metin) <= 200)
            assertEquals(metin.substring(x.bas, x.son), x.metin)
        }
        for (i in 1 until p.size) {
            assertTrue("örtüşme yok: $i", p[i].bas < p[i - 1].son)
            val ortak = say(metin.substring(p[i].bas, p[i - 1].son))
            assertTrue("örtüşme $ortak", ortak in 1..20)
        }
        assertEquals(0, p.first().bas)
        assertEquals(metin.trimEnd().length, p.last().son)
    }

    @Test fun uzunParagrafCumleVeKelimedenBolunur() {
        val cumleli = bloklar("p" to (1..10).joinToString(" ") { kelimeler(50, "c$it.") + "." })
        assertTrue(Parcalayici.parcala(cumleli, say, enCok = 120, ortusme = 10).all { say(it.metin) <= 120 })
        val tekCumle = bloklar("p" to kelimeler(1000, "w"))
        val p = Parcalayici.parcala(tekCumle, say, enCok = 120, ortusme = 10)
        assertTrue(p.size >= 9)
        assertTrue(p.all { say(it.metin) <= 120 })
    }

    @Test fun baslikSonrakiBloklaKalir() {
        val j = bloklar("p" to kelimeler(150, "a"), "h2" to "Oruç Bahsi", "p" to kelimeler(60, "b"))
        val p = Parcalayici.parcala(j, say, enCok = 200, ortusme = 20)
        assertEquals(2, p.size)
        assertTrue(p[1].metin.startsWith("Oruç Bahsi b1"))
        // Başlıkla başlayan parça örtüşme taşımaz.
        assertTrue(p[1].bas >= p[0].son)
    }

    @Test fun cokKisaSonParcaOncekineKatilir() {
        val j = bloklar("p" to kelimeler(195, "a"), "p" to "son kısa")
        val p = Parcalayici.parcala(j, say, enCok = 200, ortusme = 20)
        assertEquals(1, p.size)
        assertTrue(p[0].metin.endsWith("son kısa"))
    }

    @Test fun noktalamasizParagrafKelimeOrtasindanBolunmez() {
        val json = bloklar("p" to kelimeler(300, "kel"))
        val metin = SayfaMetni.cikar(json)
        val p = Parcalayici.parcala(json, say, enCok = 100, ortusme = 10)
        assertTrue(p.size >= 3)
        for (x in p) {
            assertTrue("başta kelime ortası: ${x.bas}", x.bas == 0 || metin[x.bas - 1] == ' ')
            assertTrue("sonda kelime ortası: ${x.son}", x.son == metin.length || metin[x.son] == ' ')
            assertTrue(!x.metin.first().isWhitespace() && !x.metin.last().isWhitespace())
            assertTrue(say(x.metin) <= 100)
        }
    }

    @Test fun modelMetniHarekeVeTatviliSiler() {
        assertEquals("بسم الله الرحمن", Parcalayici.modelMetni("بِسْمِ اللَّهِ الرَّحْمَٰنِ"))
        assertEquals("مسح على الخفين", Parcalayici.modelMetni("مَسْـحٌ عَلَى الْخُفَّيْنِ"))
        // Türkçe ve Latin harfler değişmez.
        assertEquals("Mestler üzerine mesh", Parcalayici.harekesiz("Mestler üzerine mesh"))
        assertEquals("task: search result | query: يوم وليلة", GemmaIstemleri.sorgu("يَوْمٌ وَلَيْلَةٌ"))
    }

    @Test fun modelMetniKalinImleriniSiler() {
        assertEquals("abc def", Parcalayici.modelMetni("a\u0001bc\u0002 def"))
    }

    @Test fun kesitKalinImlerindenSonraDogruYerdenBaslar() {
        val sayfa = "\u0001Başlık\u0002 birinci cümle burada. \u0001kalın\u0002 ikinci cümle buradan başlar ve devam eder."
        val bas = sayfa.indexOf("ikinci")
        val k = tr.mehaz.app.core.database.arama.Pasaj.kesit(sayfa, bas, arapca = false)
        assertTrue(k.metin, k.metin.startsWith("ikinci cümle"))
        assertTrue(k.basKesik)
        assertTrue('\u0001' !in k.metin && '\u0002' !in k.metin)
    }

    @Test fun bolumYoluIcindekilerden() {
        val t = listOf(
            Parcalayici.Baslik(1, "Kitâbü't-Tahâre", 1),
            Parcalayici.Baslik(2, "Bâbü'l-Vudû", 2),
            Parcalayici.Baslik(3, "Faslun fî sünenihî", 5),
            Parcalayici.Baslik(2, "Bâbü'l-Mesh", 9),
            Parcalayici.Baslik(1, "Kitâbü's-Salât", 20),
        )
        assertEquals(listOf("Kitâbü't-Tahâre"), Parcalayici.bolumYolu(t, 1))
        assertEquals(listOf("Kitâbü't-Tahâre", "Bâbü'l-Vudû", "Faslun fî sünenihî"), Parcalayici.bolumYolu(t, 7))
        // Yeni bab açılınca önceki babın faslı kapanır.
        assertEquals(listOf("Kitâbü't-Tahâre", "Bâbü'l-Mesh"), Parcalayici.bolumYolu(t, 9))
        assertEquals(listOf("Kitâbü's-Salât"), Parcalayici.bolumYolu(t, 25))
        assertTrue(Parcalayici.bolumYolu(t, 0).isEmpty())
        assertTrue(Parcalayici.bolumYolu(emptyList(), 5).isEmpty())
    }

    @Test fun parcaBasligi() {
        assertEquals("Hidâye — Tahâre › Mesh", Parcalayici.parcaBasligi("Hidâye", listOf("Tahâre", "Mesh"), "Sayfa başı"))
        // Bölüm yolu yoksa sayfa başlığı (eski davranış).
        assertEquals("Hidâye — Sayfa başı", Parcalayici.parcaBasligi("Hidâye", emptyList(), "Sayfa başı"))
        assertEquals("Hidâye", Parcalayici.parcaBasligi("Hidâye", emptyList(), null))
        // Çok uzun yolda dıştaki başlık atılır, en içteki kalır.
        val uzun = "a".repeat(120)
        assertEquals("K — ${uzun} › Mesh", Parcalayici.parcaBasligi("K", listOf("x".repeat(100), uzun, "Mesh"), null))
    }

    @Test fun qwenIstemleri() {
        assertEquals("Instruct: ${QwenIstemleri.GOREV}\nQuery:مسح الخف", QwenIstemleri.sorgu("مَسْحُ الخُفِّ"))
        assertEquals("Hidâye — Mesh\nmetin", QwenIstemleri.belge("Hidâye — Mesh", "metin"))
        assertEquals("metin", QwenIstemleri.belge(null, "metin"))
    }
}
