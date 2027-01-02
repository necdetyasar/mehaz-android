package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.KitapSayilari
import java.util.PriorityQueue

/**
 * Sor'un araması (4.1.0, K101): sorunun kendisi ve yapay zekânın yazdığı arama ifadeleri (Türkçe ve Arapça), kök dizininde (`page_word`)
 * ve hazırlık sorularında (`ask_page`, `ask_one`) ayrı ayrı aranır (BM25); listeler sıralarına göre birleşir (RRF). Arama bütünüyle
 * telefondadır; hazırlığı bitmemiş kitap da hemen aranır.
 */
class SorArama(private val vt: Veritabani) {
    /** [ad]: kitabın adı ve müellifi. [metin]: sayfanın aranan metni, kalın yazı imleri olmadan. */
    class Yer(val sayfaId: Long, val kitap: String, val ad: String, val sira: Int, val sayfaNo: Int, val bolum: String?, val ocr: Int, val metin: String) {
        val esli: AramaNormu.Esli by lazy { AramaNormu.esle(metin) }

        /** [aralik] verilirse oranın, yoksa [kokler]'in en sık geçtiği yerin görünen parçası. */
        fun bulgu(kokler: Set<String>, aralik: IntRange? = null): LafizArama.Bulgu {
            val harf = if (Kelimeler.dil(metin) == "ar") 230 else 300
            val p = if (aralik == null) SorKesiti.sec(metin, kokler, harf) else SorKesiti.cevre(metin, aralik, harf)
            val v = if (aralik == null) SorKesiti.gecisler(metin, kokler).filter { it.first >= p.first && it.last <= p.last }.take(EN_COK_VURGU)
            else listOf(maxOf(aralik.first, p.first)..minOf(aralik.last, p.last))
            val pasaj = Pasaj(metin.substring(p.first, p.last + 1), v.map { it.first - p.first..it.last - p.first }, p.first > 0, p.last + 1 < metin.length, 0)
            return LafizArama.Bulgu(kitap, sira, sayfaNo, bolum, pasaj, ocr)
        }
    }

    /** En uygun [adet] sayfa. [kitaplar] null ise bütün kütüphane; arşiv aranmaz. Aynı metnin başka kitaptaki kopyası atlanır. */
    fun ara(soru: String, ifadeler: List<String>, kitaplar: Collection<String>?, adet: Int, iptalMi: () -> Boolean = { false }): List<Yer> {
        val kapsam = if (kitaplar == null) null else Kapsam(kitaplar, KitapSayilari.araliklar(vt, kitaplar)?.let(::birlestir))
        if (kapsam != null && (kapsam.kitaplar.isEmpty() || kapsam.araliklar?.isEmpty() == true)) return emptyList()
        val sorular = (listOf(soru to if (ifadeler.isEmpty()) 1.0 else SORU_AGIRLIGI) + ifadeler.map { it to 1.0 })
            .map { (m, a) -> Kelimeler.kokler(m).take(EN_COK_KOK) to a }.filter { it.first.isNotEmpty() }.distinctBy { it.first }
        val ham = HashMap<Long, Double>()
        val soran = HashMap<Long, Double>()
        val hazirlik = vt.tek("SELECT 1 FROM page_ask LIMIT 1") { 1 } != null
        for ((kokler, agirlik) in sorular) {
            if (iptalMi()) return emptyList()
            fun ekle(h: HashMap<Long, Double>, l: List<Long>, a: Double) = l.forEachIndexed { i, id -> h.merge(id, a * agirlik / (RRF + i), Double::plus) }
            ekle(ham, sayfalar(Dizin.METIN, kokler, kapsam), 0.7)
            if (hazirlik) {
                ekle(soran, sayfalar(Dizin.SORULAR, kokler, kapsam), 0.7)
                ekle(soran, sayfalar(Dizin.TEK_SORU, kokler, kapsam), 1.0)
            }
        }
        fun sirala(h: Map<Long, Double>) = h.entries.sortedWith(compareByDescending<Map.Entry<Long, Double>> { it.value }.thenBy { it.key }).map { it.key }
        val metinden = sirala(ham)
        val hepsi = if (soran.isEmpty()) metinden else sirala(HashMap(ham).also { t -> soran.forEach { (k, v) -> t.merge(k, v, Double::plus) } })
        // Hazırlığı bitmemiş kitaplar geride kalmasın: yerlerin dörtte biri yalnız metne bakan sıradan gelir.
        val sira = (hepsi.take(adet * 3 / 4) + metinden.take(adet / 2) + hepsi).distinct()
        val l = ArrayList<Yer>()
        val izler = ArrayList<Pair<String, Set<String>>>()
        for (id in sira) {
            if (l.size == adet || iptalMi()) break
            val y = oku(id) ?: continue
            val iz = iz(y.metin)
            if (izler.any { (k, i) -> k != y.kitap && ayni(i, iz) }) continue
            izler += y.kitap to iz
            l += y
        }
        return l
    }

