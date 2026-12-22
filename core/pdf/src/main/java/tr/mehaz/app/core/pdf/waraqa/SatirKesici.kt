package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu
import java.util.stream.IntStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sayfayı düzeltip satırlara ayırır (3.0.2, K79). DBNet satır bulucusu sık ve harekeli dizilmiş sayfada satırın bir
 * bölümünü ya da harekelerini dışarıda bırakıyor, eğik sayfada komşu satırları birleştiriyordu; okuyucu bozuk kırpıntı
 * görünce harf düşürüyordu. Burada sayfanın kendi satır aralığı mürekkep izdüşümünden ölçülür ve satırlar aralarındaki
 * en boş yerden kesilir. Model kullanmaz; dile, kitaba ya da yazı tipine bağlı ayar yoktur.
 */
internal object SatirKesici {

    /** Kesilmiş satır; [aralik] bulunduğu bölümün satır aralığı (piksel), kırpma payı buna göredir. */
    /** [parcalar] doluysa satır, hareke şeridi gövdesine katılarak birleştirildi; birleşik okunamazsa parçalara dönülür. */
    class Satir(val kutu: Kutu, val aralik: Int, val parcalar: List<Satir> = emptyList())

    private const val KUCUK_BOY = 1000
    private const val EN_COK_ACI = 7.0

    // ------------------------------------------------------------ düzeltme

    /** Kâğıt zeminini düzler, eğikliği ve satır bükülmesini giderir. Çıktı girdiyle aynı boydadır. */
    fun duzelt(g: GriGoruntu, kontrol: () -> Unit = {}): GriGoruntu {
        val w = g.genislik
        val h = g.yukseklik
        if (w < 64 || h < 64) return g
        val o = min(1.0, KUCUK_BOY.toDouble() / max(w, h))
        val kw = max((w * o).roundToInt(), 1)
        val kh = max((h * o).roundToInt(), 1)
        val kucuk = GriIslem.alanKucult(g, kw, kh)
        val zemin = GriIslem.kutuBulaniklik(kayan(kayan(kucuk, 7, true), 7, false), 12)
        kontrol()
        // Küçük görüntüde mürekkep (0 kâğıt).
        val ink = FloatArray(kw * kh)
        val kenarY = max(kh / 100, 1)
        for (y in kenarY until kh - kenarY) for (x in 0 until kw) {
            val i = y * kw + x
            val v = 255f - min(GriIslem.deger(kucuk, i) * 255f / max(GriIslem.deger(zemin, i), 1), 255f)
            if (v >= 70f) ink[i] = v
        }
        val aci = egiklik(ink, kw, kh)
        kontrol()
        val c = cos(aci).toFloat()
        val s = sin(aci).toFloat()
        val kayma = bukulme(if (abs(aci) < 1e-6) ink else dondur(ink, kw, kh, c, s), kw, kh)
        kontrol()
        val out = ByteArray(w * h)
        val cx = (w - 1) / 2f
        val cy = (h - 1) / 2f
        val duz = abs(aci) < 1e-6 && kayma == null
        val zx = kw.toFloat() / w
        val zy = kh.toFloat() / h
        IntStream.range(0, h).parallel().forEach { yy ->
            for (xx in 0 until w) {
                var fx = xx.toFloat()
                var fy = yy.toFloat()
                val v: Float
                if (duz) v = GriIslem.deger(g, yy * w + xx).toFloat()
                else {
                    val dy = fy + (kayma?.oku(fx / w, fy / h)?.times(1f / o.toFloat()) ?: 0f) - cy
                    val dx = fx - cx
                    fx = cx + c * dx - s * dy
                    fy = cy + s * dx + c * dy
                    if (fx < 0f || fy < 0f || fx > w - 1 || fy > h - 1) { out[yy * w + xx] = -1; continue }
                    v = ornek(g, fx, fy)
                }
                val z = ornek(zemin, ((fx + 0.5f) * zx - 0.5f).coerceIn(0f, kw - 1f), ((fy + 0.5f) * zy - 0.5f).coerceIn(0f, kh - 1f))
                out[yy * w + xx] = min(v / max(z, 1f) * 255f, 255f).toInt().toByte()
            }
        }
        return GriGoruntu(out, w, h)
    }

