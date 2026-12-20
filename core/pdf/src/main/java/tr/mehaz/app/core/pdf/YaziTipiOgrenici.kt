package tr.mehaz.app.core.pdf

import java.text.Normalizer
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** OCR'ın okuduğu bir satır: metin mantıksal sırada; kutu PDF koordinatında (nokta, y yukarı doğru artar). */
data class OgretmenSatiri(val metin: String, val sol: Float, val alt: Float, val sag: Float, val ust: Float)

/**
 * 3.0.0 (K76, Görev 11.4): örnek bir sayfayı OCR ile okuyan "öğretmen". Uygulama bunu Waraqa ile sağlar.
 * Okuyamazsa (motor yok, sayfa çizilemedi) null döner; o zaman öğrenme yapılmaz.
 */
fun interface Ogretmen {
    fun satirlar(sayfaNo: Int): List<OgretmenSatiri>?
}

/**
 * Metinli Arapça PDF'te yazı tipi öğrenme (Görev 11.4). Eski ya da bozuk yazı tiplerinde PDF'in bildirdiği harf
 * yanlıştır (Latin harf, özel alan kodu, yanlış eşleme; lafzatullah bağı kaybolur). Örnek sayfalar OCR ile okunur,
 * her satırın glifleri OCR metniyle hizalanır ve yazı tipi başına "glif kodu → harf(ler)" tablosu çıkarılır.
 *
 * Tablo kullanılmadan önce ayrılmış sayfalarda sınanır (çağıran [sina] ile karar verir); tutmazsa sayfa OCR'ı
 * kullanılır. OCR metni yalnız öğretmendir: kitap metni yine PDF'in kendi glif dizisinden kurulur, model hiçbir
 * zaman metin uydurmaz; bir glifin karşılığı ancak çok sayıda örnekte tutarlı çıkarsa tabloya girer.
 */
internal object YaziTipiOgrenici {

    /** Satırdaki bir glif: yazı tipi anahtarı, PDF kodu, metin katmanının bugünkü okuması (null: okunamıyor). */
    class Parca(
        val yt: String, val kod: Int, val mevcut: String?,
        val sol: Float, val sag: Float, val alt: Float, val ust: Float,
        /** pdfium'un glif sırası (eşitlikte). */
        val sira: Int = 0,
        /** Yazıdaki yerin (ilerleme kutusunun) ortası; satır kurucu sırayı bundan kurar. */
        val gorta: Float = (sol + sag) / 2f,
    ) {
        val anahtar get() = "$yt\u0000$kod"
        fun mevcutsuz() = Parca(yt, kod, null, sol, sag, alt, ust, sira, gorta)
        val cx get() = (sol + sag) / 2f
        val cy get() = (alt + ust) / 2f
    }

    /** Bir OCR satırı ve içine düşen glifler (sağdan sola, görsel sırayla). */
    class Ornek(val parcalar: List<Parca>, val ocr: String) {
        /** Parça, harekeye benzer (küçük, büyük bir glifin üstünde ya da altında): ilk turda boşa eşlenmesi ucuzdur. */
        val isaretGibi: BooleanArray = isaretGibi(parcalar)
    }

    /** Sınama sonucu: yazı tipinin satırlarında bugünkü okumanın ve tablonun harf hata oranı. */
    data class Sinama(
        val harf: Int, val mevcutHata: Double, val tabloHata: Double,
        /** Tablonun bütün gliflerini tanıdığı satırların payı (öbürlerini çözücü okunamaz sayar, OCR okur). */
        val tabloKapsam: Double = 1.0,
    )

    // ------------------------------------------------------------ harf uzayı

    private val ARAP_RAKAM = "٠١٢٣٤٥٦٧٨٩"
    private val FARS_RAKAM = "۰۱۲۳۴۵۶۷۸۹"

    /** Karşılaştırma için kaba katlama: hemze biçimleri, elif maksure, te merbuta, Farsça harfler, rakamlar. */
    fun katla(c: Char): Char = when (c) {
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ى', 'ئ', 'ی' -> 'ي'
        'ة' -> 'ه'
        'ؤ' -> 'و'
        'ک' -> 'ك'
        in ARAP_RAKAM -> '0' + ARAP_RAKAM.indexOf(c)
        in FARS_RAKAM -> '0' + FARS_RAKAM.indexOf(c)
        else -> c
    }

    private fun atilir(c: Int) = Yazi.isaretMi(c) || c == 0x0640 || Yazi.bosluk(c) || Yazi.gorunmezMi(c) || Character.isWhitespace(c)

