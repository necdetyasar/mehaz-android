package tr.mehaz.app.core.database.ezber

import kotlin.math.E
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * FSRS-6 tekrar zamanlaması (3.3.2, K87): py-fsrs 6.3.0'ın (open-spaced-repetition, MIT) formülleri ve varsayılan
 * değerleriyle; öğrenme adımı ve rastgele kaydırma yok, birim gündür. Sonuç resmî paketin çıktısıyla testte karşılaştırılır.
 */
object Fsrs {
    data class Kart(val kararlilik: Double, val zorluk: Double)

    /** Resmî değerlendirme sırası: 1 hatırlamadı, 2 zor, 3 iyi, 4 kolay. */
    fun degerlendir(kart: Kart?, gecenGun: Int, puan: Int): Kart {
        require(puan in 1..4)
        if (kart == null) return Kart(kararli(W[puan - 1]), zorlukSinirla(ilkZorluk(puan)))
        val s = kart.kararlilik
        val yeni = when {
            gecenGun < 1 -> {
                val artis = E.pow(W[17] * (puan - 3 + W[18])) * s.pow(-W[19])
                s * if (puan >= 3) max(artis, 1.0) else artis
            }
            puan == 1 -> {
                val r = hatirlama(kart, gecenGun)
                min(W[11] * kart.zorluk.pow(-W[12]) * ((s + 1).pow(W[13]) - 1) * E.pow((1 - r) * W[14]), s / E.pow(W[17] * W[18]))
            }
            else -> {
                val r = hatirlama(kart, gecenGun)
                s * (1 + E.pow(W[8]) * (11 - kart.zorluk) * s.pow(-W[9]) * (E.pow((1 - r) * W[10]) - 1) * (if (puan == 2) W[15] else 1.0) * (if (puan == 4) W[16] else 1.0))
            }
        }
        val z = kart.zorluk + (10 - kart.zorluk) * -(W[6] * (puan - 3)) / 9
        return Kart(kararli(yeni), zorlukSinirla(W[7] * ilkZorluk(4) + (1 - W[7]) * z))
    }

    /** [gecenGun] sonra hatırlama ihtimali (0–1). */
    fun hatirlama(k: Kart, gecenGun: Int): Double = (1 + CARPAN * max(0, gecenGun) / k.kararlilik).pow(-W[20])

    /** Hatırlama ihtimalinin [hedef]e ineceği gün sayısı; en az 1. */
    fun aralik(k: Kart, enCok: Int = 365, hedef: Double = 0.9): Int =
        Math.rint(k.kararlilik / CARPAN * (hedef.pow(-1 / W[20]) - 1)).toInt().coerceIn(1, enCok)

    private fun ilkZorluk(puan: Int) = W[4] - E.pow(W[5] * (puan - 1)) + 1
    private fun kararli(s: Double) = max(s, 0.001)
    private fun zorlukSinirla(z: Double) = z.coerceIn(1.0, 10.0)

    private val W = doubleArrayOf(
        0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666, 0.796, 1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425,
        0.0912, 0.0658, 0.1542,
    )
    private val CARPAN = 0.9.pow(-1 / W[20]) - 1
}