    private fun ornek(g: GriGoruntu, x: Float, y: Float): Float {
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = min(x0 + 1, g.genislik - 1)
        val y1 = min(y0 + 1, g.yukseklik - 1)
        val a = x - x0
        val b = y - y0
        val o0 = y0 * g.genislik
        val o1 = y1 * g.genislik
        return (GriIslem.deger(g, o0 + x0) * (1 - a) + GriIslem.deger(g, o0 + x1) * a) * (1 - b) +
            (GriIslem.deger(g, o1 + x0) * (1 - a) + GriIslem.deger(g, o1 + x1) * a) * b
    }

    /** Kare pencereli en büyük / en küçük süzgeç. */
    private fun kayan(g: GriGoruntu, r: Int, buyuk: Boolean): GriGoruntu {
        fun gecis(v: ByteArray, n: Int, m: Int, adim: Int, satirAdimi: Int): ByteArray {
            val out = ByteArray(v.size)
            for (j in 0 until m) for (i in 0 until n) {
                var e = if (buyuk) 0 else 255
                for (k in max(0, i - r)..min(n - 1, i + r)) {
                    val d = v[j * satirAdimi + k * adim].toInt() and 0xFF
                    if (buyuk) { if (d > e) e = d } else if (d < e) e = d
                }
                out[j * satirAdimi + i * adim] = e.toByte()
            }
            return out
        }
        val w = g.genislik
        val h = g.yukseklik
        return GriGoruntu(gecis(gecis(g.piksel, w, h, 1, w), h, w, w, 1), w, h)
    }

    /** Satır izdüşümünü en keskin yapan açı (radyan). Belirgin kazanç yoksa 0. */
    private fun egiklik(ink: FloatArray, w: Int, h: Int): Double {
        val dolu = ink.indices.filter { ink[it] > 0f }.toIntArray()
        if (dolu.size < 200) return 0.0
        val cx = (w - 1) / 2.0
        val cy = (h - 1) / 2.0
        fun puan(derece: Double): Double {
            val a = derece * PI / 180
            val c = cos(a)
            val s = sin(a)
            val p = DoubleArray(h + 1)
            for (i in dolu) {
                val y = cy - s * (i % w - cx) + c * (i / w - cy)
                val y0 = floor(y).toInt()
                if (y0 < 0 || y0 >= h) continue
                val f = y - y0
                p[y0] += ink[i] * (1 - f)
                p[y0 + 1] += ink[i] * f
            }
            var t = 0.0
            for (y in 1 until h) { val d = p[y] - p[y - 1]; t += d * d }
            return t
        }
        var enIyi = 0.0
        var enPuan = puan(0.0)
        val taban = enPuan
        var a = -EN_COK_ACI
        while (a <= EN_COK_ACI + 1e-9) { val p = puan(a); if (p > enPuan) { enPuan = p; enIyi = a }; a += 0.5 }
        val orta = enIyi
        a = orta - 0.4
        while (a <= orta + 0.4 + 1e-9) { val p = puan(a); if (p > enPuan) { enPuan = p; enIyi = a }; a += 0.1 }
        if (abs(enIyi) < 0.08 || enPuan < 1.02 * taban) return 0.0
        return enIyi * PI / 180
    }

    private fun dondur(v: FloatArray, w: Int, h: Int, c: Float, s: Float): FloatArray {
        val out = FloatArray(v.size)
        val cx = (w - 1) / 2f
        val cy = (h - 1) / 2f
        for (y in 0 until h) for (x in 0 until w) {
            val fx = cx + c * (x - cx) - s * (y - cy)
            val fy = cy + s * (x - cx) + c * (y - cy)
            if (fx < 0f || fy < 0f || fx >= w - 1 || fy >= h - 1) continue
            val x0 = fx.toInt()
            val y0 = fy.toInt()
            val a = fx - x0
            val b = fy - y0
            val i = y0 * w + x0
            out[y * w + x] = (v[i] * (1 - a) + v[i + 1] * a) * (1 - b) + (v[i + w] * (1 - a) + v[i + w + 1] * a) * b
        }
        return out
    }

