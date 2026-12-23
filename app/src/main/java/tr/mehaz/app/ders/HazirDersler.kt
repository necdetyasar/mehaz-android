package tr.mehaz.app.ders

/**
 * Hazır Arapça dersleri (3.4.0, K90). Kural, örnek ve doğru cevap burada yazılıdır; model hiçbirini üretmez. Örneklerde
 * ayet yoktur: örnekler sentetik sesle okunur. Değişen sorunun kimliği (ders.sıra) yanlış listesinde de kullanılır.
 */
object HazirDersler {
    class Ornek(val ar: String, val tr: String)
    /** [dogru]: kabul edilen cevaplar; ilki gösterilir. [aciklama]: yanlışta hatırlatılan kural. */
    class Soru(val yonerge: String, val dogru: List<String>, val aciklama: String)
    class Adim(val metin: String, val ornekler: List<Ornek>, val soru: Soru)
    class Ders(val no: Int, val ad: String, val adimlar: List<Adim>)

    private fun o(ar: String, tr: String) = Ornek(ar, tr)
    private fun s(yonerge: String, aciklama: String, vararg dogru: String) = Soru(yonerge, dogru.toList(), aciklama)

    val hepsi: List<Ders> = listOf(
        Ders(1, "Selamlaşma", listOf(
            Adim("Selam verirken ve alırken:", listOf(o("السَّلَامُ عَلَيْكُمْ", "Selam üzerinize olsun."), o("وَعَلَيْكُمُ السَّلَامُ", "Size de selam olsun.")),
                s("Birine selam ver.", "Önce “selam”, sonra “üzerinize” gelir.", "السَّلَامُ عَلَيْكُمْ")),
            Adim("Sabah böyle denir:", listOf(o("صَبَاحُ الْخَيْرِ", "Hayırlı sabahlar."), o("صَبَاحُ النُّورِ", "Cevabı: Aydınlık sabahlar.")),
                s("“Hayırlı sabahlar” de.", "İlk kelimenin sonu ötre, ikincinin sonu esredir.", "صَبَاحُ الْخَيْرِ")),
            Adim("Hal hatır sorarken erkeğe ve kadına son hareke değişir:", listOf(o("كَيْفَ حَالُكَ؟", "Nasılsın? (erkeğe)"), o("كَيْفَ حَالُكِ؟", "Nasılsın? (kadına)"), o("أَنَا بِخَيْرٍ", "İyiyim.")),
                s("Bir erkeğe “nasılsın?” diye sor.", "Erkeğe sorarken son hareke üstündür.", "كَيْفَ حَالُكَ")),
            Adim("Şimdi sana soruyorum: كَيْفَ حَالُكَ؟", emptyList(), s("“İyiyim” de.", "“Ben” kelimesiyle başlar.", "أَنَا بِخَيْرٍ", "بِخَيْرٍ")),
        )),
        Ders(2, "Bu nedir?", listOf(
            Adim("Arapçada isimler erkek ya da dişi sayılır. Erkek olanı “hâzâ” ile gösterirsin. Türkçedeki “-dir” ayrıca söylenmez:",
                listOf(o("هٰذَا كِتَابٌ", "Bu bir kitaptır."), o("هٰذَا قَلَمٌ", "Bu bir kalemdir.")),
                s("“Bu bir kitaptır” de.", "Belirsiz ismin sonu iki ötredir (tenvin).", "هٰذَا كِتَابٌ")),
            Adim("Sonunda ة olan isimler çoğunlukla dişidir. Onları “hâzihî” ile gösterirsin:",
                listOf(o("هٰذِهِ مَدْرَسَةٌ", "Bu bir okuldur."), o("هٰذِهِ سَاعَةٌ", "Bu bir saattir.")),
                s("“Bu bir saattir” de.", "Sonu ة ile bittiği için “hâzihî” denir.", "هٰذِهِ سَاعَةٌ")),
            Adim("Sormak için başa “mâ” gelir:", listOf(o("مَا هٰذَا؟", "Bu nedir?"), o("هٰذَا قَلَمٌ", "Bu bir kalemdir.")),
                s("“Bu nedir?” diye sor.", "“Mâ” ne demektir, başa gelir.", "مَا هٰذَا", "مَا هٰذِهِ")),
        )),
        Ders(3, "Belirli isim", listOf(
            Adim("Belirsiz isim tenvin alır. Bilinen bir şeyse başına ال gelir, tenvin tek harekeye iner:",
                listOf(o("كِتَابٌ", "bir kitap"), o("الْكِتَابُ", "kitap (bilinen)"), o("بَيْتٌ", "bir ev"), o("الْبَيْتُ", "ev (bilinen)")),
                s("“Bir kalem” قَلَمٌ demek. “Kalem”i belirli söyle.", "ال ile tenvin bir arada olmaz.", "الْقَلَمُ")),
            Adim("Bazı harflerin önünde ال'ın lâmı okunmaz, o harf şeddelenir. Yazıda lâm durur:",
                listOf(o("الشَّمْسُ", "güneş"), o("الْقَمَرُ", "ay")),
                s("“Güneş” yaz.", "Şın harfi lâmı içine alır ve şeddelenir.", "الشَّمْسُ")),
            Adim("“Ders” kelimesinde de böyledir:", listOf(o("دَرْسٌ", "bir ders"), o("الدَّرْسُ", "ders (bilinen)")),
                s("“Ders”i belirli söyle.", "Dal harfi de şeddelenir, tenvin düşer.", "الدَّرْسُ")),
        )),
        Ders(4, "Basit cümle", listOf(
            Adim("Cümle bir isimle başlayabilir. Önce belirli isim, sonra onun hakkında söylediğin gelir. İkisinin de sonu ötredir:",
                listOf(o("الْبَيْتُ كَبِيرٌ", "Ev büyüktür."), o("الْقَلَمُ جَدِيدٌ", "Kalem yenidir.")),
                s("“Kitap yenidir” de.", "Birinci isim ال alır, ikincisi tenvinli kalır.", "الْكِتَابُ جَدِيدٌ")),
            Adim("Birinci isim dişiyse ikincisi de ة alır:",
                listOf(o("الْمَدْرَسَةُ كَبِيرَةٌ", "Okul büyüktür."), o("السَّاعَةُ جَدِيدَةٌ", "Saat yenidir.")),
                s("“Okul yenidir” de.", "Okul dişi olduğu için “yeni” de ة alır.", "الْمَدْرَسَةُ جَدِيدَةٌ")),
            Adim("Birini göstererek de söyleyebilirsin:", listOf(o("هٰذَا بَيْتٌ كَبِيرٌ", "Bu, büyük bir evdir.")),
                s("“Bu, yeni bir kitaptır” de.", "Sıfat isimden sonra gelir ve onun harekesini alır.", "هٰذَا كِتَابٌ جَدِيدٌ")),
        )),
        Ders(5, "Bu kimin?", listOf(
            Adim("Bir şeyin kimin olduğunu söylerken iki isim yan yana gelir. Birincisi ال ve tenvin almaz, ikincisinin sonu esre olur:",
                listOf(o("كِتَابُ الطَّالِبِ", "öğrencinin kitabı"), o("هٰذَا كِتَابُ الطَّالِبِ", "Bu, öğrencinin kitabıdır.")),
                s("“Öğrencinin kalemi” de.", "Sahip olan sonra gelir, sonu esredir.", "قَلَمُ الطَّالِبِ")),
            Adim("“Öğretmen” الْمُعَلِّمُ demektir:", listOf(o("بَيْتُ الْمُعَلِّمِ", "öğretmenin evi")),
                s("“Bu, öğretmenin kitabıdır” de.", "İkinci ismin sonu esre olur.", "هٰذَا كِتَابُ الْمُعَلِّمِ")),
            Adim("Kimin olduğunu “limen” ile sorarsın:", listOf(o("لِمَنْ هٰذَا الْكِتَابُ؟", "Bu kitap kimin?")),
                s("“Bu kalem kimin?” diye sor.", "“Limen” başa gelir, sorulan isim ال alır.", "لِمَنْ هٰذَا الْقَلَمُ")),
        )),
        Ders(6, "Ben, sen, o", listOf(
            Adim("Kişiyi söyleyip yanına ismi koyman yeter:",
                listOf(o("أَنَا طَالِبٌ", "Ben öğrenciyim. (erkek)"), o("أَنَا طَالِبَةٌ", "Ben öğrenciyim. (kadın)"), o("هُوَ مُعَلِّمٌ", "O öğretmendir. (erkek)")),
                s("Bir erkek için “O öğrencidir” de.", "Erkek için “huve” denir.", "هُوَ طَالِبٌ")),
            Adim("Kadın için “hiye” denir, isim ة alır:", listOf(o("هِيَ طَالِبَةٌ", "O öğrencidir. (kadın)")),
                s("Bir kadın için “O öğretmendir” de.", "“Öğretmen” de ة alır.", "هِيَ مُعَلِّمَةٌ")),
            Adim("“Sen” derken yine son hareke ayırır:", listOf(o("أَنْتَ طَالِبٌ", "Sen öğrencisin. (erkeğe)"), o("أَنْتِ طَالِبَةٌ", "Sen öğrencisin. (kadına)")),
                s("Bir erkeğe “Sen öğretmensin” de.", "Erkeğe “ente” denir, sonu üstündür.", "أَنْتَ مُعَلِّمٌ")),
        )),
        Ders(7, "Geçmiş zaman", listOf(
            Adim("Fiilin en yalın hali “o yaptı” demektir. Kadın içinse sonuna sakin ت gelir:",
                listOf(o("كَتَبَ", "Yazdı. (erkek)"), o("كَتَبَتْ", "Yazdı. (kadın)"), o("ذَهَبَ", "Gitti. (erkek)")),
                s("Bir kadın için “Gitti” de.", "Sondaki ت cezimlidir.", "ذَهَبَتْ")),
            Adim("“Ben” derken son harf cezimlenir ve ötreli ت gelir:", listOf(o("كَتَبْتُ", "Yazdım.")),
                s("“Gittim” de.", "Ben için ت ötrelidir.", "ذَهَبْتُ")),
            Adim("“Sen” derken ت erkeğe üstün, kadına esredir:", listOf(o("كَتَبْتَ", "Yazdın. (erkeğe)"), o("كَتَبْتِ", "Yazdın. (kadına)")),
                s("Bir kadına “Gittin” de.", "Kadına ت esrelidir.", "ذَهَبْتِ")),
        )),
        Ders(8, "Kim, neyi yaptı?", listOf(
            Adim("Fiille başlayan cümlede sıra şudur: fiil, yapan, yapılan. Yapanın sonu ötre, yapılanın sonu üstündür:",
                listOf(o("كَتَبَ الطَّالِبُ الدَّرْسَ", "Öğrenci dersi yazdı."), o("قَرَأَ الْمُعَلِّمُ الْكِتَابَ", "Öğretmen kitabı okudu.")),
                s("“Öğrenci kitabı okudu” de.", "Yapan ötre, yapılan üstün alır.", "قَرَأَ الطَّالِبُ الْكِتَابَ")),
            Adim("Şimdi yapanı değiştir:", listOf(o("كَتَبَ الْمُعَلِّمُ", "Öğretmen yazdı.")),
                s("“Öğretmen dersi yazdı” de.", "Önce fiil, sonra yapan, en sonda yapılan.", "كَتَبَ الْمُعَلِّمُ الدَّرْسَ")),
            Adim("Yapan kadınsa fiil de sonuna ت alır. Ardından ال gelince o ت esre ile bağlanır:", listOf(o("كَتَبَتِ الطَّالِبَةُ الدَّرْسَ", "Öğrenci (kadın) dersi yazdı.")),
                s("“Öğretmen (kadın) dersi yazdı” de.", "Fiilin sonuna ت gelir.", "كَتَبَتِ الْمُعَلِّمَةُ الدَّرْسَ")),
        )),
        Ders(9, "Nerede, nereye?", listOf(
            Adim("“İçinde” ve “üstünde” diyen küçük kelimeler ismin önüne gelir, ismin sonunu esre yapar:",
                listOf(o("الْمُعَلِّمُ فِي الْبَيْتِ", "Öğretmen evdedir."), o("الْكِتَابُ عَلَى الْمَكْتَبِ", "Kitap masanın üstündedir.")),
                s("“Kalem masanın üstündedir” de.", "“Alâ”dan sonra gelen isim esre alır.", "الْقَلَمُ عَلَى الْمَكْتَبِ")),
            Adim("“-e” için “ilâ”, “-den” için “min” denir:",
                listOf(o("ذَهَبَ الطَّالِبُ إِلَى الْمَدْرَسَةِ", "Öğrenci okula gitti."), o("مِنَ الْبَيْتِ", "evden")),
                s("“Öğretmen okula gitti” de.", "“İlâ”dan sonra gelen isim esre alır.", "ذَهَبَ الْمُعَلِّمُ إِلَى الْمَدْرَسَةِ")),
            Adim("İkisini bir cümlede kullanabilirsin:", listOf(o("ذَهَبْتُ مِنَ الْبَيْتِ إِلَى الْمَدْرَسَةِ", "Evden okula gittim.")),
                s("“Öğrenci okuldadır” de.", "“Fî”den sonra gelen isim esre alır.", "الطَّالِبُ فِي الْمَدْرَسَةِ")),
        )),
        Ders(10, "Şimdiki zaman", listOf(
            Adim("Süren ya da hep yapılan işte fiilin başına harf gelir: erkek için ي, kadın için ت:",
                listOf(o("يَكْتُبُ الطَّالِبُ الدَّرْسَ", "Öğrenci dersi yazıyor."), o("تَكْتُبُ الطَّالِبَةُ الدَّرْسَ", "Öğrenci (kadın) dersi yazıyor."), o("يَذْهَبُ", "Gidiyor. (erkek)")),
                s("“Öğretmen dersi yazıyor” de.", "Erkek için fiil ي ile başlar.", "يَكْتُبُ الْمُعَلِّمُ الدَّرْسَ")),
            Adim("“Ben” için elif gelir:", listOf(o("أَذْهَبُ إِلَى الْمَدْرَسَةِ", "Okula gidiyorum.")),
                s("“Dersi yazıyorum” de.", "Ben için fiil elifle başlar, ders üstün alır.", "أَكْتُبُ الدَّرْسَ")),
            Adim("“Biz” için nun gelir:", listOf(o("نَكْتُبُ الدَّرْسَ", "Dersi yazıyoruz.")),
                s("“Okula gidiyoruz” de.", "Biz için fiil nun ile başlar.", "نَذْهَبُ إِلَى الْمَدْرَسَةِ")),
        )),
    )

    fun kimlik(ders: Int, adim: Int) = "h$ders.${adim + 1}"

    /** Kaydedilmiş soru kimliğinden soru; ders değişip o adım kalktıysa null. */
    fun soru(kimlik: String): Soru? = Regex("^h(\\d+)\\.(\\d+)$").find(kimlik)?.let { m ->
        hepsi.firstOrNull { it.no == m.groupValues[1].toIntOrNull() }?.adimlar?.getOrNull((m.groupValues[2].toIntOrNull() ?: 0) - 1)?.soru
    }
}
