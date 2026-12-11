package tr.mehaz.app

/** Alt ilim dalı; kimliği ana dalın kimliğiyle başlar (cat-04-01 → cat-04). */
data class AltDal(val id: String, val title: String)

/** Ana ilim dalı ve alt dalları (docs/05_ARAMA_MIM/veri/taxonomy.json, K24). Eşliği birim test denetler. */
data class IlimDali(val id: String, val title: String, val children: List<AltDal>)

object IlimDallari {
    val all = listOf(
        IlimDali(
            "cat-01", "Kur’an-ı Kerim",
            listOf(AltDal("cat-01-01", "Mushaf"), AltDal("cat-01-02", "Meal"), AltDal("cat-01-03", "Kur’an İlimleri"), AltDal("cat-01-04", "Kıraat ve Tecvid")),
        ),
        IlimDali(
            "cat-02", "Tefsir",
            listOf(AltDal("cat-02-01", "Rivayet"), AltDal("cat-02-02", "Dirayet"), AltDal("cat-02-03", "İşârî"), AltDal("cat-02-04", "Çağdaş"), AltDal("cat-02-05", "Tefsir Usulü")),
        ),
        IlimDali(
            "cat-03", "Hadis",
            listOf(AltDal("cat-03-01", "Kütüb-i Sitte"), AltDal("cat-03-02", "Diğer Kaynaklar"), AltDal("cat-03-03", "Şerhler"), AltDal("cat-03-04", "Derlemeler"), AltDal("cat-03-05", "Hadis Usulü")),
        ),
        IlimDali(
            "cat-04", "Fıkıh",
            listOf(AltDal("cat-04-01", "Hanefî"), AltDal("cat-04-02", "Şâfiî"), AltDal("cat-04-03", "Mâlikî"), AltDal("cat-04-04", "Hanbelî"), AltDal("cat-04-05", "Mukayeseli"), AltDal("cat-04-06", "Fetva"), AltDal("cat-04-07", "İlmihal"), AltDal("cat-04-08", "Fıkıh Usulü")),
        ),
        IlimDali(
            "cat-05", "Akaid",
            listOf(AltDal("cat-05-01", "Mâtürîdî"), AltDal("cat-05-02", "Eş’arî"), AltDal("cat-05-03", "Selefî"), AltDal("cat-05-04", "Kelam"), AltDal("cat-05-05", "Fırkalar")),
        ),
        IlimDali(
            "cat-06", "Siyer",
            listOf(AltDal("cat-06-01", "Hz. Peygamber"), AltDal("cat-06-02", "Şemâil"), AltDal("cat-06-03", "Delâil"), AltDal("cat-06-04", "Peygamberler")),
        ),
        IlimDali(
            "cat-07", "Tarih",
            listOf(AltDal("cat-07-01", "Asr-ı Saadet"), AltDal("cat-07-02", "İslam Devletleri"), AltDal("cat-07-03", "Osmanlı"), AltDal("cat-07-04", "Medeniyet")),
        ),
        IlimDali(
            "cat-08", "Tasavvuf",
            listOf(AltDal("cat-08-01", "Temel Eserler"), AltDal("cat-08-02", "Ahlak"), AltDal("cat-08-03", "Âdâb"), AltDal("cat-08-04", "Evrâd ve Ezkâr"), AltDal("cat-08-05", "Menâkıb")),
        ),
        IlimDali(
            "cat-09", "Arapça",
            listOf(AltDal("cat-09-01", "Sarf"), AltDal("cat-09-02", "Nahiv"), AltDal("cat-09-03", "Belâgat"), AltDal("cat-09-04", "Mantık"), AltDal("cat-09-05", "Edebiyat")),
        ),
        IlimDali(
            "cat-10", "Sözlük",
            listOf(AltDal("cat-10-01", "Arapça"), AltDal("cat-10-02", "Osmanlıca"), AltDal("cat-10-03", "Istılahlar"), AltDal("cat-10-04", "Ansiklopedi")),
        ),
        IlimDali(
            "cat-11", "Biyografi",
            listOf(AltDal("cat-11-01", "Sahabe"), AltDal("cat-11-02", "Âlimler"), AltDal("cat-11-03", "Râviler"), AltDal("cat-11-04", "Tabakât")),
        ),
        IlimDali(
            "cat-12", "Diğer",
            listOf(AltDal("cat-12-01", "Felsefe"), AltDal("cat-12-02", "Dinler Tarihi"), AltDal("cat-12-03", "Vaaz ve Hutbe"), AltDal("cat-12-04", "Dua"), AltDal("cat-12-05", "Makale ve Tez"), AltDal("cat-12-06", "Sınıflandırılmamış")),
        ),
    )

    fun byId(id: String): IlimDali = all.first { it.id == id }

    /** Alt dalın bağlı olduğu ana dal. */
    fun anaDal(altDalId: String): IlimDali = byId(altDalId.substring(0, 6))

    fun altDal(altDalId: String): AltDal = anaDal(altDalId).children.first { it.id == altDalId }

    /** Ana dalın seçim durumu: hiç, bir kısmı, tamamı. */
    enum class Secim { YOK, KISMEN, TAMAMI }

    fun secim(dal: IlimDali, secili: Set<String>): Secim {
        val n = dal.children.count { it.id in secili }
        return when (n) {
            0 -> Secim.YOK
            dal.children.size -> Secim.TAMAMI
            else -> Secim.KISMEN
        }
    }

    /** Ana dal işaretlenince bütün alt dalları seçilir; tamamı seçiliyse hepsi kalkar. */
    fun anaDalDegistir(dal: IlimDali, secili: Set<String>): Set<String> {
        val ids = dal.children.map { it.id }.toSet()
        return if (secim(dal, secili) == Secim.TAMAMI) secili - ids else secili + ids
    }

    /** Kısa özet: "Fıkıh · Tefsir (2)" — tamamı seçili dal adıyla, kısmen seçili dal alt dal sayısıyla. */
    fun ozet(secili: Set<String>): String = all.mapNotNull { dal ->
        when (secim(dal, secili)) {
            Secim.YOK -> null
            Secim.TAMAMI -> dal.title
            Secim.KISMEN -> "${dal.title} (${dal.children.count { it.id in secili }})"
        }
    }.joinToString(" · ")
}
