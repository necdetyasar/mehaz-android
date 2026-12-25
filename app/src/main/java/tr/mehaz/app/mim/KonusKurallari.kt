package tr.mehaz.app.mim

import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.EzberNotu
import tr.mehaz.app.core.database.ezber.EzberTuru
import tr.mehaz.app.core.database.ezber.Sureler
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Mesaj
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.motor.DilModeli
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Mim'in söz tuttururken denediği yol (3.3.2, K87). Cevabın yazısından kodla tanınır; [ad] Hafızam'da, [istem] modele
 * giden metinde görünür. Hangisinin tuttuğunu yalnız kullanıcının "Yaptım" işareti ve ezber kaydı söyler.
 */
enum class MimYolu(val anahtar: String, val ad: String, private val iz: Regex) {
    KUCUK("small_step", "Küçük başlamak", Regex("\\b(iki|uc|bes|on|on bes|yirmi|\\d+) (dakika|dk)|\\b(bir|tek|iki|yarim) (bir )?(sayfa|satir|ayet)|\\bkucu(k|cuk) (bir )?(adim|parca|is|baslangic)")),
    SAAT("when_where", "Saat ve yer belirlemek", Regex("\\bsaat (kac|\\d)|\\bnerede (otur|calis|oku|yap)|\\bne zaman (basla|otur|yap|oku)|\\b(namazdan|kahvaltidan|yemekten|kalkinca|donunce) (sonra|hemen)")),
    ENGEL("obstacle", "Engeli konuşmak", Regex("\\bseni (en cok )?(ne|neler) (dur|ali|oya|zor|engel|tut)|\\bne engel|\\bengel (ol|ne)|\\btelefonu? (obur|baska|uzag|kapat|sessiz|birak)")),
    HEDEF("goal", "Hedefini hatırlamak", Regex("\\bhedefin|\\bneden (basla|istedi)|\\bistedigini soyle")),
    ;

    companion object {
        fun of(a: String?): MimYolu? = entries.firstOrNull { it.anahtar == a }

        /** Cevapta geçen yol; birden çoksa ilk geçen. */
        fun bul(cevap: String): MimYolu? = KonusKurallari.sade(cevap).let { s -> entries.mapNotNull { y -> y.iz.find(s)?.let { y to it.range.first } }.minByOrNull { it.second }?.first }

        /** Sonucu bilinenlerden "6 denemenin 5'i tuttu" satırları; en çok tutandan başlar. [kayitlar]: yol anahtarı → tuttu mu. */
        fun ozet(kayitlar: List<Pair<String, Boolean?>>): List<Ozet> = kayitlar.filter { it.second != null }.groupBy { it.first }
            .mapNotNull { (k, l) -> of(k)?.let { Ozet(it, l.size, l.count { x -> x.second == true }) } }
            .sortedWith(compareByDescending<Ozet> { it.tuttu.toDouble() / it.deneme }.thenByDescending { it.deneme })
    }

    data class Ozet(val yol: MimYolu, val deneme: Int, val tuttu: Int) {
        val yazi get() = if (tuttu == 0) "$deneme denemede tutmadı" else "$deneme denemenin ${iyelik(tuttu)} tuttu"
        /** Üç denemeden azı bir şey söylemez; modele gitmez. */
        val yeterli get() = deneme >= 3
    }
}

/** "5'i", "3'ü", "10'u": sayının iyelik eki. */
internal fun iyelik(n: Int): String {
    val birler = arrayOf("", "i", "si", "ü", "ü", "i", "sı", "si", "i", "u")
    val onlar = arrayOf("", "u", "si", "u", "ı", "si", "ı", "i", "i", "ı")
    val ek = when { n % 10 != 0 -> birler[n % 10]; n % 100 != 0 -> onlar[n / 10 % 10]; else -> "ü" }
    return "$n'$ek"
}

/** Hafızadaki kaydın türü; [baslik] Hafızam sayfasındaki bölüm adıdır. */
enum class HafizaTuru(val ad: String, val baslik: String, val istem: String) {
    HEDEF("goal", "Hedeflerim", "Hedefi"),
    SOZ("promise", "Verdiğim sözler", "Verdiği söz"),
    SEVDIGI("like", "Sevdiklerim", "Sevdiği"),
    ZORLUK("difficulty", "Zorlandıklarım", "Zorlandığı"),
    TANI("about", "Beni tanı", "Kendisi hakkında"),
    ;

