package tr.mehaz.app.mim

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Kırık mananın denetimi (3.2.0, K82). Model "ibare | mana" satırları yazar; ekrandaki Arapça modelin yazdığı değil,
 * kitaptan seçilen metnin kendisidir. Modelin ibareleri kitap metniyle harf harf hizalanır: harf yanlışı düzelir,
 * eklediği atılır, atladığı kelime manasız ayrı satır olarak görünür.
 */
object KirikMana {
    /** [mana] null: model bu kelimeleri atladı. [uyari]: kodun gördüğü şüphe. */
    data class Satir(val arapca: String, val mana: String?, val uyari: String? = null)

    /** Bir seferde çevrilen en çok kelime; uzun seçim cümle sonlarından bölünür. */
    const val PARCA_KELIME = 30

    /** Modelin çıktısı kitap metnine oturmuyorsa (kelimelerin [EN_AZ_ESLESME]'sinden azı) null. */
    fun hizala(asil: String, cikti: String): List<Satir>? {
        val gruplar = cikti.substringAfterLast("</think>").lineSequence().mapNotNull(::satir).toList()
        val kelimeler = asil.trim().split(BOSLUK).filter { it.isNotEmpty() }
        if (gruplar.isEmpty() || kelimeler.isEmpty()) return null
        val a = StringBuilder(); val aKelime = ArrayList<Int>()
        kelimeler.forEachIndexed { i, k -> harfler(k).forEach { a.append(it); aKelime += i } }
        val m = StringBuilder(); val mGrup = ArrayList<Int>()
        gruplar.forEachIndexed { i, (ibare, _) -> harfler(ibare).forEach { m.append(it); mGrup += i } }
        if (a.isEmpty() || m.isEmpty()) return null
        val es = eslestir(a, m)

        val oy = Array(kelimeler.size) { HashMap<Int, Int>() }
        val harf = IntArray(kelimeler.size)
        for (i in a.indices) {
            harf[aKelime[i]]++
            if (es[i] >= 0) oy[aKelime[i]].merge(mGrup[es[i]], 1, Int::plus)
        }
        // Harfsiz parça (sayı, noktalama) öncekinin yanında kalır.
        val grup = arrayOfNulls<Int>(kelimeler.size)
        var son: Int? = null
        for (i in kelimeler.indices) {
            grup[i] = if (harf[i] == 0) son ?: 0 else oy[i].maxByOrNull { it.value }?.key?.takeIf { oy[i].values.sum() * 2 >= harf[i] } ?: ATLANDI
            son = grup[i]
        }
        val harfli = kelimeler.indices.filter { harf[it] > 0 }
        if (harfli.count { grup[it] != ATLANDI } < harfli.size * EN_AZ_ESLESME) return null
        val sonuc = ArrayList<Satir>()
        var bas = 0
        for (i in 1..kelimeler.size) if (i == kelimeler.size || grup[i] != grup[bas]) {
            val ibare = kelimeler.subList(bas, i).joinToString(" ")
            val mana = grup[bas]!!.takeIf { it != ATLANDI }?.let { gruplar[it].second }
            sonuc += Satir(ibare, mana, mana?.let { uyari(ibare, it) })
            bas = i
        }
        return sonuc
    }

    private fun satir(ham: String): Pair<String, String>? {
        val l = ham.trim().trim('|').trim()
        val i = l.indexOf('|').takeIf { it > 0 } ?: return null
        val ibare = l.substring(0, i).trim()
        val mana = l.substring(i + 1).trim().trim('*', ' ')
        return if (mana.none { it.isLetter() } || harfler(ibare).isEmpty()) null else ibare to mana
    }

    /** Karşılaştırılan harfler: harekesiz, yazım farkları (أ/ا, ى/ي) eşitlenmiş. */
    internal fun harfler(s: String): String = AramaNormu.normallestir(s).filter { it.isLetter() }

    /** En az değişiklikle hizalama: a'nın her harfinin m'deki yeri; karşılığı yoksa -1. */
    private fun eslestir(a: CharSequence, m: CharSequence): IntArray {
        val g = m.length + 1
        val d = IntArray((a.length + 1) * g)
        for (i in a.length downTo 0) for (j in m.length downTo 0) d[i * g + j] = when {
            i == a.length -> m.length - j
            j == m.length -> a.length - i
            else -> minOf(d[(i + 1) * g + j + 1] + (if (a[i] == m[j]) 0 else 2), d[(i + 1) * g + j] + 1, d[i * g + j + 1] + 1)
        }
        val r = IntArray(a.length) { -1 }
        var i = 0; var j = 0
        while (i < a.length && j < m.length) when {
            a[i] == m[j] && d[i * g + j] == d[(i + 1) * g + j + 1] -> { r[i] = j; i++; j++ }
            d[i * g + j] == d[(i + 1) * g + j] + 1 -> i++
            d[i * g + j] == d[i * g + j + 1] + 1 -> j++
            else -> { i++; j++ }
        }
        return r
    }

    /** Uzun seçimi, cümle sonuna yakın yerlerden en çok [PARCA_KELIME] kelimelik parçalara böler; kelime kaybolmaz. */
    fun parcala(metin: String): List<String> {
        val k = metin.trim().split(BOSLUK).filter { it.isNotEmpty() }
        val l = ArrayList<String>()
        var bas = 0
        while (bas < k.size) {
            var son = minOf(k.size, bas + PARCA_KELIME)
            if (son < k.size) {
                val aday = bas + PARCA_KELIME / 3 until son
                (aday.lastOrNull { k[it].last() in ".؟!؛:" } ?: aday.lastOrNull { k[it].last() in "،," })?.let { son = it + 1 }
            }
            l += k.subList(bas, son).joinToString(" ")
            bas = son
        }
        return l
    }

    private val AR_OLUMSUZ = setOf("لا", "لم", "لن", "ليس", "ليست", "بلا")
    private val TR_OLUMSUZ = Regex(
        "\\b(değil|yok|asla|hiç|olmaksızın|olmadan)|\\p{L}(m[ae]z|m[ae]d[ıiuü]|m[ae]y[ae]n|m[ae]yıp|m[ae]yip|m[ae]m[ıi]ş|m[ae]s[ıi]n|m[ae]dan|m[ae]den|m[ae]m[ae]|m[ae]y[ae]c|m[ıiuü]yor|m[ae]d[ıi]k|s[ıiuü]z)",
    )

    /** Arapçadaki olumsuzluk Türkçede görünmüyorsa. Kaba bir denetimdir; susması doğruluk demek değildir. */
    internal fun uyari(ibare: String, mana: String): String? {
        val olumsuz = AramaNormu.normallestir(ibare).split(' ').any(::olumsuz)
        return if (olumsuz && !TR_OLUMSUZ.containsMatchIn(mana.lowercase(java.util.Locale.forLanguageTag("tr")))) "Arapçada olumsuzluk var, manada görünmüyor" else null
    }

    /** "لا … إلا": modelin hükmü en çok ters çevirdiği kalıp; toplu mananın kırık manayla karşılaştırılması istenir. */
    fun istisnaVar(metin: String): Boolean = AramaNormu.normallestir(metin).split(' ').let { k -> k.any { it == ILLA } && k.any(::olumsuz) }

    private fun olumsuz(k: String) = k in AR_OLUMSUZ || (k.length > 2 && k[0] in "وف" && k.drop(1) in AR_OLUMSUZ)

    private val ILLA = AramaNormu.normallestir("إلا")
    private val BOSLUK = Regex("\\s+")
    private const val ATLANDI = -1
    private const val EN_AZ_ESLESME = 0.7
}
