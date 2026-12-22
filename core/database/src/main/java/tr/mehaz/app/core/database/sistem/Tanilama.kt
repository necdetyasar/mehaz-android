package tr.mehaz.app.core.database.sistem

/**
 * Kural tabanlı tanılama (modelsiz, Görev 4.3). Ölçülen olgulardan gerçek sorunları çıkarır; her sorunun
 * kanıtı ölçülen değerdir. Olgu yoksa (ör. denetim hiç yapılmadı) sorun da üretilmez.
 */
object Tanilama {
    data class Olgular(
        val bosYer: Long,
        /** Son veritabanı denetiminin sonucu; hiç denetlenmediyse null. */
        val vtSaglam: Boolean?,
        /** Son dizin denetimi; hiç denetlenmediyse null. */
        val dizinSaglam: Boolean?,
        val dizinHatasi: Boolean,
        val dizinYerYok: Boolean,
        /** Son 7 gündeki çökme sayısı (kayıttan). */
        val sonCokmeler: Int,
    )

    data class Sorun(val kod: HataKodu, val kanit: String)

    const val AZ_YER = 500L * 1024 * 1024
    const val HAFTA = 7L * 24 * 60 * 60 * 1000

    fun tani(o: Olgular, mb: (Long) -> String): List<Sorun> {
        val l = ArrayList<Sorun>()
        fun ekle(kod: String, kanit: String) {
            l += Sorun(requireNotNull(HataKodlari.bul(kod)), kanit)
        }
        if (o.vtSaglam == false) ekle("VT_BUTUNLUK_HATASI", "Son denetimde veritabanı bütünlük denetimi geçmedi.")
        if (o.dizinSaglam == false) ekle("DIZIN_BOZUK", "Son denetimde arama dizini denetimi geçmedi.")
        else if (o.dizinHatasi) ekle("DIZIN_TAMAMLANAMADI", "Dizin hazırlanırken hata oldu.")
        if (o.bosYer < AZ_YER || o.dizinYerYok) {
            ekle(
                "DEPOLAMA_AZ",
                "Boş yer: ${mb(o.bosYer)} (en az ${mb(AZ_YER)} önerilir)" + if (o.dizinYerYok) "; arama dizini bu yüzden durdu." else ".",
            )
        }
        if (o.sonCokmeler > 0) ekle("YEREL_COKME", "Son 7 günde ${o.sonCokmeler} kez.")
        return l
    }

    /** Kayıttan: son 7 günün çökmeleri; son denetimin sonucu (en yeni VT_DENETLENDI / VT_BUTUNLUK_HATASI / DIZIN_BOZUK). */
    fun kayittan(olaylar: List<KayitOlayi>, simdi: Long): Triple<Int, Boolean?, Boolean?> {
        val cokme = olaylar.count { it.kod in HataKodlari.KAPANMALAR && it.zaman >= simdi - HAFTA }
        val enYeni = olaylar.sortedByDescending { it.zaman }
        val vtSon = enYeni.firstOrNull { it.kod == "VT_DENETLENDI" || it.kod == "VT_BUTUNLUK_HATASI" }
        val dizinSon = enYeni.firstOrNull { it.kod == "VT_DENETLENDI" || it.kod == "DIZIN_BOZUK" || it.kod == "DIZIN_YENIDEN_KURULDU" }
        return Triple(
            cokme,
            vtSon?.let { it.kod == "VT_DENETLENDI" },
            dizinSon?.let { it.kod != "DIZIN_BOZUK" },
        )
    }
}
