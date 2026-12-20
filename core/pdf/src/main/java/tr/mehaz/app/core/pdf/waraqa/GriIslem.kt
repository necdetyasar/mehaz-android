package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Waraqa'nın görüntü ön işlemesi (3.0.0, K76). waraqa-rs `preprocess.rs`'in (Apache-2.0, ieasybooks) Kotlin
 * uyarlamasıdır: satır kırpma, kâğıt zeminini düzleştirme, karşıtlık germe, 64 piksel boya ölçekleme.
 * Görüntüler 8 bit gri, satır satır ([GriGoruntu]); 0 siyah, 255 beyaz.
 */
internal object GriIslem {

    const val EN_DAR_SATIR = 8
    private const val DUSUK_KARSITLIK = 25f
    private const val DUZENSIZ = 40f
    private const val SOLUK = 100f
    private const val TAM_ELIPS_YARICAPI = 64

    fun deger(g: GriGoruntu, i: Int): Int = g.piksel[i].toInt() and 0xFF

    fun bos(w: Int, h: Int, renk: Int = 255) = GriGoruntu(ByteArray(w * h) { renk.toByte() }, w, h)

    // ------------------------------------------------------------ yüzdelik

    fun histogram(p: ByteArray): IntArray {
        val h = IntArray(256)
        for (b in p) h[b.toInt() and 0xFF]++
        return h
    }

    private fun histSirasi(h: IntArray, hedef0: Int): Int {
        var hedef = hedef0
        for (v in 0 until 256) {
            if (hedef < h[v]) return v
            hedef -= h[v]
        }
        return 255
    }

    fun yuzdelikHist(h: IntArray, n: Int, yuzde: Float): Float {
        if (n == 0) return 0f
        val konum = (yuzde / 100f) * (n - 1)
        val a = floor(konum).toInt()
        val b = ceil(konum).toInt()
        val k = konum - a
        return histSirasi(h, a) * (1 - k) + histSirasi(h, b) * k
    }

    fun yuzdelik(p: ByteArray, yuzde: Float): Float = if (p.isEmpty()) 0f else yuzdelikHist(histogram(p), p.size, yuzde)

    // ------------------------------------------------------------ karşıtlık

    /** Satır kırpıntısının karşıtlığını düzeltir: koyu zeminse ters çevir, eşit olmayan kâğıdı düzle, soluksa ger. */
    fun karsitlikDuzelt(g0: GriGoruntu): GriGoruntu {
        val w = g0.genislik
        val h = g0.yukseklik
        if (min(w, h) < 4) return g0
        val g = GriGoruntu(g0.piksel.copyOf(), w, h)
        if (koyuMu(g)) for (i in g.piksel.indices) g.piksel[i] = (255 - deger(g, i)).toByte()
        if (min(w, h) >= 8) {
            val kagit = kagitTahmini(g)
            val lo = yuzdelik(kagit.piksel, 5f)
            val hi = yuzdelik(kagit.piksel, 95f)
            if (hi - lo > DUZENSIZ) {
                for (i in g.piksel.indices) {
                    val z = max(deger(kagit, i), 1).toFloat()
                    g.piksel[i] = (deger(g, i) / z * 255f).coerceIn(0f, 255f).toInt().toByte()
                }
            }
        }
        val lo = yuzdelik(g.piksel, 1f)
        val hi = yuzdelik(g.piksel, 99f)
        if (hi - lo < SOLUK) ger(g, lo, hi)
        return g
    }

    private fun koyuMu(g: GriGoruntu): Boolean {
        val lo = yuzdelik(g.piksel, 1f)
        val hi = yuzdelik(g.piksel, 99f)
        if (hi - lo < DUSUK_KARSITLIK) return false
        val orta = (lo + hi) / 2f
        var parlak = 0
        for (i in g.piksel.indices) if (deger(g, i) > orta) parlak++
        return parlak.toFloat() / max(g.piksel.size, 1) < 0.5f
    }

