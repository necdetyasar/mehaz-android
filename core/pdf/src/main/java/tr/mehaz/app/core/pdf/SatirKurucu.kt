package tr.mehaz.app.core.pdf

import java.text.Bidi
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Sayfadaki gliflerden okuma sırasında satırlar kurar (Paket A2, K74). PDF üreticisine bakmaz; yalnız geometri ve
 * Unicode kurallarıyla çalışır:
 *  1. Aynı çıkış noktasından çizilen glifler tek çizim birimidir (bir glif → birden çok harf; sırası korunur).
 *  2. Aynı yere ikinci kez çizilmiş birimler (sahte kalın, gölge) atılır; kutular neredeyse aynı olmalı.
 *  3. Hareke ve benzeri işaretler, yatayda en çok örtüştüğü harfe bağlanır (kendi satırı/kelimesi sayılmaz).
 *  4. Sayfada boş dikey koridorlar aranır (sütunlar); sütunlar Arapça sayfada sağdan, Latin sayfada soldan okunur.
 *  5. Satırlar taban çizgisinden kurulur; her satır iki yoldan dizilir:
 *     A) çizim sırası (mantıksal sırayla yazan üreticiler), B) soldan sağa geometri + Unicode çift yön algoritması
 *     (görsel sırayla yazan üreticiler). Hangisinin kullanılacağına belge düzeyinde [DilOlcer] karar verir.
 *  6. Sunum biçimleri SIRALAMADAN SONRA temel harflere katlanır.
 */
class SatirKurucu(private val sirala: Siralama = Siralama.GEOMETRI) {

    enum class Siralama { CIZIM, GEOMETRI }

    private companion object {
        /** Sonraki kelimeye bitişik yazılan tek harfler: و ف ب ل ك ve harf-i tarif elifi (ا أ إ). */
        val ONEK = setOf(0x0648, 0x0641, 0x0628, 0x0644, 0x0643, 0x0627, 0x0623, 0x0625)
    }

    /** Kurucunun girdisi: çözülmüş glif ([okunamaz] ise metni yer tutucu olur). */
    class G(
        val kod: Int, val sol: Float, val sag: Float, val alt: Float, val ust: Float,
        val x: Float, val y: Float, val boyut: Float, val sira: Int, val kalin: Boolean, val okunamaz: Boolean,
        val bosluk: Boolean = false,
        val genisSol: Float = sol, val genisSag: Float = sag,
    )

    /** Okuma sırasında bir satır. [paragrafBasi] önceki satırla arasında belirgin boşluk var. */
    data class Satir(
        val metin: String, val boyut: Float, val kalin: Boolean, val y: Float, val sol: Float, val sag: Float,
        val arapca: Boolean, val paragrafBasi: Boolean, val okunamaz: Boolean,
        /** Satırın mürekkep kutusunun altı ve üstü (PDF noktası, y yukarı); harekeler dahil. */
        val alt: Float = y, val ust: Float = y + boyut,
        /** Satırda okunamayan yer var mı (OCR bu satırı yeniden okur). */
        val okunamazVar: Boolean = okunamaz,
        /**
         * 3.0.0 (11.6): satırdaki okunamayan yer tek parçaysa onun yatay aralığı (sol, sağ; nokta). OCR satırın
         * tamamı yerine yalnız bu parçayı okur. Birden çok parça varsa ya da satırın tamamı okunamıyorsa null.
         */
        val okunamazParca: Pair<Float, Float>? = null,
    )