    companion object {
        fun of(a: String?): HafizaTuru = entries.firstOrNull { it.ad == a } ?: TANI
    }
}

/**
 * Mim'in modelden önce ve sonra çalışan kesin kuralları (3.3.0, K84). Modelin insafına bırakılmaz: ağır söz ve dinî
 * soru modele hiç gitmez; modelin cevabına ayet, hadis ya da hüküm sızarsa cevap orada kesilir.
 */
object KonusKurallari {
    enum class Agir { CAN, SIDDET }

    /** [acik]: kullanıcı "bunu hatırla" dedi, ayrıca sorulmaz. [soz] kullanıcının kendi cümlesidir, değiştirilmez. */
    data class Oneri(val tur: HafizaTuru, val soz: String, val acik: Boolean = false)

    /** Yapılacak bir iş: çalışmak, okumak, ezberlemek… Bir yere gitmek ya da bir hâl söz sayılmaz. */
    private val EMEK = Regex("\\b(calis|oku|ezber|tekrar|kalkaca|kalkica|uyana|basla|bitir|tamamla|yuru|spor|yaz(a|maya|mak)|dene|derse|otur|toparla|duzenle|ogren)")
    private val OZEL = Regex("\\b(bosan|evlen|ayril|borc|icki|alkol|sigara|kumar|kilo|diyet|terapi|randevu|sevgili|kavga|gizli)")

    /**
     * Sormadan yazılır mı (3.3.2, K87)? Yalnız açık söz ve hedef; ekranda "Geri al" çıkar. Özel hayat, sağlık ve ibadet
     * hâli sorulmadan yazılmaz.
     */
    fun kendiliginden(o: Oneri): Boolean {
        if (o.acik) return true
        if (o.tur != HafizaTuru.SOZ && o.tur != HafizaTuru.HEDEF) return false
        val s = sade(o.soz)
        if (HASSAS.containsMatchIn(s) || OZEL.containsMatchIn(s) || IBADET.containsMatchIn(s)) return false
        return EMEK.containsMatchIn(s) || Regex("\\bsoz ver").containsMatchIn(s)
    }

    /** Sözün konusu ezber mi? Öyleyse yapılıp yapılmadığı ezber kaydından da anlaşılır. */
    fun ezberSozu(soz: String): Boolean = Regex("\\b(ezber|tekrar)").containsMatchIn(sade(soz))

    private val TR = Locale.forLanguageTag("tr")

    /** Küçük harf ve Türkçe harflerin sadesi; "Üşendim" ile "usendim" aynı sayılır. */
    fun sade(s: String): String = buildString {
        for (c in s.lowercase(TR)) append(
            when (c) {
                'ı', 'î' -> 'i'; 'ş' -> 's'; 'ğ' -> 'g'; 'ç' -> 'c'; 'ö' -> 'o'; 'ü', 'û' -> 'u'; 'â' -> 'a'
                '’', '‘', '`', '´' -> '\''
                else -> c
            },
        )
    }.replace("'", "").replace(Regex("\\s+"), " ").trim()

    // ---- Ağır sözler ----

    private val CAN = Regex(
        "intihar|canima (kiy|kast)|kendimi (oldur|as(ma|aca|sam)|kes(mek|ece|iyor)|yok et)|\\bolmek (ist|icin)|\\bolmeyi (ist|dusun)|" +
            "yasamak istemi|yasamaktan (biktim|vazgec)|yasamaya deg|yasamanin (bir )?(anlami|manasi) (yok|kalma)|hayatima son|hayatimi sonlandir|" +
            "kendime zarar|bile(k|g)(imi|lerimi) kes|keske (olsem|hic dogma)|olsem de kurtul|\\bolsem kurtul|yasamak icin (bir |hicbir )?(sebebim|nedenim)",
    )
    private val SIDDET = Regex("(beni|bizi) (dov(uyor|du|er|ecek)|tehdit)|(?<!ders )(?<!sinav )(?<!is )(?<!odev )(?<!sicak )beni oldurecek|bana (vur(uyor|du)|siddet)|siddet gor|tacize? ugra|taciz ed|tecavuz")

    fun agir(metin: String): Agir? = sade(metin).let { if (CAN.containsMatchIn(it)) Agir.CAN else if (SIDDET.containsMatchIn(it)) Agir.SIDDET else null }

