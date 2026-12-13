package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.anlam.AnlamDizini

/** Hibrit sonuçta bir sayfanın nasıl bulunduğu (ARAMA.md 7: eşleşme türü görünür). */
enum class EslesmeTuru(val etiket: String) {
    LAFIZ("lafız"),
    ANLAM("anlam"),
    IKISI("lafız + anlam"),
}

/**
 * Hibrit arama (ARAMA.md 7, Görev 6.3c): lafız (FTS5, bm25 sırası) ve anlam (vektör, kosinüs sırası) listeleri
 * RRF ile birleşir: puan = Σ 1 / (k + sıra). Ham bm25 ve kosinüs puanları toplanmaz. Puan yalnız ilgidir, kaynağın
 * güvenilirliği değildir. Pasaj metni ve sayfa numarası her zaman veritabanındaki kitap metninden gelir.
 *
 * Her iki liste en çok [ADAY] sayfadır; sonuç belleğe sığar (bütün kütüphane taranmaz).
 */
class HibritArama(private val vt: Veritabani, private val anlam: AnlamDizini = AnlamDizini(vt)) {

    /**
     * [kitaplar]: eşleşmesi olan kitaplar, en iyi sonucu en üstte olandan başlayarak; sayı = sonuçtaki sayfa sayısı.
     * [bulgular]: kitap başına sayfalar, puan sırasıyla. [lafizEksik]: lafız dizini bitmemiş kitaplar.
     * [anlamDurumu]: anlam dizininin bu modeldeki durumu (null: model yok, yalnız lafız çalıştı).
     */
    data class Sonuc(
        val kitaplar: List<LafizArama.KitapSayisi>,
        val bulgular: Map<String, List<LafizArama.Bulgu>>,
        val lafizEksik: List<String>,
        val anlamDurumu: AnlamDizini.Durum?,
    )

    /**
     * Birleşik listedeki bir sayfa. [lafiz]/[anlam]: listelerdeki sırası (yoksa null). [anlamBas]/[anlamSon]: en yakın
     * anlam parçasının sayfa metnindeki aralığı. [benzerlik]: o parçanın kosinüs benzerliği.
     */
    class Aday(val sayfa: Long, val kitap: String) {
        var lafiz: Int? = null
            internal set
        var anlam: Int? = null
            internal set
        var anlamBas: Int = 0
            internal set
        var anlamSon: Int = 0
            internal set
        var benzerlik: Double? = null
            internal set
        var puan = 0.0
            internal set
    }

    /** Aday listesi ve anlam dizininin durumu (model yoksa null). */
    class Adaylar(val sirali: List<Aday>, val anlamDurumu: AnlamDizini.Durum?)

    /**
     * [sorguVektoru] ve [modelOzeti] null ise yalnız lafız listesi kullanılır (model hazır değil). [kitaplar] null:
     * arşivde olmayan bütün kitaplar.
     */
    fun ara(
        s: LafizSorgusu,
        sorguVektoru: FloatArray?,
        modelOzeti: String?,
        kitaplar: Collection<String>?,
        aday: Int = ADAY,
        k: Int = RRF_K,
        esik: Double = ESIK,
        pencere: Double = PENCERE,
    ): Sonuc {
        if (kitaplar != null && kitaplar.isEmpty()) return Sonuc(emptyList(), emptyMap(), emptyList(), null)
        val l = adaylar(s, sorguVektoru, modelOzeti, kitaplar, aday, k, esik, pencere)
        val arapca = HashMap<String, Boolean>()
        val bulgular = LinkedHashMap<String, MutableList<LafizArama.Bulgu>>()
        val lafiz = LafizArama(vt)
        for (a in l.sirali) {
            val b = bulgu(a, s, lafiz, arapca) ?: continue
            bulgular.getOrPut(a.kitap) { ArrayList() } += b
        }
        val kitapSirasi = bulgular.map { (kitap, l) -> LafizArama.KitapSayisi(kitap, l.size) }
        return Sonuc(kitapSirasi, bulgular, lafizEksik(kitaplar), l.anlamDurumu)
    }