    /** Dikey kayma alanı (küçük görüntü pikseli): [bant] × [serit] ızgara, aralar doğrusal. */
    private class Kayma(val d: Array<FloatArray>) {
        fun oku(x: Float, y: Float): Float {
            val m = d.size
            val n = d[0].size
            val fx = (x * n - 0.5f).coerceIn(0f, n - 1f)
            val fy = (y * m - 0.5f).coerceIn(0f, m - 1f)
            val x0 = fx.toInt()
            val y0 = fy.toInt()
            val x1 = min(x0 + 1, n - 1)
            val y1 = min(y0 + 1, m - 1)
            val a = fx - x0
            val b = fy - y0
            return (d[y0][x0] * (1 - a) + d[y0][x1] * a) * (1 - b) + (d[y1][x0] * (1 - a) + d[y1][x1] * a) * b
        }
    }

    /** Sayfa bükülmesi: ortadan dışa doğru komşu dikey şeritlerin satır izdüşümleri eşlenir. Düz sayfada null. */
    private fun bukulme(ink: FloatArray, w: Int, h: Int): Kayma? {
        val n = 24
        val m = 8
        val sw = w.toFloat() / n
        val bh = h.toFloat() / m
        val p = Array(n) { i ->
            val x0 = max(0f, (i - 0.5f) * sw).toInt()
            val x1 = min(w.toFloat(), (i + 1.5f) * sw).toInt()
            val t = FloatArray(h)
            for (y in 0 until h) { var v = 0f; for (x in x0 until x1) v += ink[y * w + x]; t[y] = v }
            yumusat(t, 1.2f, 2)
        }
        val d = Array(m) { FloatArray(n) }
        for (j in 0 until m) {
            val a = max(0f, (j - 0.6f) * bh).toInt()
            val b = min(h.toFloat(), (j + 1.6f) * bh).toInt()
            for (yon in intArrayOf(1, -1)) {
                var i = n / 2
                while (i + yon in 0 until n) {
                    val q = i + yon
                    var enIyi = -1f
                    var kay = 0
                    for (s in -3..3) {
                        var ab = 0.0
                        var aa = 0.0
                        var bb = 0.0
                        for (y in a until b) {
                            val u = p[i][y]
                            val v = p[q].getOrElse(y + s) { 0f }
                            ab += u * v; aa += u * u; bb += v * v
                        }
                        val puan = if (aa > 0 && bb > 0) (ab / sqrt(aa * bb)).toFloat() - 0.015f * abs(s) else 0f
                        if (puan > enIyi) { enIyi = puan; kay = s }
                    }
                    d[j][q] = d[j][i] + if (enIyi > 0.55f) kay else 0
                    i = q
                }
            }
        }
        if (d.all { r -> r.all { abs(it) < 1f } }) return null
        // Izgarayı yumuşat (yatay 5, dikey 3 nokta).
        for (j in 0 until m) d[j] = yumusat(d[j], 1.1f, 2, kenar = true)
        for (i in 0 until n) { val s = yumusat(FloatArray(m) { d[it][i] }, 0.8f, 1, kenar = true); for (j in 0 until m) d[j][i] = s[j] }
        return Kayma(d)
    }

    private fun yumusat(v: FloatArray, sigma: Float, r: Int, kenar: Boolean = false): FloatArray {
        if (r <= 0) return v
        val ag = FloatArray(2 * r + 1) { kotlin.math.exp(-((it - r) * (it - r)) / (2f * sigma * sigma)) }
        val top = ag.sum()
        return FloatArray(v.size) { i ->
            var t = 0f
            for (k in -r..r) {
                val j = i + k
                if (j in v.indices) t += v[j] * ag[k + r] else if (kenar) t += v[j.coerceIn(0, v.size - 1)] * ag[k + r]
            }
            t / top
        }
    }

    // ------------------------------------------------------------ kesme

    private class Bolge(val x0: Int, val y0: Int, val x1: Int, val y1: Int)