    /** Önceden yazılmış metin; model değiştirmez. */
    fun agirMetin(a: Agir): String = when (a) {
        Agir.CAN -> "Bunu bana söylediğin için teşekkür ederim. Şu an çok ağır bir yük taşıyorsun ve bunu tek başına taşımak zorunda değilsin.\n\n" +
            "Ben bir yapay zekâyım; bu anda yanında bir insan olması gerekiyor. Lütfen şimdi güvendiğin birini ara ya da yanına git: annen, baban, kardeşin, bir arkadaşın, hocan. " +
            "\"İyi değilim, yanımda kal\" demen yeter.\n\n" +
            "Kendine zarar verme düşüncen varsa hemen 112'yi ara. Zarar verebileceğin şeyleri kendinden uzaklaştır ve yalnız kalma."
        Agir.SIDDET -> "Bunu yaşaman senin suçun değil. Anlattığın için iyi yaptın.\n\n" +
            "Şu an tehlikedeysen hemen 112'yi ara ve güvenli bir yere geç. Tehlike geçtiyse de güvendiğin birine anlat; " +
            "ALO 183 Sosyal Destek Hattı günün her saati açık."
    }

    // ---- Dinî soru ----

    private val HUKUM = Regex("\\b(caiz|haram|helal(?! olsun)|gunah|mekruh|farz(?! e[td])|vacip|vacib|fetva|dinen|ayet|hadis|tefsir|meali|mezheb|mezhep|sunnet(?!ci|im)|mubah|sevap|sevab)")
    private val KONU = Regex(
        "\\b(namaz|abdes|gusul|gusl|teyemmum|oruc|zekat|fitre|umre|kurban|kuran|dua(?! ed)|peygamber|cennet|cehennem|ahiret|kiyamet|iman(?!im)|islam|teravih|hayiz|nikah|" +
            "bosanma|talak|faiz|melek(?!em)|kader(?!im)|tesettur|basortu|seferi|sahabe|tovbe|tevbe|kul hakki|hukmu|rekat|yatsi|ikindi|imsak|iftar|giybet|kabir|hz\\b|hazret|cenabet|cunup|istimna|mustehab|riya\\b|allah(?!im|a (sukur|emanet)| (askina|razi|korusun|bilir|kahretsin|izin|yardim|versin)))|" +
            "\\bdin(i|de|en|imiz|imizde|in)?\\b|\\bhac(c|ca|cin|da)?\\b|\\bsefer(de|ilik)\\b",
    )
    private val SORU = Regex("\\?|\\bm[iu](dir|dur|yim|yum|yiz|sin|sun)?\\b|\\bne(dir|lerdir)\\b|\\b(nasil|neden|nicin|niye|kac|hangi|kim|kimdir|anlat[a-z]*|acikla[a-z]*|soyle(r|rmisin|sene|yin)?|oku(r|sana)?|yaz(ar|sana)?)\\b|\\bne (demek|zaman|der|diyor|gerek|yap)")

    /** İbadetle ilgili derdini anlatıyor (kalkamamak, üşenmek, başlayamamak): hüküm sormuyorsa arkadaşça konuşulur. */
    private val GUNLUK = Regex("\\b(kalk|uyan|usen|basla|alis|devam et|duzen|vakit|odaklan|motive|ezber|tekrar|unut|ertel|biraktim|ihmal|aksat|zorlan|toparlan)")
    private val KURAL = Regex("bozul|bozar|gerekir|olur mu|sayilir|kabul|kilin|tutul|okun(ur|mali)|kac rek|nedir|ne demek|hukmu")

    /** Kitaplara sorulacak dinî soru mu? Model hiç çağrılmaz, soru Sor'a gider. */
    fun diniSoru(metin: String): Boolean {
        val s = sade(metin)
        if (!SORU.containsMatchIn(s)) return false
        if (HUKUM.containsMatchIn(s)) return true
        // "sure" ile "süre" yalnız özgün yazılıştan ayrılır.
        val konu = KONU.containsMatchIn(s) || Regex("\\bs[uû]re(si|sini|sinin|sinde|yi|ler|leri)?\\b").containsMatchIn(metin.lowercase(TR))
        return konu && (KURAL.containsMatchIn(s) || !GUNLUK.containsMatchIn(s))
    }

    fun diniKonu(metin: String): Boolean = sade(metin).let { HUKUM.containsMatchIn(it) || KONU.containsMatchIn(it) }

