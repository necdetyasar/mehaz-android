package tr.mehaz.app

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Seçenek panellerinin (Araştır +, Kütüphane filtre, Defterim süzgeci) arayüzden bağımsız mantığı (K39).
 * Kapsam tek seçimdir: tüm kütüphane, bir ana dal veya bir alt dal. Seçim eskisi gibi alt dal kümesi olarak
 * saklanır ([KutuphaneListesi.dalaGore] ile aynı anlam): ana dal = bütün alt dalları, alt dal = yalnız kendisi.
 */
object KapsamSecimi {
    sealed interface Durum {
        data object Tum : Durum
        data class Ana(val dal: IlimDali) : Durum
        data class Alt(val ana: IlimDali, val alt: AltDal) : Durum

        /** Eski sürümden kalan çoklu seçim; ilk dokunuşta tek seçime döner. */
        data class Karisik(val dallar: Set<String>) : Durum
    }

    fun durum(dallar: Set<String>): Durum {
        if (dallar.isEmpty()) return Durum.Tum
        IlimDallari.all.firstOrNull { d -> d.children.map { it.id }.toSet() == dallar }?.let { return Durum.Ana(it) }
        if (dallar.size == 1) {
            val id = dallar.single()
            val ana = IlimDallari.all.firstOrNull { d -> d.children.any { it.id == id } }
            if (ana != null) return Durum.Alt(ana, ana.children.first { it.id == id })
        }
        return Durum.Karisik(dallar)
    }

    fun anaDal(dal: IlimDali): Set<String> = dal.children.map { it.id }.toSet()

    fun altDal(alt: AltDal): Set<String> = setOf(alt.id)

    /** Satırda ve hapta görünen değer: "Tüm kütüphane", "Fıkıh", "Fıkıh › Hanefî". */
    fun ozet(dallar: Set<String>): String = when (val d = durum(dallar)) {
        Durum.Tum -> "Tüm kütüphane"
        is Durum.Ana -> d.dal.title
        is Durum.Alt -> "${d.ana.title} › ${d.alt.title}"
        is Durum.Karisik -> IlimDallari.ozet(d.dallar)
    }

    /**
     * Arama kutusuna yazılınca: adı ya da alt dallarından birinin adı uyan ana dallar ve uyan alt dallar.
     * Boş sorguda bütün ana dallar, alt dal listesi boş.
     */
    fun ara(sorgu: String): Pair<List<IlimDali>, List<Pair<IlimDali, AltDal>>> {
        if (sorgu.isBlank()) return IlimDallari.all to emptyList()
        val analar = IlimDallari.all.filter { ListeArama.uyar(it.title, sorgu) }
        val altlar = IlimDallari.all.flatMap { d -> d.children.filter { ListeArama.uyar(it.title, sorgu) }.map { d to it } }
        return analar to altlar
    }
}

/** Liste içi arama: Türkçe/Arapça harf ve şapka farkı gözetmez (arama normuyla aynı). */
object ListeArama {
    fun uyar(ad: String, sorgu: String): Boolean {
        val q = AramaNormu.normallestir(sorgu)
        return q.isEmpty() || AramaNormu.normallestir(ad).contains(q)
    }

    fun <T> suz(ogeler: List<T>, sorgu: String, ad: (T) -> String): List<T> =
        if (sorgu.isBlank()) ogeler else ogeler.filter { uyar(ad(it), sorgu) }
}

/**
 * Henüz gelmemiş seçenekler: panelde soluk ve sürüm etiketiyle görünür, seçilemez (K39, kullanıcı kararı).
 * Etiketler PLAN.md "Sürüm kapıları" ile aynıdır.
 */
object GelecekSecenekler {
    const val V2 = "v2.0'da"
    const val V3 = "v3.0'da"
    const val SONRA = "sonra"

    data class Oge(val ad: String, val aciklama: String, val etiket: String)

    val aramaTurleri = listOf(
        Oge("Hibrit", "Lafız + anlam araması", V2),
        Oge("Nakil", "Yalnız doğrulanmış özgün pasajlar; yorum yok", V2),
    )

    val mimModlari = listOf(
        Oge("Tahkik", "Tüm kütüphanede araştırma; kaynak ve sayfasıyla cevap", V2),
        Oge("Mütalaa", "Tek kitap veya seçili kitaplarla sohbet", V2),
        Oge("Sohbet", "Model bilgisi; \"Kütüphane kaynağı değil\" etiketli", V2),
    )

    val kaynakKalitesi = listOf(
        Oge("Tümü", "Bütün metinler", V3),
        Oge("Yalnız doğrulanmış", "Kontrol edilmiş metinler", V3),
        Oge("\"OCR – kontrol edilmedi\" dahil", "Taranmış, henüz okunup onaylanmamış metinler de", V3),
    )

    val ilmiAraclar = listOf(
        Oge("Kur'an'da kök araması", "Bir kökten türeyen kelimelerin geçtiği ayetler", SONRA),
        Oge("Tefsir karşılaştırma", "Aynı ayetin tefsirlerini yan yana gösterir", SONRA),
        Oge("Hadis ve tahric", "Hadisin geçtiği kaynaklar ve rivayet yolları", SONRA),
    )

    fun mesaj(etiket: String): String =
        if (etiket == SONRA) "Bu seçenek sonraki sürümlerde gelecek." else "Bu seçenek ${etiket.removeSuffix("'da")} ile gelecek."
}
