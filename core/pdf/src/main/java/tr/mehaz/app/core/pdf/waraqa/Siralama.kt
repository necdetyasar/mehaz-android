package tr.mehaz.app.core.pdf.waraqa

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Eksene hizalı kutu (görüntü pikseli, y aşağı). */
data class Kutu(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    val genislik get() = max(x1 - x0, 0f)
    val yukseklik get() = max(y1 - y0, 0f)
    val cx get() = (x0 + x1) / 2f
    val cy get() = (y0 + y1) / 2f
    val enBoy get() = genislik / max(yukseklik, 1f)

    companion object {
        fun noktalardan(n: List<Pair<Float, Float>>): Kutu? {
            if (n.isEmpty()) return null
            return Kutu(n.minOf { it.first }, n.minOf { it.second }, n.maxOf { it.first }, n.maxOf { it.second })
        }

        fun birlesim(l: List<Kutu>): Kutu? {
            if (l.isEmpty()) return null
            return Kutu(l.minOf { it.x0 }, l.minOf { it.y0 }, l.maxOf { it.x1 }, l.maxOf { it.y1 })
        }
    }
}

/**
 * Arapça okuma sırası (sağdan sola): karşılıklı iki sayfa (açık kitap taraması), sütunlar ve sütunları kesen başlıklar.
 * waraqa-rs `order.rs`'in (Apache-2.0) Kotlin uyarlaması.
 */
internal object Siralama {

    fun ortanca(sirali: List<Float>): Float? {
        if (sirali.isEmpty()) return null
        val m = sirali.size / 2
        return if (sirali.size % 2 == 0) (sirali[m - 1] + sirali[m]) / 2f else sirali[m]
    }

    private fun ortancaBoy(k: List<Kutu>): Float = max(ortanca(k.map { it.yukseklik }.sorted()) ?: 1f, 1f)

    private fun yuzdelikSirali(s: List<Float>, p: Float): Float {
        if (s.isEmpty()) return 0f
        val i = (p / 100f) * (s.size - 1)
        val a = floor(i).toInt()
        val b = ceil(i).toInt()
        val f = i - a
        return s[a] * (1 - f) + s[b] * f
    }

    fun sirala(k: List<Kutu>, w: Float, h: Float): List<Int> {
        if (k.isEmpty()) return emptyList()
        val hm = ortancaBoy(k)
        val acik = ikiSayfa(k, w, h)
        if (acik != null) return parca(acik.first, k, hm) + parca(acik.second, k, hm)
        return parca(k.indices.toList(), k, hm)
    }

    /** Açık kitap: ortada boş bir oluk varsa (sağ sayfa önce) iki parça. */
    private fun ikiSayfa(k: List<Kutu>, width: Float, height: Float): Pair<List<Int>, List<Int>>? {
        if (width < 1.1f * height || k.size < 6) return null
        val wi = width.toInt() + 1
        val ortu = IntArray(wi)
        val cys = k.map { it.cy }.sorted()
        val yLo = yuzdelikSirali(cys, 5f)
        val yHi = yuzdelikSirali(cys, 95f)
        for (b in k) {
            val c = b.cy
            if (b.genislik < 0.6f * width && c >= yLo && c <= yHi) {
                val s = min(max(b.x0, 0f).toInt(), wi - 1)
                val e = min(max(b.x1, 0f).toInt() + 1, wi)
                for (x in s until e) ortu[x]++
            }
        }
        val izin = max(floor(0.04f * k.size).toInt(), 1)
        val xs = (0.35f * width).toInt()
        val xe = min((0.65f * width).toInt(), wi)
        var enIyi = 0
        var oluk = -1
        var seri = 0
        for (x in xs until xe) {
            seri = if (ortu[x] <= izin) seri + 1 else 0
            if (seri > enIyi) { enIyi = seri; oluk = x - seri / 2 }
        }
        if (oluk < 0 || enIyi < 0.01f * width) return null
        val g = oluk.toFloat()
        var sol = 0
        var sag = 0
        var govdeKesen = 0
        var kesen = 0
        for (b in k) {
            if (b.x0 < g && b.x1 > g) {
                kesen++
                if (b.cy in yLo..yHi) govdeKesen++
            } else if (b.genislik < 0.6f * width) {
                if (b.x1 <= g) sol++ else if (b.x0 >= g) sag++
            }
        }
        if (sol < 2 || sag < 2 || govdeKesen > izin || kesen * 4 >= k.size) return null
        return k.indices.filter { k[it].cx >= g } to k.indices.filter { k[it].cx < g }
    }