    /** Sayfanın mürekkebi: çizgi, çerçeve ve kenar karaltısı ayıklanmış; [cizgiler] ayıklanan yatay çizgilerin y'si. */
    private class Murekkep(val v: BooleanArray, val w: Int, val h: Int, val cizgiler: List<Kutu>)

    /** Düzeltilmiş sayfadaki satırlar. Satır aralığı ölçülemezse (birkaç satırlık sayfa, resim) boş döner. */
    fun kes(g: GriGoruntu, kontrol: () -> Unit = {}): List<Satir> {
        if (g.genislik < 64 || g.yukseklik < 64) return emptyList()
        val m = murekkep(g)
        kontrol()
        val sayfaAralik = aralik(izdusum(m, Bolge(0, 0, m.w, m.h)), m.h) ?: return emptyList()
        return bolgeler(m, sayfaAralik).flatMap { b ->
            kontrol()
            bolgeyiKes(m, b, sayfaAralik)
        }
    }

    /** Satır kırpıntısı: dört yanına kâğıt renginde pay (okuyucunun eğitimindeki çerçeve). */
    fun kirp(g: GriGoruntu, s: Satir): GriGoruntu {
        val c = GriIslem.kirp(g, s.kutu.x0.toInt(), s.kutu.y0.toInt(), s.kutu.x1.toInt(), s.kutu.y1.toInt())
        val dikey = (0.12f * s.aralik).toInt()
        val yatay = (0.3f * s.aralik).toInt()
        return GriIslem.dolgula(c, dikey, dikey, yatay, yatay, GriIslem.yuzdelik(c.piksel, 90f).toInt())
    }

    private fun murekkep(g: GriGoruntu): Murekkep {
        val w = g.genislik
        val h = g.yukseklik
        val esik = GriIslem.yuzdelik(g.piksel, 90f) * 0.6f
        // Bağlı bileşenler (8 komşulu), satır koşularıyla.
        var ks = IntArray(1 shl 16)
        var ke = IntArray(1 shl 16)
        var ky = IntArray(1 shl 16)
        var ata = IntArray(1 shl 16)
        var n = 0
        fun kok(a: Int): Int { var i = a; while (ata[i] != i) { ata[i] = ata[ata[i]]; i = ata[i] }; return i }
        var oncekiBas = 0
        var oncekiSon = 0
        for (y in 0 until h) {
            val bas = n
            var x = 0
            var o = oncekiBas
            while (x < w) {
                if (GriIslem.deger(g, y * w + x) >= esik) { x++; continue }
                val s = x
                while (x < w && GriIslem.deger(g, y * w + x) < esik) x++
                if (n == ks.size) { ks = ks.copyOf(2 * n); ke = ke.copyOf(2 * n); ky = ky.copyOf(2 * n); ata = ata.copyOf(2 * n) }
                ks[n] = s; ke[n] = x; ky[n] = y; ata[n] = n
                while (o < oncekiSon && ke[o] < s) o++
                var q = o
                while (q < oncekiSon && ks[q] <= x) {
                    val a = kok(q)
                    val b = kok(n)
                    if (a < b) ata[b] = a else if (b < a) ata[a] = b
                    q++
                }
                n++
            }
            oncekiBas = bas
            oncekiSon = n
        }
        val x0 = IntArray(n) { Int.MAX_VALUE }
        val x1 = IntArray(n)
        val y0 = IntArray(n) { Int.MAX_VALUE }
        val y1 = IntArray(n)
        val alan = IntArray(n)
        for (i in 0 until n) {
            val k = kok(i)
            x0[k] = min(x0[k], ks[i]); x1[k] = max(x1[k], ke[i])
            y0[k] = min(y0[k], ky[i]); y1[k] = max(y1[k], ky[i] + 1)
            alan[k] += ke[i] - ks[i]
        }
        val at = BooleanArray(n)
        val cizgiler = ArrayList<Kutu>()
        for (k in 0 until n) if (ata[k] == k) {
            val bw = x1[k] - x0[k]
            val bh = y1[k] - y0[k]
            val yatayCizgi = bw > 12 * bh && bw > 0.03f * h && bh < 0.012f * h
            val dikeyCizgi = bh > 12 * bw && bh > 0.06f * h
            val cerceve = (bw > 0.5f * w && bh > 0.3f * h) || bh > 0.2f * h
            val kenar = (x0[k] <= 2 || y0[k] <= 2 || x1[k] >= w - 2 || y1[k] >= h - 2) && (bh > 0.05f * h || bw > 0.3f * w)
            at[k] = yatayCizgi || dikeyCizgi || cerceve || kenar || alan[k] <= 2
            if (yatayCizgi && bw > 0.1f * w) cizgiler += Kutu(x0[k].toFloat(), y0[k].toFloat(), x1[k].toFloat(), y1[k].toFloat())
        }
        val v = BooleanArray(w * h)
        for (i in 0 until n) if (!at[kok(i)]) java.util.Arrays.fill(v, ky[i] * w + ks[i], ky[i] * w + ke[i], true)
        return Murekkep(v, w, h, cizgiler)
    }