    private class Birim(val parcalar: MutableList<G>) {
        val isaretler = ArrayList<G>()
        val sol = parcalar.minOf { it.sol }
        val sag = parcalar.maxOf { it.sag }
        val y = parcalar[0].y
        val x = parcalar[0].x
        val boyut = parcalar.maxOf { it.boyut }
        val sira = parcalar.minOf { it.sira }
        val sonSira = parcalar.maxOf { it.sira }
        val taban = parcalar.any { !Yazi.isaretMi(it.kod) }
        val okunamaz = parcalar.all { it.okunamaz }
        val alt get() = min(parcalar.minOf { it.alt }, isaretler.minOfOrNull { it.alt } ?: Float.MAX_VALUE)
        val ust get() = max(parcalar.maxOf { it.ust }, isaretler.maxOfOrNull { it.ust } ?: -Float.MAX_VALUE)
        val kalin = parcalar.all { it.kalin }
        val arap = parcalar.any { Yazi.arapHarfMi(it.kod) }
        val orta get() = (sol + sag) / 2
        /** Yazıdaki yer (ilerleme genişliği); kelime arası ve görsel sıra bundan ölçülür. */
        // Birden çok harfli glifte pdfium geniş kutuyu dar kutuya indirger; glifin yeri çıkış noktasından başlar.
        val gsol = if (parcalar.size > 1) min(parcalar.minOf { it.genisSol }, (parcalar.filter { !Yazi.isaretMi(it.kod) }.ifEmpty { parcalar }).minOf { it.x }) else parcalar[0].genisSol
        val gsag = parcalar.maxOf { it.genisSag }.let { if (it - gsol < 0.05f * boyut) sag.coerceAtLeast(gsol) else it }
        val gorta get() = (gsol + gsag) / 2
        val arapIsaret = parcalar.any { Yazi.arapMi(it.kod) }

        fun metin(): String {
            if (okunamaz) return Yazi.OKUNAMADI.toString()
            val sb = StringBuilder()
            // Bir glifin birden çok harfi: pdfium glif kutusunu harflere mantıksal sırayla böler (Arapçada sağdan sola).
            val tabanlar = parcalar.filter { !Yazi.isaretMi(it.kod) && !it.okunamaz }
            val sirali = when {
                tabanlar.size < 2 -> tabanlar
                tabanlar.any { Yazi.arapHarfMi(it.kod) } -> tabanlar.sortedWith(compareBy<G>({ -(it.sol + it.sag) }, { it.sira }))
                else -> tabanlar.sortedWith(compareBy<G>({ it.sol + it.sag }, { it.sira }))
            }
            for (g in sirali) sb.appendCodePoint(g.kod)
            for (g in (parcalar.filter { Yazi.isaretMi(it.kod) } + isaretler).sortedBy { it.sira }) if (!g.okunamaz) sb.appendCodePoint(g.kod)
            return sb.toString()
        }

        fun anahtar() = parcalar.map { it.kod }.sorted()
    }

