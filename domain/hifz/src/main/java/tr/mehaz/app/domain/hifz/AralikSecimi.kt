package tr.mehaz.app.domain.hifz

/**
 * Ezber ekranında A–B aralığı seçimi (Görev 5.2). Aralık seçili değilse oynatıcı görünen bölümü (sure, cüz veya
 * sayfa) kullanır. A ve B ayet etiketinden ayrı ayrı verilir; ters verilirse aralık tek ayete iner, hiç boş kalmaz.
 */
object AralikSecimi {
    fun tekAyet(sira: Int): IntRange = sira..sira

    /** A = [sira]; mevcut B sıradan önce değilse korunur. */
    fun basla(mevcut: IntRange?, sira: Int): IntRange = sira..(mevcut?.last?.takeIf { it >= sira } ?: sira)

    /** B = [sira]; mevcut A sıradan sonra değilse korunur. */
    fun bitir(mevcut: IntRange?, sira: Int): IntRange = (mevcut?.first?.takeIf { it <= sira } ?: sira)..sira

    /** "2:255" veya "2:255–2:257". */
    fun yazi(aralik: IntRange): String {
        val (s1, a1) = MushafBilgisi.konum(aralik.first)
        if (aralik.first == aralik.last) return "$s1:$a1"
        val (s2, a2) = MushafBilgisi.konum(aralik.last)
        return "$s1:$a1–$s2:$a2"
    }
}
