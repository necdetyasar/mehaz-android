package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * PP-OCRv5 DBNet satır bulucusunun ön ve son işlemesi (waraqa-rs `text_lines.rs`, Apache-2.0). Model olasılık
 * haritası verir; burada 8 komşulu bileşenler, dışbükey zarf, en küçük alanlı döndürülmüş dikdörtgen ve DBNet
 * "unclip" genişletmesiyle satır kutularına çevrilir.
 */
internal object SatirBulucu {

    private val ORT = floatArrayOf(0.485f, 0.456f, 0.406f)
    private val SAP = floatArrayOf(0.229f, 0.224f, 0.225f)
    private const val KUCUK = 160
    private const val EN_COK_YAKIN = 4f
    private const val PAY = 8
    private const val UZUN_KENAR = 960
    private const val ESIK = 0.3f
    private const val KUTU_ESIGI = 0.6f
    private const val GENISLET = 1.5f
    private const val EN_COK_ADAY = 1000
    private const val EN_KUCUK = 3f

    /** Model girdisi: 1×3×rh×rw, ImageNet ortalamasıyla. */
    class Girdi(val veri: FloatArray, val h: Int, val w: Int)

    /** Olasılık haritası: ph×pw. */
    class Harita(val olasilik: FloatArray, val h: Int, val w: Int)

    fun bul(g: GriGoruntu, model: (Girdi) -> Harita): List<Kutu> {
        val w = g.genislik
        val h = g.yukseklik
        if (w < 2 || h < 2) return emptyList()
        if (h >= KUCUK) return tek(g, model)
        // Kısa şerit (tek satır gibi): kenarı çoğaltarak dolgula, 160 piksele büyüt, sonra geri ölçekle.
        val dolu = kenarCogalt(g, PAY)
        val o = (KUCUK.toFloat() / dolu.yukseklik).coerceIn(1f, EN_COK_YAKIN)
        var buyuk = dolu
        var sx = 1f
        var sy = 1f
        if (o > 1f) {
            val bw = max((dolu.genislik * o).roundToInt(), 1)
            val bh = max((dolu.yukseklik * o).roundToInt(), 1)
            if (bw.toLong() * bh <= 4_000_000L && dolu.genislik.toLong() * bh <= 4_000_000L) {
                sx = bw.toFloat() / dolu.genislik
                sy = bh.toFloat() / dolu.yukseklik
                buyuk = GriIslem.kubik(dolu, bw, bh)
            }
        }
        return tek(buyuk, model).mapNotNull { b ->
            val x0 = max(b.x0 / sx - PAY, 0f)
            val y0 = max(b.y0 / sy - PAY, 0f)
            val x1 = min(b.x1 / sx - PAY, w.toFloat())
            val y1 = min(b.y1 / sy - PAY, h.toFloat())
            if (x1 - x0 >= 2f && y1 - y0 >= 2f) Kutu(x0, y0, x1, y1) else null
        }
    }

    private fun kenarCogalt(g: GriGoruntu, m: Int): GriGoruntu {
        val w = g.genislik
        val h = g.yukseklik
        val nw = w + 2 * m
        val nh = h + 2 * m
        val out = ByteArray(nw * nh)
        for (ny in 0 until nh) {
            val sy = (ny - m).coerceIn(0, h - 1)
            for (nx in 0 until nw) out[ny * nw + nx] = g.piksel[sy * w + (nx - m).coerceIn(0, w - 1)]
        }
        return GriGoruntu(out, nw, nh)
    }

    fun hedefBoyut(w: Int, h: Int): Pair<Int, Int> {
        val uzun = max(w, h)
        val oran = if (uzun > UZUN_KENAR) UZUN_KENAR.toDouble() / uzun else 1.0
        val rh = max((Math.rint(Math.floor(h * oran) / 32.0).toInt()) * 32, 32)
        val rw = max((Math.rint(Math.floor(w * oran) / 32.0).toInt()) * 32, 32)
        return rh to rw
    }

