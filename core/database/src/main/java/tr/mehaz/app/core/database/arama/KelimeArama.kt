package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.Ilgililik
import tr.mehaz.app.core.database.anlam.KelimeEsi
import tr.mehaz.app.core.database.anlam.Parcalayici

/**
 * Kelimenin kaba kökü (3.7.0, K94): dizinde ve soruda aynı kural uygulanır. Arapçada baştaki bitişik harf ve sondaki zamir ya da
 * çoğul eki atılır, Türkçede ilk beş harf kalır. Sözlük yoktur; kök yalnız aday bulur, sonucu Eleyici seçer.
 */
object KabaKok {
    fun kok(k: String): String {
        if (!Ilgililik.arapca(k)) return k.take(5)
        // Önce "ال" ve bitişiği, sonra tek harf: "الوضوء", "والوضوء" ve "وضوء" aynı köke iner.
        fun at(w: String, ekler: List<String>) = ekler.firstOrNull { w.startsWith(it) && w.length - it.length >= 3 }?.let { w.substring(it.length) } ?: w
        val y = at(at(k, ON), TEK)
        return SON.firstOrNull { y.endsWith(it) && y.length - it.length >= 3 }?.let { y.dropLast(it.length) } ?: y
    }

    fun metin(ham: String): String = AramaNormu.normallestir(ham).split(' ').filter { it.isNotEmpty() }.joinToString(" ", transform = ::kok)

    private val ON = "وال بال كال فال لل ال".split(' ')
    private val TEK = "و ف ب ل ك".split(' ')
    private val SON = "هما كما ات ون ين ان ها هم كم نا يه ه ي ا ك".split(' ')
}

/** Kök dizininde (`page_word`) arama: soruyla en çok ve en seyrek kelimeyi paylaşan yerler (BM25). */
class KelimeArama(private val vt: Veritabani) {
    /**
     * [metinler]: soru ve varsa çevirisi. [baslikta]: yalnız başlıklarda aranır ve sayfanın başı verilir. Sonuç yakından uzağa;
     * her sayfa bir kez. [AnlamDizini.Yer.uzaklik] burada anlam taşımaz (1).
     */
    fun ara(metinler: List<String>, diller: Set<String>, kitaplar: Collection<String>?, adet: Int, baslikta: Boolean = false): List<AnlamDizini.Yer> {
        val kokler = metinler.flatMap(KelimeEsi::kelimeler).map(KabaKok::kok).distinct().take(EN_COK_KOK)
        if (kokler.isEmpty() || kitaplar?.isEmpty() == true) return emptyList()
        val sorgu = kokler.joinToString(" OR ", if (baslikta) "title : (" else "text : (", ")") { "\"$it\"" }
        // Kapsam yokken eşleşen her sayfa için kitaba bakılmaz (milyonlarca olabilir); arşiv ve dil sonradan süzülür.
        val sayfalar = if (kitaplar == null) {
            vt.sorgu("SELECT rowid FROM page_word WHERE page_word MATCH ? ORDER BY rank LIMIT ?", sorgu, adet * 4) { it.long(0) }
        } else {
            vt.sorgu(
                "SELECT f.rowid FROM page_word f JOIN page p ON p.id=f.rowid WHERE page_word MATCH ? AND p.book_id IN (${kitaplar.joinToString(",") { "?" }}) ORDER BY f.rank LIMIT ?",
                sorgu, *kitaplar.toTypedArray(), adet * 4,
            ) { it.long(0) }
        }
        val kume = kokler.toSet()
        val lafiz = LafizArama(vt)
        val l = ArrayList<AnlamDizini.Yer>()
        for (id in sayfalar) {
            if (l.size == adet) break
            vt.tek(
                "SELECT p.book_id, p.idx, p.no, p.title, p.blocks, p.ocr FROM page p JOIN book b ON b.id=p.book_id WHERE p.id=? AND b.archived_at IS NULL AND p.searchable=1", id,
            ) { r ->
                val metin = SayfaMetni.cikar(r.metin(4) ?: "[]")
                val parcalar = Parcalayici.parcala(metin).filter { it.dil in diller }
                val p = (if (baslikta) parcalar.firstOrNull() else parcalar.maxByOrNull { p -> KabaKok.metin(metin.substring(p.bas, p.son)).split(' ').toSet().count { it in kume } })
                    ?: return@tek null
                AnlamDizini.yer(LafizArama.Bulgu(r.metin(0)!!, r.int(1), r.int(2), r.metin(3), BOS, r.int(5)), metin, p.bas, p.son, p.dil, 1.0)
            }?.let { y -> l += if (y.bulgu.bolum != null) y else y.copy(bulgu = y.bulgu.copy(bolum = lafiz.bolum(y.bulgu.kitap, y.bulgu.sayfaNo))) }
        }
        return l
    }

    private companion object {
        const val EN_COK_KOK = 24
        val BOS = Pasaj("", emptyList(), false, false, 0)
    }
}