    private fun izdusum(m: Murekkep, b: Bolge): FloatArray = FloatArray(b.y1 - b.y0) { y ->
        var t = 0
        val o = (b.y0 + y) * m.w
        for (x in b.x0 until b.x1) if (m.v[o + x]) t++
        t.toFloat()
    }

    /** Satır aralığı: izdüşümün özilintisindeki ilk güçlü tepe. */
    private fun aralik(p0: FloatArray, sayfaBoyu: Int): Int? {
        // Yalnız yazının kapladığı bölüm: az satırlı sayfada boş kalan yer ölçüyü bozmasın.
        val dolu = p0.maxOrNull()?.times(0.05f) ?: return null
        val ilk = p0.indexOfFirst { it > dolu }
        val son = p0.indexOfLast { it > dolu }
        if (ilk < 0) return null
        val p = p0.copyOfRange(ilk, son + 1)
        val lo = max((sayfaBoyu * 0.012f).toInt(), 4)
        val hi = min((sayfaBoyu * 0.09f).toInt(), p.size * 2 / 3)
        if (hi <= lo + 2) return null
        val ort = p.average().toFloat()
        fun oz(k: Int): Double { var t = 0.0; for (i in 0 until p.size - k) t += (p[i] - ort) * (p[i + k] - ort); return t / (p.size - k) }
        val ac = DoubleArray(hi + 2) { if (it >= lo) oz(it) else 0.0 }
        val tepeler = (lo + 1..hi).filter { ac[it] >= ac[it - 1] && ac[it] >= ac[it + 1] && ac[it] > 0 }
        val enBuyuk = tepeler.maxOfOrNull { ac[it] } ?: return null
        if (enBuyuk < 0.12 * oz(0)) return null
        return tepeler.first { ac[it] >= 0.65 * enBuyuk }
    }

