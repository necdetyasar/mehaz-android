package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrSatiri
import java.io.Closeable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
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

    /** Süren çalışmayı (başka iş parçacığından) keser; sonraki çağrılar da kesilir. */
    fun durdur() {}

    class Okuma(val logOlasilik: FloatArray, val adim: Int, val sinif: Int, val uzunluk: LongArray)
}

/**
 * Waraqa (ieasybooks, Apache-2.0) Arapça satır OCR'ı: PP-OCRv5 DBNet satır bulucu + CTC satır okuyucu (3.0.0, K76).
 * waraqa-rs `inference.rs`'in Kotlin uyarlamasıdır. Uydurmaz: her harf modelin o karede en olası sınıfıdır; güven,
 * harflerin tepe olasılıklarının ortalamasıdır. Çıktı "OCR – kontrol edilmedi" sayılır.
 * İş parçacığı güvenli değildir.
 */
class Waraqa(private val m: WaraqaModelleri, private val yonBul: Boolean = true) : Closeable {

    /** [konum]: [gorsel]'deki her karakterin (UTF-16) satır görüntüsündeki yeri, soldan sağa 0–1; [harfGuven]: güveni. */
    class Tanima(
        val metin: String, val gorsel: String, val guven: Float,
        val konum: FloatArray = FloatArray(0), val harfGuven: FloatArray = FloatArray(0),
    )

    /** [aralik] > 0: satır [SatirKesici] ile kesildi (kırpma payı satır aralığına göre); 0: DBNet kutusu. */
    data class SatirSonucu(val kutu: Kutu, val tanima: Tanima, internal val aralik: Int = 0)