    private fun oku(id: Long): Yer? = vt.tek(
        "SELECT p.book_id, p.idx, p.no, p.title, p.blocks, p.ocr, b.title, b.author FROM page p JOIN book b ON b.id=p.book_id WHERE p.id=? AND b.archived_at IS NULL AND p.searchable=1", id,
    ) { r ->
        val metin = SayfaMetni.duz(r.metin(4) ?: "[]")
        Yer(id, r.metin(0)!!, listOfNotNull(r.metin(6), r.metin(7)).filter { it.isNotBlank() }.joinToString(" · "), r.int(1), r.int(2), r.metin(3), r.int(5), metin)
    }?.let { y -> if (y.bolum != null) y else Yer(y.sayfaId, y.kitap, y.ad, y.sira, y.sayfaNo, LafizArama(vt).bolum(y.kitap, y.sayfaNo), y.ocr, y.metin) }

    /** Dizinde bir sayfanın [kat] satırı vardır: satır numarası / kat = page.id. */
    private enum class Dizin(val tablo: String, val kat: Int, val puan: String) {
        METIN("page_word", 1, "bm25(page_word, 1.0, 1.0)"),
        SORULAR("ask_page", 1, "bm25(ask_page)"),
        TEK_SORU("ask_one", 32, "bm25(ask_one)"),
    }

    /** Seçili kitapların `page.id` aralıkları, sırayla; null: aralıklar çakışıyor (olmamalı), kitaba tek tek bakılır. */
    private class Kapsam(val kitaplar: Collection<String>, val araliklar: List<LongRange>?) {
        val genislik = araliklar?.sumOf { it.last - it.first + 1 }
    }

    /** Ardışık kitaplar tek aralık olur. */
    private fun birlestir(l: List<KitapSayilari.Aralik>): List<LongRange> = ArrayList<LongRange>().also { c ->
        for (a in l) if (c.isNotEmpty() && c.last().last + 1 == a.ilk) c[c.lastIndex] = c.last().first..a.son else c += a.ilk..a.son
    }

    private fun sayfalar(d: Dizin, kokler: List<String>, kapsam: Kapsam?): List<Long> {
        val k = seyrekler(d, kokler, kapsam).ifEmpty { return emptyList() }
        val sorgu = k.joinToString(" OR ") { "\"$it\"" }
        val sec = "SELECT f.rowid,${d.puan} FROM ${d.tablo} f WHERE ${d.tablo} MATCH ?"
        // Kapsam yokken eşleşen her sayfa için kitaba bakılmaz (milyonlarca olabilir); arşiv sonradan süzülür.
        if (kapsam == null) return vt.sorgu("$sec ORDER BY 2 LIMIT $LISTE", sorgu) { it.long(0) / d.kat }.distinct()
        val l = kapsam.araliklar ?: return vt.sorgu(
            "$sec AND f.rowid/${d.kat} IN (SELECT id FROM page WHERE book_id IN (SELECT value FROM json_each(?))) ORDER BY 2 LIMIT $LISTE", sorgu, MiniJson.yaz(kapsam.kitaplar.toList()),
        ) { it.long(0) / d.kat }.distinct()
        // En iyi LISTE satır; en kötüsü başta durur (bm25 küçüldükçe iyidir).
        val eniyi = PriorityQueue<Pair<Long, Double>>(compareByDescending<Pair<Long, Double>> { it.second }.thenByDescending { it.first })
        fun tara(parca: List<LongRange>) {
            var i = 0
            vt.gez("$sec AND f.rowid BETWEEN ? AND ?", sorgu, parca.first().first * d.kat, parca.last().last * d.kat + d.kat - 1) { r ->
                val satir = r.long(0)
                val id = satir / d.kat
                while (i < parca.size && parca[i].last < id) i++
                if (i < parca.size && id >= parca[i].first) {
                    val puan = r.double(1)
                    if (eniyi.size < LISTE || puan < eniyi.peek()!!.second) { eniyi += satir to puan; if (eniyi.size > LISTE) eniyi.poll() }
                }
                i < parca.size
            }
        }
        // Az aralıkta yalnız onlara bakılır; çoksa dizin bir kez baştan sona geçilir.
        if (l.size <= TEK_TEK) l.forEach { tara(listOf(it)) } else tara(l)
        return eniyi.sortedWith(compareBy<Pair<Long, Double>> { it.second }.thenBy { it.first }).map { it.first / d.kat }.distinct()
    }

    private val sayilar = HashMap<Pair<Dizin, String>, Long>()
    private val sonSayfa by lazy { vt.tek("SELECT max(id) FROM page") { it.long(0) } ?: 0 }