    fun kur(glifler: List<G>): List<Satir> {
        val bosluklar = glifler.filter { it.bosluk }
        val gorunur = glifler.filter { !it.bosluk && it.boyut > 0.5f && it.sag >= it.sol }
        if (gorunur.isEmpty()) return emptyList()

        // 1) Birimler: aynı çıkış noktasından çizilen glifler (bir glif → birden çok harf). pdfium sağdan sola satırları
        //    kendi içinde yeniden dizebildiği için aynı birimin harfleri art arda gelmeyebilir; yakın sırada aranır.
        val birimler = ArrayList<Birim>()
        val acik = HashMap<Long, Pair<MutableList<G>, Int>>()
        val sirali = gorunur.sortedBy { it.sira }
        val gruplar = ArrayList<MutableList<G>>()
        for (g in sirali) {
            val tol = max(0.01f * g.boyut, 0.05f)
            val anahtar = (Math.round(g.x / tol).toLong() shl 32) xor (Math.round(g.y / tol).toLong() and 0xffffffffL)
            val var_ = acik[anahtar]
            if (var_ != null && g.sira - var_.second <= 8) {
                var_.first += g
                acik[anahtar] = Pair(var_.first, g.sira)
            } else {
                val yeni = mutableListOf(g)
                gruplar += yeni
                acik[anahtar] = Pair(yeni, g.sira)
            }
        }
        for (gr in gruplar) birimler += Birim(gr)

        // 2) Yinelenen birimler: aynı harfler, aynı taban çizgisi ve yatayda belirgin örtüşme (sahte kalın, gölge,
        //    bir harf kümesini iki glife birden yazan üreticiler). Gerçek metinde aynı hece üst üste binmez.
        val tekil = ArrayList<Birim>()
        val izgara = HashMap<Long, MutableList<Birim>>()
        for (b in birimler.sortedBy { it.sira }) {
            val hucre = max(b.boyut, 1f)
            val kx = (b.orta / hucre).toLong()
            val ky = (b.y / hucre).toLong()
            var kopya = false
            loop@ for (dx in -1L..1L) for (dy in -1L..1L) {
                for (o in izgara[(kx + dx) * 1_000_003L + (ky + dy)] ?: continue) {
                    if (abs(o.y - b.y) > 0.15f * b.boyut || o.anahtar() != b.anahtar()) continue
                    val ortusme = min(o.sag, b.sag) - max(o.sol, b.sol)
                    val genis = max(max(o.sag - o.sol, b.sag - b.sol), 0.01f)
                    val dar = max(min(o.sag - o.sol, b.sag - b.sol), 0.01f)
                    val ayniNokta = abs(o.x - b.x) <= max(0.08f * b.boyut, 0.3f)
                    // 2.6.0: tek harflik birimde yarı örtüşme kopya sayılmaz: Arapçada bitişik iki aynı harf (اللّٰه'daki
                    // iki lam) yarı yarıya örtüşebilir ve biri siliniyordu ("الله" → "اله"). Tek harfte kutular neredeyse
                    // aynı olmalı (%80 örtüşme, küçük kayma). Birden çok harfli küme (harf + hareke) aynı içerikle yarı
                    // örtüşerek ikinci kez çizildiyse (Chromium) kopyadır; gerçek metinde aynı hece üst üste binmez.
                    val kume = b.parcalar.size > 1
                    val kopyaMi = ayniNokta ||
                        (ortusme >= 0.8f * genis && abs(o.x - b.x) <= 0.2f * b.boyut) ||
                        (kume && ortusme >= 0.5f * dar)
                    if (kopyaMi) { kopya = true; break@loop }
                }
            }
            if (!kopya) {
                tekil += b
                izgara.getOrPut(kx * 1_000_003L + ky) { ArrayList() } += b
            }
        }

        // 3) Yalnız işaretten oluşan birimler taban harfe bağlanır.
        val tabanlar = tekil.filter { it.taban }
        if (tabanlar.isEmpty()) return emptyList()
        val solaGore = tabanlar.sortedBy { it.sol }
        val sollar = FloatArray(solaGore.size) { solaGore[it].sol }
        val enGenis = tabanlar.maxOf { it.sag - it.sol }
        for (m in tekil.filter { !it.taban }) {
            val ms = m.sol; val mg = m.sag
            val arapIsareti = m.arapIsaret
            val bas = altSinir(sollar, ms - enGenis - m.boyut)
            var en: Birim? = null
            var enPuan = Double.MAX_VALUE
            var i = bas
            while (i < solaGore.size && solaGore[i].sol <= mg + m.boyut) {
                val t = solaGore[i]
                i++
                val dikey = abs(t.y - m.y)
                if (dikey > 1.2f * max(t.boyut, m.boyut)) continue
                // Arapça hareke Arapça harfe, Latin işaret Latin harfe bağlanır (komşu satırdaki başka yazıya değil).
                val yaziUyumsuz = if (arapIsareti != t.arap) 100.0 else 0.0
                val ortusme = min(t.sag, mg) - max(t.sol, ms)
                val genislik = max(mg - ms, 0.1f)
                // Önce örtüşme (oranı), sonra yatay uzaklık, sonra çizim sırası yakınlığı.
                val puan = if (ortusme > 0) -ortusme / genislik * 10.0 + dikey / max(t.boyut, 1f) * 0.5
                else abs(t.orta - (ms + mg) / 2) / max(t.boyut, 1f) + 5.0 + dikey / max(t.boyut, 1f)
                val siraFarki = min(abs(t.sira - m.sira), abs(t.sonSira - m.sira)).toDouble()
                val toplam = puan + yaziUyumsuz + min(siraFarki, 50.0) * 0.001
                if (toplam < enPuan) { enPuan = toplam; en = t }
            }
            (en ?: tabanlar.minByOrNull { abs(it.sira - m.sira) })?.isaretler?.addAll(m.parcalar)
        }

        // 4) Sütunlar.
        val boyutlar = tabanlar.map { it.boyut }.sorted()
        val govdeBoyut = boyutlar[boyutlar.size / 2]
        val arapSayfa = tabanlar.count { it.arap } * 2 > tabanlar.size
        val sutunlar = sutunlaraBol(tabanlar, govdeBoyut, arapSayfa)

        val sonuc = ArrayList<Satir>()
        for (sutun in sutunlar) sonuc += satirlar(sutun, bosluklar, govdeBoyut)
        return sonuc
    }