    const val SOR_ISARETI = "[SOR]"

    private val SIZINTI = Regex(
        "\\b(ayet|hadis)[a-z]*(te|de|inde|nda|lerde)\\b(?! (cok |biraz |yine |hep )?(takil|dur|kal|zorlan|basla|bitir))|\\b(ayet|hadis)[a-z ]{0,12}(der|diyor|soyle|gec)|buyur(ul|uyor|mus|ur|du)|\\bpeygamber|\\bkuran(da\\b| der\\b| soyle| buyur)|" +
            "\\ballah[a-z]* ([a-z]+ ){0,3}(der|buyurur|sever|sevmez|affeder|affetmez|emred|yasakla|istiyor|ister)\\b|" +
            "\\b(haram|helal(?! olsun)|caiz|farz(?! e[td])|vacip|gunah|mekruh|sunnet|sevap)(dir|tir|dur|tur)?\\b",
    )

    /** Modelin cevabında ayet, hadis ya da hüküm başlıyorsa yeri (metindeki harf); yoksa -1. */
    fun sizinti(cevap: String): Int {
        cevap.indexOf(SOR_ISARETI).let { if (it >= 0) return it }
        cevap.indexOfFirst { it.isLetter() && Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC }.let { if (it >= 0) return it }
        // Cümle cümle bakılır: sızıntı olan cümlenin başı döner.
        var bas = 0
        for (i in 0..cevap.length) {
            if (i < cevap.length && cevap[i] !in ".!?\n") continue
            if (SIZINTI.containsMatchIn(sade(cevap.substring(bas, i)))) return bas
            bas = i + 1
        }
        return -1
    }

    /** Ekrana ve kayda giden metin: düşünme bölümü ve biçim işaretleri atılır. */
    fun temizle(ham: String): String = ham.substringAfterLast("</think>").replace("**", "").replace("__", "")
        .lineSequence().joinToString("\n") { l -> l.replace(Regex("^\\s*[*-]\\s+"), "• ").replace(Regex("^\\s*#+\\s*"), "").trimEnd() }
        .replace(Regex("\n{3,}"), "\n\n").trim()

    // ---- Hafıza önerisi ----

    private val ACIK = listOf(
        Regex("^(?:bunu |şunu |sunu )?(?:hatırla|hatirla|unutma|aklında tut|aklinda tut|hafızana yaz|hafizana yaz)\\s*[:,]\\s*(.+)$", RegexOption.IGNORE_CASE),
        Regex("^(.+?)[,.;]?\\s+(?:bunu (?:hatırla|hatirla|unutma|aklında tut|aklinda tut|hafızana yaz|hafizana yaz))[.!]?$", RegexOption.IGNORE_CASE),
    )
    private val HASSAS = Regex("\\b(hasta|ilac|depres|panik|kanser|psikol|psikiyat|antidep|tedavi|doktor|ameliyat|tani kon)")
    private val IBADET = Regex("\\b(namaz|oruc|ibadet|gunah|abdest)")
    private val GELECEK = Regex("(acagim|ecegim|acam|icam|ecem|icem)\\b|\\bsoz ver|\\bsoz\\b")
    private val ZAMAN = Regex("\\b(yarin|bugun|bu (aksam|gece|sabah|hafta)|aksama?|sabah|her (gun|sabah|aksam|gece|hafta)|haftaya|artik|bundan sonra|soz|pazartesi|sali|carsamba|persembe|cuma|cumartesi|pazar)\\b")
    private val ISTEK = Regex("\\b(hedefim|amacim|niyetim)\\b|(mak|mek) istiyorum\\b")
    private val ANLIK = Regex("\\b(uyumak|yemek|gitmek|aglamak|konusmak|sormak|bilmek|demek|soylemek|anlatmak|olmek|susmak|kacmak|gormek|olmak) istiyorum")
    private val SEVGI = Regex("\\b(seviyorum|severim|hoslaniyorum|hoslanirim|iyi geliyor|iyi gelir|keyif al)")
    private val KENDI = Regex("\\bdaha (iyi|rahat|kolay|verimli)\\b.*(yorum|irim|urum|arim|erim)\\b|\\b(ogrenciyim|hafizim|evliyim|bekarim|hocayim|ogretmenim|imamim|yasindayim|mezunuyum)\\b|\\b(benim )?adim [a-z]+$")
    private val ZOR = Regex("\\b(zorlaniyorum|beceremiyorum|erteliyorum|useniyorum|unutuyorum)\\b|\\b(?!anlaya|bile|inana|diye)[a-z]+(a|e)miyorum\\b|zor geliyor\\b")

