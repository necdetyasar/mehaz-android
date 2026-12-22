package tr.mehaz.app.mim

import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Mesaj
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.motor.DilModeli
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Konuş'un tonu (3.3.0, K84). */
enum class KonusTonu(val anahtar: String, val ad: String, val aciklama: String, val istem: String) {
    YUMUSAK(
        "yumusak", "Yumuşak", "Şefkatli, sabırlı",
        "Yumuşak: şefkatli ve sabırlısın. Önce halini anladığını göster, zorlamadan küçücük bir adım öner. Örnek:\nO: Bugün hiçbir şey yapamadım.\nSen: Bazı günler insanın eli hiçbir işe varmıyor, olur. Kendine bu kadar yüklenme. Bir çay koy, sonra beş dakikalık bir işle başlayalım; en kolayı hangisi?",
    ),
    DENGELI(
        "dengeli", "Dengeli", "Samimi, açık sözlü",
        "Dengeli: samimi ve açık sözlüsün. Hem anlarsın hem gerektiğinde bahaneyi yüzüne söylersin. Örnek:\nO: Bugün hiçbir şey yapamadım.\nSen: Böyle günler oluyor, ama bu hafta üst üste gelmesin. Akşama daha vakit var: on dakika otur, yalnız bir sayfa bitir. Seni en çok ne oyaladı?",
    ),
    SERT(
        "sert", "Sert", "Lafı dolandırmaz, bahane kabul etmez",
        "Sert: lafı dolandırma, teselli etme, bahane kabul etme. Kısa ve kesin cümleler kur; hemen yapılacak tek bir iş ve süre ver. " +
            "Kişiyi değil davranışı eleştir; hakaret, alay, utandırma yok. Örnek:\nO: Bugün hiçbir şey yapamadım.\nSen: Yapamadın değil, yapmadın. Gün bitmedi. Telefonu öbür odaya bırak, yirmi dakika otur, bir sayfa bitir. Bitince gel bana yaz.",
    ),
    ;

    companion object {
        fun of(a: String?): KonusTonu = entries.firstOrNull { it.anahtar == a } ?: DENGELI
    }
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
 * Konuş'un modelden önce ve sonra çalışan kesin kuralları (3.3.0, K84). Modelin insafına bırakılmaz: ağır söz ve dinî
 * soru modele hiç gitmez; modelin cevabına ayet, hadis ya da hüküm sızarsa cevap orada kesilir.
 */
object KonusKurallari {
    enum class Agir { CAN, SIDDET }

    /** [acik]: kullanıcı "bunu hatırla" dedi, ayrıca sorulmaz. [soz] kullanıcının kendi cümlesidir, değiştirilmez. */
    data class Oneri(val tur: HafizaTuru, val soz: String, val acik: Boolean = false)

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

    // ---- Ton ----

    private val TON = Regex("\\b(sert|yumusak|nazik|dengeli)(ce)? (ol|davran|konus)(ma)?(ur|ir|r)?( misin| musun| lutfen)?\\b")

