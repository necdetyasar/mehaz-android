package tr.mehaz.app

import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.kitap.KitapKaydi

/** Sor sonuçlarının düzeni (3.1.0, K81): Bul'daki üst/alt kategori düzeni; en ilgili sonucu olan önce gelir. */
object SorDuzeni {
    /**
     * İki dilin listesi sırayla birleşir (Türkçe 1, Arapça 1, Türkçe 2…): farklı dillerin puanları birbiriyle
     * kıyaslanamaz, sıraları kıyaslanır. Aynı sayfa iki kez görünmez.
     */
    fun birlestir(turkce: List<AnlamDizini.Yer>, arapca: List<AnlamDizini.Yer>): List<AnlamDizini.Yer> {
        val l = ArrayList<AnlamDizini.Yer>(turkce.size + arapca.size)
        for (i in 0 until maxOf(turkce.size, arapca.size)) {
            turkce.getOrNull(i)?.let(l::add)
            arapca.getOrNull(i)?.let(l::add)
        }
        return l.distinctBy { it.bulgu.kitap to it.bulgu.sira }
    }

    fun grupla(kitaplar: List<KitapKaydi>, yerler: List<AnlamDizini.Yer>): List<SonucDuzeni.AnaGrup> {
        val sira = LinkedHashMap<String, Int>()
        yerler.forEachIndexed { i, y -> sira.putIfAbsent(y.bulgu.kitap, i) }
        val sayi = yerler.groupingBy { it.bulgu.kitap }.eachCount()
        fun ilk(a: SonucDuzeni.AltGrup) = a.eserler.minOf { sira.getValue(it.kitap.id) }
        return SonucDuzeni.grupla(kitaplar, sira.keys.map { LafizArama.KitapSayisi(it, sayi.getValue(it)) }, sirali = true)
            .map { g -> g.copy(altGruplar = g.altGruplar.sortedBy(::ilk)) }
            .sortedBy { g -> g.altGruplar.minOf(::ilk) }
    }
}