    fun hazirla(g: GriGoruntu): Girdi {
        val (rh, rw) = hedefBoyut(g.genislik, g.yukseklik)
        val r = when {
            rh == g.yukseklik && rw == g.genislik -> g
            rw <= g.genislik && rh <= g.yukseklik -> GriIslem.alanKucult(g, rw, rh)
            else -> GriIslem.ikiDogrusal(g, rw, rh)
        }
        val duz = rh * rw
        val out = FloatArray(3 * duz)
        for (i in 0 until duz) {
            val f = GriIslem.deger(r, i) / 255f
            out[i] = (f - ORT[0]) / SAP[0]
            out[duz + i] = (f - ORT[1]) / SAP[1]
            out[2 * duz + i] = (f - ORT[2]) / SAP[2]
        }
        return Girdi(out, rh, rw)
    }

    private fun tek(g: GriGoruntu, model: (Girdi) -> Harita): List<Kutu> {
        val harita = model(hazirla(g))
        require(harita.olasilik.size == harita.h * harita.w) { "DBNet çıktı boyu tutmadı" }
        return kutular(harita.olasilik, harita.w, harita.h, g.genislik, g.yukseklik)
    }

    private class Dikdortgen(val cx: Float, val cy: Float, val ux: Float, val uy: Float, val yu: Float, val yv: Float) {
        fun kisaKenar() = min(2 * yu, 2 * yv)
        fun genislet(oran: Float): Dikdortgen {
            val w = 2 * yu
            val h = 2 * yv
            val cevre = 2 * (w + h)
            val d = if (cevre > 1e-6f) (w * h) * oran / cevre else 0f
            return Dikdortgen(cx, cy, ux, uy, yu + d, yv + d)
        }
        fun koseler(): List<Pair<Float, Float>> {
            val u = ux * yu to uy * yu
            val v = -uy * yv to ux * yv
            return listOf(
                cx - u.first - v.first to cy - u.second - v.second,
                cx + u.first - v.first to cy + u.second - v.second,
                cx + u.first + v.first to cy + u.second + v.second,
                cx - u.first + v.first to cy - u.second + v.second,
            )
        }
        fun icinde(x: Float, y: Float): Boolean {
            val dx = x - cx
            val dy = y - cy
            return kotlin.math.abs(dx * ux + dy * uy) <= yu + 1e-3f && kotlin.math.abs(-dx * uy + dy * ux) <= yv + 1e-3f
        }
    }

