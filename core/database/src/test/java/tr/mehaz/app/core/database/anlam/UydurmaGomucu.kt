package tr.mehaz.app.core.database.anlam

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Testler için uydurma anlam modeli: normalize kelimelerin özet kovalarından vektör (gerçek model değil). [esAnlam]
 * aynı kovaya düşen kelimeler: lafız aramasının bulamadığı "anlam" eşleşmesini taklit eder.
 */
class UydurmaGomucu(
    override val boyut: Int = 64,
    override val modelOzeti: String = "a".repeat(64),
    private val esAnlam: Map<String, String> = mapOf("salat" to "namaz", "siyam" to "oruc"),
) : Gomucu {
    var belgeSayisi = 0
        private set
    /** Gömmeye giden başlıklar (bölüm yolu testi). */
    val basliklar = LinkedHashSet<String?>()

    override fun belirtecSay(metin: String): Int = metin.split(' ').count { it.isNotBlank() }

    private fun vektor(metin: String): FloatArray {
        val v = FloatArray(boyut)
        for (k in AramaNormu.normallestir(metin).split(' ').filter { it.length >= 3 }) {
            val kok = esAnlam[k] ?: k
            v[Math.floorMod(kok.hashCode(), boyut)] += 1f
        }
        if (v.all { it == 0f }) v[0] = 1f
        return Vektor.normalize(v)!!
    }

    override fun belgeler(parcalar: List<Pair<String?, String>>): List<FloatArray> {
        belgeSayisi += parcalar.size
        parcalar.forEach { basliklar += it.first }
        return parcalar.map { vektor(it.second) }
    }

    override fun sorgu(metin: String): FloatArray = vektor(metin)
}