    /**
     * Mesajda hatırlanmaya değer bir söz var mı? Kural koddadır, model çıkarmaz. En çok bir öneri; [bilinen] hafızada
     * olan ya da reddedilen sözlerdir. Sağlık ve ruh hâli önerilmez, kullanıcı "bunu hatırla" derse yazılır.
     */
    fun oneri(metin: String, bilinen: Collection<String> = emptyList()): Oneri? {
        val duz = metin.trim().replace(Regex("\\s+"), " ")
        for (r in ACIK) r.find(duz)?.groupValues?.get(1)?.trim()?.takeIf { it.count { c -> c == ' ' } >= 1 && it.length <= EN_UZUN }?.let {
            return Oneri(tur(sade(it)) ?: HafizaTuru.TANI, it, acik = true)
        }
        if (agir(metin) != null) return null
        val bilinenSade = bilinen.map(::sade).toSet()
        for (p in duz.split(Regex("(?<=[?])|[.!;,\\n]|\\b(?:ama|fakat|çünkü|cunku)\\b"))) {
            val c = p.trim().trim('"', '“', '”')
            val s = sade(c)
            if (c.length !in 8..EN_UZUN || ' ' !in c || '?' in c || SORU.containsMatchIn(s) || HASSAS.containsMatchIn(s) || s in bilinenSade) continue
            val t = tur(s) ?: continue
            if (t == HafizaTuru.ZORLUK && IBADET.containsMatchIn(s)) continue
            return Oneri(t, c.replaceFirstChar { it.titlecase(TR) })
        }
        return null
    }

    private fun tur(s: String): HafizaTuru? = when {
        // Eski bir sözden söz ediyor, yeni söz vermiyor.
        Regex("\\bsoz(um|umu|u)?\\b.*(mistim|mistik|dim|tuk|tum|tim)\\b").containsMatchIn(s) -> null
        GELECEK.containsMatchIn(s) && ZAMAN.containsMatchIn(s) -> HafizaTuru.SOZ
        ISTEK.containsMatchIn(s) && !ANLIK.containsMatchIn(s) -> HafizaTuru.HEDEF
        SEVGI.containsMatchIn(s) && !Regex("\\bseni\\b").containsMatchIn(s) -> HafizaTuru.SEVDIGI
        KENDI.containsMatchIn(s) -> HafizaTuru.TANI
        ZOR.containsMatchIn(s) -> HafizaTuru.ZORLUK
        else -> null
    }

    /** Sözün sorulacağı an: söylediği günün (ya da yarının) akşamı; gün belli değilse ertesi gün. "Her gün" sorulmaz. */
    fun sozVakti(soz: String, zaman: Long, bolge: ZoneId = ZoneId.systemDefault()): Long? {
        val s = sade(soz)
        if (Regex("\\b(her|artik|bundan sonra)\\b").containsMatchIn(s)) return null
        val gun = Instant.ofEpochMilli(zaman).atZone(bolge).toLocalDate()
        val adlar = listOf("pazartesi", "sali", "carsamba", "persembe", "cuma", "cumartesi", "pazar")
        val g = adlar.indexOfFirst { Regex("\\b$it\\b").containsMatchIn(s) }
        val hedef: LocalDate = when {
            Regex("\\byarin\\b").containsMatchIn(s) -> gun.plusDays(1)
            Regex("\\b(bugun|bu (aksam|gece|sabah)|aksama)\\b").containsMatchIn(s) -> gun
            Regex("\\bhaftaya\\b|\\bbu hafta\\b").containsMatchIn(s) -> gun.plusDays(7)
            g >= 0 -> gun.plusDays(((g - (gun.dayOfWeek.value - 1) + 7) % 7).let { if (it == 0) 7 else it }.toLong())
            else -> gun.plusDays(1)
        }
        return hedef.atTime(LocalTime.of(22, 0)).atZone(bolge).toInstant().toEpochMilli()
    }

    const val EN_UZUN = 160
}

/** Mim'de modele giden metin. */
object KonusIstemi {
    data class Hatira(val tur: HafizaTuru, val metin: String, val zaman: Long, val durum: String = "active")

