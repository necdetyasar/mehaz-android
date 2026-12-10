package tr.mehaz.app

/** 14 ana ilim dalı (docs/05_ARAMA_MIM/veri/taxonomy.json). Eşliği birim test denetler. */
data class IlimDali(val id: String, val title: String)

object IlimDallari {
    val all = listOf(
        IlimDali("cat-01", "Kur’an ve Mealler"),
        IlimDali("cat-02", "Tefsir"),
        IlimDali("cat-03", "Hadis"),
        IlimDali("cat-04", "Hadis Usulü"),
        IlimDali("cat-05", "Fıkıh"),
        IlimDali("cat-06", "Fıkıh Usulü"),
        IlimDali("cat-07", "Akaid ve Kelam"),
        IlimDali("cat-08", "Siyer"),
        IlimDali("cat-09", "İslam Tarihi"),
        IlimDali("cat-10", "Tasavvuf ve Ahlak"),
        IlimDali("cat-11", "Arapça ve Alet İlimleri"),
        IlimDali("cat-12", "Sözlükler"),
        IlimDali("cat-13", "Biyografi ve Ricâl"),
        IlimDali("cat-14", "Diğer Eserler"),
    )

    fun byId(id: String): IlimDali = all.first { it.id == id }
}