    /**
     * Harf uzayı: sunum biçimleri ve bağlar (ﻻ, ﷲ) temel harflere açılır; hareke, tatvil, boşluk atılır. Döner:
     * harfler ve her harften sonra gelen harekeler (hareke öğrenmek için).
     */
    fun ayir(metin: String): Pair<String, List<String>> {
        val acik = Normalizer.normalize(metin, Normalizer.Form.NFKC)
        val harf = StringBuilder()
        val isaret = ArrayList<StringBuilder>()
        var i = 0
        while (i < acik.length) {
            val c = acik.codePointAt(i)
            i += Character.charCount(c)
            if (Yazi.isaretMi(c)) {
                if (isaret.isNotEmpty()) isaret.last().appendCodePoint(c)
                continue
            }
            if (atilir(c)) continue
            harf.appendCodePoint(c)
            repeat(Character.charCount(c)) { isaret += StringBuilder() }
        }
        return harf.toString() to isaret.map { it.toString() }
    }

    fun harfler(metin: String) = ayir(metin).first

    // ------------------------------------------------------------ öğrenme

    private const val BETA = 2.0
    private const val ATLA = 12.0
    private const val EN_UZUN = 4
    private const val TUR = 6

    /** Ön olasılık: metin katmanının okuması, harekeye benzeyen glifin boş eşlenmesi, uzunluğa göre ceza. */
    private fun onsel(p: Parca, isaret: Boolean, s: String): Double {
        val m = p.mevcut?.let { harfler(it) }
        if (m != null && m == s) return 0.6
        if (s.isEmpty()) return if (isaret) 0.6 else 0.02
        return when (s.length) { 1 -> 0.005; 2 -> 0.0003; 3 -> 0.00003; else -> 0.00001 }
    }

    private class Sayim {
        val s = HashMap<String, HashMap<String, Double>>()
        val n = HashMap<String, Double>()
        fun ekle(a: String, v: String, w: Double = 1.0) {
            s.getOrPut(a) { HashMap() }.merge(v, w, Double::plus)
            n.merge(a, w, Double::plus)
        }
    }

    /** Satırı hizalar: her glif için harf uzayındaki karşılığının başlangıcı ve uzunluğu. */
    private fun hizala(o: Ornek, t: String, maliyet: (Int, String) -> Double): Array<IntArray> {
        val n = o.parcalar.size
        val m = t.length
        val dp = Array(n + 1) { DoubleArray(m + 1) { Double.POSITIVE_INFINITY } }
        val geri = Array(n + 1) { IntArray(m + 1) { -2 } } // -1: harf atlandı; L ≥ 0: glif L harf aldı
        dp[0][0] = 0.0
        for (i in 0..n) for (j in 0..m) {
            val d = dp[i][j]
            if (d == Double.POSITIVE_INFINITY) continue
            if (j < m && d + ATLA < dp[i][j + 1]) { dp[i][j + 1] = d + ATLA; geri[i][j + 1] = -1 }
            if (i < n) for (l in 0..min(EN_UZUN, m - j)) {
                val c = d + maliyet(i, t.substring(j, j + l))
                if (c < dp[i + 1][j + l]) { dp[i + 1][j + l] = c; geri[i + 1][j + l] = l }
            }
        }
        val sonuc = Array(n) { IntArray(2) }
        var i = n
        var j = m
        while (i > 0 || j > 0) {
            val g = geri[i][j]
            if (g == -1) { j--; continue }
            if (g < 0) break
            i--; j -= g
            sonuc[i][0] = j; sonuc[i][1] = g
        }
        return sonuc
    }

