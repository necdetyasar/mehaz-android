package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.Veritabani

/**
 * Defterim'in verisi (EKRANLAR.md "Defterim"): okuyucuda eklenen yer imi, vurgu ve notlar ile Araştır'dan
 * kaydedilen pasajlar `library.db`'den. Not, vurgunun `note` alanıdır; notu silmek vurguyu silmez. Kitap
 * kütüphaneden kalkmışsa kayıt yine gösterilir (kitap adı boş gelir). Kitap var ama kaydın sayfası yoksa veya
 * kitabın metni kayıttan sonra değiştiyse kayıt "konum belirsiz" sayılır; kayıt yine korunur.
 */
class Defter(private val vt: Veritabani) {

    enum class Tur(internal val etiketTuru: String) { YER_IMI("bookmark"), VURGU("highlight"), PASAJ("passage") }

    data class Kayit(
        val tur: Tur,
        val id: String,
        val kitapId: String,
        /** Kitap kütüphanede yoksa null. */
        val kitapAdi: String?,
        val muellif: String?,
        val dal: String?,
        val sayfa: Int,
        /** Yer iminde sayfanın bulunduğu bölüm; vurguda boş. */
        val bolum: String?,
        /** Vurguda 1 sarı, 2 yeşil, 3 pembe; yer iminde 0. */
        val renk: Int,
        val alinti: String,
        val not: String,
        val zaman: Long,
        /** Kitap var ama sayfa yok ya da metin sürümü değişti: kayıt korunur, yeri kesin değildir. */
        val konumBelirsiz: Boolean = false,
        /** Pasajda alıntının boyalı yerleri (son dahil). */
        val isaretler: List<IntRange> = emptyList(),
        /** Pasajı bulan normalize arama terimleri (okuyucuda boyanır). */
        val terimler: List<String> = emptyList(),
        /** Kaydın sayfası OCR ile okunmuş ve henüz kontrol edilmemiş: "OCR – kontrol edilmedi" gösterilir. */
        val ocrKontrolsuz: Boolean = false,
        /** Kullanıcının verdiği etiketler (v18), veriliş sırasıyla. */
        val etiketler: List<String> = emptyList(),
    )

    /** Kaydedilecek pasaj ([pasajlariKaydet]). */
    data class YeniPasaj(val kitapId: String, val sayfa: Int, val alinti: String, val isaretler: List<IntRange>, val terimler: List<String>)