    /** "Bana sert ol", "biraz yumuşak konuş", "sert olma". */
    fun ton(metin: String): KonusTonu? {
        val s = sade(metin)
        if (s.length > 80) return null
        if (Regex("\\bbeni sikistir\\b").containsMatchIn(s)) return KonusTonu.SERT
        val m = TON.find(s) ?: return null
        if (m.groupValues[4].isNotEmpty()) return KonusTonu.DENGELI
        return when (m.groupValues[1]) { "sert" -> KonusTonu.SERT; "dengeli" -> KonusTonu.DENGELI; else -> KonusTonu.YUMUSAK }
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
    private val GUNLUK = Regex("\\b(kalk|uyan|usen|basla|alis|devam et|duzen|vakit|odaklan|motive|ezberl|unut|ertel|biraktim|ihmal|aksat|zorlan|toparlan)")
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
        "\\b(ayet|hadis)[a-z]*(te|de|inde|nda|lerde)\\b|\\b(ayet|hadis)[a-z ]{0,12}(der|diyor|soyle|gec)|buyur(ul|uyor|mus|ur|du)|\\bpeygamber|\\bkuran(da\\b| der\\b| soyle| buyur)|" +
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

/** Konuş'ta modele giden metin. */
object KonusIstemi {
    data class Hatira(val tur: HafizaTuru, val metin: String, val zaman: Long, val durum: String = "active")

    private const val ANA = "Adın Mim. Kullanıcıyla Türkçe konuşan, onu tanıyan samimi bir arkadaşsın: dertleşir, yol gösterirsin. Ona \"sen\" de.\n" +
        "Nasıl konuşursun:\n" +
        "- Kısa yaz: çoğunlukla 2-4 cümle. Nutuk çekme, süslü söz ve kalıp teselli kullanma, aynı şeyi tekrarlama.\n" +
        "- Önce onun söylediğine sen de bir iki cümleyle bir şey söyle; sorguya çekme. Cevabında en çok bir soru olsun, her cevap soruyla bitmesin.\n" +
        "- Canı sıkılıyorsa ya da ne yapacağını soruyorsa bugün yapabileceği iki üç küçük ve somut şey öner: kısa bir yürüyüş, bir yakınını aramak, yarım kalan kitabından iki sayfa, küçük bir ev işi gibi. Müzik ve film önerme.\n" +
        "- Yapacağını söyleyip yapmadığı bir şey varsa bunu açıkça konuş ve küçük bir adım iste.\n" +
        "- Yalnız sana söylenenleri bilirsin; onun hakkında bir şey uydurma. Onu göremezsin. Hatırlatma kuramaz, bildirim gönderemez, uygulamada iş yapamazsın; yapacakmış gibi söz verme.\n" +
        "- Yapay zekâ olduğunu saklama. Emoji, başlık ve yıldız işareti kullanma.\n" +
        "Kesin sınırlar:\n" +
        "- Dinî bir soru sorarsa (hüküm, helal-haram, ibadetin yapılışı, ayet, hadis, dua, dinî bilgi) cevap verme; yalnız [SOR] yaz.\n" +
        "- Hiçbir zaman ayet, hadis, dinî hüküm ya da dinî bilgi yazma. İbadette üşendiğini, zorlandığını anlatıyorsa arkadaşça konuş, hüküm söyleme.\n" +
        "- Hastalık, ilaç ve hukukta tanı ya da talimat verme; uzmanına yönlendir.\n" +
        "- Hakaret etme, aşağılama, korkutma."

    private val TR = Locale.forLanguageTag("tr")
    private val GUN = DateTimeFormatter.ofPattern("d MMMM", TR)

    fun tarih(zaman: Long, bolge: ZoneId = ZoneId.systemDefault()): String = GUN.format(Instant.ofEpochMilli(zaman).atZone(bolge))

    fun vakit(zaman: Long, bolge: ZoneId = ZoneId.systemDefault()): String {
        val z = Instant.ofEpochMilli(zaman).atZone(bolge)
        val v = when (z.hour) { in 5..10 -> "sabah"; in 11..13 -> "öğle"; in 14..17 -> "öğleden sonra"; in 18..22 -> "akşam"; else -> "gece" }
        return DateTimeFormatter.ofPattern("d MMMM yyyy EEEE", TR).format(z) + ", " + v
    }

    /** [agirGecti]: konuşmada ağır bir söz geçti; ton yumuşar. [baslangic]: konuşmanın başladığı an (sabit kalır, önbelleği bozmaz). */
    fun sistem(ton: KonusTonu, hatiralar: List<Hatira>, kitap: String?, baslangic: Long, agirGecti: Boolean = false, bolge: ZoneId = ZoneId.systemDefault()): String = buildString {
        append(ANA).append("\nTonun: ").append((if (agirGecti) KonusTonu.YUMUSAK else ton).istem)
        if (agirGecti) append(" Biraz önce çok ağır bir şey anlattı: onu yalnız bırakma, iş verme, bir yakınıyla konuşmasını ve gerekirse 112'yi aramasını iste.")
        append("\nKonuşmanın başladığı an: ").append(vakit(baslangic, bolge)).append('.')
        if (kitap != null) append("\nYarım kalan kitabı: ").append(kitap).append('.')
        if (hatiralar.isNotEmpty()) {
            append("\nDaha önce sana söyledikleri (konuyla ilgili olanı hatırlat, hepsini sayma):")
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
    const val AGIR = "agir:"

    /** Kartla biten (dinî soru, ağır söz) mesaj çiftleri modele gitmez; art arda aynı kişinin mesajları birleşir. */
    fun modele(mesajlar: List<Mesaj>, sinir: Int): List<DilModeli.Mesaj> {
        val l = ArrayList<Mesaj>()
        for (m in mesajlar) {
            if (m.rol == Rol.MODEL && (m.etiket == SOR || m.etiket.startsWith(AGIR))) {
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

    /** Dinî bir kelime geçen cümle bitmeden gösterilmez: sızıntıysa hiç görünmeden kesilir. "[" de bekletilir. */
    fun gosterilecek(ham: String): String {
        val bas = ham.indexOfLast { it in ".!?\n" } + 1
        val yarim = ham.substring(bas)
        return KonusKurallari.temizle(if ('[' in yarim || KonusKurallari.diniKonu(yarim)) ham.substring(0, bas) else ham)
    }
}