    /**
     * Öğrenir. Döner: yazı tipi → (glif kodu → karşılık). Karşılık harf(ler), hareke ya da "" (yalnız süs: atılır).
     * Kanıtı zayıf glif tabloya girmez (o glif okunamaz sayılır, satırı OCR okur). Metin katmanının okumasıyla
     * katlanmış hâli aynı olan karşılıkta metin katmanınınki korunur (OCR'ın hemze düşürmesi gibi hatalar girmesin).
     */
    fun ogren(ornekler: List<Ornek>): Map<String, Map<Int, String>> {
        val ayrik = ornekler.map { ayir(it.ocr) }
        var sayim = Sayim()
        var hizalar: List<Array<IntArray>> = emptyList()
        repeat(TUR) {
            val onceki = sayim
            hizalar = ornekler.mapIndexed { k, o ->
                val t = ayrik[k].first
                hizala(o, t) { i, s ->
                    val p = o.parcalar[i]
                    val a = p.anahtar
                    val c = onceki.s[a]?.get(s) ?: 0.0
                    val toplam = onceki.n[a] ?: 0.0
                    -ln((c + BETA * onsel(p, o.isaretGibi[i], s)) / (toplam + BETA))
                }
            }
            val yeni = Sayim()
            ornekler.forEachIndexed { k, o ->
                val t = ayrik[k].first
                val h = hizalar[k]
                o.parcalar.forEachIndexed { i, p -> yeni.ekle(p.anahtar, t.substring(h[i][0], h[i][0] + h[i][1])) }
            }
            sayim = yeni
        }

        // Hareke: boşa eşlenen glif, en çok örtüştüğü harf glifinin harfinden sonra OCR'da gelen harekeye oy verir.
        val harekeOy = Sayim()
        ornekler.forEachIndexed { k, o ->
            val (t, isaretler) = ayrik[k]
            val h = hizalar[k]
            o.parcalar.forEachIndexed { i, p ->
                if (h[i][1] != 0) return@forEachIndexed
                var en = -1
                var enOrtusme = 0f
                o.parcalar.forEachIndexed { j, q ->
                    if (j == i || h[j][1] == 0) return@forEachIndexed
                    val ort = min(p.sag, q.sag) - max(p.sol, q.sol)
                    if (ort > enOrtusme) { enOrtusme = ort; en = j }
                }
                if (en < 0 || enOrtusme < (p.sag - p.sol) * 0.3f) return@forEachIndexed
                val q = o.parcalar[en]
                val ustte = p.cy > q.cy
                val adaylar = StringBuilder()
                for (x in h[en][0] until h[en][0] + h[en][1]) if (x < isaretler.size) adaylar.append(isaretler[x])
                val uygun = adaylar.filter { if (ustte) it in USTTE else it in ALTTA }
                if (uygun.isEmpty() || t.isEmpty()) return@forEachIndexed
                for (c in uygun) harekeOy.ekle(p.anahtar, c.toString(), 1.0 / uygun.length)
            }
        }

        val mevcutlar = HashMap<String, String?>()
        val ytler = HashMap<String, Pair<String, Int>>()
        for (o in ornekler) for (p in o.parcalar) { mevcutlar[p.anahtar] = p.mevcut; ytler[p.anahtar] = p.yt to p.kod }

        val tablolar = HashMap<String, HashMap<Int, String>>()
        for ((a, dagilim) in sayim.s) {
            val (yt, kod) = ytler[a] ?: continue
            val n = sayim.n[a] ?: continue
            val (enS, enC) = dagilim.maxByOrNull { it.value }?.toPair() ?: continue
            val pay = enC / n
            val mevcut = mevcutlar[a]
            val mevcutHarf = mevcut?.let { harfler(it) }
            var karsilik: String? = when {
                n >= 2 && pay >= 0.6 -> enS
                else -> null
            }
            if (karsilik == "") {
                // Boşa eşlenen glif: hareke mi, süs mü?
                val oy = harekeOy.s[a]
                val (hS, hC) = oy?.maxByOrNull { it.value }?.toPair() ?: ("" to 0.0)
                karsilik = if (hC >= 2.0 && hC / n >= 0.4) hS else ""
            }
            if (mevcut != null) {
                val ayni = mevcutHarf != null && karsilik != null && mevcutHarf.map(::katla) == karsilik.map(::katla) &&
                    (mevcutHarf.isNotEmpty() || karsilik.isEmpty() || Yazi.isaretMi(mevcut.codePointAt(0)))
                val zayif = karsilik == null || n < 3 || pay < 0.7
                if (ayni || zayif) karsilik = mevcut
            }
            if (System.getenv("YT_HATA") != null) System.err.println("YT %04X n=$n ${dagilim.entries.sortedByDescending { it.value }.take(4)} -> $karsilik".format(kod))
            if (karsilik != null) tablolar.getOrPut(yt) { HashMap() }[kod] = karsilik
        }
        return tablolar
    }

    private const val USTTE = "\u064B\u064C\u064E\u064F\u0651\u0652\u0653\u0654\u0670"
    private const val ALTTA = "\u064D\u0650\u0655\u0656"

    // ------------------------------------------------------------ sınama

    private fun duz(s: String) = harfler(s).map(::katla).joinToString("")