    private fun ger(g: GriGoruntu, lo: Float, hi: Float) {
        if (hi - lo < DUSUK_KARSITLIK) return
        val o = 255f / (hi - lo)
        for (i in g.piksel.indices) g.piksel[i] = ((deger(g, i) - lo) * o).coerceIn(0f, 255f).toInt().toByte()
    }

    /** Kâğıt zemini: elips biçimli kapama (genişlet + aşındır) ve kutu bulanıklığı. Büyük yarıçapta küçültülerek. */
    fun kagitTahmini(g: GriGoruntu): GriGoruntu {
        val w = g.genislik
        val h = g.yukseklik
        val k = max((min(w, h) / 3) or 1, 3)
        val r = k / 2
        if (r <= TAM_ELIPS_YARICAPI) {
            return kutuBulaniklik(morf(morf(g, r, true), r, false), r)
        }
        val bolen = (r + TAM_ELIPS_YARICAPI - 1) / TAM_ELIPS_YARICAPI
        val sw = max(w / bolen, 8)
        val sh = max(h / bolen, 8)
        val kucuk = alanKucult(g, sw, sh)
        val sr = max((min(sw, sh) / 3) or 1, 3) / 2
        val bul = kutuBulaniklik(morf(morf(kucuk, sr, true), sr, false), sr)
        return ikiDogrusal(bul, w, h)
    }

    private fun elipsYariGenislikleri(r: Int): IntArray {
        val rf = r.toDouble()
        val r2 = rf * rf
        return IntArray(r + 1) { dy ->
            val v = if (r > 0) rf * sqrt(max(r2 - dy.toDouble() * dy, 0.0) / r2) else 0.0
            Math.rint(v).toInt()
        }
    }

    /** Elips yapı öğesiyle gri genişletme ([genislet]: en büyük) ya da aşındırma (en küçük). */
    fun morf(g: GriGoruntu, r: Int, genislet: Boolean): GriGoruntu {
        val w = g.genislik
        val h = g.yukseklik
        if (w == 0 || h == 0 || r == 0) return g
        val yg = elipsYariGenislikleri(r)
        val baslangic = if (genislet) 0 else 255
        val hedef = IntArray(w * h) { baslangic }
        val satir = IntArray(w)
        val yatay = HashMap<Int, IntArray>()
        val kuyruk = IntArray(w)
        for (sy in 0 until h) {
            for (x in 0 until w) satir[x] = deger(g, sy * w + x)
            yatay.clear()
            for (dx in yg.distinct()) yatay[dx] = kayanUc(satir, dx, genislet, kuyruk)
            for (ady in 0..r) {
                val hv = yatay.getValue(yg[ady])
                if (sy >= ady) katla(hedef, (sy - ady) * w, hv, genislet)
                if (ady > 0 && sy + ady < h) katla(hedef, (sy + ady) * w, hv, genislet)
            }
        }
        return GriGoruntu(ByteArray(w * h) { hedef[it].toByte() }, w, h)
    }

    private fun katla(hedef: IntArray, bas: Int, hv: IntArray, genislet: Boolean) {
        for (x in hv.indices) {
            val a = hedef[bas + x]
            hedef[bas + x] = if (genislet) max(a, hv[x]) else min(a, hv[x])
        }
    }

    /** [x-dx, x+dx] penceresinde (kenarda kırpılarak) en büyük/en küçük; tek yönlü kuyrukla O(w). */
    private fun kayanUc(s: IntArray, dx: Int, buyuk: Boolean, q: IntArray): IntArray {
        val w = s.size
        val out = IntArray(w)
        if (dx == 0) { s.copyInto(out); return out }
        var bas = 0
        var son = 0
        var sag = 0
        for (x in 0 until w) {
            val ust = min(x + dx, w - 1)
            while (sag <= ust) {
                while (son > bas && (if (buyuk) s[q[son - 1]] <= s[sag] else s[q[son - 1]] >= s[sag])) son--
                q[son++] = sag
                sag++
            }
            while (q[bas] < x - dx) bas++
            out[x] = s[q[bas]]
        }
        return out
    }

