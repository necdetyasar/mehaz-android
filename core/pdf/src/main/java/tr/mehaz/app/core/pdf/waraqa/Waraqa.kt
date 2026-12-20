package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrSatiri
import java.io.Closeable
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Waraqa modellerini çalıştıran katman (ONNX Runtime ya da testte uydurma model). Model yalnız sayı dizisi alır ve
 * verir; metin üretmez, alfabe modelin kendi üst verisinden gelir.
 */
interface WaraqaModelleri : Closeable {
    /** CTC alfabesi (boşluk sınıfı hariç; sınıf 0 boşluktur). */
    val alfabe: List<String>
    val satirBoyu: Int
    val enGenis: Int
    val genislikAdimi: Int

    /** DBNet: girdi 1×3×h×w; döner olasılık haritası (ph, pw). */
    fun satirHaritasi(veri: FloatArray, h: Int, w: Int): Triple<FloatArray, Int, Int>

    /**
     * Satır okuyucu: girdi parti×1×h×w mürekkep değerleri ve her satırın gerçek genişliği.
     * Döner: log olasılıklar (parti×adım×sınıf), adım, sınıf, her satırın geçerli adım sayısı.
     */
    fun oku(veri: FloatArray, parti: Int, h: Int, w: Int, genislikler: LongArray): Okuma

    class Okuma(val logOlasilik: FloatArray, val adim: Int, val sinif: Int, val uzunluk: LongArray)
}

/**
 * Waraqa (ieasybooks, Apache-2.0) Arapça satır OCR'ı: PP-OCRv5 DBNet satır bulucu + CTC satır okuyucu (3.0.0, K76).
 * waraqa-rs `inference.rs`'in Kotlin uyarlamasıdır. Uydurmaz: her harf modelin o karede en olası sınıfıdır; güven,
 * harflerin tepe olasılıklarının ortalamasıdır. Çıktı "OCR – kontrol edilmedi" sayılır.
 * İş parçacığı güvenli değildir.
 */
class Waraqa(private val m: WaraqaModelleri, private val yonBul: Boolean = true) : Closeable {

    data class Tanima(val metin: String, val gorsel: String, val guven: Float)

    data class SatirSonucu(val kutu: Kutu, val tanima: Tanima)