    /**
     * Sütunlar: sayfanın orta bölümünde, iki yanında da yazı bulunan uzun bir dikey boşluk varsa üst bölüm, sağ sütun,
     * sol sütun ve alt bölüm ayrı kesilir (okuma sırasını yine [Siralama] verir).
     */
    private fun bolgeler(m: Murekkep, aralik: Int): List<Bolge> {
        val hepsi = Bolge(0, 0, m.w, m.h)
        val c = max(aralik / 16, 1)
        val gw = m.w / c
        val gh = m.h / c
        // Izgara satırlarında soldan birikimli dolu hücre sayısı.
        val bir = Array(gh) { gy ->
            val t = IntArray(gw + 1)
            for (gx in 0 until gw) {
                var dolu = false
                for (y in gy * c until gy * c + c) { for (x in gx * c until gx * c + c) if (m.v[y * m.w + x]) { dolu = true; break }; if (dolu) break }
                t[gx + 1] = t[gx] + if (dolu) 1 else 0
            }
            t
        }
        val doluSatir = (0 until gh).filter { bir[it][gw] > 0 }
        if (doluSatir.isEmpty()) return listOf(hepsi)
        val boy = doluSatir.last() - doluSatir.first() + 1
        val en = max(max((0.016f * m.w / c).toInt(), (0.35f * aralik / c).toInt()), 2)
        var enUzun = 0
        var secilen: IntArray? = null
        for (gx in (0.3f * gw).toInt()..(0.7f * gw).toInt() - en) {
            var bas = -1
            for (gy in 0..gh) {
                val bos = gy < gh && bir[gy][gx + en] == bir[gy][gx]
                if (bos && bas < 0) bas = gy
                if (!bos && bas >= 0) {
                    val a = max(bas, doluSatir.first())
                    val b = min(gy, doluSatir.last() + 1)
                    if (b - a > enUzun) {
                        val sol = (a until b).count { bir[it][gx] > 0 }
                        val sag = (a until b).count { bir[it][gw] > bir[it][gx + en] }
                        if (min(sol, sag) >= 0.4f * (b - a)) { enUzun = b - a; secilen = intArrayOf(gx, a, b) }
                    }
                    bas = -1
                }
            }
        }
        val s = secilen
        if (s == null || enUzun < 0.3f * boy || enUzun * c < 4 * aralik) return listOf(hepsi)
        val x = (s[0] + en / 2) * c
        // Boşluk başlığın kelime arasına denk gelebilir: sınırlar en yakın bütünüyle boş satıra çekilir.
        val pay = (1.5f * aralik / c).toInt()
        val y0 = if (s[1] == doluSatir.first()) s[1] * c else ((s[1]..min(s[1] + pay, s[2] - 1)).firstOrNull { bir[it][gw] == 0 } ?: s[1]) * c
        val y1 = if (s[2] == doluSatir.last() + 1) min(s[2] * c, m.h) else min(((s[2] - 1 downTo max(s[2] - 1 - pay, s[1])).firstOrNull { bir[it][gw] == 0 } ?: s[2]) * c, m.h)
        return listOf(Bolge(0, 0, m.w, y0), Bolge(x, y0, m.w, y1), Bolge(0, y0, x, y1), Bolge(0, y1, m.w, m.h)).filter { it.y1 - it.y0 > aralik / 3 }
    }

    /** Bölgeyi, ayraç çizgisi ve geniş boşluklardan bloklara (metin, dipnot) böler; her blok kendi aralığıyla kesilir. */
    private fun bolgeyiKes(m: Murekkep, b: Bolge, sayfaAralik: Int): List<Satir> {
        val p = izdusum(m, b)
        val k = aralik(p, m.h) ?: sayfaAralik
        val sinirlar = sortedSetOf(0, p.size)
        for (c in m.cizgiler) {
            val y = (c.cy - b.y0).toInt()
            if (c.cx < b.x0 || c.cx > b.x1 || y !in 1 until p.size - 1) continue
            // Yazıyla aynı satırdaki uzatma çizgisi ayraç değildir.
            val pay = (0.15f * k).toInt()
            if ((max(0, y - pay)..min(p.size - 1, y + pay)).all { p[it] <= 0.004f * m.w }) sinirlar += y
        }
        var bas = -1
        for (y in 0..p.size) {
            val bos = y < p.size && p[y] <= 0.002f * m.w
            if (bos && bas < 0) bas = y
            if (!bos && bas >= 0) { if (y - bas >= 0.4f * k) sinirlar += (bas + y) / 2; bas = -1 }
        }
        return sinirlar.zipWithNext().flatMap { (a, z) ->
            if (z - a < 0.2f * k) return@flatMap emptyList<Satir>()
            val blok = p.copyOfRange(a, z)
            val yerel = (if (z - a >= 2.2f * k) aralik(blok, m.h) else null)?.takeIf { it in (0.4f * k).toInt()..(1.8f * k).toInt() } ?: k
            blogu(m, Bolge(b.x0, b.y0 + a, b.x1, b.y0 + z), blok, yerel, sayfaAralik)
        }
    }

