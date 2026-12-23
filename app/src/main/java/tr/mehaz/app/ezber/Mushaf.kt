package tr.mehaz.app.ezber

import android.content.Context
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.Sureler

/**
 * Mushaf metni (3.5.0, K92): Hafs, Medine yazısı; derlemede sabit özetle indirilir (`app/build.gradle.kts`). Yalnız ezber
 * denetiminde kullanılır, değiştirilmeden gösterilir.
 */
object Mushaf {
    data class Ayet(val sure: Int, val no: Int, val metin: String)

    @Volatile private var hepsi: List<Ayet>? = null

    /** Arka iş parçacığından çağrılır. */
    fun oku(c: Context): List<Ayet> = hepsi ?: synchronized(this) {
        hepsi ?: c.assets.open("ezber/mushaf.txt").bufferedReader().useLines { coz(it) }.also { hepsi = it }
    }

    internal fun coz(satirlar: Sequence<String>): List<Ayet> = satirlar.filter { it.isNotEmpty() }.map { s ->
        val (a, b, m) = s.split('|', limit = 3)
        Ayet(a.toInt(), b.toInt(), m)
    }.toList()

    /** Bölümün ilk ve son ayeti; mushafta yeri belli olmayan ("Başka") bölümde null. */
    fun yer(b: Ezber.Bolum): Pair<Pair<Int, Int>, Pair<Int, Int>>? = yer(b.baslik, b.sure, b.ilk, b.son)

    internal fun yer(baslik: String, sure: Int?, ilk: Int?, son: Int?): Pair<Pair<Int, Int>, Pair<Int, Int>>? {
        if (sure != null && ilk != null && son != null) return (sure to ilk) to (sure to son)
        val n = Regex("^(\\d+)\\. cüz$").find(baslik)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..30 } ?: return null
        val bas = CUZLER[n - 1]
        val (s, a) = CUZLER.getOrNull(n) ?: return bas to (114 to 6)
        return bas to if (a > 1) s to a - 1 else (s - 1) to Sureler.hepsi[s - 2].ayet
    }

    fun ayetler(hepsi: List<Ayet>, yer: Pair<Pair<Int, Int>, Pair<Int, Int>>): List<Ayet> {
        val (b, s) = yer
        return hepsi.filter { (it.sure > b.first || it.sure == b.first && it.no >= b.second) && (it.sure < s.first || it.sure == s.first && it.no <= s.second) }
    }

    /** Yaklaşık sayfa (604 sayfalık mushafta, harf sayısına göre). */
    fun sayfa(hepsi: List<Ayet>, ayetler: List<Ayet>): Double {
        fun harf(l: List<Ayet>) = l.sumOf { a -> a.metin.count(Char::isLetter) }
        return SAYFA * harf(ayetler).toDouble() / harf(hepsi)
    }

    private const val SAYFA = 604

    /** Cüzlerin başladığı sure ve ayet. */
    internal val CUZLER = listOf(
        1 to 1, 2 to 142, 2 to 253, 3 to 93, 4 to 24, 4 to 148, 5 to 82, 6 to 111, 7 to 88, 8 to 41, 9 to 93, 11 to 6, 12 to 53, 15 to 1, 17 to 1,
        18 to 75, 21 to 1, 23 to 1, 25 to 21, 27 to 56, 29 to 46, 33 to 31, 36 to 28, 39 to 32, 41 to 47, 46 to 1, 51 to 31, 58 to 1, 67 to 1, 78 to 1,
    )
}
