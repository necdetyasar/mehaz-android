package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * İçindekiler'de yalnız gerçek başlıklar kalır (K97): sayfa üstünde yinelenen kitap ya da bölüm adı başlık değildir.
 * Sayfa metnine dokunulmaz.
 */
object IcindekilerDuzeni {
    /** Bundan yakın sayfalarda yinelenen aynı yazı sayfa üstü sayılır. */
    private const val YAKIN = 3
    /** Kitapta bundan çok geçen ve bölüm kelimesiyle başlamayan yazı da öyle. */
    private const val EN_COK = 4

    /** [supheli]: satır kaynağın kendi listesinden gelmiyor; öbürlerinden yalnız aynı sayfadaki kopyalar atılır. */
    fun temizle(l: List<IcindekilerSatiri>, supheli: (Int) -> Boolean = { true }): List<IcindekilerSatiri> {
        val sayi = HashMap<String, Int>()
        val anahtar = l.map { AramaNormu.normallestir(it.baslik) }
        anahtar.forEach { sayi.merge(it, 1, Int::plus) }
        val son = HashMap<String, Int>()
        return l.filterIndexed { i, s ->
            val a = anahtar[i]
            val once = son.put(a, s.sayfaNo)
            when {
                a.isEmpty() -> false
                once == s.sayfaNo -> bolum(s.baslik) && !supheli(i)
                !supheli(i) -> true
                bolum(s.baslik) -> a.length < 12 || once == null || s.sayfaNo - once > YAKIN
                once != null && s.sayfaNo - once <= YAKIN -> false
                else -> sayi.getValue(a) <= EN_COK
            }
        }
    }

    private fun bolum(b: String) = BelgeMetni.arapcaBaslikDuzeyi(b) != null
}