    fun yerImleri(): List<Kayit> = vt.sorgu(
        """SELECT m.id, m.book_id, b.title, b.author, b.category, m.page_no, m.created_at,
                  ${KullaniciBasliklari.bolumSql("m.book_id", "m.page_no")},
                  b.id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM page p WHERE p.book_id=m.book_id AND p.no=m.page_no),
                  EXISTS(SELECT 1 FROM page p WHERE p.book_id=m.book_id AND p.no=m.page_no AND p.ocr=1)
           FROM bookmark m LEFT JOIN book b ON b.id=m.book_id
           ORDER BY m.created_at DESC, m.id""",
    ) { s ->
        Kayit(
            Tur.YER_IMI, s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2), s.metin(3), s.metin(4), s.int(5),
            s.metin(7), 0, "", "", s.long(6), konumBelirsiz = s.int(8) == 1, ocrKontrolsuz = s.int(9) == 1,
        )
    }.etiketli(Tur.YER_IMI)

    fun vurgular(): List<Kayit> = vt.sorgu(
        """SELECT h.id, h.book_id, b.title, b.author, b.category, h.page_no, h.color, h.quote, h.note, h.created_at,
                  b.id IS NOT NULL AND (h.text_revision<>b.text_revision OR NOT EXISTS(SELECT 1 FROM page p WHERE p.book_id=h.book_id AND p.no=h.page_no)),
                  EXISTS(SELECT 1 FROM page p WHERE p.book_id=h.book_id AND p.no=h.page_no AND p.ocr=1)
           FROM highlight h LEFT JOIN book b ON b.id=h.book_id
           ORDER BY h.created_at DESC, h.id""",
    ) { s ->
        Kayit(
            Tur.VURGU, s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2), s.metin(3), s.metin(4), s.int(5),
            null, s.int(6), s.metin(7) ?: "", s.metin(8) ?: "", s.long(9), konumBelirsiz = s.int(10) == 1, ocrKontrolsuz = s.int(11) == 1,
        )
    }.etiketli(Tur.VURGU)

    /** Araştır'dan kaydedilen pasajlar; bölüm adı sayfanın içindekiler başlığıdır. */
    fun pasajlar(): List<Kayit> = vt.sorgu(
        """SELECT a.id, a.book_id, b.title, b.author, b.category, a.page_no, a.quote, a.marks, a.terms, a.created_at,
                  ${KullaniciBasliklari.bolumSql("a.book_id", "a.page_no")},
                  b.id IS NOT NULL AND (a.text_revision<>b.text_revision OR NOT EXISTS(SELECT 1 FROM page p WHERE p.book_id=a.book_id AND p.no=a.page_no)),
                  EXISTS(SELECT 1 FROM page p WHERE p.book_id=a.book_id AND p.no=a.page_no AND p.ocr=1)
           FROM saved_passage a LEFT JOIN book b ON b.id=a.book_id
           ORDER BY a.created_at DESC, a.id""",
    ) { s ->
        val alinti = s.metin(6) ?: ""
        Kayit(
            Tur.PASAJ, s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2), s.metin(3), s.metin(4), s.int(5),
            s.metin(10), 0, alinti, "", s.long(9), konumBelirsiz = s.int(11) == 1, ocrKontrolsuz = s.int(12) == 1,
            isaretler = isaretleriOku(s.metin(7) ?: "", alinti.length),
            terimler = (s.metin(8) ?: "").split('\n').filter { terimGecerli(it) }.take(EN_COK_TERIM),
        )
    }.etiketli(Tur.PASAJ)

    /**
     * Araştır sonucundaki pasajı kaydeder. Aynı kitap, sayfa ve kesit zaten kayıtlıysa yenisi eklenmez, var olanın
     * kimliği döner. Kitap kütüphanede yoksa veya bilgiler geçersizse null (hiçbir şey yazılmaz).
     * [isaretler] alıntıdaki boyalı yerler (son dahil); [terimler] normalize arama terimleri.
     */
    fun pasajKaydet(
        kitapId: String,
        sayfa: Int,
        alinti: String,
        isaretler: List<IntRange>,
        terimler: List<String>,
        zaman: Long = System.currentTimeMillis(),
    ): String? {
        if (alinti.isBlank() || alinti.length > EN_UZUN_ALINTI) return null
        val t = terimler.filter { terimGecerli(it) }.distinct().take(EN_COK_TERIM)
        if (t.isEmpty()) return null
        val isaret = isaretler.filter { it.first >= 0 && it.last < alinti.length && it.first <= it.last }
            .joinToString(",") { "${it.first}-${it.last + 1}" }
        return vt.islem {
            val surum = vt.tek("SELECT text_revision FROM book WHERE id=?", kitapId) { it.int(0) } ?: return@islem null
            vt.tek("SELECT id FROM saved_passage WHERE book_id=? AND page_no=? AND quote=?", kitapId, sayfa, alinti) { it.metin(0) }
                ?.let { return@islem it }
            val id = "p" + java.util.UUID.randomUUID().toString().replace("-", "")
            vt.calistir(
                "INSERT INTO saved_passage(id,book_id,page_no,quote,marks,terms,text_revision,created_at) VALUES(?,?,?,?,?,?,?,?)",
                id, kitapId, sayfa, alinti, isaret, t.joinToString("\n"), surum, zaman,
            )
            id
        }
    }

    /** Birden çok pasajı tek işlemde kaydeder; dönen: yeni eklenenlerin kimlikleri (zaten kayıtlı olanlar girmez). */
    fun pasajlariKaydet(l: List<YeniPasaj>, zaman: Long = System.currentTimeMillis()): List<String> = vt.islem {
        val once = vt.sorgu("SELECT id FROM saved_passage") { it.metin(0) ?: "" }.toSet()
        l.mapNotNull { pasajKaydet(it.kitapId, it.sayfa, it.alinti, it.isaretler, it.terimler, zaman) }.distinct().filter { it !in once }
    }

    fun pasajlariSil(idler: List<String>): Int = vt.islem { idler.count { pasajSil(it) } }

    /**
     * Kaydın etiketlerini [adlar] yapar. Boşlar ve tekrarlar atılır; aynı etiket başka kayıtta varsa oradaki yazılışı
     * kullanılır. Kayıt yoksa hiçbir şey yazılmaz.
     */
    fun etiketle(tur: Tur, id: String, adlar: List<String>, zaman: Long = System.currentTimeMillis()): Boolean = vt.islem {
        val tablo = when (tur) { Tur.YER_IMI -> "bookmark"; Tur.VURGU -> "highlight"; Tur.PASAJ -> "saved_passage" }
        if (vt.tek("SELECT 1 FROM $tablo WHERE id=?", id) { 1 } == null) return@islem false
        val yeni = adlar.mapNotNull(::etiketAdi).distinctBy(::etiketAnahtari).take(EN_COK_ETIKET).map { ad ->
            val k = etiketAnahtari(ad)
            k to (vt.tek("SELECT name FROM tag WHERE key=? LIMIT 1", k) { it.metin(0) } ?: ad)
        }
        val eski = vt.sorgu("SELECT key FROM tag WHERE kind=? AND ref=?", tur.etiketTuru, id) { it.metin(0) ?: "" }.toSet()
        (eski - yeni.map { it.first }.toSet()).forEach { vt.calistir("DELETE FROM tag WHERE kind=? AND ref=? AND key=?", tur.etiketTuru, id, it) }
        // Sıra korunsun diye her yeni etiket bir öncekinden sonra sayılır.
        yeni.filter { it.first !in eski }.forEachIndexed { i, (k, ad) ->
            vt.calistir("INSERT INTO tag(kind,ref,key,name,created_at) VALUES(?,?,?,?,?)", tur.etiketTuru, id, k, ad, zaman + i)
        }
        true
    }

    private fun etiketler(tur: Tur): Map<String, List<String>> =
        vt.sorgu("SELECT ref, name FROM tag WHERE kind=? ORDER BY created_at, key", tur.etiketTuru) { (it.metin(0) ?: "") to (it.metin(1) ?: "") }
            .groupBy({ it.first }, { it.second })

    private fun List<Kayit>.etiketli(tur: Tur): List<Kayit> {
        val e = etiketler(tur)
        return if (e.isEmpty()) this else map { k -> e[k.id]?.let { k.copy(etiketler = it) } ?: k }
    }

    fun pasajSil(id: String): Boolean = vt.calistir("DELETE FROM saved_passage WHERE id=?", id) == 1

    fun tumPasajlariSil(): Int = vt.calistir("DELETE FROM saved_passage")

    /** Notu olan vurgular. */
    fun notlar(): List<Kayit> = vurgular().filter { it.not.isNotBlank() }

    fun yerImiSil(id: String): Boolean = vt.calistir("DELETE FROM bookmark WHERE id=?", id) == 1

    /** Vurguyu (notuyla birlikte) siler. */
    fun vurguSil(id: String): Boolean = vt.calistir("DELETE FROM highlight WHERE id=?", id) == 1

    /** Yalnız notu siler; vurgu kalır. */
    fun notSil(id: String): Boolean = vt.calistir("UPDATE highlight SET note='', updated_at=? WHERE id=? AND note<>''", System.currentTimeMillis(), id) == 1

    fun tumYerImleriniSil(): Int = vt.calistir("DELETE FROM bookmark")

    /** Bütün vurgular ve notları silinir. */
    fun tumVurgulariSil(): Int = vt.calistir("DELETE FROM highlight")

    /** Bütün notlar silinir; vurgular kalır. */
    fun tumNotlariSil(): Int = vt.calistir("UPDATE highlight SET note='', updated_at=? WHERE note<>''", System.currentTimeMillis())

    companion object {
        const val EN_UZUN_ALINTI = 2000
        const val EN_COK_TERIM = 20
        const val EN_UZUN_ETIKET = 30
        const val EN_COK_ETIKET = 10
        private val TR = java.util.Locale.forLanguageTag("tr")

        /** Yazılan etiketin kaydedilecek hâli: baştaki # ve fazla boşluk atılır; boşsa null. */
        fun etiketAdi(ham: String): String? =
            ham.trim().trimStart('#').replace(Regex("[\\s,]+"), " ").trim().take(EN_UZUN_ETIKET).trim().takeIf { it.isNotEmpty() }

        /** Aynı etiketi tanımak için: Türkçe küçük harf. */
        fun etiketAnahtari(ad: String): String = ad.lowercase(TR)

        /** Normalize arama terimi: 1–200 karakter, yalnız harf, rakam ve tek boşluk (Kopru.aramaTerimleri ile aynı kural). */
        fun terimGecerli(t: String): Boolean =
            t.length in 1..200 && t.trim() == t && "  " !in t && t.all { it == ' ' || Character.isLetterOrDigit(it) }

        /** "bas-son,bas-son" (son hariç) → aralıklar (son dahil); bozuk veya taşan parça atlanır. */
        fun isaretleriOku(ham: String, uzunluk: Int): List<IntRange> = ham.split(',').mapNotNull { p ->
            val ab = p.split('-')
            val a = ab.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val b = ab.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
            if (ab.size != 2 || a < 0 || b <= a || b > uzunluk) null else a until b
        }
    }
}
