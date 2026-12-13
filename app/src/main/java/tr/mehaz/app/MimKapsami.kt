package tr.mehaz.app

/**
 * Mim'in kapsamı (Görev 6.5b, MIM.md "Modlar"): Tahkik'te tüm kütüphane, bir ana dal ya da bir alt dal
 * ([KapsamSecimi] kümesi, Araştır'la aynı anlam); Mütalaa'da seçili kitaplar (en az biri gerekir). Sohbet, Vird ve
 * Ayn kütüphaneye bakmaz, kapsamları yoktur. Seçim yazma kutusunun altındaki hapta ve + menüsünde görünür;
 * cihazda saklanır. Soruya kapsamın uygulanması ve mesajla kaydı Görev 6.5c'de.
 */
data class MimKapsami(val dallar: Set<String> = emptySet(), val kitaplar: Set<String> = emptySet()) {

    /** Kütüphanede artık olmayan kitaplar düşer (silinen ya da arşivlenen kitap kapsamda kalmaz). */
    fun temizle(mevcut: Set<String>): MimKapsami = if (kitaplar.all { it in mevcut }) this else copy(kitaplar = kitaplar intersect mevcut)

    companion object {
        /** Bu kip kapsam taşır mı. */
        fun kapsamli(kip: MimKip): Boolean = kip == MimKip.TAHKIK || kip == MimKip.MUTALAA

        /**
         * Hapta görünen değer: Tahkik "Tüm kütüphane" / "Fıkıh" / "Fıkıh › Hanefî"; Mütalaa "Kitap seç" / kitap adı /
         * "Kitap adı +2". Kapsamsız kipte null.
         */
        fun ozet(kip: MimKip, k: MimKapsami, kitapAdi: (String) -> String?): String? = when (kip) {
            MimKip.TAHKIK -> KapsamSecimi.ozet(k.dallar)
            MimKip.MUTALAA -> {
                val adlar = k.kitaplar.mapNotNull(kitapAdi).sorted()
                when (adlar.size) {
                    0 -> "Kitap seç"
                    1 -> adlar.single()
                    else -> "${adlar.first()} +${adlar.size - 1}"
                }
            }
            else -> null
        }
    }
}
