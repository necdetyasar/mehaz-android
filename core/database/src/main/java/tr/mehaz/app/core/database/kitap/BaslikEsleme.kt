package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * İki kitap birlikte okunurken (3.8.0, K95) bir kitaptaki bahsin öbüründeki yeri: başlık kelimeleri karşılaştırılır.
 * Metin ile şerhin başlıkları çoğu zaman aynıdır; tutmazsa tahmin yürütülmez, null döner.
 */
object BaslikEsleme {
    private val GENEL = setOf("كتاب", "باب", "فصل", "بيان", "في", "من", "ما", "علي", "عن", "ذكر", "قوله", "مساله", "مطلب", "تتمه", "تنبيه", "فروع", "bab", "babi", "bolum", "bolumu", "fasil", "fasli", "kitabi", "kitab", "bahsi", "ve", "ile", "hakkinda", "dair")

    private fun kelimeler(s: String): Set<String> = SamileKitabi.kelimeler(s).filter { it.length > 1 && it !in GENEL && !it.all(Char::isDigit) }.toSet()

    /** [a]nın [sayfa]sındaki bahsin [b]deki sayfası; bulunamazsa null. Listeler sayfa sırasındadır. */
    fun esle(a: List<KullaniciBasliklari.Satir>, sayfa: Int, b: List<KullaniciBasliklari.Satir>): Int? {
        if (b.isEmpty()) return null
        val hedef = b.map { kelimeler(it.baslik) }
        var i = a.indexOfLast { it.sayfa <= sayfa }
        var deneme = 0
        // Bulunulan başlık "فصل" gibi genelse ya da öbür kitapta yoksa bir öncekine bakılır.
        while (i >= 0 && deneme < EN_COK_DENEME) {
            val k = kelimeler(a[i].baslik)
            if (k.isNotEmpty()) {
                deneme++
                // Aynı ad birkaç yerde geçerse kitap içindeki oranı en yakın olan seçilir.
                val oran = a[i].sayfa.toDouble() / (a.last().sayfa.coerceAtLeast(1))
                val iyi = b.indices.map { j -> j to benzerlik(k, hedef[j]) }.filter { it.second >= EN_AZ }
                    .sortedWith(compareByDescending<Pair<Int, Double>> { it.second }.thenBy { Math.abs(b[it.first].sayfa.toDouble() / b.last().sayfa.coerceAtLeast(1) - oran) })
                    .firstOrNull()
                if (iyi != null) return b[iyi.first].sayfa
            }
            i--
        }
        return null
    }

    private fun benzerlik(a: Set<String>, b: Set<String>): Double = if (b.isEmpty()) 0.0 else a.count { it in b }.let { it.toDouble() / (a.size + b.size - it) }

    private const val EN_AZ = 0.5
    private const val EN_COK_DENEME = 6
}
