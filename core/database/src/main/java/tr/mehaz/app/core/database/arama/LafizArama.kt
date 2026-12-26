package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.KitapSayilari

/**
 * Lafız sorgusu (ARAMA.md 4): kullanıcının yazdığı metin normalize edilir.
 * - Tam ifade: normalize ifade bir bütün olarak (kelime içinde de) geçmeli.
 * - Tüm kelimeler: her kelime aynı sayfada, sırası önemsiz.
 */
class LafizSorgusu private constructor(val ham: String, val kip: AramaNormu.Kip, val ifade: String) {
    /** Aranan terimler: tam ifadede tek terim, tüm kelimelerde tekrarsız kelimeler. Okuyucu boyamada da bunları kullanır. */
    val terimler: List<String> =
        if (kip == AramaNormu.Kip.TAM_IFADE) {
            listOf(ifade)
        } else {
            val k = ifade.split(' ').filter { it.isNotEmpty() }.distinct()
            // Tek harfli kelime neredeyse her sayfada geçer ve bütün dizini taratır; başka kelime varsa atılır.
            k.filter { it.length >= 2 }.ifEmpty { k }
        }

    companion object {
        const val EN_AZ_HARF = 2
        const val EN_COK_HARF = 200
        const val EN_COK_KELIME = 20

        /**
         * Türkçe soru eki ("mi, mı, mu, mü" ve çekimleri) ayrı kelime olarak yazılır ve aranacak bir şey taşımaz;
         * kelime içinde de geçtiği için ("yirmi", "vermiş") alakasız sayfaları eşleştirir. Tüm kelimelerde her yerde,
         * tam ifadede yalnız sondan atılır (ortadaki ek ifadenin parçasıdır). Sorgu yalnız eklerden oluşuyorsa aynen kalır.
         */
        val SORU_EKLERI: Set<String> = run {
            val l = HashSet<String>()
            for (u in listOf('i', 'ı', 'u', 'ü')) {
                val a = if (u == 'i' || u == 'ü') 'e' else 'a'
                listOf(
                    "m$u", "m${u}d${u}r", "m${u}s${u}n", "m${u}y${u}m", "m${u}y${u}z", "m${u}s${u}n${u}z",
                    "m${u}yd${u}", "m${u}ym${u}ş", "m${u}ys$a", "m${u}d${u}rl${a}r",
                ).forEach { l += AramaNormu.normallestir(it) }
            }
            l
        }

        /** "müdür", "müdürler" normalde soru ekiyle aynı yazılır; sorgu ortasında isim sayılır (denetim 1.10.0). */
        private val ISIM_OLABILIR = setOf(AramaNormu.normallestir("müdür"), AramaNormu.normallestir("müdürler"))

        internal fun soruEkleriniAt(n: String, kip: AramaNormu.Kip): String {
            val k = n.split(' ').filter { it.isNotEmpty() }
            if (k.all { it in SORU_EKLERI }) return n
            return if (kip == AramaNormu.Kip.TUM_KELIMELER) {
                // "müdür" de normalde "mudur" olur: bu biçimler yalnız sonda soru eki sayılır.
                k.dropLastWhile { it in SORU_EKLERI }.filter { it !in SORU_EKLERI || it in ISIM_OLABILIR }.joinToString(" ")
            } else {
                k.dropLastWhile { it in SORU_EKLERI }.joinToString(" ")
            }
        }

        /** Normalize sorgu en az 2 harf değilse null (referans: "En az 2 harf yazın"). Uzun sorgu kısaltılır. */
        fun olustur(metin: String, kip: AramaNormu.Kip): LafizSorgusu? {
            var n = AramaNormu.normallestir(metin.take(EN_COK_HARF * 2)).take(EN_COK_HARF).trimEnd()
            n = soruEkleriniAt(n, kip)
            if (kip == AramaNormu.Kip.TUM_KELIMELER) n = n.split(' ').distinct().take(EN_COK_KELIME).joinToString(" ")
            if (n.length < EN_AZ_HARF) return null
            return LafizSorgusu(metin, kip, n)
        }
    }
}

/**
 * Katı Tam ifade (K51): normalize metinde [k]'de başlayan [uz] uzunluklu geçiş kelime sınırında mı (önünde ve
 * arkasında boşluk ya da metnin başı/sonu). Tüm kelimeler kipinde her geçiş sayılır.
 */
internal fun sinirda(kip: AramaNormu.Kip, nm: CharSequence, k: Int, uz: Int): Boolean =
    kip != AramaNormu.Kip.TAM_IFADE ||
        ((k == 0 || nm[k - 1] == ' ') && (k + uz >= nm.length || nm[k + uz] == ' '))