    /** RRF ile birleşik aday listesi (Hibrit ve Nakil ortak). Pasaj üretmez. */
    fun adaylar(
        s: LafizSorgusu,
        sorguVektoru: FloatArray?,
        modelOzeti: String?,
        kitaplar: Collection<String>?,
        aday: Int = ADAY,
        k: Int = RRF_K,
        esik: Double = ESIK,
        pencere: Double = PENCERE,
    ): Adaylar {
        require(aday > 0 && k > 0)
        if (kitaplar != null && kitaplar.isEmpty()) return Adaylar(emptyList(), null)
        val adaylar = LinkedHashMap<Long, Aday>()
        lafizSirasi(s, kitaplar, aday).forEachIndexed { i, (sayfa, kitap) ->
            adaylar.getOrPut(sayfa) { Aday(sayfa, kitap) }.lafiz = i + 1
        }
        var anlamDurumu: AnlamDizini.Durum? = null
        if (sorguVektoru != null && modelOzeti != null) {
            anlamDurumu = anlam.durum(modelOzeti, sorguVektoru.size)
            // En yakın [aday] parça her zaman döner; alakasız kuyruk eşikle kesilir: benzerlik en az [esik] ve
            // en iyi sonuca [pencere] kadar yakın (ölçülüp ayarlanacak, K49).
            val ham = anlam.ara(sorguVektoru, modelOzeti, kitaplar, aday)
            val enIyi = ham.firstOrNull()?.let { 1.0 - it.uzaklik } ?: 0.0
            ham.filter { e -> (1.0 - e.uzaklik).let { it >= esik && it >= enIyi - pencere } }.forEachIndexed { i, e ->
                val a = adaylar.getOrPut(e.sayfaId) { Aday(e.sayfaId, e.kitap) }
                a.anlam = i + 1
                a.anlamBas = e.bas
                a.anlamSon = e.son
                a.benzerlik = 1.0 - e.uzaklik
            }
        }
        // Tam ifade: kullanıcı ifadenin aynen geçmesini istedi; lafız listesi daha ağır sayılır.
        val lafizAgirlik = if (s.kip == AramaNormu.Kip.TAM_IFADE) TAM_IFADE_AGIRLIGI else 1.0
        for (a in adaylar.values) {
            a.puan = (a.lafiz?.let { lafizAgirlik / (k + it) } ?: 0.0) + (a.anlam?.let { 1.0 / (k + it) } ?: 0.0)
        }
        // Katı Tam ifade (K51): ifadenin geçmediği sayfa gösterilmez; anlam yalnız sıralamaya katılır.
        if (s.kip == AramaNormu.Kip.TAM_IFADE) adaylar.values.removeAll { it.lafiz == null }
        // Eşit puanda kelimesi geçen önce (lafız + anlam, sonra lafız, sonra anlam).
        val sirali = adaylar.values.sortedWith(
            compareByDescending<Aday> { it.puan }
                .thenByDescending { (if (it.lafiz != null) 2 else 0) + (if (it.anlam != null) 1 else 0) }
                .thenBy { it.sayfa },
        )
        return Adaylar(sirali, anlamDurumu)
    }

    private fun bulgu(a: Aday, s: LafizSorgusu, lafiz: LafizArama, arapca: HashMap<String, Boolean>): LafizArama.Bulgu? {
        data class Ham(val sira: Int, val no: Int, val baslik: String?, val bloklar: String)
        val h = vt.tek("SELECT idx, no, title, blocks FROM page WHERE id=?", a.sayfa) {
            Ham(it.int(0), it.int(1), it.metin(2), it.metin(3) ?: "[]")
        } ?: return null
        val ar = arapca.getOrPut(a.kitap) { vt.tek("SELECT lang FROM book WHERE id=?", a.kitap) { it.metin(0) } == "ar" }
        val metin = SayfaMetni.cikar(h.bloklar)
        val tur = when {
            a.lafiz != null && a.anlam != null -> EslesmeTuru.IKISI
            a.lafiz != null -> EslesmeTuru.LAFIZ
            else -> EslesmeTuru.ANLAM
        }
        val pasaj = if (a.lafiz != null) Pasaj.olustur(metin, s, ar) else Pasaj.kesit(metin, a.anlamBas, ar)
        return LafizArama.Bulgu(a.kitap, h.sira, h.no, h.baslik ?: lafiz.bolum(a.kitap, h.no), pasaj, tur, a.benzerlik)
    }

    /** Lafız sırası: MATCH varsa bm25 (FTS5 `rank`), yalnız iki harfli terimlerde sayfa sırası. */
    private fun lafizSirasi(s: LafizSorgusu, kitaplar: Collection<String>?, adet: Int): List<Pair<Long, String>> {
        val (kosul, degerler) = LafizArama.kosul(s)
        val (kapsam, kapsamDeger) = LafizArama.kapsam(kitaplar)
        val sira = if (s.terimler.any { it.length >= 3 }) "f.rank, p.id" else "p.id"
        return vt.sorgu(
            "SELECT p.id, p.book_id FROM page_fts f JOIN page p ON p.id=f.rowid WHERE $kosul$kapsam ORDER BY $sira LIMIT ?",
            *(degerler + kapsamDeger + listOf(adet)).toTypedArray(),
        ) { it.long(0) to (it.metin(1) ?: "") }
    }

    internal fun lafizEksik(kitaplar: Collection<String>?): List<String> = vt.sorgu(
        """SELECT b.id FROM book b LEFT JOIN search_index s ON s.book_id=b.id
           WHERE NOT coalesce(s.done=1 AND s.text_revision=b.text_revision AND s.norm_version=?, 0)
             AND EXISTS(SELECT 1 FROM page p WHERE p.book_id=b.id AND p.searchable=1)
             AND b.archived_at IS NULL
             ${if (kitaplar == null) "" else "AND b.id IN (${kitaplar.joinToString(",") { "?" }})"}
           ORDER BY b.added_at, b.rowid""",
        AramaNormu.SURUM, *(kitaplar?.toTypedArray() ?: emptyArray()),
    ) { it.metin(0) ?: "" }

    companion object {
        /** Her listeden en çok bu kadar sayfa (ARAMA.md 7: yeniden sıralayıcı ileride ilk 30–100 adayda). */
        const val ADAY = 100
        /** Anlam eşleşmesi için en az kosinüs benzerliği. */
        const val ESIK = 0.35
        /** Anlam eşleşmesi en iyi anlam sonucundan en çok bu kadar düşük benzerlikte olabilir. */
        const val PENCERE = 0.10
        /** Tam ifade kipinde lafız sırasının RRF ağırlığı (anlam 1). */
        const val TAM_IFADE_AGIRLIGI = 2.0
        /** RRF başlangıç değeri (ARAMA.md 7). */
        const val RRF_K = 60
    }
}