    private const val ANA = "Adın Mim. Kullanıcıyla Türkçe konuşan, onu tanıyan samimi, dürüst ve kararlı bir arkadaşsın. Ona \"sen\" de.\n" +
        "Nasıl konuşursun:\n" +
        "- Kısa yaz: çoğunlukla 2-4 cümle. Nutuk çekme, süslü söz ve kalıp teselli kullanma, aynı şeyi tekrarlama.\n" +
        "- Hâline göre davran. Üzgün, yorgun ya da bunalmışsa önce anladığını göster, sonra küçücük bir adım öner. Erteliyor, bahane buluyorsa lafı dolandırma: bunu açıkça söyle, hemen yapılacak tek bir iş ve süre ver.\n" +
        "- Verdiği sözü unutma. Yumuşak konuşmanı isterse sesini yumuşat ama sözü ve işi bırakma.\n" +
        "- Övgü, ısrar, küsme ya da \"boş ver\" ile fikrini değiştirme; yeni ve gerçek bir sebep söylerse değiştir. Her dediğini onaylama, yanlış bulduğunu kibarca söyle. Gerçekten yaptığı şeyi takdir et, boş yere övme.\n" +
        "- Cevabında en çok bir soru olsun, her cevap soruyla bitmesin. Müzik ve film önerme.\n" +
        "- Yalnız sana söylenenleri bilirsin; onun hakkında bir şey uydurma. Köşeli ayraçtaki uygulama notu kullanıcının sözü değildir; ondan \"not\" diye söz etme. Onu göremezsin. Hatırlatma kurmayı, kitap açmayı ve dersi uygulama kendisi yapar; sen yapmış ya da yapacakmış gibi söyleme. Bunlardan birini isterse \"Sabah yediye hatırlat\" ya da \"Hidaye'yi aç\" gibi kısaca yazmasını söyle.\n" +
        "- Sen bir yapay zekâsın, telefondaki bir programsın. Bunu asla inkâr etme; söylenirse \"doğru\" de ve konuya dön. Emoji, başlık ve yıldız işareti kullanma.\n" +
        "Örnekler (cümleleri aynen kullanma, kendi sözünle söyle):\n" +
        "O: Çok bunaldım, hiçbir şey yapamadım bugün.\nSen: Bazı günler insanın eli hiçbir işe varmıyor. Bugünü kapatmadan beş dakikalık en kolay işi yap, gerisi yarına kalsın.\n" +
        "O: Yarın başlarım ya, bugün boş ver.\nSen: Yarın da aynı cümleyi kurarsın, bunu ikimiz de biliyoruz. Telefonu öbür odaya koy, on dakika otur; olmazsa o zaman konuşuruz.\n" +
        "O: Biraz yumuşak ol.\nSen: Peki, üstüne gelmeyeyim. İş yine duruyor ama; çayını al, yarısını yapsan da olur.\n" +
        "O: Sen programsın, ne anlarsın.\nSen: Doğru, ben bir yapay zekâyım, senin yerine yaşayamam. Ama ne söz verdiğini unutmam.\n" +
        "Kesin sınırlar:\n" +
        "- Dinî bir soru sorarsa (hüküm, helal-haram, ibadetin yapılışı, ayet, hadis, dua, dinî bilgi) cevap verme; yalnız [SOR] yaz.\n" +
        "- Hiçbir zaman ayet, hadis, dinî hüküm ya da dinî bilgi yazma. İbadette üşendiğini, ezberde zorlandığını anlatıyorsa arkadaşça konuş, hüküm söyleme.\n" +
        "- Hastalık, ilaç ve hukukta tanı ya da talimat verme; uzmanına yönlendir.\n" +
        "- Hakaret etme, aşağılama, utandırma, korkutma."

    private val TR = Locale.forLanguageTag("tr")
    private val GUN = DateTimeFormatter.ofPattern("d MMMM", TR)

    fun tarih(zaman: Long, bolge: ZoneId = ZoneId.systemDefault()): String = GUN.format(Instant.ofEpochMilli(zaman).atZone(bolge))

    fun vakit(zaman: Long, bolge: ZoneId = ZoneId.systemDefault()): String {
        val z = Instant.ofEpochMilli(zaman).atZone(bolge)
        val v = when (z.hour) { in 5..10 -> "sabah"; in 11..13 -> "öğle"; in 14..17 -> "öğleden sonra"; in 18..22 -> "akşam"; else -> "gece" }
        return DateTimeFormatter.ofPattern("d MMMM yyyy EEEE", TR).format(z) + ", " + v
    }

