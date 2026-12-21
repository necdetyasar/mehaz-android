package tr.mehaz.app.core.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 3.0.1 (K78): hattat yazı tipiyle (Amiri) dizilmiş harekeli Arapçanın glif geometrisi. Konumlar uydurmadır; her
 * harfin çıkış noktası, mürekkep kutusu ve çizim sırası bu biçimdeki PDF'lerdeki düzeni taklit eder.
 */
class ArapcaDizilisTest {

    private var sira = 0

    /** x: çıkış noktası; kutu sol..sag; y: taban çizgisi (kaydırılmış harekede farklı). */
    private fun g(c: Char, x: Float, sol: Float, sag: Float, y: Float = 100f) =
        SatirKurucu.G(c.code, sol, sag, y, y + 8f, x, y, 13f, sira++, false, false, genisSol = minOf(x, sol), genisSag = sag)

    private fun kur(vararg g: SatirKurucu.G) = SatirKurucu().kur(g.toList()).joinToString("\n") { it.metin }

    /** ح, م'in altına uzanır: kutusunun ortası م'inkinden sağda ama kalem sırası solda. */
    @Test fun ustUsteBinenHarflerKalemSirasinda() {
        assertEquals("المحتاج", kur(
            g('ا', 122.5f, 123.3f, 125.4f), g('ل', 118.9f, 118.3f, 122.5f), g('م', 115.1f, 114.7f, 120.9f),
            g('ح', 114.3f, 113.9f, 122.0f), g('ت', 111.1f, 110.8f, 114.6f), g('ا', 108.2f, 108.7f, 111.5f), g('ج', 99.6f, 100.0f, 109.4f),
        ))
    }

    /** pdfium'un çevirdiği ayraç yeniden çevrilmez; çevrilmemiş olan çevrilir. */
    @Test fun ayracYonuKanitaGore() {
        fun satir(ac: Char, kapa: Char) = kur(
            g('ب', 190f, 190f, 196f), g('ا', 187f, 187f, 190f), g('ب', 181f, 181f, 187f),
            g(ac, 172f, 172f, 176f), g('ب', 166f, 166f, 172f), g('ا', 163f, 163f, 166f), g('ب', 157f, 157f, 163f), g(kapa, 153f, 153f, 157f),
            g('ب', 142f, 142f, 148f), g('ا', 139f, 139f, 142f), g('ب', 133f, 133f, 139f),
        )
        assertEquals("باب (باب) باب", satir('(', ')'))
        assertEquals("باب (باب) باب", satir(')', '('))
    }

    /** Dar harfte hareke komşusunun üstüne taşar: her harf kendi harekesini alır; kaydırılmış hareke de silinmez. */
    @Test fun harekeKendiHarfinde() {
        val gl = ArrayList<SatirKurucu.G>()
        var x = 400f
        // Beş kez "لُبِسَ": her harekenin mürekkebi soldaki komşu harfle daha çok örtüşür.
        repeat(5) {
            for ((h, i) in listOf('ل' to 'ُ', 'ب' to 'ِ', 'س' to 'َ')) {
                gl += g(h, x, x, x + 3.6f); gl += g(i, x - 2.6f, x - 2.4f, x + 0.9f); x -= 3.6f
            }
            x -= 6f
        }
        assertEquals(List(5) { "لُبِسَ" }.joinToString(" "), SatirKurucu().kur(gl).single().metin)
    }

    /** Aynı noktadan başlayıp ayrı yere basılan iki hareke kopya değildir ("وَأَ"). */
    @Test fun ayniNoktadanIkiHarekeKopyaDegil() {
        val ustun = g('َ', 156.4f, 154.7f, 157.0f, 99.8f)
        assertEquals("وَأَ", kur(ustun, g('و', 157.9f, 156.9f, 163.1f), g('َ', 157.1f, 158.8f, 162.0f), g('أ', 154.0f, 154.0f, 156.9f)))
    }

    /** Kuyruğu sola taşan harften (ر) sonraki kelime arası çıkış noktasından ölçülür. */
    @Test fun kuyrukKelimeArasiniKapatmaz() {
        assertEquals("دار باب", kur(
            g('د', 130f, 130f, 135f), g('ا', 127f, 127f, 130f), g('ر', 122f, 120f, 127f),
            g('ب', 113f, 113f, 119.4f), g('ا', 110f, 110f, 113f), g('ب', 104f, 104f, 110f),
        ))
    }
}