    class SayfaSonucu(
        val genislik: Int,
        val yukseklik: Int,
        val donus: Int,
        val satirlar: List<SatirSonucu>,
        /** Döndürülmüş (okunan) sayfa görüntüsü; kutular bu görüntünün pikselidir. */
        internal val goruntu: GriGoruntu,
    ) {
        fun metin() = satirlar.map { it.tanima.metin.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }

    @Volatile private var durdu = false

    /** Süren sayfa okumasını bir sonraki satır partisinde keser. */
    fun durdur() { durdu = true }

    override fun close() = m.close()

    fun satirlariBul(g: GriGoruntu): List<Kutu> = SatirBulucu.bul(g) { girdi ->
        val (p, ph, pw) = m.satirHaritasi(girdi.veri, girdi.h, girdi.w)
        SatirBulucu.Harita(p, ph, pw)
    }

    /** Bütün sayfa: satırları bul, gerekirse 90°/270° döndür, sağdan sola sırala, oku. */
    fun sayfa(g: GriGoruntu): SayfaSonucu {
        durdu = false
        val (yonlu, bulunan, donus) = if (yonBul) yonlendir(g) else Triple(g, satirlariBul(g), 0)
        val kutular = harekeBirlestir(bulunan)
        if (kutular.isEmpty()) return SayfaSonucu(yonlu.genislik, yonlu.yukseklik, donus, emptyList(), yonlu)
        val sira = Siralama.sirala(kutular, yonlu.genislik.toFloat(), yonlu.yukseklik.toFloat())
        val okunan = kutulariOku(yonlu, kutular, sira)
        return SayfaSonucu(yonlu.genislik, yonlu.yukseklik, donus, sira.zip(okunan).map { (i, t) -> SatirSonucu(kutular[i], t) }, yonlu)
    }

    /** Tek satırlık kırpıntı (okunamayan satır bölgesi): yalnız karşıtlık düzeltilir. */
    fun satir(g: GriGoruntu): Tanima {
        if (g.genislik == 0 || g.yukseklik == 0) return Tanima("", "", 0f)
        return hazirOku(listOf(GriIslem.boyaOlcekle(GriIslem.karsitlikDuzelt(g), m.satirBoyu, m.enGenis))).single()
    }

    /**
     * [sayfa] sonucundaki [i]. satırın kırpıntısı (komşu satırlara taşmadan). Karışık sayfada Latin yazılı satır bu
     * kırpıntıyla Tesseract'a verilir.
     */
    fun satirGoruntusu(s: SayfaSonucu, i: Int): GriGoruntu =
        GriIslem.satirKirp(s.goruntu, s.satirlar[i].kutu, s.satirlar.map { it.kutu })

    /** [sayfa] sonucunu Paket B satır biçimine çevirir (güven 0–100; kutu görüntü pikseli). */
    fun ocrSatirlari(s: SayfaSonucu): List<OcrSatiri> = s.satirlar.map { r ->
        OcrSatiri(
            metin = r.tanima.metin,
            guven = r.tanima.guven * 100f,
            sol = r.kutu.x0.roundToInt(), ust = r.kutu.y0.roundToInt(),
            sag = r.kutu.x1.roundToInt(), alt = r.kutu.y1.roundToInt(),
        )
    }

    private fun kutulariOku(g: GriGoruntu, hepsi: List<Kutu>, sira: List<Int>): List<Tanima> {
        val out = ArrayList<Tanima>(sira.size)
        val bekleyen = ArrayList<Pair<Int, FloatArray>>()
        var oge = 0
        for (i in sira) {
            if (durdu) throw IptalEdildi()
            val kirp = GriIslem.karsitlikDuzelt(GriIslem.satirKirp(g, hepsi[i], hepsi))
            val o = GriIslem.boyaOlcekle(kirp, m.satirBoyu, m.enGenis)
            oge += o.second.size
            bekleyen += o
            if (bekleyen.size >= 64 || oge >= 4 * PARTI_OGESI) {
                out += hazirOku(bekleyen); bekleyen.clear(); oge = 0
            }
        }
        if (bekleyen.isNotEmpty()) out += hazirOku(bekleyen)
        return out
    }

    class IptalEdildi : RuntimeException("Waraqa durduruldu")

    private fun yonlendir(g: GriGoruntu): Triple<GriGoruntu, List<Kutu>, Int> {
        val kutular = satirlariBul(g)
        val oranlar = kutular.map { it.enBoy }.sorted()
        val dikUzun = kutular.any { it.yukseklik >= 120f && it.enBoy < 0.25f }
        val ortanca = Siralama.ortanca(oranlar)
        var murekkep = 0
        for (b in g.piksel) if ((b.toInt() and 0xFF) < 200) murekkep++
        val pay = murekkep.toFloat() / max(g.piksel.size, 1)
        val supheli = dikUzun || (ortanca != null && ortanca < 0.85f) || (kutular.size <= 2 && pay > 0.015f)
        if (!supheli) return Triple(g, kutular, 0)
        val taban = yonPuani(g, kutular)
        var enIyi = Triple(g, kutular, 0)
        var enIyiPuan = taban
        val r90 = GriIslem.sola90(g)
        val k90 = satirlariBul(r90)
        val p90 = yonPuani(r90, k90)
        if (p90 >= 6f && p90 > enIyiPuan && (taban == 0f || p90 > 1.5f * taban)) { enIyi = Triple(r90, k90, 90); enIyiPuan = p90 }
        val r270 = GriIslem.ters180(r90)
        val k270 = satirlariBul(r270)
        val p270 = yonPuani(r270, k270)
        if (p270 >= 6f && p270 > enIyiPuan && (taban == 0f || p270 > 1.5f * taban)) return Triple(r270, k270, 270)
        return enIyi
    }

    private fun yonPuani(g: GriGoruntu, k: List<Kutu>): Float {
        val yatay = k.indices.filter { k[it].enBoy >= 1.2f }.sortedByDescending { k[it].genislik }.take(5)
        if (yatay.isEmpty()) return 0f
        return kutulariOku(g, k, yatay).sumOf { (it.metin.trim().codePointCount(0, it.metin.trim().length) * it.guven).toDouble() }.toFloat()
    }

    private fun hazirOku(girdiler: List<Pair<Int, FloatArray>>): List<Tanima> {
        val sonuc = arrayOfNulls<Tanima>(girdiler.size)
        for (parti in partiPlani(girdiler.map { it.first }, m.satirBoyu, m.genislikAdimi)) {
            if (durdu) throw IptalEdildi()
            partiCalistir(parti, girdiler, sonuc)
        }
        return sonuc.map { it ?: Tanima("", "", 0f) }
    }

    private fun partiCalistir(parti: List<Int>, girdiler: List<Pair<Int, FloatArray>>, sonuc: Array<Tanima?>) {
        val h = m.satirBoyu
        val enW = parti.maxOf { girdiler[it].first }
        val w = sonrakiKat(enW + SAG_DOLGU, m.genislikAdimi)
        val x = FloatArray(parti.size * h * w)
        val gen = LongArray(parti.size)
        for ((satir, idx) in parti.withIndex()) {
            val (sw, murekkep) = girdiler[idx]
            gen[satir] = sw.toLong()
            val o = satir * h * w
            for (y in 0 until h) System.arraycopy(murekkep, y * sw, x, o + y * w, sw)
        }
        val ok = m.oku(x, parti.size, h, w, gen)
        require(ok.sinif == m.alfabe.size + 1) { "okuyucu sınıf sayısı (${ok.sinif}) alfabeyle (${m.alfabe.size + 1}) tutmadı" }
        require(ok.logOlasilik.size == parti.size * ok.adim * ok.sinif) { "okuyucu çıktı boyu tutmadı" }
        for ((satir, idx) in parti.withIndex()) {
            val uz = ok.uzunluk[satir].coerceIn(0, ok.adim.toLong()).toInt()
            val (gorselHam, guvenler) = ctcCoz(m.alfabe, ok.logOlasilik, satir * ok.adim * ok.sinif, uz, ok.sinif)
            val gorsel = gorselHam.trim()
            sonuc[idx] = Tanima(Bidi.mantiksal(gorsel).trim(), gorsel, if (guvenler.isEmpty()) 0f else guvenler.average().toFloat())
        }
    }

    companion object {
        /**
         * Satır aralığı geniş harekeli metinde satır bulucu hareke dizisini ayrı, alçak bir "satır" sanabilir. Gövde
         * boyunun yarısından alçak olup üstünde ya da altında (yatayda örtüşen, yakın) gövde boylu bir satır bulunan
         * kutu o satıra katılır; kırpıntı harekeleri de içerir, ayrı çöp satır çıkmaz. Yalnız kutular birleşir; metin
         * hep modelin okuduğudur.
         */
        internal fun harekeBirlestir(k0: List<Kutu>): List<Kutu> {
            if (k0.size < 2) return k0
            // Gövde boyu genişlik ağırlıklı ortancadır: hareke parçaları çok ama dar, gövde satırları az ama geniş.
            val agirlikli = k0.sortedBy { it.yukseklik }
            val yari = k0.sumOf { it.genislik.toDouble() } / 2
            var birikim = 0.0
            val hm = agirlikli.first { birikim += it.genislik; birikim >= yari }.yukseklik
            val k = k0.toMutableList()
            val silinen = BooleanArray(k.size)
            for (i in k.indices.sortedBy { k[it].yukseklik }) {
                val b = k[i]
                if (b.yukseklik >= 0.6f * hm) continue
                var enIyi = -1
                var enIyiMesafe = Float.MAX_VALUE
                for (j in k.indices) {
                    if (j == i || silinen[j]) continue
                    val o = k[j]
                    if (o.yukseklik < 0.8f * hm) continue
                    val ortusme = minOf(b.x1, o.x1) - maxOf(b.x0, o.x0)
                    if (ortusme < 0.5f * b.genislik) continue
                    val mesafe = maxOf(0f, maxOf(b.y0, o.y0) - minOf(b.y1, o.y1))
                    if (mesafe < 0.8f * hm && mesafe < enIyiMesafe) { enIyi = j; enIyiMesafe = mesafe }
                }
                if (enIyi >= 0) {
                    val o = k[enIyi]
                    k[enIyi] = Kutu(minOf(o.x0, b.x0), minOf(o.y0, b.y0), maxOf(o.x1, b.x1), maxOf(o.y1, b.y1))
                    silinen[i] = true
                }
            }
            return k.filterIndexed { i, _ -> !silinen[i] }
        }

        private const val SAG_DOLGU = 16
        private const val PARTI_SATIRI = 16
        private const val PARTI_OGESI = 512 * 1024

        private fun sonrakiKat(n: Int, k: Int) = (n + k - 1) / k * k

        /** Açgözlü CTC çözümü: tekrarlar birleşir, boşluk sınıfı ayırır; her harfin güveni tepe olasılığıdır. */
        internal fun ctcCoz(alfabe: List<String>, lp: FloatArray, bas: Int, uz: Int, sinif: Int): Pair<String, List<Float>> {
            val sb = StringBuilder()
            val guven = ArrayList<Float>()
            var onceki = 0
            for (t in 0 until uz) {
                val o = bas + t * sinif
                var k = 0
                var v = lp[o]
                for (j in 1 until sinif) if (lp[o + j] > v) { v = lp[o + j]; k = j }
                val p = exp(v)
                if (k != 0 && k != onceki) {
                    val harf = alfabe.getOrNull(k - 1)
                    if (harf != null) { sb.append(harf); guven += p }
                } else if (k != 0 && guven.isNotEmpty()) {
                    guven[guven.size - 1] = max(guven.last(), p)
                }
                onceki = k
            }
            return sb.toString() to guven
        }

        /** Genişliğe göre sıralı, öğe sınırlı partiler (en çok 16 satır). */
        internal fun partiPlani(genislikler: List<Int>, h: Int, adim: Int): List<List<Int>> {
            if (genislikler.isEmpty()) return emptyList()
            val sira = genislikler.indices.sortedBy { genislikler[it] }
            val out = ArrayList<List<Int>>()
            var bas = 0
            while (bas < sira.size) {
                var son = bas + 1
                while (son < sira.size && son - bas < PARTI_SATIRI) {
                    val oge = (son - bas + 1).toLong() * sonrakiKat(genislikler[sira[son]] + SAG_DOLGU, adim) * h
                    if (oge <= PARTI_OGESI) son++ else break
                }
                out += sira.subList(bas, son).toList()
                bas = son
            }
            return out
        }
    }
}