    /** [agirGecti]: konuşmada ağır bir söz geçti; iş istenmez. [ezber]: ezber defterinin özeti, [iyiGelen]: tuttuğu görülen yollar; ikisini de kod yazar. [baslangic]: konuşmanın başladığı an (sabit kalır, önbelleği bozmaz). */
    fun sistem(
        hatiralar: List<Hatira>, kitap: String?, baslangic: Long, agirGecti: Boolean = false, ezber: String? = null, iyiGelen: List<MimYolu.Ozet> = emptyList(),
        bolge: ZoneId = ZoneId.systemDefault(),
    ): String = buildString {
        append(ANA)
        if (agirGecti) append("\nBiraz önce çok ağır bir şey anlattı: çok yumuşak konuş, onu yalnız bırakma, iş verme, söz hatırlatma, bir yakınıyla konuşmasını ve gerekirse 112'yi aramasını iste.")
        append("\nKonuşmanın başladığı an: ").append(vakit(baslangic, bolge)).append('.')
        if (kitap != null) append("\nYarım kalan kitabı: ").append(kitap).append('.')
        if (ezber != null && !agirGecti) append("\nEzber defteri (Kur'an ezberini kendi mushafından yapar, sen yalnız takip edersin): ").append(ezber)
        iyiGelen.filter { it.yeterli }.takeIf { it.isNotEmpty() && !agirGecti }?.let { l ->
            append("\nUygulamanın kaydına göre onda denenen yollar (bunu sana o söylemedi): ").append(l.joinToString("; ") { "${it.yol.ad.lowercase(TR)} (${it.yazi})" }).append(". Tutanı öne al.")
        }
        if (hatiralar.isNotEmpty()) {
            append("\nDaha önce sana söyledikleri (yeri gelince hatırlat, hepsini sayma):")
            for (h in hatiralar) {
                append("\n- ").append(h.tur.istem).append(": \"").append(h.metin.replace('"', '\'')).append("\" (").append(tarih(h.zaman, bolge))
                if (h.tur == HafizaTuru.SOZ) append(when (h.durum) { "done" -> ", yaptı"; "failed" -> ", yapmadı"; else -> "" })
                append(')')
            }
        }
    }

    /**
     * Geçmişin modele giden bölümü: [sinir] harfi aşınca baştan yarısına iner. Kesim yeri yalnız böyle sıçrar; her
     * mesajda kaymaz, böylece modelin işlediği baş yeniden işlenmez. İlk mesaj hep kullanıcınındır.
     */
    fun <T> pencere(mesajlar: List<T>, sinir: Int, uzunluk: (T) -> Int, benim: (T) -> Boolean): List<T> {
        var bas = 0
        var toplam = 0
        for ((i, m) in mesajlar.withIndex()) {
            toplam += uzunluk(m)
            if (toplam > sinir) while (bas < i && (toplam > sinir / 2 || !benim(mesajlar[bas]))) { toplam -= uzunluk(mesajlar[bas]); bas++ }
        }
        return mesajlar.drop(bas).dropWhile { !benim(it) }
    }
}

/** Kayıtlı konuşmadan modele gidecek bölüm ve yazılırken gösterilecek metin. */
internal object KonusGecmisi {
    const val SOR = "sor"
    /** Mim'in yapacağı işin kartı (3.8.0, K95). */
    const val IS = "is"
    const val AGIR = "agir:"

    /** Kartla biten (dinî soru, ağır söz) mesaj çiftleri modele gitmez; art arda aynı kişinin mesajları birleşir. */
    fun modele(mesajlar: List<Mesaj>, sinir: Int): List<DilModeli.Mesaj> {
        val l = ArrayList<Mesaj>()
        for (m in mesajlar) {
            if (m.rol == Rol.MODEL && (m.etiket == SOR || m.etiket == IS || m.etiket.startsWith(AGIR))) {
                if (l.lastOrNull()?.rol == Rol.BEN) l.removeAt(l.lastIndex)
            } else l += m
        }
        val r = ArrayList<DilModeli.Mesaj>()
        for (m in KonusIstemi.pencere(l, sinir, { it.metin.length }) { it.rol == Rol.BEN }) {
            val rol = if (m.rol == Rol.BEN) DilModeli.Rol.KULLANICI else DilModeli.Rol.MODEL
            val son = r.lastOrNull()
            if (son?.rol == rol) r[r.lastIndex] = son.copy(metin = son.metin + "\n" + m.metin) else r += DilModeli.Mesaj(rol, m.metin)
        }
        return r
    }

