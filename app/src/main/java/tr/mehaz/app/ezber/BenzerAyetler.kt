package tr.mehaz.app.ezber

import kotlin.math.ln

/**
 * Birbirine benzeyen ayetler (3.8.0, K95): ezberde en çok karışan yerler. Yalnız mushafın kendi metni kelime kelime
 * karşılaştırılır; model, meal ya da hazır liste kullanılmaz ve metin değiştirilmez.
 */
class BenzerAyetler(private val hepsi: List<Mushaf.Ayet>) {
    /** [fark]: mushaftaki kelimelerden öbür ayette karşılığı olmayanların sırası. */
    data class Taraf(val ayet: Mushaf.Ayet, val kelimeler: List<String>, val fark: Set<Int>)

    data class Cift(val benim: Taraf, val obur: Taraf, val puan: Double)

    /** Kelimenin harfleri ve sonu dışındaki harekeleri; son hareke vakıf ve geçişle değişebildiği için ayrı tutulur. */
    private class Kelime(val metin: String, val harf: String, val govde: String, val son: Char?)

    private class Satir(val ayet: Mushaf.Ayet, val kelimeler: List<Kelime>)

    private val satirlar = hepsi.map { a -> Satir(a, a.metin.split(' ').filter { k -> k.any(Char::isLetter) }.map(::kelime)) }
    private val agirlik: Map<String, Double>
    private val ucluler = HashMap<String, MutableList<Int>>()

    init {
        val sayi = HashMap<String, Int>()
        satirlar.forEach { s -> s.kelimeler.mapTo(HashSet()) { it.harf }.forEach { sayi.merge(it, 1, Int::plus) } }
        agirlik = sayi.mapValues { ln((satirlar.size + 1.0) / it.value) }
        satirlar.forEachIndexed { i, s -> uclu(s).forEach { ucluler.getOrPut(it) { ArrayList() } += i } }
    }

    private fun uclu(s: Satir): Set<String> = s.kelimeler.windowed(3).mapTo(HashSet()) { w -> w.joinToString(" ") { it.harf } }
    private fun w(k: Kelime) = agirlik[k.harf] ?: 0.0

    /** [bolum]deki ayetlerin mushaftaki benzerleri: bölüm sırasıyla, ayet başına en çok [enCok]. */
    fun bul(bolum: List<Mushaf.Ayet>, enCok: Int = 3): List<Cift> {
        val yerler = bolum.mapTo(HashSet()) { it.sure to it.no }
        val gorulen = HashSet<Pair<Int, Int>>()
        return satirlar.indices.filter { satirlar[it].ayet.let { a -> a.sure to a.no } in yerler }.flatMap { i ->
            val a = satirlar[i]
            val aday = HashMap<Int, Int>()
            uclu(a).forEach { u -> ucluler[u]?.takeIf { it.size <= YAYGIN }?.forEach { if (it != i) aday.merge(it, 1, Int::plus) } }
            aday.entries.sortedByDescending { it.value }.take(ADAY).mapNotNull { (j, _) -> karsilastir(a, satirlar[j]) }
                .sortedByDescending { it.puan }.distinctBy { c -> c.obur.kelimeler }.take(enCok)
                // İkisi de bölümdeyse çift bir kez görünür.
                .filter { c -> satirlar.indexOfFirst { it.ayet === c.obur.ayet }.let { j -> gorulen.add(minOf(i, j) to maxOf(i, j)) } }
        }
    }

    private fun karsilastir(a: Satir, b: Satir): Cift? {
        val x = a.kelimeler
        val y = b.kelimeler
        // En ağır ortak kelime dizisi.
        val t = Array(x.size + 1) { DoubleArray(y.size + 1) }
        for (i in x.indices.reversed()) for (j in y.indices.reversed())
            t[i][j] = maxOf(t[i + 1][j], t[i][j + 1], if (x[i].harf == y[j].harf) t[i + 1][j + 1] + w(x[i]) + 0.1 else 0.0)
        val fx = x.indices.toMutableSet()
        val fy = y.indices.toMutableSet()
        var i = 0
        var j = 0
        var ortak = 0.0
        var dizi = 0.0
        var enDizi = 0.0
        while (i < x.size && j < y.size) {
            if (x[i].harf == y[j].harf && t[i][j] == t[i + 1][j + 1] + w(x[i]) + 0.1) {
                if (x[i].govde == y[j].govde && (x[i].son == y[j].son || x[i].son == null || y[j].son == null)) { fx -= i; fy -= j }
                ortak += w(x[i]); dizi += w(x[i]); enDizi = maxOf(enDizi, dizi)
                i++; j++
            } else { dizi = 0.0; if (t[i + 1][j] >= t[i][j + 1]) i++ else j++ }
        }
        // Aynı ayet: karşılaştırılacak fark yoktur.
        if (fx.isEmpty() && fy.isEmpty()) return null
        val oran = 2 * ortak / (x.sumOf(::w) + y.sumOf(::w))
        if (ortak < EN_AZ || oran < ORAN && enDizi < DIZI) return null
        return Cift(Taraf(a.ayet, x.map { it.metin }, fx), Taraf(b.ayet, y.map { it.metin }, fy), oran + enDizi / 100)
    }

    companion object {
        private const val YAYGIN = 60
        private const val ADAY = 40
        private const val EN_AZ = 12.0
        private const val ORAN = 0.6
        private const val DIZI = 30.0

        private fun kelime(m: String): Kelime {
            // İdğam ve iklâb işaretleri kelimenin kendisi değil, komşusuyla okunuşudur.
            val s = StringBuilder()
            for (c in m) when (c) {
                'ٰ' -> s.append('ا')
                'أ', 'إ', 'آ', 'ٱ' -> s.append('ا')
                'ى' -> s.append('ي')
                '\u064B', '\u08F0', '\u0657' -> s.append('\u064B')
                '\u064C', '\u08F1', '\u065E' -> s.append('\u064C')
                '\u064D', '\u08F2', '\u0656' -> s.append('\u064D')
                '\u06E2', '\u06ED' -> when (s.lastOrNull()) {
                    '\u064E' -> s.setCharAt(s.length - 1, '\u064B')
                    '\u064F' -> s.setCharAt(s.length - 1, '\u064C')
                    '\u0650' -> s.setCharAt(s.length - 1, '\u064D')
                    else -> Unit
                }
                '\u064E', '\u064F', '\u0650', '\u0651' -> s.append(c)
                else -> if (c.isLetter() && c != 'ـ' && c !in '\u06E5'..'\u06E6') s.append(c)
            }
            // Baştaki şedde önceki kelimeden gelir.
            if (s.getOrNull(1) == '\u0651') s.deleteCharAt(1)
            val son = s.lastOrNull()?.takeIf { it in '\u064B'..'\u0650' }
            val govde = if (son != null) s.dropLast(1).toString() else s.toString()
            return Kelime(m, govde.filter { it !in '\u064B'..'\u0651' }, govde, son)
        }
    }
}