    private fun altSinir(a: FloatArray, v: Float): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (a[m] < v) lo = m + 1 else hi = m }
        return lo
    }

    /** Boş dikey koridorlara göre sütunlar (okuma sırasıyla). Koridoru kesen birimler (ortak başlık) ayrı gruptur. */
    private fun sutunlaraBol(b: List<Birim>, govde: Float, arapSayfa: Boolean): List<List<Birim>> {
        if (b.size < 40) return listOf(b)
        val sol = b.minOf { it.sol }
        val sag = b.maxOf { it.sag }
        val genislik = sag - sol
        if (genislik < 10 * govde) return listOf(b)
        val kutu = 1f
        val n = (genislik / kutu).toInt() + 2
        // Her x kutusunu kaç farklı satır kaplıyor (satır ≈ taban çizgisi bandı).
        val satirBandi = HashMap<Int, MutableSet<Int>>()
        for (u in b) {
            val band = (u.y / max(govde, 1f)).toInt()
            val a = ((u.sol - sol) / kutu).toInt().coerceIn(0, n - 1)
            val z = ((u.sag - sol) / kutu).toInt().coerceIn(0, n - 1)
            for (k in a..z) satirBandi.getOrPut(k) { HashSet() } += band
        }
        val kaplama = IntArray(n) { satirBandi[it]?.size ?: 0 }
        val enCok = kaplama.maxOrNull() ?: 0
        if (enCok < 8) return listOf(b)
        // Koridor: en az 1.2 gövde genişliğinde, kaplaması ≤ 2 satır, iki yanında da yeterli metin.
        val koridorlar = ArrayList<Pair<Float, Float>>()
        var k = (genislik * 0.12f / kutu).toInt()
        val bitis = (genislik * 0.88f / kutu).toInt()
        while (k < bitis) {
            if (kaplama[k] <= 2) {
                var s = k
                while (s < bitis && kaplama[s] <= 2) s++
                val w = (s - k) * kutu
                if (w >= max(1.2f * govde, genislik * 0.015f)) koridorlar += Pair(sol + k * kutu, sol + s * kutu)
                k = s
            } else k++
        }
        if (koridorlar.isEmpty()) return listOf(b)
        val kesimler = koridorlar.map { (it.first + it.second) / 2 }
        val ortak = ArrayList<Birim>()
        val gruplar = Array(kesimler.size + 1) { ArrayList<Birim>() }
        for (u in b) {
            if (koridorlar.any { (a, z) -> u.sol < a - 0.5f && u.sag > z + 0.5f }) { ortak += u; continue }
            val i = kesimler.count { u.orta > it }
            gruplar[i] += u
        }
        // Her sütunda yeterli satır olmalı; yoksa bölme.
        val satirSayisi = gruplar.map { g -> g.map { (it.y / max(govde, 1f)).toInt() }.toSet().size }
        if (satirSayisi.any { it < 5 }) return listOf(b)
        val sirali = if (arapSayfa) gruplar.reversed() else gruplar.toList()
        if (ortak.isEmpty()) return sirali
        // Ortak birimler (sütunları kesen başlık): sütunların üstündeyse başa, altındaysa sona.
        val ustSinir = sirali.maxOf { g -> g.maxOf { it.y } }
        val ustte = ortak.filter { it.y >= ustSinir - govde }
        val altta = ortak - ustte.toSet()
        return listOfNotNull(ustte.ifEmpty { null }) + sirali + listOfNotNull(altta.ifEmpty { null })
    }

    private fun satirlar(birimler: List<Birim>, bosluklar: List<G>, govde: Float): List<Satir> {
        // Taban çizgileri: en çok birimin paylaştığı y değerleri önce seçilir; yakınındaki (hemze, lafzatullah, üs
        // gibi dikey kaydırılmış) birimler ona katılır. Böylece kayık bir glif kendi satırını açmaz.
        val sayac = HashMap<Int, Int>()
        for (u in birimler) sayac.merge(Math.round(u.y * 4), 1, Int::plus)
        val adaylar = sayac.entries.sortedWith(compareBy({ -it.value }, { -it.key })).map { it.key / 4f }
        val cizgiler = ArrayList<Float>()
        for (y in adaylar) if (cizgiler.none { abs(it - y) < 0.5f * govde }) cizgiler += y
        val satirlar = ArrayList<MutableList<Birim>>()
        val cizgiSatiri = HashMap<Float, MutableList<Birim>>()
        for (u in birimler) {
            val en = cizgiler.minByOrNull { abs(it - u.y) }!!
            val hedef = if (abs(en - u.y) <= 0.55f * max(u.boyut, govde * 0.5f)) en else u.y
            cizgiSatiri.getOrPut(hedef) { ArrayList<Birim>().also { satirlar += it } } += u
        }
        val sira = satirlar.indices.sortedByDescending { i -> satirlar[i].groupingBy { it.y }.eachCount().maxByOrNull { it.value }!!.key }
        val araliklar = ArrayList<Float>()
        val yler = sira.map { i -> satirlar[i].map { it.y }.sorted()[satirlar[i].size / 2] }
        for (j in 1 until yler.size) araliklar += yler[j - 1] - yler[j]
        val tipik = araliklar.filter { it > 0 }.sorted().let { if (it.isEmpty()) govde * 1.3f else it[it.size / 2] }
        return sira.mapIndexed { j, i ->
            val s = satirlar[i]
            val (metin, arap) = diz(s, bosluklar)
            val boyut = s.map { it.boyut }.sorted()[s.size / 2]
            Satir(
                metin = metin, boyut = boyut, kalin = s.count { it.kalin } * 10 >= s.size * 9, y = yler[j],
                sol = s.minOf { it.sol }, sag = s.maxOf { it.sag }, arapca = arap,
                paragrafBasi = j > 0 && yler[j - 1] - yler[j] > tipik * 1.6f,
                okunamaz = s.all { it.okunamaz },
                alt = s.minOf { it.alt }, ust = s.maxOf { it.ust },
                okunamazVar = s.any { it.okunamaz },
                okunamazParca = okunamazParca(s),
            )
        }
    }

    /** Okunamayan birimler, aralarına okunabilir birim girmeden tek öbek oluşturuyorsa öbeğin yatay aralığı. */
    private fun okunamazParca(s: List<Birim>): Pair<Float, Float>? {
        if (s.none { it.okunamaz } || s.all { it.okunamaz }) return null
        // Yarı okunabilir birim (bir kısmı çözülemeyen çok harfli glif) parçayı belirsiz kılar: satırın tamamı okunur.
        if (s.any { !it.okunamaz && it.parcalar.any { g -> g.okunamaz } }) return null
        val sirali = s.sortedBy { it.orta }
        val ilk = sirali.indexOfFirst { it.okunamaz }
        val son = sirali.indexOfLast { it.okunamaz }
        if ((ilk..son).any { !sirali[it].okunamaz }) return null
        return sirali.subList(ilk, son + 1).let { o -> o.minOf { it.sol } to o.maxOf { it.sag } }
    }

    /** Bir satırın birimlerini metne çevirir; seçilen sıralama yolunu uygular. */
    private fun diz(s: List<Birim>, bosluklar: List<G>): Pair<String, Boolean> {
        val arap = s.count { it.arap } * 2 > s.size
        val araplik = s.any { it.arap }
        val ham = if (sirala == Siralama.CIZIM && araplik) cizimSirasi(s, bosluklar) else geometri(s, bosluklar, arap)
        return Pair(Yazi.sonHal(okunamazlariBirlestir(ham)), arap)
    }

    private fun okunamazlariBirlestir(s: String): String =
        s.replace(Regex("${Yazi.OKUNAMADI}(?:[\\s\\p{P}]*${Yazi.OKUNAMADI})+"), Yazi.OKUNAMADI.toString())

    /** Yol A: çizim sırası; kelime araları PDF'in boşluk karakterlerinden ya da büyük boşluktan. */
    private fun cizimSirasi(s: List<Birim>, bosluklar: List<G>): String {
        val sirali = s.sortedBy { it.sira }
        val boslukSiralari = bosluklar.map { it.sira }.sorted().toIntArray()
        val sb = StringBuilder()
        for ((i, u) in sirali.withIndex()) {
            if (i > 0) {
                val o = sirali[i - 1]
                val a = min(o.sonSira, u.sira); val z = max(o.sonSira, u.sira)
                val idx = java.util.Arrays.binarySearch(boslukSiralari, a + 1).let { if (it < 0) -it - 1 else it }
                val araBosluk = idx < boslukSiralari.size && boslukSiralari[idx] < z
                val uzak = min(abs(u.gsol - o.gsag), abs(o.gsol - u.gsag)) > 0.25f * max(u.boyut, o.boyut)
                if (araBosluk || uzak) sb.append(' ')
            }
            sb.append(u.metin())
        }
        return sb.toString()
    }

    /**
     * Yol B: geometri. Birimler ilerleme kutusunun ortasına göre soldan sağa dizilir; aralarında gövdenin 0,15'inden
     * geniş boşluk ya da genişliği olan gerçek boşluk karakteri varsa kelime arasıdır. Sonra çift yön algoritması.
     */
    private fun geometri(s: List<Birim>, bosluklar: List<G>, arapSatir: Boolean): String {
        val gorsel = s.sortedWith(compareBy<Birim>({ it.gorta }, { it.sira }))
        val boyut = gorsel.map { it.boyut }.sorted()[gorsel.size / 2]
        val ust = s.maxOf { it.y } + 0.4f * boyut
        val alt = s.minOf { it.y } - 0.4f * boyut
        val solU = gorsel.first().gsol - boyut
        val sagU = gorsel.last().gsag + boyut
        // Genişliği olmayan boşluk karakterinin yeri güvenilmez (bazı üreticiler onu kelimenin ortasına koyar); yalnız
        // ilerleme genişliği olan boşluklar kanıt sayılır.
        val araBosluklar = bosluklar.filter { it.y in alt..ust && it.genisSag - it.genisSol > 0.05f * boyut && (it.genisSol + it.genisSag) / 2 in solU..sagU }
            .map { (it.genisSol + it.genisSag) / 2 }.sorted()
        // Komşu birimler arasında kelime boşluğu var mı: PDF'in kendi boşluk karakteri arada mı, aralık ne kadar?
        val bosVar = BooleanArray(gorsel.size) { i ->
            if (i == 0) false else {
                val o = gorsel[i - 1]; val u = gorsel[i]
                araBosluklar.any { it > o.gorta && it < u.gorta && it >= o.gsag - 0.3f * boyut && it <= u.gsol + 0.3f * boyut }
            }
        }
        val aralik = FloatArray(gorsel.size) { i -> if (i == 0) 0f else gorsel[i].gsol - gorsel[i - 1].gsag }
        // Üretici boşluk karakteri yazıyorsa (geniş aralıkların çoğunda boşluk var) ona güvenilir; aralık eşiği yalnız
        // boşluğu hiç yazmayan üreticilerde ve çok geniş aralıklarda belirleyicidir. Hattat yazı tiplerinde harfler
        // arasında doğal açıklık olur (ا ile ل gibi); boşluk yazan üreticide bunlar kelime sayılmaz.
        val genis = (1 until gorsel.size).filter { aralik[it] > 0.15f * boyut }
        val boslukYazan = araBosluklar.isNotEmpty() && genis.count { bosVar[it] } * 2 >= genis.size
        val esik = if (boslukYazan) 0.6f * boyut else 0.15f * boyut
        val sinir = BooleanArray(gorsel.size) { i -> i > 0 && (aralik[i] > esik || bosVar[i]) }
        if (arapSatir) tekHarfleriBagla(gorsel, sinir, bosVar, aralik, boyut)
        val parcalar = ArrayList<String>()
        for ((i, u) in gorsel.withIndex()) {
            if (sinir[i]) parcalar += " "
            parcalar += u.metin()
        }
        if (parcalar.none { p -> p.any { Yazi.arapHarfMi(it.code) } }) return parcalar.joinToString("")
        return cevir(parcalar, arapSatir)
    }

    /**
     * Arapçada tek harften oluşan bağımsız kelime pek olmaz (و ف ب ل ك önekleri sonraki kelimeye yazılır). Aralık
     * ölçüsünden doğmuş, kanıtsız (araya boşluk karakteri girmemiş) ve dar bir sınır tek harfli bir Arapça kelime
     * bırakıyorsa sınır kaldırılır: önek harfi ve elif sonraki kelimeye, diğerleri önceki kelimeye bağlanır.
     * Hattat yazı tiplerinde harf arası doğal açıklıkların yol açtığı bölünmeleri giderir; geniş aralıklı kısaltmalar
     * (ص، ح gibi) dokunulmadan kalır.
     */
    private fun tekHarfleriBagla(gorsel: List<Birim>, sinir: BooleanArray, kanit: BooleanArray, aralik: FloatArray, boyut: Float) {
        fun kaldirilabilir(i: Int) = i in 1 until gorsel.size && sinir[i] && !kanit[i] && aralik[i] < 0.4f * boyut && gorsel[i].arap && gorsel[i - 1].arap
        var bas = 0
        while (bas < gorsel.size) {
            var son = bas + 1
            while (son < gorsel.size && !sinir[son]) son++
            val tabanlar = (bas until son).flatMap { k -> gorsel[k].parcalar.filter { Character.isLetter(it.kod) } }
            if (tabanlar.size == 1 && Yazi.arapHarfMi(tabanlar[0].kod)) {
                // Görsel sıra soldan sağa; sağdan sola yazıda sonraki kelime soldadır (bas sınırı), önceki sağdadır (son).
                val temel = java.text.Normalizer.normalize(String(Character.toChars(tabanlar[0].kod)), java.text.Normalizer.Form.NFKC).codePointAt(0)
                val onek = temel in ONEK // sunum biçimi (ﻭ U+FEED) temel harfe katlanarak
                val ilk = if (onek) bas else son
                val ikinci = if (onek) son else bas
                when {
                    kaldirilabilir(ilk) -> sinir[ilk] = false
                    kaldirilabilir(ikinci) -> sinir[ikinci] = false
                }
            }
            bas = son
        }
    }

    /** Görsel sıradaki parçaları mantıksal sıraya çevirir (temsilî karakterlerle seviye; tek seviyeli koşular ters). */
    private fun cevir(parcalar: List<String>, arapSatir: Boolean): String {
        val temsil = StringBuilder()
        for (p in parcalar) {
            val c = p.firstOrNull { !Yazi.isaretMi(it.code) } ?: 'ب'
            temsil.append(if (Character.isSurrogate(c)) 'x' else c)
        }
        val bidi = Bidi(temsil.toString(), if (arapSatir) Bidi.DIRECTION_RIGHT_TO_LEFT else Bidi.DIRECTION_LEFT_TO_RIGHT)
        val seviye = ByteArray(parcalar.size) { bidi.getLevelAt(it).toByte() }
        val dizi: Array<Any> = Array(parcalar.size) { i -> if (seviye[i].toInt() and 1 == 1) Yazi.aynala(parcalar[i]) else parcalar[i] }
        Bidi.reorderVisually(seviye, 0, dizi, 0, dizi.size)
        return dizi.joinToString("") { it as String }
    }
}