    /**
     * Milyonlarca sayfada sık kelimenin puanı neredeyse sıfırdır ama bütün geçişleri okunur; bu yüzden en seyrek kökler alınır,
     * toplam geçiş [EN_COK_GECIS]'i aşınca durulur (K97). Sıklık, ilk [ORNEK] geçişin yayıldığı yerden kestirilir.
     */
    private fun seyrekler(d: Dizin, kokler: List<String>, kapsam: Kapsam?): List<String> {
        if (sonSayfa < KUCUK || (kapsam?.genislik ?: Long.MAX_VALUE) < KUCUK) return kokler
        val son = sonSayfa * d.kat
        fun sayi(k: String) = sayilar.getOrPut(d to k) {
            var n = 0L
            var yer = 0L
            vt.gez("SELECT rowid FROM ${d.tablo} WHERE ${d.tablo} MATCH ? LIMIT $ORNEK", "\"$k\"") { yer = it.long(0); n++; true }
            if (n < ORNEK) n else maxOf(n, n * son / maxOf(1, yer))
        }
        var toplam = 0L
        return kokler.filter { sayi(it) > 0 }.sortedBy(::sayi).filterIndexed { i, k ->
            toplam += sayi(k)
            i == 0 || toplam <= EN_COK_GECIS
        }
    }

    private companion object {
        const val RRF = 16.0
        const val SORU_AGIRLIGI = 0.7
        const val LISTE = 60
        const val EN_COK_KOK = 24
        const val EN_COK_VURGU = 6
        const val TEK_TEK = 40
        const val KUCUK = 50_000L
        const val ORNEK = 5000L
        const val EN_COK_GECIS = 200_000L

        fun iz(metin: String): Set<String> =
            AramaNormu.normallestir(metin.take(2000)).split(' ').filter { it.isNotEmpty() }.zipWithNext { a, b -> "$a $b" }.toSet()

        /** Kısa olanın kelime ikililerinin çoğu ötekinde de var. */
        fun ayni(a: Set<String>, b: Set<String>): Boolean {
            val (k, u) = if (a.size <= b.size) a to b else b to a
            return k.size >= 6 && k.count { it in u } * 10 >= k.size * 8
        }
    }
}

/** Uzun sayfadan bir parça seçer; metin değişmez, yalnız aralık döner (son dahil). */
object SorKesiti {
    private val KELIME = Regex("[\\p{L}\\p{N}\\p{M}ـ'’‘]+")

    fun gecisler(metin: String, kokler: Set<String>): List<IntRange> = KELIME.findAll(metin).filter { m ->
        AramaNormu.normallestir(m.value).split(' ').any { it.length >= 2 && KabaKok.kok(it) in kokler }
    }.map { it.range }.toList()

    /** En çok [harf] harflik, içinde en çok farklı kök geçen pencere; hiçbiri geçmiyorsa sayfanın başı. */
    fun sec(metin: String, kokler: Set<String>, harf: Int): IntRange {
        if (metin.length <= harf) return 0 until metin.length
        val l = gecisler(metin, kokler).map { it to AramaNormu.normallestir(metin.substring(it)).split(' ').filter { k -> k.length >= 2 }.map(KabaKok::kok).first { k -> k in kokler } }
        if (l.isEmpty()) return cevre(metin, 0..0, harf)
        val sayi = HashMap<String, Int>()
        var bas = 0
        var enIyi = -1
        var secili = l[0].first
        for ((i, x) in l.withIndex()) {
            sayi.merge(x.second, 1, Int::plus)
            while (x.first.last - l[bas].first.first >= harf * 4 / 5) {
                if (sayi.merge(l[bas].second, -1, Int::plus) == 0) sayi.remove(l[bas].second)
                bas++
            }
            val puan = sayi.size * 100 + minOf(99, i - bas + 1)
            if (puan > enIyi) { enIyi = puan; secili = l[bas].first.first..x.first.last }
        }
        return cevre(metin, secili, harf)
    }

    /** [yer]'i ortaya alan, kelime sınırında başlayıp biten en çok [harf] harflik aralık. */
    fun cevre(metin: String, yer: IntRange, harf: Int): IntRange {
        if (metin.isEmpty()) return IntRange.EMPTY
        val pay = maxOf(0, harf - (yer.last - yer.first + 1)) / 2
        var a = maxOf(0, minOf(yer.first - pay, metin.length - harf))
        var z = minOf(metin.length, a + harf)
        if (a > 0) while (a < yer.first && !metin[a - 1].isWhitespace()) a++
        if (z < metin.length) { val s = z; while (z > a + 1 && z > s - 25 && !metin[z].isWhitespace()) z-- }
        return a until z
    }
}