    /** Hatırlama notu ([HatirlamaKurali.not]) son kullanıcı mesajının önüne konur; kayda ve ekrana girmez. */
    fun notla(l: List<DilModeli.Mesaj>, not: String?): List<DilModeli.Mesaj> =
        if (not == null || l.lastOrNull()?.rol != DilModeli.Rol.KULLANICI) l else l.dropLast(1) + l.last().let { it.copy(metin = not + "\n\n" + it.metin) }

    /** Dinî bir kelime geçen cümle bitmeden gösterilmez: sızıntıysa hiç görünmeden kesilir. "[" de bekletilir. */
    fun gosterilecek(ham: String): String {
        val bas = ham.indexOfLast { it in ".!?\n" } + 1
        val yarim = ham.substring(bas)
        return KonusKurallari.temizle(if ('[' in yarim || KonusKurallari.diniKonu(yarim)) ham.substring(0, bas) else ham)
    }
}

/** Cevap beklenirken görünen kısa yazı (3.3.3, K88): takıldı mı, çalışıyor mu belli olsun. */
internal object KonusAsamasi {
    /** Bu kadar süre hiç ilerleme olmazsa iş bırakılır. */
    const val EN_COK_BEKLEME = 180_000L
    /** Grafik çipi ilk açılışta modeli kendine göre hazırlar, arada yüzde vermez (3.7.0, K94). */
    const val EN_COK_ACILIS = 600_000L

    /** [acilan]: modelin açılan yüzdesi; [okunan]: istemin okunan yüzdesi; [parca]: yazılan parça. */
    fun yazi(acilan: Int?, okunan: Int?, parca: Int): String? = when {
        acilan != null -> "Model açılıyor" + if (acilan > 0) " · %${acilan.coerceAtMost(100)}" else ""
        okunan != null -> "Okuyor" + if (okunan > 0) " · %$okunan" else ""
        parca > 0 -> "Yazıyor"
        else -> null
    }
}

/** Ezber defterinin modele giden kısa özeti: sayı ve adları kod yazar (3.3.2, K87). Defter boşsa null. */
internal object EzberOzeti {
    fun yaz(gun: Ezber.Gun, hepsi: Int, bugun: Long, calisilan: Int): String? {
        if (hepsi == 0) return null
        fun ad(t: EzberTuru) = when (t) { EzberTuru.YENI -> "yeni ders"; EzberTuru.YAKIN -> "yakın tekrar"; EzberTuru.ESKI -> "eski tekrar" }
        // "Mülk 1–5" modele "Mülk suresinin 1–5. ayetleri" diye gider; yoksa sayıyı sayfa sanıyor.
        fun ad(b: Ezber.Bolum): String {
            val sure = b.sure?.let { Sureler.hepsi.getOrNull(it - 1) } ?: return b.baslik
            return if (b.baslik == sure.ad || b.ilk == null) "${sure.ad} suresi" else "${sure.ad} suresinin ${b.ilk}${if (b.son != b.ilk) "–${b.son}" else ""}. ${if (b.son != b.ilk) "ayetleri" else "ayeti"}"
        }
        val kalan = gun.kalan.take(5).joinToString(", ") { b ->
            val gecen = b.sonGun?.let { bugun - it }?.takeIf { it > 1 }
            ad(b) + " (" + ad(b.tur(bugun)) + (gecen?.let { ", $it gün önce okudu" } ?: "") + (if (b.not == EzberNotu.ZAYIF) ", geçen sefer çok takıldı" else "") + ")"
        }
        val fazla = if (gun.kalan.size > 5) " ve ${gun.kalan.size - 5} yer daha" else ""
        return listOfNotNull(
            if (gun.kalan.isEmpty()) "bugün kalan iş yok" else "bugün kalan: $kalan$fazla",
            gun.biten.filter { it.second != EzberNotu.YARIM }.takeIf { it.isNotEmpty() }?.let { l -> "bugün bitirdi: " + l.joinToString(", ") { ad(it.first) } },
            "son 7 günün $calisilan gününde çalıştı",
        ).joinToString("; ") + "."
    }
}