/**
 * Lafız araması (ARAMA.md 4–5) `page_fts` dizininde. Sonuçlar kitap kitap sayılır; pasajlar sayfa sırasıyla,
 * istenen kadar (imleçle: son gösterilen sayfanın sırasından sonrası) okunur; bütün sonuç belleğe alınmaz.
 * Pasaj metni ve sayfa numarası her zaman veritabanındaki kitap metninden gelir.
 */
class LafizArama(private val vt: Veritabani) {

    /** Bir kitapta eşleşen sayfa sayısı (kesin). */
    data class KitapSayisi(val kitap: String, val sayfa: Int)

    /**
     * [kitaplar]: eşleşmesi olan kitaplar, çoktan aza. [eksikKitaplar]: kapsamda olup arama dizini henüz bitmemiş
     * kitaplar; boş değilse sonuç kısmîdir ve "sonuç yok" denmemelidir. [suruyor]: sayım bitmedi.
     */
    data class Ozet(val kitaplar: List<KitapSayisi>, val eksikKitaplar: List<String>, val suruyor: Boolean = false) {
        val toplamSayfa: Int get() = kitaplar.sumOf { it.sayfa }
        val kismi: Boolean get() = eksikKitaplar.isNotEmpty()
    }

    /**
     * Bir sonuç: kitabın [sira]. sayfası (0'dan), gerçek sayfa numarası [sayfaNo], bölüm başlığı ve pasaj.
     */
    data class Bulgu(
        val kitap: String,
        val sira: Int,
        val sayfaNo: Int,
        val bolum: String?,
        val pasaj: Pasaj,
        /** Sayfa OCR ile okundu (K75): 1 kontrol edilmedi, 2 kontrol edildi, 0 dijital metin. */
        val ocr: Int = 0,
    )

    /**
     * [kitaplar] null ise bütün kitaplar (arşivdekiler hariç). Eşleşen sayfalar dizinden sırayla geçer, bellekte yalnız kitap
     * başına sayı durur (K97). Uzun sürerse [ara] o ana kadarki sayılarla çağrılır ([Ozet.suruyor]); [devamMi] false olunca bırakılır.
     */
    fun ozet(s: LafizSorgusu, kitaplar: Collection<String>?, devamMi: () -> Boolean = { true }, ara: ((Ozet) -> Unit)? = null): Ozet {
        if (kitaplar != null && kitaplar.isEmpty()) return Ozet(emptyList(), emptyList())
        val eksik = eksikKitaplar(vt, kitaplar)
        val sayilar = LinkedHashMap<String, IntArray>()
        fun ozetle(suruyor: Boolean) = Ozet(
            sayilar.map { (k, n) -> KitapSayisi(k, n[0]) }.sortedWith(compareByDescending<KitapSayisi> { it.sayfa }.thenBy { it.kitap }), eksik, suruyor,
        )
        val araliklar = KitapSayilari.araliklar(vt, kitaplar)
        if (araliklar == null) {
            val (kapsam, degerler) = kapsam(kitaplar)
            vt.gez("SELECT p.book_id FROM page_fts f JOIN page p ON p.id=f.rowid WHERE page_fts MATCH ?$kapsam", kosul(s), *degerler.toTypedArray()) {
                sayilar.getOrPut(it.metin(0)!!) { IntArray(1) }[0]++
                true
            }
            return ozetle(false)
        }
        if (araliklar.isEmpty()) return ozetle(false)
        var n = 0
        var bekle = ILK_ARA
        var son = System.nanoTime()
        fun tara(l: List<KitapSayilari.Aralik>) {
            var i = 0
            var sayac: IntArray? = null
            vt.gez("SELECT rowid FROM page_fts WHERE page_fts MATCH ? AND rowid BETWEEN ? AND ?", kosul(s), l.first().ilk, l.last().son) { r ->
                val id = r.long(0)
                while (i < l.size && l[i].son < id) { i++; sayac = null }
                if (i < l.size && l[i].ilk <= id) (sayac ?: sayilar.getOrPut(l[i].kitap) { IntArray(1) }.also { sayac = it })[0]++
                if (++n and 4095 == 0) {
                    if (!devamMi()) return@gez false
                    val simdi = System.nanoTime()
                    if (ara != null && simdi - son > bekle) { ara(ozetle(true)); son = simdi; bekle *= 2 }
                }
                i < l.size
            }
        }
        // Az kitapta yalnız onların aralığına bakılır; çoksa dizin bir kez baştan sona geçilir.
        if (kitaplar != null && araliklar.size <= TEK_TEK) araliklar.forEach { tara(listOf(it)) } else tara(araliklar)
        return ozetle(false)
    }

