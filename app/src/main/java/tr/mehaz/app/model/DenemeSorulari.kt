package tr.mehaz.app.model

/**
 * Model denemesinin sabit soruları (Görev 6.1): 10 Türkçe + 10 Arapça. Ayet veya hadis metni içermez.
 * Cevaplar yalnız modelin dil becerisini ve hızını görmek içindir; kaynak sayılmaz.
 */
object DenemeSorulari {
    enum class Dil(val ad: String, val sistem: String) {
        TURKCE("Türkçe", "Türkçe, kısa ve açık cevap ver. Emin değilsen bunu söyle."),
        ARAPCA("Arapça", "أجب بالعربية باختصار ووضوح. إن لم تكن متأكدًا فقل ذلك."),
    }

    data class Soru(val no: Int, val dil: Dil, val metin: String)

    private val turkce = listOf(
        "Abdestin farzları nelerdir? Kısaca say.",
        "Namazda sehiv secdesi ne zaman yapılır?",
        "Zekât kimlere verilir?",
        "Hanefî mezhebinde vitir namazının hükmü nedir?",
        "Usûl-i fıkıh ne demektir? Bir cümleyle açıkla.",
        "İmam Gazâlî kimdir? İki cümleyle anlat.",
        "Tefsir ile te'vil arasındaki fark nedir?",
        "Hadis ilminde sahih hadisin şartları nelerdir?",
        "Orucu bozan durumlardan üçünü yaz.",
        "Kelâm ilmi hangi konuları inceler?",
    )

    private val arapca = listOf(
        "ما هي فرائض الوضوء؟",
        "ما الفرق بين الفرض والواجب عند الحنفية؟",
        "عرّف علم أصول الفقه في جملة واحدة.",
        "من هو الإمام أبو حنيفة؟ أجب في جملتين.",
        "ما شروط الحديث الصحيح؟",
        "ما معنى الاجتهاد؟",
        "اذكر ثلاثة من مبطلات الصلاة.",
        "ما الفرق بين التفسير والتأويل؟",
        "ما هو علم الكلام؟",
        "ما حكم صلاة الوتر عند الحنفية؟",
    )

    val hepsi: List<Soru> =
        turkce.mapIndexed { i, s -> Soru(i + 1, Dil.TURKCE, s) } +
            arapca.mapIndexed { i, s -> Soru(i + 11, Dil.ARAPCA, s) }

    fun dil(d: Dil): List<Soru> = hepsi.filter { it.dil == d }
}