    private fun sutunlar(ids: List<Int>, k: List<Kutu>, hm: Float): List<List<Int>> {
        class Grup(var x1: Float, val ids: MutableList<Int>)
        val gruplar = ArrayList<Grup>()
        for (i in ids.sortedBy { k[it].x0 }) {
            val b = k[i]
            val son = gruplar.lastOrNull()
            if (son != null && b.x0 <= son.x1 - 0.4f * hm) {
                son.ids += i
                son.x1 = max(son.x1, b.x1)
            } else gruplar += Grup(b.x1, mutableListOf(i))
        }
        return gruplar.sortedByDescending { it.x1 }.map { it.ids }
    }

    private fun serit(band: List<Int>, k: List<Kutu>, hm: Float): List<Int> =
        sutunlar(band, k, hm).flatMap { col -> col.sortedWith(compareBy<Int> { k[it].y0 }.thenByDescending { k[it].x1 }) }

    private fun satirGrupla(ids: List<Int>, k: List<Kutu>, hm: Float): List<List<Int>> {
        val out = ArrayList<Pair<Float, MutableList<Int>>>()
        for (i in ids.sortedBy { k[it].cy }) {
            val son = out.lastOrNull()
            if (son != null && abs(k[i].cy - son.first) < 0.5f * hm) son.second += i else out += k[i].cy to mutableListOf(i)
        }
        return out.map { it.second }
    }

    private fun sutunBul(adaylar: List<Int>, k: List<Kutu>, hm: Float): List<Kutu> {
        var cols = sutunlar(adaylar, k, hm).filter { it.size >= 2 }
        if (cols.size >= 3) {
            val suzulmus = cols.filterIndexed { idx, col ->
                col.any { i ->
                    val bi = k[i]
                    cols.withIndex().any { (o, other) -> o != idx && other.any { j -> bi.y0 < k[j].y1 && bi.y1 > k[j].y0 } }
                }
            }
            if (suzulmus.size >= 2) cols = suzulmus
        }
        if (cols.size < 2) return emptyList()
        val sinirlar = cols.mapNotNull { c -> Kutu.birlesim(c.map { k[it] }) }
        val yanyana = sinirlar.indices.any { a -> (a + 1 until sinirlar.size).any { b -> max(sinirlar[a].y0, sinirlar[b].y0) < min(sinirlar[a].y1, sinirlar[b].y1) } }
        return if (yanyana) sinirlar else emptyList()
    }