    fun kutuBulaniklik(g: GriGoruntu, r: Int): GriGoruntu {
        val w = g.genislik
        val h = g.yukseklik
        val k = (2 * r + 1).toLong()
        val tmp = LongArray(w * h)
        for (y in 0 until h) {
            val o = y * w
            var t = deger(g, o).toLong() * (r + 1)
            for (dx in 1..r) t += deger(g, o + min(dx, w - 1))
            tmp[o] = t
            for (x in 1 until w) {
                t += deger(g, o + min(x + r, w - 1)) - deger(g, o + max(x - r - 1, 0))
                tmp[o + x] = t
            }
        }
        val alan = k * k
        val out = ByteArray(w * h)
        for (x in 0 until w) {
            var t = tmp[x] * (r + 1)
            for (dy in 1..r) t += tmp[min(dy, h - 1) * w + x]
            out[x] = min((t + alan / 2) / alan, 255).toInt().toByte()
            for (y in 1 until h) {
                t += tmp[min(y + r, h - 1) * w + x] - tmp[max(y - r - 1, 0) * w + x]
                out[y * w + x] = min((t + alan / 2) / alan, 255).toInt().toByte()
            }
        }
        return GriGoruntu(out, w, h)
    }

    // ------------------------------------------------------------ boyutlandırma

    /** Alan ortalamalı küçültme (OpenCV INTER_AREA benzeri). */
    fun alanKucult(g: GriGoruntu, dw: Int, dh: Int): GriGoruntu {
        val sw = g.genislik
        val sh = g.yukseklik
        if (sw == 0 || sh == 0) return bos(dw, dh)
        if (sw == dw && sh == dh) return g
        val ox = sw.toFloat() / dw
        val oy = sh.toFloat() / dh
        val out = ByteArray(dw * dh)
        for (dy in 0 until dh) {
            val sy0 = dy * oy
            val sy1 = (dy + 1) * oy
            val iy0 = min(floor(sy0).toInt(), sh - 1)
            val iy1 = max(min(ceil(sy1).toInt(), sh), iy0 + 1)
            for (dx in 0 until dw) {
                val sx0 = dx * ox
                val sx1 = (dx + 1) * ox
                val ix0 = min(floor(sx0).toInt(), sw - 1)
                val ix1 = max(min(ceil(sx1).toInt(), sw), ix0 + 1)
                var top = 0f
                var agirlik = 0f
                for (iy in iy0 until iy1) {
                    val wy = max(min((iy + 1).toFloat(), sy1) - max(iy.toFloat(), sy0), 0f)
                    val o = iy * sw
                    for (ix in ix0 until ix1) {
                        val wx = max(min((ix + 1).toFloat(), sx1) - max(ix.toFloat(), sx0), 0f)
                        top += deger(g, o + ix) * wy * wx
                        agirlik += wy * wx
                    }
                }
                out[dy * dw + dx] = (if (agirlik > 0) top / agirlik else 255f).roundToInt().coerceIn(0, 255).toByte()
            }
        }
        return GriGoruntu(out, dw, dh)
    }

    /** İki doğrusal örnekleme (yarım piksel merkezli). */
    fun ikiDogrusal(g: GriGoruntu, dw: Int, dh: Int): GriGoruntu {
        val sw = g.genislik
        val sh = g.yukseklik
        val out = ByteArray(dw * dh)
        val x0 = IntArray(dw)
        val x1 = IntArray(dw)
        val wx = FloatArray(dw)
        for (dx in 0 until dw) {
            val fx = ((dx + 0.5f) * sw / max(dw, 1) - 0.5f).coerceIn(0f, (sw - 1).toFloat())
            x0[dx] = floor(fx).toInt()
            x1[dx] = min(x0[dx] + 1, sw - 1)
            wx[dx] = fx - x0[dx]
        }
        for (y in 0 until dh) {
            val fy = ((y + 0.5f) * sh / max(dh, 1) - 0.5f).coerceIn(0f, (sh - 1).toFloat())
            val y0 = floor(fy).toInt()
            val y1 = min(y0 + 1, sh - 1)
            val wy = fy - y0
            for (dx in 0 until dw) {
                val ust = (1 - wx[dx]) * deger(g, y0 * sw + x0[dx]) + wx[dx] * deger(g, y0 * sw + x1[dx])
                val alt = (1 - wx[dx]) * deger(g, y1 * sw + x0[dx]) + wx[dx] * deger(g, y1 * sw + x1[dx])
                out[y * dw + dx] = ((1 - wy) * ust + wy * alt).roundToInt().coerceIn(0, 255).toByte()
            }
        }
        return GriGoruntu(out, dw, dh)
    }