    /** İki dizinin düzenleme uzaklığı. */
    fun uzaklik(a: String, b: String): Int {
        var onceki = IntArray(b.length + 1) { it }
        var simdi = IntArray(b.length + 1)
        for (i in 1..a.length) {
            simdi[0] = i
            for (j in 1..b.length) {
                simdi[j] = minOf(onceki[j] + 1, simdi[j - 1] + 1, onceki[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            val t = onceki; onceki = simdi; simdi = t
        }
        return onceki[b.length]
    }

    /**
     * Ayrılmış satırlarda sınar. Satır, glif sayısının en az %80'ini taşıyan yazı tipine yazılır; satırın metni bugünkü
     * okumayla ve tabloyla ayrı ayrı kurulup OCR'la karşılaştırılır (harf uzayında, katlanmış). Okunamayan glif hata sayılır.
     */
    fun sina(ornekler: List<Ornek>, tablolar: Map<String, Map<Int, String>>): Map<String, Sinama> {
        class Top { var harf = 0; var mevcut = 0; var tablo = 0; var tabloHarf = 0 }
        val toplam = HashMap<String, Top>()
        for (o in ornekler) {
            if (o.parcalar.isEmpty()) continue
            val yt = o.parcalar.groupingBy { it.yt }.eachCount().maxByOrNull { it.value } ?: continue
            if (yt.value * 5 < o.parcalar.size * 4) continue
            val hedef = duz(o.ocr)
            if (hedef.isEmpty()) continue
            val mevcut = duz(o.parcalar.joinToString("") { it.mevcut ?: "\uFFFC" })
            // Tabloda olmayan glif bugünkü okumasıyla kalır (çözücü de öyle yapar); o da yoksa okunamaz.
            val tablo = duz(o.parcalar.joinToString("") { p -> tablolar[p.yt]?.get(p.kod) ?: p.mevcut ?: "\uFFFC" })
            val t = toplam.getOrPut(yt.key) { Top() }
            t.harf += hedef.length
            t.mevcut += uzaklik(mevcut, hedef)
            // Tanınmayan glifli satır uygulamada OCR'a gider: tablonun hatasına sayılmaz, kapsamı düşürür.
            if ('\uFFFC' !in tablo) {
                t.tablo += uzaklik(tablo, hedef)
                t.tabloHarf += hedef.length
            }
        }
        return toplam.mapValues { (_, t) ->
            Sinama(
                t.harf, t.mevcut.toDouble() / max(1, t.harf),
                if (t.tabloHarf == 0) 1.0 else t.tablo.toDouble() / t.tabloHarf,
                t.tabloHarf.toDouble() / max(1, t.harf),
            )
        }
    }

    // ------------------------------------------------------------ geometri

    private fun isaretGibi(p: List<Parca>): BooleanArray {
        if (p.isEmpty()) return BooleanArray(0)
        val boylar = p.map { it.ust - it.alt }.sorted()
        val orta = boylar[boylar.size / 2]
        return BooleanArray(p.size) { i ->
            val a = p[i]
            val h = a.ust - a.alt
            if (h >= orta * 0.45f) return@BooleanArray false
            val w = max(a.sag - a.sol, 0.01f)
            p.indices.any { j ->
                if (j == i) return@any false
                val b = p[j]
                val hb = b.ust - b.alt
                hb >= orta * 0.6f && min(a.sag, b.sag) - max(a.sol, b.sol) >= w * 0.5f &&
                    (a.cy > b.ust - hb * 0.25f || a.cy < b.alt + hb * 0.25f)
            }
        }
    }

    /**
     * Satır içi sıra: [SatirKurucu] ile aynı ölçü (ilerleme kutusunun ortası, sağdan sola; eşitlikte pdfium sırası).
     * Mürekkep kutusu kullanılmaz: üst üste binen bağlarda (Amiri'de baştaki "هج", "لم") alttaki harfin mürekkebi
     * daha sağa taşar, tablo harfleri ters öğrenirdi. pdfium'un sırası da kullanılmaz: kodu Arapça olmayan glifleri
     * (özel alan) kendi bildiği yöne göre dizer.
     */
    fun sirala(p: List<Parca>): List<Parca> = p.sortedWith(compareBy<Parca>({ -it.gorta }, { it.sira }))

    /** Satırın Arapça harf payı (harf olmayanlar sayılmaz). */
    fun arapPayi(metin: String): Double {
        var harf = 0
        var arap = 0
        metin.codePoints().forEach { c -> if (Character.isLetter(c)) { harf++; if (Yazi.arapHarfMi(c)) arap++ } }
        return if (harf == 0) 0.0 else arap.toDouble() / harf
    }
}