    class SayfaSonucu(
        val genislik: Int,
        val yukseklik: Int,
        val donus: Int,
        val satirlar: List<SatirSonucu>,
        /** Okunan sayfa görüntüsü (döndürülmüş, düzeltilmiş); kutular bu görüntünün pikselidir. */
        val goruntu: GriGoruntu,
    ) {
        fun metin() = satirlar.map { it.tanima.metin.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }

    @Volatile private var durdu = false

    /** Okumayı hemen keser (süren model çalışması dahil). Kalıcıdır: durdurulan motor yeniden okumaz, kapatılır. */
    fun durdur() {
        durdu = true
        m.durdur()
    }

    private fun kontrol() { if (durdu) throw IptalEdildi() }

    /** Model çalışması [durdur] ile kesildiyse hata yerine [IptalEdildi]. */
    private inline fun <T> kesilebilir(is_: () -> T): T {
        kontrol()
        return try { is_() } catch (e: Exception) { if (durdu) throw IptalEdildi() else throw e }
    }

    override fun close() = m.close()

    fun satirlariBul(g: GriGoruntu): List<Kutu> = SatirBulucu.bul(g) { girdi ->
        val (p, ph, pw) = kesilebilir { m.satirHaritasi(girdi.veri, girdi.h, girdi.w) }
        SatirBulucu.Harita(p, ph, pw)
    }

    /**
     * Bütün sayfa: gerekirse 90°/270° döndür, düzelt, satırlara ayır, sağdan sola sırala, oku.
     *
     * 3.0.2 (K79): satırları önce [SatirKesici] keser. Okuma güvenli değilse ya da DBNet başka bir düzen gördüyse
     * DBNet kutularıyla da okunur ve iyi olan sonuç alınır. [duzelt] false: görüntüye dokunulmaz, yalnız DBNet
     * (kutuları özgün sayfayla eşleştiren yazı tipi öğretmeni için).
     */
    fun sayfa(g: GriGoruntu, duzelt: Boolean = true): SayfaSonucu {
        kontrol()
        val (yonlu, bulunan, donus) = if (yonBul) yonlendir(g) else Triple(g, satirlariBul(g), 0)
        if (!duzelt) return SayfaSonucu(yonlu.genislik, yonlu.yukseklik, donus, dbnetOku(yonlu, harekeBirlestir(bulunan)), yonlu)
        val duz = SatirKesici.duzelt(yonlu, ::kontrol)
        fun sonuc(l: List<SatirSonucu>) = SayfaSonucu(duz.genislik, duz.yukseklik, donus, l, duz)
        val kutular = harekeBirlestir(satirlariBul(duz))
        val kesilen = SatirKesici.kes(duz, ::kontrol)
        if (kesilen.isEmpty()) return sonuc(dbnetOku(duz, kutular))
        val tanimalar = oku(kesilen.map { s -> { SatirKesici.kirp(duz, s) } })
        // Hareke şeridi gövdesine katılan satır güvenle okunmadıysa şerit aslında ayrı bir satırdır: parçaları okunur.
        val ayrilan = kesilen.indices.filter { kesilen[it].parcalar.isNotEmpty() && tanimalar[it].guven < BIRLESIK_GUVENI }
        val parcalar = ayrilan.flatMap { kesilen[it].parcalar }
        val satirlar = kesilen.zip(tanimalar).filterIndexed { i, _ -> i !in ayrilan } +
            parcalar.zip(oku(parcalar.map { s -> { SatirKesici.kirp(duz, s) } }))
        val sira = Siralama.sirala(satirlar.map { it.first.kutu }, duz.genislik.toFloat(), duz.yukseklik.toFloat())
        val yeni = sira.map { satirlar[it] }.map { (s, t) -> SatirSonucu(s.kutu, t, s.aralik) }
        if (ortalamaGuven(yeni) >= GUVENLI && duzenUyuyor(satirlar.map { it.first }, kutular)) return sonuc(yeni)
        val eski = dbnetOku(duz, kutular)
        return sonuc(if (puan(yeni) >= puan(eski)) yeni else eski)
    }

    private fun dbnetOku(g: GriGoruntu, kutular: List<Kutu>): List<SatirSonucu> {
        if (kutular.isEmpty()) return emptyList()
        val sira = Siralama.sirala(kutular, g.genislik.toFloat(), g.yukseklik.toFloat())
        return sira.zip(kutulariOku(g, kutular, sira)).map { (i, t) -> SatirSonucu(kutular[i], t) }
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
        s.satirlar[i].let { r ->
            if (r.aralik > 0) SatirKesici.kirp(s.goruntu, SatirKesici.Satir(r.kutu, r.aralik))
            else GriIslem.satirKirp(s.goruntu, r.kutu, s.satirlar.map { it.kutu })
        }

    /** [sayfa] sonucunu Paket B satır biçimine çevirir (güven 0–100; kutu görüntü pikseli). */
    fun ocrSatirlari(s: SayfaSonucu): List<OcrSatiri> = s.satirlar.map { r ->
        OcrSatiri(
            metin = r.tanima.metin,
            guven = r.tanima.guven * 100f,
            sol = r.kutu.x0.roundToInt(), ust = r.kutu.y0.roundToInt(),
            sag = r.kutu.x1.roundToInt(), alt = r.kutu.y1.roundToInt(),
        )
    }

    private fun kutulariOku(g: GriGoruntu, hepsi: List<Kutu>, sira: List<Int>): List<Tanima> =
        oku(sira.map { i -> { GriIslem.satirKirp(g, hepsi[i], hepsi) } })

    private fun oku(kirpintilar: List<() -> GriGoruntu>): List<Tanima> {
        val out = ArrayList<Tanima>(kirpintilar.size)
        val bekleyen = ArrayList<Pair<Int, FloatArray>>()
        var oge = 0
        for (kirpinti in kirpintilar) {
            kontrol()
            val kirp = GriIslem.karsitlikDuzelt(kirpinti())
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
            kontrol()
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
        val ok = kesilebilir { m.oku(x, parti.size, h, w, gen) }
        require(ok.sinif == m.alfabe.size + 1) { "okuyucu sınıf sayısı (${ok.sinif}) alfabeyle (${m.alfabe.size + 1}) tutmadı" }
        require(ok.logOlasilik.size == parti.size * ok.adim * ok.sinif) { "okuyucu çıktı boyu tutmadı" }
        for ((satir, idx) in parti.withIndex()) {
            val uz = ok.uzunluk[satir].coerceIn(0, ok.adim.toLong()).toInt()
            val adimlar = ArrayList<Int>()
            val (gorselHam, guvenler) = ctcCoz(m.alfabe, ok.logOlasilik, satir * ok.adim * ok.sinif, uz, ok.sinif, adimlar)
            val gorsel = gorselHam.trim()
            // Adımdan yere: alfabenin öğesi birden çok karakterse hepsi aynı yerdedir. Baştaki kırpılan boşluk atlanır.
            val on = gorselHam.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            val yer = FloatArray(gorsel.length) { (adimlar[on + it] / HARF_CARPANI + 0.5f) / max(uz, 1) }
            val hg = FloatArray(gorsel.length) { guvenler[adimlar[on + it] % HARF_CARPANI] }
            sonuc[idx] = Tanima(Bidi.mantiksal(gorsel).trim(), gorsel, if (guvenler.isEmpty()) 0f else guvenler.average().toFloat(), yer, hg)
        }
    }

    companion object {
        /** Bu ortalama güvenin üstünde okunan ve düzeni DBNet'le uyuşan sayfa ikinci kez okunmaz. */
        private const val GUVENLI = 0.94f

        /** Hareke şeridi katılmış satır bu güvenin altında okunursa birleştirme geri alınır. */
        private const val BIRLESIK_GUVENI = 0.9f

        private fun ortalamaGuven(l: List<SatirSonucu>): Float {
            val harf = l.sumOf { it.tanima.metin.length }
            return if (harf == 0) 0f else (l.sumOf { (it.tanima.metin.length * it.tanima.guven).toDouble() } / harf).toFloat()
        }

        /** Okumanın değeri: çok ve güvenli harf artırır, güvensiz harf eksiltir. */
        private fun puan(l: List<SatirSonucu>): Double = l.sumOf { it.tanima.metin.length * (it.tanima.guven - 0.8) }

        /**
         * DBNet'in gördüğü her gövde satırı kesilen bir satırın içinde mi ve bir satıra üst üste iki DBNet satırı
         * düşmüyor mu: atlanan (dipnot) ya da birleşen satır böyle yakalanır.
         */
        internal fun duzenUyuyor(kesilen: List<SatirKesici.Satir>, kutular: List<Kutu>): Boolean {
            val icinde = Array(kesilen.size) { ArrayList<Kutu>() }
            for (b in kutular) {
                val i = kesilen.indices.filter { b.cy in kesilen[it].kutu.y0..kesilen[it].kutu.y1 && b.cx in kesilen[it].kutu.x0..kesilen[it].kutu.x1 }
                    .minByOrNull { abs(kesilen[it].kutu.cy - b.cy) }
                if (i == null) { if (b.enBoy > 2f) return false else continue }
                icinde[i] += b
            }
            return icinde.withIndex().none { (i, l) ->
                l.any { a -> l.any { b -> b.cy - a.cy > 0.45f * kesilen[i].aralik && min(a.x1, b.x1) - max(a.x0, b.x0) > 0.3f * min(a.genislik, b.genislik) } }
            }
        }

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
        /** Karakterin adımı ve güven sırası tek sayıda taşınır (adım × çarpan + sıra). */
        private const val HARF_CARPANI = 4096
        private const val PARTI_SATIRI = 16
        private const val PARTI_OGESI = 512 * 1024

        private fun sonrakiKat(n: Int, k: Int) = (n + k - 1) / k * k

        /** Açgözlü CTC çözümü: tekrarlar birleşir, boşluk sınıfı ayırır; her harfin güveni tepe olasılığıdır. */
        internal fun ctcCoz(alfabe: List<String>, lp: FloatArray, bas: Int, uz: Int, sinif: Int, adimlar: MutableList<Int>? = null): Pair<String, List<Float>> {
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
                    if (harf != null) { repeat(harf.length) { adimlar?.add(t * HARF_CARPANI + guven.size) }; sb.append(harf); guven += p }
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