    private fun catmullRom(x0: Float): Float {
        val x = kotlin.math.abs(x0)
        return when {
            x < 1f -> (1.5f * x - 2.5f) * x * x + 1f
            x < 2f -> ((-0.5f * x + 2.5f) * x - 4f) * x + 2f
            else -> 0f
        }
    }

    /** Ayrılabilir çekirdekle boyutlandırma: büyütmede Catmull-Rom, küçültmede çekirdek ölçek oranında genişler. */
    fun kubik(g: GriGoruntu, dw: Int, dh: Int): GriGoruntu {
        if (g.genislik == dw && g.yukseklik == dh) return g
        val yatay = eksen(g.genislik, dw)
        val dikey = eksen(g.yukseklik, dh)
        val sw = g.genislik
        val ara = FloatArray(dw * g.yukseklik)
        for (y in 0 until g.yukseklik) {
            for (x in 0 until dw) {
                val (bas, ag) = yatay[x]
                var t = 0f
                for (k in ag.indices) t += ag[k] * deger(g, y * sw + bas + k)
                ara[y * dw + x] = t
            }
        }
        val out = ByteArray(dw * dh)
        for (y in 0 until dh) {
            val (bas, ag) = dikey[y]
            for (x in 0 until dw) {
                var t = 0f
                for (k in ag.indices) t += ag[k] * ara[(bas + k) * dw + x]
                out[y * dw + x] = t.roundToInt().coerceIn(0, 255).toByte()
            }
        }
        return GriGoruntu(out, dw, dh)
    }

    private fun eksen(kaynak: Int, hedef: Int): Array<Pair<Int, FloatArray>> {
        val oran = kaynak.toFloat() / hedef
        val olcek = max(oran, 1f)
        val destek = 2f * olcek
        return Array(hedef) { i ->
            val merkez = (i + 0.5f) * oran
            val bas = max(floor(merkez - destek).toInt(), 0)
            val son = min(ceil(merkez + destek).toInt(), kaynak)
            val ag = FloatArray(max(son - bas, 1))
            var top = 0f
            for (k in ag.indices) {
                val v = catmullRom((bas + k + 0.5f - merkez) / olcek)
                ag[k] = v
                top += v
            }
            if (top != 0f) for (k in ag.indices) ag[k] /= top else ag[0] = 1f
            bas.coerceAtMost(kaynak - 1) to ag
        }
    }

    // ------------------------------------------------------------ satır