    /**
     * [kitap] içindeki eşleşmeler, sayfa sırasıyla, sırası [sonraki]'nden büyük olanlardan [adet] tane
     * (ilk çağrıda `sonraki = -1`). Devamı için son bulgunun [Bulgu.sira]'sı verilir.
     */
    fun bulgular(s: LafizSorgusu, kitap: String, sonraki: Int, adet: Int): List<Bulgu> {
        require(adet > 0)
        data class Ham(val sira: Int, val no: Int, val baslik: String?, val bloklar: String, val ocr: Int)
        val (ilk, son, dil) = vt.tek(
            "SELECT ${KitapSayilari.sutun("first_id")},${KitapSayilari.sutun("last_id")},b.lang FROM book b LEFT JOIN book_stat bs ON bs.book_id=b.id WHERE b.id=?", kitap,
        ) { if (it.bosMu(0)) null else Triple(it.long(0), it.long(1), it.metin(2)) } ?: return emptyList()
        val sayfalar = vt.sorgu(
            "SELECT p.id FROM page_fts f JOIN page p ON p.id=f.rowid WHERE page_fts MATCH ? AND f.rowid BETWEEN ? AND ? AND p.book_id=? AND p.idx>? ORDER BY p.idx LIMIT ?",
            kosul(s), ilk, son, kitap, sonraki, adet,
        ) { it.long(0) }
        val hamlar = sayfalar.mapNotNull { id ->
            vt.tek("SELECT idx, no, title, blocks, ocr FROM page WHERE id=?", id) { Ham(it.int(0), it.int(1), it.metin(2), it.metin(3) ?: "[]", it.int(4)) }
        }
        return hamlar.map { h ->
            Bulgu(
                kitap = kitap,
                sira = h.sira,
                sayfaNo = h.no,
                bolum = h.baslik ?: bolum(kitap, h.no),
                pasaj = Pasaj.olustur(SayfaMetni.cikar(h.bloklar), s, dil == "ar"),
                ocr = h.ocr,
            )
        }
    }

    /** Sayfanın içinde bulunduğu son İçindekiler başlığı (kullanıcının ekledikleri dahil). */
    internal fun bolum(kitap: String, no: Int): String? = vt.tek(
        "SELECT ${tr.mehaz.app.core.database.kitap.KullaniciBasliklari.bolumSql("?1", "?2")}",
        kitap, no,
    ) { it.metin(0) }

    companion object {
        /** İlk ara sonuç bu kadar sürede (ns); sonrakiler iki kat aralıkla. */
        private const val ILK_ARA = 1_200_000_000L
        private const val TEK_TEK = 40

        /**
         * `page_fts MATCH` ifadesi (FTS5 trigram, alt dizi). Dizindeki metnin başında ve sonunda boşluk vardır; bu yüzden kelime
         * sınırı da dizinde aranır (K97): Tam ifade (K51) boşlukla çevrilir, iki harfli kelime bir kelimenin başında ya da sonunda
         * geçmelidir. Normalize metinde yalnız harf, rakam ve tek boşluk vardır; tırnak olamaz.
         */
        internal fun kosul(s: LafizSorgusu): String {
            if (s.kip == AramaNormu.Kip.TAM_IFADE) return "\" ${s.ifade} \""
            return s.terimler.joinToString(" AND ") { t ->
                when (t.length) {
                    1 -> "\" $t \""
                    2 -> "(\" $t\" OR \"$t \")"
                    else -> "\"$t\""
                }
            }
        }

        /** Dizini henüz bitmemiş, aranır sayfası olan kitaplar (arşivdekiler hariç). */
        internal fun eksikKitaplar(vt: Veritabani, kitaplar: Collection<String>?): List<String> {
            val secili = kitaplar?.toHashSet()
            return vt.sorgu(
                """SELECT b.id FROM book b LEFT JOIN search_index s ON s.book_id=b.id
                   WHERE NOT coalesce(s.done=1 AND s.text_revision=b.text_revision AND s.norm_version=?, 0) AND b.archived_at IS NULL
                     AND EXISTS(SELECT 1 FROM page p WHERE p.book_id=b.id AND p.searchable=1) ORDER BY b.added_at, b.rowid""",
                AramaNormu.SURUM,
            ) { it.metin(0) ?: "" }.filter { secili == null || it in secili }
        }

        /** Arşivdeki kitaplar (Görev 4.5) hiçbir kapsamda aranmaz. */
        internal fun kapsam(kitaplar: Collection<String>?): Pair<String, List<Any>> {
            val arsivsiz = " AND p.book_id IN (SELECT id FROM book WHERE archived_at IS NULL)"
            return if (kitaplar == null) arsivsiz to emptyList()
            else "$arsivsiz AND p.book_id IN (${kitaplar.joinToString(",") { "?" }})" to kitaplar.toList()
        }
    }
}

