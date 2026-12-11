package tr.mehaz.app.domain.hifz

/**
 * Ayet görünümü için yalnız gösterim kuralları (Görev 5.1). Saklanan metne dokunmaz.
 *
 * Tanzil metin dosyalarında Fâtiha ve Tevbe dışındaki surelerin ilk ayeti besmeleyle başlar
 * (`2|1|<besmele> <ayet>`); XML'de besmele ayrı bir niteliktir. Mushaftaki gibi besmele sure
 * başlığının altında ayrı satırda gösterilir, ilk ayet besmelesiz yazılır. Besmele metni aynı baskının 1:1 ayetidir.
 */
object AyetGosterimi {

    /** Bu surenin başında ayrı besmele satırı gösterilir mi (Fâtiha'da besmele 1. ayettir, Tevbe'de yoktur). */
    fun besmeleSatiri(sure: Int): Boolean = sure != 1 && sure != 9

    /**
     * Ekranda gösterilecek ayet metni: başlığında besmele satırı olan surenin 1. ayeti besmeleyle başlıyorsa
     * besmele ve ardından gelen tek boşluk atlanır. Başka her durumda metin olduğu gibidir.
     */
    fun metin(sure: Int, ayet: Int, metin: String, besmele: String?): String {
        if (ayet != 1 || !besmeleSatiri(sure) || besmele.isNullOrEmpty()) return metin
        val onEk = "$besmele "
        return if (metin.startsWith(onEk) && metin.length > onEk.length) metin.substring(onEk.length) else metin
    }

    /**
     * Sure başlığının altında ayrı besmele satırı gösterilir mi. İlk ayet besmeleyle başlıyor ama 1:1'den
     * harfi harfine farklıysa (ayrılamıyorsa) ayrı satır gösterilmez; besmele iki kez görünmez.
     */
    fun besmeleSatiriGoster(sure: Int, ilkAyet: String, besmele: String?): Boolean {
        if (!besmeleSatiri(sure) || besmele.isNullOrEmpty()) return false
        if (metin(sure, 1, ilkAyet, besmele) != ilkAyet) return true
        // Harekeler atlanarak ilk iki harf "بس" ise ayet besmeleyle başlıyordur (ayrılamamış).
        val ilkIki = ilkAyet.filter { Character.isLetter(it) }.take(2)
        return ilkIki != "بس"
    }

    /**
     * Ezber ekranındaki "İlk kelime" ipucu (Görev 5.2): gösterilen metnin harf içeren ilk kelimesi, olduğu gibi
     * (metinden alınır, üretilmez). Durak işaretleri gibi harfsiz parçalar atlanır.
     */
    fun ilkKelime(gosterilen: String): String =
        gosterilen.split(' ', '\u00A0').firstOrNull { k -> k.any { Character.isLetter(it) } } ?: ""

    private const val ARAP_RAKAMLARI = "٠١٢٣٤٥٦٧٨٩"

    /** 255 → "٢٥٥" (Arap-Hint rakamları). */
    fun arapRakam(n: Int): String = n.toString().map { ARAP_RAKAMLARI[it - '0'] }.joinToString("")

    /** Ayet sonu işareti: ﴿٢٥٥﴾ — metne eklenmez, ayrı gösterilir. */
    fun ayetSonu(ayet: Int): String = "﴿${arapRakam(ayet)}﴾"
}