    fun kutular(p: FloatArray, pw: Int, ph: Int, ow: Int, oh: Int): List<Kutu> {
        val gorulen = BooleanArray(pw * ph)
        val kuyruk = IntArray(pw * ph)
        val sx = ow.toFloat() / pw
        val sy = oh.toFloat() / ph
        val out = ArrayList<Kutu>()
        var aday = 0
        for (y in 0 until ph) for (x in 0 until pw) {
            val bas = y * pw + x
            if (gorulen[bas] || p[bas] <= ESIK) continue
            if (aday >= EN_COK_ADAY) return out
            aday++
            gorulen[bas] = true
            var qb = 0
            var qs = 0
            kuyruk[qs++] = bas
            val sinir = ArrayList<Long>()
            var say = 0
            while (qb < qs) {
                val idx = kuyruk[qb++]
                val cx = idx % pw
                val cy = idx / pw
                say++
                var kenar = cx == 0 || cy == 0 || cx + 1 == pw || cy + 1 == ph
                for (dy in -1..1) {
                    val ny = cy + dy
                    if (ny < 0 || ny >= ph) continue
                    for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = cx + dx
                        if (nx < 0 || nx >= pw) continue
                        val n = ny * pw + nx
                        if (p[n] <= ESIK) kenar = true
                        else if (!gorulen[n]) { gorulen[n] = true; kuyruk[qs++] = n }
                    }
                }
                if (kenar) sinir += (cx.toLong() shl 32) or cy.toLong()
            }
            if (say < 4 || sinir.size < 3) continue
            val r = enKucukDikdortgen(sinir.map { (it shr 32).toInt() to (it and 0xFFFFFFFFL).toInt() })
            if (r.kisaKenar() < EN_KUCUK) continue
            if (ortalamaPuan(p, pw, ph, r) < KUTU_ESIGI) continue
            val e = r.genislet(GENISLET)
            if (e.kisaKenar() < EN_KUCUK + 2f) continue
            val k = Kutu.noktalardan(e.koseler().map { (px, py) ->
                Math.round(px * sx).toFloat().coerceIn(0f, ow.toFloat()) to Math.round(py * sy).toFloat().coerceIn(0f, oh.toFloat())
            })
            if (k != null && k.x1 > k.x0 && k.y1 > k.y0) out += k
        }
        return out
    }

    private fun ortalamaPuan(p: FloatArray, pw: Int, ph: Int, r: Dikdortgen): Float {
        val b = Kutu.noktalardan(r.koseler()) ?: return 0f
        val x0 = kotlin.math.floor(b.x0).toInt().coerceIn(0, pw - 1)
        val x1 = kotlin.math.ceil(b.x1).toInt().coerceIn(0, pw - 1)
        val y0 = kotlin.math.floor(b.y0).toInt().coerceIn(0, ph - 1)
        val y1 = kotlin.math.ceil(b.y1).toInt().coerceIn(0, ph - 1)
        var t = 0f
        var n = 0
        for (y in y0..y1) for (x in x0..x1) if (r.icinde(x.toFloat(), y.toFloat())) { t += p[y * pw + x]; n++ }
        return if (n > 0) t / n else 0f
    }

    private fun enKucukDikdortgen(noktalar: List<Pair<Int, Int>>): Dikdortgen {
        val zarf = disbukeyZarf(noktalar)
        if (zarf.size <= 2) {
            val b = Kutu.noktalardan(noktalar.map { it.first.toFloat() to it.second.toFloat() }) ?: Kutu(0f, 0f, 0f, 0f)
            return Dikdortgen(b.cx, b.cy, 1f, 0f, 0.5f * b.genislik, 0.5f * b.yukseklik)
        }
        var enIyiAlan = Float.POSITIVE_INFINITY
        var enIyi = Dikdortgen(0f, 0f, 1f, 0f, 0f, 0f)
        val m = zarf.size
        for (i in 0 until m) {
            val p0 = zarf[i]
            val p1 = zarf[(i + 1) % m]
            val ex = (p1.first - p0.first).toFloat()
            val ey = (p1.second - p0.second).toFloat()
            val uz = hypot(ex, ey)
            if (uz < 1e-6f) continue
            val ux = ex / uz
            val uy = ey / uz
            val vx = -uy
            val vy = ux
            var minU = Float.POSITIVE_INFINITY
            var maxU = Float.NEGATIVE_INFINITY
            var minV = Float.POSITIVE_INFINITY
            var maxV = Float.NEGATIVE_INFINITY
            for ((hx, hy) in zarf) {
                val pu = hx * ux + hy * uy
                val pv = hx * vx + hy * vy
                minU = min(minU, pu); maxU = max(maxU, pu)
                minV = min(minV, pv); maxV = max(maxV, pv)
            }
            val alan = (maxU - minU) * (maxV - minV)
            if (alan < enIyiAlan) {
                enIyiAlan = alan
                val cu = (minU + maxU) / 2f
                val cv = (minV + maxV) / 2f
                enIyi = Dikdortgen(cu * ux + cv * vx, cu * uy + cv * vy, ux, uy, 0.5f * (maxU - minU), 0.5f * (maxV - minV))
            }
        }
        return enIyi
    }

    private fun capraz(o: Pair<Int, Int>, a: Pair<Int, Int>, b: Pair<Int, Int>): Long =
        (a.first - o.first).toLong() * (b.second - o.second) - (a.second - o.second).toLong() * (b.first - o.first)

    private fun disbukeyZarf(n: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        val p = n.distinct().sortedWith(compareBy({ it.first }, { it.second }))
        if (p.size <= 2) return p
        val alt = ArrayList<Pair<Int, Int>>()
        for (q in p) {
            while (alt.size >= 2 && capraz(alt[alt.size - 2], alt[alt.size - 1], q) <= 0) alt.removeAt(alt.size - 1)
            alt += q
        }
        val ust = ArrayList<Pair<Int, Int>>()
        for (q in p.asReversed()) {
            while (ust.size >= 2 && capraz(ust[ust.size - 2], ust[ust.size - 1], q) <= 0) ust.removeAt(ust.size - 1)
            ust += q
        }
        alt.removeAt(alt.size - 1)
        ust.removeAt(ust.size - 1)
        return alt + ust
    }
}