    private fun olukVadisi(dar: List<Int>, k: List<Kutu>, parca: Kutu, hm: Float): List<Kutu> {
        if (dar.size < 4) return emptyList()
        val sw = max(parca.genislik, 1f)
        val lo = parca.x0 + 0.25f * sw
        val hi = parca.x1 - 0.25f * sw
        if (hi <= lo) return emptyList()
        val duraklar = ArrayList<Float>()
        duraklar += lo; duraklar += hi
        for (i in dar) {
            val b = k[i]
            if (b.x0 > lo && b.x0 < hi) duraklar += b.x0
            if (b.x1 > lo && b.x1 < hi) duraklar += b.x1
        }
        duraklar.sort()
        data class Seri(val a: Float, var b: Float, val n: Int)
        val seriler = ArrayList<Seri>()
        for (j in 0 until duraklar.size - 1) {
            val a = duraklar[j]
            val b = duraklar[j + 1]
            if (b - a <= 1e-6f) continue
            val orta = (a + b) / 2f
            val n = dar.count { k[it].x0 < orta && orta < k[it].x1 }
            val son = seriler.lastOrNull()
            if (son != null && son.n == n) son.b = b else seriler += Seri(a, b, n)
        }
        val enAz = seriler.minOfOrNull { it.n } ?: return emptyList()
        val enIyi = seriler.filter { it.n == enAz }.maxByOrNull { it.b - it.a } ?: return emptyList()
        val gx = (enIyi.a + enIyi.b) / 2f
        val sol = ArrayList<Int>()
        val sag = ArrayList<Int>()
        var kesen = 0
        for (i in dar) {
            val b = k[i]
            val s = b.x1 <= gx + 0.2f * hm
            val r = b.x0 >= gx - 0.2f * hm
            when {
                s && !r -> sol += i
                r && !s -> sag += i
                else -> kesen++
            }
        }
        if (sol.size < 2 || sag.size < 2 || kesen >= min(sol.size, sag.size)) return emptyList()
        val ls = Kutu.birlesim(sol.map { k[it] }) ?: return emptyList()
        val rs = Kutu.birlesim(sag.map { k[it] }) ?: return emptyList()
        val ayri = ls.x1 < rs.x0 - 0.4f * hm
        val ortusur = max(ls.y0, rs.y0) < min(ls.y1, rs.y1)
        return if (ayri && ortusur) listOf(rs, ls) else emptyList()
    }

    private fun parca(ids: List<Int>, k: List<Kutu>, hm: Float): List<Int> {
        if (ids.size < 3) return serit(ids, k, hm)
        val sinir = Kutu.birlesim(ids.map { k[it] }) ?: return emptyList()
        val sw = max(sinir.genislik, 1f)
        val dar = ids.filter { k[it].genislik < 0.58f * sw }
        var cols = sutunBul(dar, k, hm)
        if (cols.isEmpty()) cols = sutunBul(satirGrupla(dar, k, hm).filter { it.size >= 2 }.flatten(), k, hm)
        if (cols.isEmpty()) cols = olukVadisi(dar, k, sinir, hm)
        if (cols.size < 2) return serit(ids, k, hm)
        val sirali = cols.sortedBy { it.x0 }
        val oluklar = sirali.zipWithNext().filter { (a, b) -> b.x0 > a.x1 }.map { (a, b) -> a.x1 to b.x0 }
        val kesenler = ids.filter { i ->
            val eb = k[i]
            val ortusen = cols.count { c -> min(eb.x1, c.x1) - max(eb.x0, c.x0) > 0.2f * hm }
            if (ortusen >= 2) return@filter true
            val cx = eb.cx
            val oluktaMi = oluklar.any { (a, b) -> cx in a..b }
            if (!oluktaMi || eb.genislik < 1.2f * hm) return@filter false
            ids.none { j -> j != i && (max(k[j].y0, eb.y0) < min(k[j].y1, eb.y1) || abs(k[j].cy - eb.cy) < 0.5f * hm) }
        }.sortedWith(compareBy<Int> { k[it].cy }.thenByDescending { k[it].x1 })
        if (kesenler.isEmpty()) return serit(ids, k, hm)
        var kalan = ids.filter { it !in kesenler }
        val akis = ArrayList<Int>(ids.size)
        for (s in kesenler) {
            val sy = k[s].cy
            val (once, sonra) = kalan.partition { k[it].cy < sy }
            if (once.isNotEmpty()) akis += serit(once, k, hm)
            akis += s
            kalan = sonra
        }
        if (kalan.isNotEmpty()) akis += serit(kalan, k, hm)
        return akis
    }
}
