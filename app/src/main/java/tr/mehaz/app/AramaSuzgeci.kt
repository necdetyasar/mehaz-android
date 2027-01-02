package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.KitapKaydi

/**
 * Araştır süzgeci (Görev 4.4, ARAMA.md 4): müellif, eser, dil. İlim dalı Kapsam'dadır (K32).
 * Bir başlık içindeki seçimler "veya", başlıklar arası "ve" ile birleşir; boş başlık süzmez.
 */
data class AramaSuzgeci(
    val muellifler: Set<String> = emptySet(),
    val eserler: Set<String> = emptySet(),
    val diller: Set<String> = emptySet(),
) {
    val bos: Boolean get() = muellifler.isEmpty() && eserler.isEmpty() && diller.isEmpty()

    fun uyar(k: KitapKaydi): Boolean =
        (muellifler.isEmpty() || muellifAnahtari(k) in muellifler) &&
            (eserler.isEmpty() || k.id in eserler) &&
            (diller.isEmpty() || k.dilKodu in diller || (k.karma && "ar" in diller))

    fun uygula(kitaplar: List<KitapKaydi>): List<KitapKaydi> = if (bos) kitaplar else kitaplar.filter(::uyar)

    /** Kütüphanede artık olmayan eser ve müellif seçimden düşer. */
    fun temizle(kitaplar: List<KitapKaydi>): AramaSuzgeci = AramaSuzgeci(
        muellifler = muellifler.filter { m -> kitaplar.any { muellifAnahtari(it) == m } }.toSet(),
        eserler = eserler.filter { e -> kitaplar.any { it.id == e } }.toSet(),
        diller = diller,
    )

    /** Hap özeti: "Müellif: X", "2 müellif", "Arapça", "Eser: Y"…; boşsa null. */
    fun ozet(kitaplar: List<KitapKaydi>): String? {
        if (bos) return null
        val parcalar = mutableListOf<String>()
        when (muellifler.size) {
            0 -> Unit
            1 -> parcalar += "Müellif: " + kisalt(muellifAdi(muellifler.single()))
            else -> parcalar += "${muellifler.size} müellif"
        }
        when (eserler.size) {
            0 -> Unit
            1 -> parcalar += "Eser: " + kisalt(kitaplar.firstOrNull { it.id in eserler }?.baslik ?: "?")
            else -> parcalar += "${eserler.size} eser"
        }
        if (diller.isNotEmpty()) parcalar += DILLER.filter { it.first in diller }.joinToString(", ") { it.second }
        return parcalar.joinToString(" · ")
    }

    companion object {
        /** Kitap dilleri (KitapKaydi.dilKodu) ve adları. */
        val DILLER = listOf("tr" to "Türkçe", "ar" to "Arapça", "ku" to "Kürtçe")

        fun dilAdi(kod: String): String = DILLER.firstOrNull { it.first == kod }?.second ?: "Türkçe"

        /** Müellifi yazılmamış kitaplar tek grupta: anahtar boş metin. */
        fun muellifAnahtari(k: KitapKaydi): String = k.muellif?.trim().orEmpty()

        fun muellifAdi(anahtar: String): String = anahtar.ifEmpty { "Müellif belirtilmemiş" }

        /** Kütüphanedeki müellifler ve kitap sayıları, Türkçe alfabe sırasıyla (belirtilmemiş en sonda). */
        fun muellifler(kitaplar: List<KitapKaydi>): List<Pair<String, Int>> {
            val kiyas = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr"))
            return kitaplar.groupingBy(::muellifAnahtari).eachCount().toList()
                .sortedWith(compareBy<Pair<String, Int>> { it.first.isEmpty() }.thenComparator { a, b -> kiyas.compare(a.first, b.first) })
        }

        private fun kisalt(s: String) = if (s.length > 24) s.take(23) + "…" else s
    }
}

/** Araştır › Dil (3.0.0, K76): kitabın diline göre; boş küme = hepsi. */
enum class DilSecimi(val ad: String, val aciklama: String, val diller: Set<String>) {
    HEPSI("Hepsi", "Bütün dillerde", emptySet()),
    TURKCE("Türkçe", "Yalnız Türkçe kitaplarda", setOf("tr")),
    ARAPCA("Arapça", "Yalnız Arapça kitaplarda", setOf("ar")),
    KURTCE("Kürtçe", "Yalnız Kürtçe kitaplarda", setOf("ku")),
    ;

    companion object {
        fun of(diller: Set<String>): DilSecimi = entries.firstOrNull { it.diller == diller } ?: HEPSI
    }
}