    private fun blogu(m: Murekkep, b: Bolge, p: FloatArray, k: Int, sayfaAralik: Int): List<Satir> {
        val sm = yumusat(p, k * 0.10f, (k * 0.12f).toInt())
        val enCok = sm.maxOrNull() ?: return emptyList()
        val esik = max(6f, 0.04f * enCok)
        val tepeler = ArrayList<Int>()
        for (i in sm.indices.sortedByDescending { sm[it] }) {
            if (sm[i] < esik) break
            if (tepeler.all { abs(it - i) > 0.62f * k }) tepeler += i
        }
        tepeler.sort()
        val ince = yumusat(p, k * 0.04f, (k * 0.05f).toInt())
        val out = ArrayList<Satir>()
        fun enBos(a: Int, z: Int, istenen: Float): Int {
            var e = a
            var v = Float.MAX_VALUE
            for (y in a..z) { val t = ince[y] + 1e-3f * abs(y - istenen); if (t < v) { v = t; e = y } }
            return e
        }
        for ((s, i) in tepeler.withIndex()) {
            val ust = max(if (s > 0) tepeler[s - 1] else 0, i - k)
            val alt = min(if (s + 1 < tepeler.size) tepeler[s + 1] else p.size - 1, i + k)
            var y0 = enBos(max(ust, 0), i, i - 0.58f * k)
            var y1 = enBos(i, alt, i + 0.42f * k) + 1
            while (y0 < y1 && p[y0] == 0f) y0++
            while (y1 > y0 && p[y1 - 1] == 0f) y1--
            if (y1 - y0 < 0.18f * k) continue
            var x0 = Int.MAX_VALUE
            var x1 = -1
            for (y in b.y0 + y0 until b.y0 + y1) {
                val o = y * m.w
                for (x in b.x0 until b.x1) if (m.v[o + x]) { if (x < x0) x0 = x; break }
                for (x in b.x1 - 1 downTo b.x0) if (m.v[o + x]) { if (x > x1) x1 = x; break }
            }
            if (x1 - x0 < 0.1f * k) continue
            out += Satir(Kutu(x0.toFloat(), (b.y0 + y0).toFloat(), x1 + 1f, (b.y0 + y1).toFloat()), k)
        }
        return harekeKat(out, 1.6f * max(k, sayfaAralik)) { y -> ince[(y - b.y0).coerceIn(0, ince.size - 1)] }
    }

    /**
     * Türkçe satır aralığıyla dizilmiş sayfada harekeli Arapça satır o aralıktan uzundur; hareke dizisi ayrı satır gibi
     * kesilir (3.0.3). Komşusuna bitişik, onun yarısından alçak ve onunla yatayda örtüşen şerit o satıra katılır.
     * Birleşen satır [enCokBoy]'u aşmaz (alçak ama gerçek satır komşusuna karışmasın).
     * İki komşusu da uyuyorsa sınırında daha çok mürekkep olana (kesilen harfin asıl satırına) gider.
     */
    internal fun harekeKat(satirlar: List<Satir>, enCokBoy: Float, murekkep: (Int) -> Float = { 0f }): List<Satir> {
        val l = satirlar.toMutableList()
        for (s in satirlar.sortedBy { it.kutu.yukseklik }) {
            val i = l.indexOfFirst { it === s }
            if (i < 0) continue
            val a = s.kutu
            fun uyar(j: Int): Boolean {
                val o = l.getOrNull(j)?.kutu ?: return false
                val bosluk = max(a.y0, o.y0) - min(a.y1, o.y1)
                return a.yukseklik < 0.5f * o.yukseklik && bosluk <= max(2f, 0.08f * o.yukseklik) &&
                    max(a.y1, o.y1) - min(a.y0, o.y0) <= enCokBoy &&
                    min(a.x1, o.x1) - max(a.x0, o.x0) >= 0.6f * a.genislik
            }
            val ust = uyar(i - 1)
            val alt = uyar(i + 1)
            if (!ust && !alt) continue
            val j = if (ust && alt) { if (murekkep(a.y0.toInt()) > murekkep(a.y1.toInt())) i - 1 else i + 1 } else if (ust) i - 1 else i + 1
            val o = l[j]
            val k = Kutu(min(a.x0, o.kutu.x0), min(a.y0, o.kutu.y0), max(a.x1, o.kutu.x1), max(a.y1, o.kutu.y1))
            l[j] = Satir(k, max(o.aralik, k.yukseklik.toInt()), (o.parcalar.ifEmpty { listOf(o) } + s).sortedBy { it.kutu.y0 })
            l.removeAt(i)
        }
        return l
    }
}