/**
 * Sonuç pasajı (ARAMA.md 5): sayfa metninden ilk eşleşmenin çevresi, 2–4 satırlık kesit. [vurgular] metin
 * içindeki eşleşmelerdir (başlangıç dahil, bitiş hariç). [gecis] sayfadaki eşleşme sayısı (en çok [EN_COK_GECIS]).
 * Eşleşme metinde bulunamazsa (olmamalı) sayfanın başı vurgusuz gösterilir.
 */
data class Pasaj(
    val metin: String,
    val vurgular: List<IntRange>,
    val basKesik: Boolean,
    val sonKesik: Boolean,
    val gecis: Int,
) {
    companion object {
        const val EN_COK_GECIS = 30
        private const val EN_COK_VURGU = 6

        fun olustur(sayfaMetni: String, s: LafizSorgusu, arapca: Boolean): Pasaj {
            // Kalın yazı imleri (\u0001 \u0002) gösterilmez; normalizasyonda zaten silinir.
            val metin = sayfaMetni.replace("\u0001", "").replace("\u0002", "")
            val e = AramaNormu.esle(metin)
            val bulunan = ArrayList<IntRange>() // normalize metinde
            // Sayfadaki geçiş: tam ifadede ifadenin, tüm kelimelerde en az geçen kelimenin sayısı.
            var gecis = Int.MAX_VALUE
            for (t in s.terimler) {
                var k = e.metin.indexOf(t)
                var n = 0
                while (k >= 0 && n < EN_COK_GECIS) {
                    // Katı Tam ifade: kelime içindeki geçiş boyanmaz ve sayılmaz (K51).
                    if (sinirda(s.kip, e.metin, k, t.length)) {
                        bulunan += k until k + t.length
                        n++
                        k = e.metin.indexOf(t, k + t.length)
                    } else {
                        k = e.metin.indexOf(t, k + 1)
                    }
                }
                gecis = minOf(gecis, n)
            }
            val sirali = bulunan.sortedBy { it.first }
            val once = if (arapca) 55 else 75
            val sonra = if (arapca) 70 else 90
            if (sirali.isEmpty()) {
                val z = kelimeSonu(metin, minOf(metin.length, once + sonra))
                return Pasaj(metin.substring(0, z).trim(), emptyList(), false, z < metin.length, 0)
            }
            val ilk = sirali.first()
            val oa = e.bas[ilk.first]
            val oz = e.son[ilk.last]
            val a = kelimeBasi(metin, maxOf(0, oa - once), oa)
            val z = kelimeSonu(metin, minOf(metin.length, oz + sonra)).coerceAtLeast(oz)
            val vurgular = sirali.asSequence()
                .map { e.bas[it.first] until e.son[it.last] }
                .filter { it.first >= a && it.last < z }
                .take(EN_COK_VURGU)
                .map { (it.first - a)..(it.last - a) }
                .toList()
            return Pasaj(metin.substring(a, z), vurgular, a > 0, z < metin.length, gecis)
        }

        /**
         * Anlam eşleşmesinin pasajı (Görev 6.3c): sayfa metninde parçanın başından itibaren 2–4 satır, boyasız
         * (anlam eşleşmesinde boyanacak kelime yoktur). [bas]: parçanın sayfa metnindeki başlangıcı.
         */
        fun kesit(sayfaMetni: String, bas: Int, arapca: Boolean): Pasaj {
            val metin = sayfaMetni.replace("\u0001", "").replace("\u0002", "")
            // Kalın yazı imleri silinince konum kayar: başlangıçtan önceki imler düşülür.
            val b = bas.coerceIn(0, sayfaMetni.length)
            val a = (b - sayfaMetni.substring(0, b).count { it == '\u0001' || it == '\u0002' }).coerceIn(0, metin.length)
            val z = kelimeSonu(metin, minOf(metin.length, a + if (arapca) 125 else 165)).coerceAtLeast(a)
            return Pasaj(metin.substring(a, z).trim(), emptyList(), a > 0, z < metin.length, 0)
        }

        /** [aday]'dan ileri, ilk kelime başına (en çok [sinir]'e kadar; bulunamazsa [aday]). */
        private fun kelimeBasi(t: String, aday: Int, sinir: Int): Int {
            if (aday == 0) return 0
            var i = aday
            while (i < sinir && !t[i - 1].isWhitespace()) i++
            return if (i < sinir) i else aday
        }

        /** [aday]'dan geri, kelime sonuna (çok kısalırsa [aday]). */
        private fun kelimeSonu(t: String, aday: Int): Int {
            if (aday >= t.length) return t.length
            var i = aday
            while (i > aday - 20 && i > 0 && !t[i].isWhitespace()) i--
            return if (i > aday - 20 && i > 0) i else aday
        }
    }
}
