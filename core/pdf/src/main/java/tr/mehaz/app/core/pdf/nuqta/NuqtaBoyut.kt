package tr.mehaz.app.core.pdf.nuqta

import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.waraqa.GriIslemAcik
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Nuqta'nın girdi boyu (3.0.0, K76; Nuqta model kartı "Three settings that matter"): sayfa biçimli görüntü (uzun
 * kenar ≤ 2 × kısa kenar, kısa kenar ≥ 450) eğitim boyuna, yaklaşık 2,4 megapiksele ölçeklenir ("Hassas"); yavaş
 * telefonda 1,2 megapiksel ("Hızlı"). Satır kırpıntısı olduğu gibi kalır; 2,4 MP hiç aşılmaz.
 */
object NuqtaBoyut {
    const val HASSAS = 2_400_000
    const val HIZLI = 1_200_000

    fun sayfaMi(w: Int, h: Int): Boolean = min(w, h) >= 450 && max(w, h) <= 2 * min(w, h)

    /** Hedef boyut (genişlik, yükseklik). */
    fun hedef(w: Int, h: Int, piksel: Int): Pair<Int, Int> {
        val alan = w.toLong() * h
        val o = when {
            sayfaMi(w, h) -> sqrt(piksel.toDouble() / alan)
            alan > HASSAS -> sqrt(HASSAS.toDouble() / alan)
            else -> 1.0
        }
        return max((w * o).roundToInt(), 1) to max((h * o).roundToInt(), 1)
    }

    /** Gri görüntüyü hedef boya getirir ve RGB baytlarına çevirir (model RGB ister). */
    fun rgb(g: GriGoruntu, piksel: Int): Triple<ByteArray, Int, Int> {
        val (w, h) = hedef(g.genislik, g.yukseklik, piksel)
        val r = GriIslemAcik.boyutlandir(g, w, h)
        val out = ByteArray(w * h * 3)
        for (i in 0 until w * h) {
            val v = r.piksel[i]
            out[3 * i] = v; out[3 * i + 1] = v; out[3 * i + 2] = v
        }
        return Triple(out, w, h)
    }
}
