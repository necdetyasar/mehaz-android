package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Mim'e söylenen kitap adını kütüphanedeki kitapla eşler (3.8.0, K95): "Mültekayı", "Hidaye'nin", "ibni abidin". Adı model
 * değil kod bulur; kütüphanede olmayan kitap uydurulmaz.
 */
object KitapBulucu {
    class Kitap(val id: String, val baslik: String, val arapca: String?, val muellif: String?, val cilt: String?) {
        internal val tr = duz(baslik)
        internal val ar = SamileKitabi.kelimeler(listOfNotNull(baslik, arapca).joinToString(" ")).filter { k -> k.any(BelgeMetni::arapcaHarf) }
        internal val yazan = duz(muellif ?: "")
        internal val yazanAr = SamileKitabi.kelimeler(muellif ?: "").filter { k -> k.any(BelgeMetni::arapcaHarf) }
    }

    private val EK = Regex("(?:n[iu]n|y[iu]|n[iu]|[iu]n|d[ea]n|t[ea]n|d[ea]|t[ea]|y[ea]|n[ea]|[iuea])$")
    private val ATLA = setOf("el", "ul", "l", "u", "i", "fi", "ve", "nin", "nun", "yi", "yu", "ni", "nu", "in", "un", "ye", "ya", "e", "a")

    private fun duz(s: String) = AramaNormu.normallestir(s.replace('\'', ' ').replace('’', ' ').replace('-', ' ')).split(' ').filter { it.isNotEmpty() }

    /** Ada en çok uyan kitaplar (aynı eserin ciltleri birlikte döner, sıra korunur); uyan yoksa boş. */
    fun bul(ad: String, kitaplar: List<Kitap>, cilt: Int? = null): List<Kitap> {
        val q = duz(ad).filter { it !in ATLA }
        if (q.isEmpty()) return emptyList()
        val puanli = kitaplar.mapNotNull { k -> puan(q, k)?.let { k to it } }
        val iyi = puanli.maxOfOrNull { it.second } ?: return emptyList()
        val l = puanli.filter { it.second == iyi }.map { it.first }
        return if (cilt == null) l else l.filter { it.cilt?.trim()?.takeWhile(Char::isDigit) == cilt.toString() }.ifEmpty { l }
    }

    private fun puan(q: List<String>, k: Kitap): Int? {
        var toplam = 0
        var adda = false
        for (w in q) {
            val a = maxOf(turkce(w, k.tr), arapca(w, k.ar))
            val m = maxOf(turkce(w, k.yazan), arapca(w, k.yazanAr))
            if (a == 0 && m == 0) return null
            if (a > 0) adda = true
            toplam += maxOf(a * 2, m)
        }
        // Yalnız müellif söylenmiş olabilir ("Birgivî'yi aç"); ad tutan her zaman öndedir. Kısa ad uzundan önce gelir.
        return toplam * 100 + (if (adda) 1000 else 0) - (k.tr.size + k.ar.size).coerceAtMost(40)
    }

    private fun turkce(w: String, l: List<String>): Int = l.maxOfOrNull { t ->
        when {
            t == w -> 3
            t.length >= 3 && w.startsWith(t) && EK.matchEntire(w.drop(t.length)) != null -> 3
            // "Riyâzü's-Sâlihîn" bitişik yazılınca "riyazüs" olur.
            t.length >= 4 && t.endsWith('u') && w.length == t.length + 1 && w.startsWith(t) -> 3
            w.length >= 4 && t.startsWith(w) -> 2
            else -> 0
        }
    } ?: 0

    private fun arapca(w: String, l: List<String>): Int {
        if (w.length < 3 || l.isEmpty()) return 0
        if (w.any(BelgeMetni::arapcaHarf)) return if (SamileKitabi.kelimeler(w).firstOrNull() in l) 3 else 0
        val b = (HarfEsleme.bicimler(w) + EK.replace(w, "").takeIf { it.length >= 3 }?.let(HarfEsleme::bicimler).orEmpty()).distinct()
        return if (l.any { a -> b.any { HarfEsleme.esle(a, it) == 3 } }) 3 else 0
    }
}