    /** Satır kutusu, komşu satırlara taşmadan ve kâğıt rengiyle dolgulanarak kırpılır (waraqa `line_crop`). */
    fun satirKirp(g: GriGoruntu, b: Kutu, komsular: List<Kutu>): GriGoruntu {
        val width = g.genislik
        val height = g.yukseklik
        val h = max(b.yukseklik, 4f)
        val cy = b.cy
        var ustSinir = 0f
        var altSinir = height.toFloat()
        for (n in komsular) {
            if (n == b || min(n.x1, b.x1) - max(n.x0, b.x0) <= 0f) continue
            val ncy = n.cy
            if (ncy < cy) ustSinir = max(ustSinir, min((n.y1 + b.y0) / 2f, b.y0 + 0.12f * h))
            else if (ncy > cy) altSinir = min(altSinir, max((b.y1 + n.y0) / 2f, b.y1 - 0.12f * h))
        }
        var sx0 = (b.x0 - 0.25f * h).roundToInt().coerceIn(0, width)
        var sx1 = (b.x1 + 0.25f * h).roundToInt().coerceIn(0, width)
        var sy0 = max(ustSinir, b.y0 - 0.14f * h).roundToInt().coerceIn(0, height)
        var sy1 = min(altSinir, b.y1 + 0.14f * h).roundToInt().coerceIn(0, height)
        if (sy1 <= sy0) {
            sy0 = b.y0.roundToInt().coerceIn(0, max(height - 1, 0))
            sy1 = b.y1.roundToInt().coerceIn(sy0 + 1, height)
        }
        if (sx1 <= sx0) {
            sx0 = b.x0.roundToInt().coerceIn(0, max(width - 1, 0))
            sx1 = b.x1.roundToInt().coerceIn(sx0 + 1, width)
        }
        val kirpik = kirp(g, sx0, sy0, sx1, sy1)
        val pt = max(sy0 - (b.y0 - 0.18f * h).roundToInt(), 0)
        val pb = max((b.y1 + 0.18f * h).roundToInt() - sy1, 0)
        val pl = max(sx0 - (b.x0 - 0.35f * h).roundToInt(), 0)
        val pr = max((b.x1 + 0.35f * h).roundToInt() - sx1, 0)
        if (kirpik.genislik == 0 || kirpik.yukseklik == 0 || (pt == 0 && pb == 0 && pl == 0 && pr == 0)) return kirpik
        val kagit = yuzdelik(kirpik.piksel, 90f).toInt()
        return dolgula(kirpik, pt, pb, pl, pr, kagit)
    }

    fun kirp(g: GriGoruntu, x0: Int, y0: Int, x1: Int, y1: Int): GriGoruntu {
        val w = max(x1 - x0, 0)
        val h = max(y1 - y0, 0)
        val out = ByteArray(w * h)
        for (r in 0 until h) System.arraycopy(g.piksel, (y0 + r) * g.genislik + x0, out, r * w, w)
        return GriGoruntu(out, w, h)
    }

    fun dolgula(g: GriGoruntu, ust: Int, alt: Int, sol: Int, sag: Int, renk: Int): GriGoruntu {
        val nw = g.genislik + sol + sag
        val nh = g.yukseklik + ust + alt
        if (nw.toLong() * nh > 4_000_000L) return g
        val out = ByteArray(nw * nh) { renk.toByte() }
        for (y in 0 until g.yukseklik) System.arraycopy(g.piksel, y * g.genislik, out, (ust + y) * nw + sol, g.genislik)
        return GriGoruntu(out, nw, nh)
    }

    /**
     * Satırı okuyucunun boyuna ([satirBoyu], 64) ölçekler ve mürekkep değerine çevirir (1 siyah, 0 kâğıt).
     * Döner: genişlik ve satır satır değerler.
     */
    fun boyaOlcekle(g: GriGoruntu, satirBoyu: Int, enGenis0: Int): Pair<Int, FloatArray> {
        val w = g.genislik
        val h = g.yukseklik
        val enGenis = max(enGenis0, EN_DAR_SATIR)
        if (w == 0 || h == 0) return EN_DAR_SATIR to FloatArray(satirBoyu * EN_DAR_SATIR)
        val yeniW = Math.round(w.toDouble() * satirBoyu / h).toInt().coerceIn(EN_DAR_SATIR, enGenis)
        val r = if (h < satirBoyu) kubik(g, yeniW, satirBoyu) else alanKucult(g, yeniW, satirBoyu)
        return yeniW to FloatArray(r.piksel.size) { 1f - deger(r, it) / 255f }
    }

    /** Saat yönünün tersine 90° döndürme (waraqa `rotate270`'in karşılığı: görüntü 90° sola döner). */
    fun sola90(g: GriGoruntu): GriGoruntu {
        val w = g.genislik
        val h = g.yukseklik
        val out = ByteArray(w * h)
        // Yeni görüntü h × w; (x, y) → (y, w-1-x)
        for (y in 0 until h) for (x in 0 until w) out[(w - 1 - x) * h + y] = g.piksel[y * w + x]
        return GriGoruntu(out, h, w)
    }

    fun ters180(g: GriGoruntu): GriGoruntu {
        val n = g.piksel.size
        return GriGoruntu(ByteArray(n) { g.piksel[n - 1 - it] }, g.genislik, g.yukseklik)
    }
}
