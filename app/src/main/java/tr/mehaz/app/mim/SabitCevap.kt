package tr.mehaz.app.mim

import java.util.Locale

/**
 * Mim'in kimliği, amacı, gizliliği ve selamlaşma için kodun verdiği sabit cevaplar (1.14.2, kullanıcı onayı).
 * Model bu sorularda her seferinde başka (ve yanlış: "Google geliştirdi") cevap veriyordu; bu cevaplar modele hiç
 * gitmez. Yalnız kısa mesajlar yakalanır: "Hz. Ömer kimdir?" gibi sorular modele gider.
 */
object SabitCevap {
    /** Sabit cevabın etiketi (kütüphane kaynağı değil; asistanın kendisi hakkında). */
    const val ETIKET = "Mim hakkında"
    const val AYN_ETIKETI = "Ayn hakkında"

    /** Kayıtlı cevap sabit cevap mı (Yeniden yaz ve Devam et sunulmaz). */
    fun sabitMi(etiket: String): Boolean = etiket == ETIKET || etiket == AYN_ETIKETI

    /** En çok bu kadar kelimelik mesaj yakalanır. */
    const val EN_COK_KELIME = 10

    enum class Konu { KIMLIK, GELISTIREN, AMAC, NE_OLDUGU, GIZLILIK, ALEYKUM_SELAM, NASILSIN, SELAM }

    /** Asistanın sabit metinleri (1.15.0: Mim ve Ayn; Vird v2.5'te). */
    class Kimlik(
        val ad: String,
        val etiket: String,
        val kimlik: String,
        val amac: String,
        val selamCumlesi: String,
        val nasilsin: String,
        /** Bu asistana hitap sayılan adlar (düzlenmiş biçimde → kalıplardaki "asistan" yer tutucusu). Başka asistanın adı hitap değildir. */
        val adlar: Map<String, String>,
    )

    val MIM = Kimlik(
        ad = "Mim",
        etiket = ETIKET,
        kimlik = "Ben Mim. Me'haz'ın araştırma yardımcısıyım; Necdet Yaşar tarafından geliştirildim. Telefonunda, internetsiz " +
            "çalışırım; sorduğun hiçbir şey dışarı çıkmaz.",
        amac = "Araştır'da + menüsünden seçersin:\n\n" +
            "- **Bul:** Kitaplarda kelime ve anlam araması; ben yazmam, yalnız kitap konuşur.\n" +
            "- **Sor:** Kütüphanendeki kitaplardan alıntılı ve sayfalı cevap.\n" +
            "- **Sohbet:** Genel bilgiyle konuşma; bunlar kaynak sayılmaz.\n" +
            "- **Vird:** Ezber ve tekrar için sesli eşlikçi (yakında).",
        selamCumlesi = "Ben Mim, Me'haz'ın araştırma yardımcısıyım. Ne sormak istersin?",
        nasilsin = "Elhamdülillah, buradayım. Sen nasılsın? Ne üzerine konuşalım?",
        adlar = mapOf("mim" to "asistan", "mimi" to "asistani"),
    )

    val AYN = Kimlik(
        ad = "Ayn",
        etiket = AYN_ETIKETI,
        kimlik = "Ben Ayn. Me'haz'ın genel bilgi yardımcısıyım; Necdet Yaşar tarafından geliştirildim. Telefonunda, internetsiz " +
            "çalışırım; sorduğun hiçbir şey dışarı çıkmaz.",
        amac = "Genel konularda soru cevaplar, sohbet ederim. Me'haz kütüphanesine bakmam; cevaplarım kaynak sayılmaz ve " +
            "yanlış olabilir. Kaynaklı araştırma için **Mim**'i kullan.",
        selamCumlesi = "Ben Ayn, Me'haz'ın genel bilgi yardımcısıyım. Ne sormak istersin?",
        nasilsin = "İyiyim, buradayım. Sen nasılsın? Ne üzerine konuşalım?",
        // "ayni" yok: düzlenmiş "aynı" ile karışır; "Ayn'ı" kesme işaretiyle "ayn i" olur.
        adlar = mapOf("ayn" to "asistan"),
    )

    private const val GIZLILIK =
        "Uygulamanın internet izni yok. Sorularım da cevaplarım da yalnız bu telefonda durur; Android'in bulut yedeğine de girmez. Sohbetleri istediğin an silebilirsin."

    private fun neOldugu(k: Kimlik, modelAdi: String?): String =
        "Evet, bir yapay zekâyım. Necdet Yaşar'ın Me'haz için hazırladığı ${k.ad}'ım; telefonunda çalışan açık bir dil modeli " +
            "kullanıyorum" + (modelAdi?.takeIf { it.isNotBlank() }?.let { " (şu an: $it)" } ?: "") +
            ". Cevap yazarken internete hiç çıkmam."

    /** Mesaj sabit cevaplı bir konuysa [k] asistanının cevabı, değilse null. */
    fun bul(mesaj: String, modelAdi: String?, k: Kimlik = MIM): String? = when (konu(mesaj, k)) {
        Konu.KIMLIK, Konu.GELISTIREN -> k.kimlik
        Konu.AMAC -> k.amac
        Konu.NE_OLDUGU -> neOldugu(k, modelAdi)
        Konu.GIZLILIK -> GIZLILIK
        Konu.ALEYKUM_SELAM -> "Aleyküm selam! " + k.selamCumlesi
        Konu.NASILSIN -> k.nasilsin
        Konu.SELAM -> "Merhaba! " + k.selamCumlesi
        null -> null
    }

    fun konu(mesaj: String, k: Kimlik = MIM): Konu? {
        val duz = duzle(mesaj)
        if (duz.isEmpty()) return null
        // Asistanın kendi adı yer tutucuya çevrilir; öbür asistanın adı hitap sayılmaz (denetim 1.15.0).
        val kelimeler = duz.split(' ').map { k.adlar[it] ?: it }
        val d = kelimeler.joinToString(" ")
        if (kelimeler.size > EN_COK_KELIME) return null
        selam(kelimeler)?.let { return it }
        // Başkasına yönelik ya da Mim'e hitap etmeyen mesaj modele gider (denetim 1.14.2: "Allah bizi izliyor mu").
        if (BASKASI.containsMatchIn(d) || !SANA.containsMatchIn(d)) return null
        // Sıra önemli: "hangi modelsin" ne olduğu, "seni kim yaptı" geliştiren sorusudur.
        if (GELISTIREN.any { it.containsMatchIn(d) }) return Konu.GELISTIREN
        if (NE_OLDUGU.any { it.containsMatchIn(d) }) return Konu.NE_OLDUGU
        if (GIZLILIK_K.any { it.containsMatchIn(d) }) return Konu.GIZLILIK
        if (AMAC_K.any { it.containsMatchIn(d) }) return Konu.AMAC
        if (KIMLIK_K.any { it.containsMatchIn(d) }) return Konu.KIMLIK
        return null
    }

    /** Yalnız selamdan (ve "Mim", "hocam" gibi hitaplardan) oluşan mesaj selamdır. */
    private fun selam(k: List<String>): Konu? {
        var aleykum = false
        var nasil = false
        var selam = false
        var i = 0
        while (i < k.size) {
            val w = k[i]
            val iki = if (i + 1 < k.size) "$w ${k[i + 1]}" else null
            when {
                iki != null && iki in IKILI_ALEYKUM -> { aleykum = true; i += 2; continue }
                iki != null && iki in IKILI_SELAM -> { selam = true; i += 2; continue }
                iki != null && iki in IKILI_NASIL -> { nasil = true; i += 2; continue }
                w in TEK_ALEYKUM -> aleykum = true
                w in TEK_SELAM -> selam = true
                w in TEK_NASIL -> nasil = true
                w in HITAP -> Unit
                else -> return null
            }
            i++
        }
        return when {
            aleykum -> Konu.ALEYKUM_SELAM
            nasil -> Konu.NASILSIN
            selam -> Konu.SELAM
            else -> null
        }
    }

    private val TEK_ALEYKUM = setOf(
        "sa", "selamunaleykum", "selamunaleykm", "selamualeykum", "slmunaleykum", "aleykumselam", "esselamualeykum",
        "selaminaleykum", "rahmetullah", "rahmetullahi", "berekatuhu", "vebarekatuhu", "verahmetullahi",
    )
    private val IKILI_ALEYKUM = setOf(
        "selamun aleykum", "selamu aleykum", "esselamu aleykum", "aleykum selam", "selamun aleykm", "selamin aleykum", "s a",
    )
    private val TEK_SELAM = setOf("merhaba", "merhabalar", "mrb", "mrhb", "selam", "selamlar", "slm", "gunaydin", "hey", "hello", "hi")
    private val IKILI_SELAM = setOf("iyi aksamlar", "iyi gunler", "hayirli gunler", "hayirli aksamlar", "hayirli sabahlar", "tunaydin")
    private val TEK_NASIL = setOf("nasilsin", "nasilsiniz", "naber", "napiyorsun", "nbr", "iyimisin")
    private val IKILI_NASIL = setOf("ne haber", "iyi misin", "ne yapiyorsun", "nasil gidiyor")
    private val HITAP = setOf("asistan", "hocam", "hoca", "kardesim", "dostum", "abi", "efendim", "canim", "ve", "sana", "size", "sen")

    /**
     * Bu sözcükler geçen mesaj Mim'e değil başkasına (Allah, melek, peygamber, kitap…) yöneliktir: sabit cevap verilmez.
     * Örn. "Allah beni dinliyor mu", "Melekler amellerimizi kaydediyor mu", "Seni kim yarattı".
     */
    private val BASKASI = Regex(
        "\\b(allah|allahin|rab|rabb|rabbim|rabbin|rabbimiz|tanri|yaradan|yaratan|yaratti|halik|melek|melekler|meleklerin|peygamber|" +
            "resul|nebi|hz|hazreti|kuran|ayet|hadis|sure|imam|sahabe|kul|kullar|insanlar|amel|amellerimizi|namaz|oruc|zekat|" +
            "kripto|banka|bankacilik|faiz|para|yatirim|islam|islamda|fikih|fikh|ekonomi|ekonomisinde|haram|helal)\\b",
    )

    /** Soru Mim'e yönelik mi: ikinci tekil/çoğul şahıs (sen, senin, -sin/-sun…) ya da "Mim", "bu uygulama". */
    private val SANA = Regex(
        "\\b(sen|seni|senin|sana|sende|senden|siz|sizi|sizin|size|asistan|asistani|uygulama|uygulaman|kendini|kendinizi|tanisalim|" +
            "politikan|verilerim|bilgilerim|sorularim|konusmalarim|mesajlarim|yazdiklarim|gizlilik)\\b|" +
            "\\w(sin|sun|siniz|sunuz|din|dun|dunuz|diniz|in|un|iniz|unuz)\\b",
    )

    private fun r(s: String) = Regex(s)

    private const val GELISTIRME = "(yapti|gelistirdi|tasarladi|programladi|olusturdu|yazdi|kodladi|egitti|uretti|kurdu|hazirladi)"
    private val GELISTIREN = listOf(
        r("\\b(seni|sizi|asistani|asistan i) (kim|kimler|hangi sirket|hangi firma)( \\w+)? $GELISTIRME\\b"),
        r("\\b(kim|kimler|hangi sirket|hangi firma) (seni|sizi) $GELISTIRME\\b"),
        r("\\b(yapimcin|sahibin|gelistiricin|gelistirenin|yaraticin|tasarimcin|programcin|kodlayanin) (kim|kimdir|kimler)\\b"),
        r("\\bkime aitsin\\b"),
        r("\\bkimin eseri(sin|siniz)\\b"),
        r("\\bkim tarafindan (gelistirildin|yapildin|olusturuldun|tasarlandin|programlandin|yazildin|egitildin|uretildin)\\b"),
    )
    private val NE_OLDUGU = listOf(
        r("\\b(yapay ?zeka|robot|bot|insan|makine|program|chatgpt|gpt|google|gemini|gemma|openai|claude|llama|qwen|bard|siri) ?(mi|mu)(sin|sun|siniz|sunuz)\\b"),
        r("\\bhangi (model|modeli|dil modelini|yapay ?zekayi|llm) ?(kullaniyorsun|kullaniyorsunuz)\\b"),
        r("\\bhangi ?(modelsin|yapay ?zekasin)\\b"),
        r("\\b(modelin|motorun|altyapin) (ne|nedir|hangisi)\\b"),
        r("\\bne (modelisin|modeli kullaniyorsun)\\b"),
    )
    private val GIZLILIK_K = listOf(
        r("\\binternet(e|le)? (bagli|cikiyor|baglaniyor) ?(mi|mu)(sin|sun)\\b"),
        r("\\binterneti? (kullaniyor|gerekiyor) (mu|musun)\\b"),
        r("^(verilerim|bilgilerim|sorularim|konusmalarim|mesajlarim|yazdiklarim) (nereye|kaydediliyor|saklaniyor|gidiyor|kimde|guvende)"),
        r("\\b(beni )?(dinliyor|izliyor|kaydediyor) musun\\b"),
        r("\\bguvenli (misin|misiniz)\\b"),
        r("^(bu uygulama|uygulama|asistan) guvenli mi\\b"),
        r("^gizlilik( politikan| politikasi)?$"),
    )
    private val AMAC_K = listOf(
        r("\\bne ise (yararsin|yariyorsun)\\b"),
        r("\\b(amacin|gorevin|islevin) (ne|nedir)\\b"),
        r("^ne(ler)? (yapabilirsin|yapabiliyorsun|yaparsin)\\b"),
        r("^(sen )?ne(ler)? (yapabilirsin|yapabiliyorsun|yaparsin)$"),
        r("\\b(sana|size) ne(ler)? sor(abilirim|ayim)\\b"),
        r("\\bnasil yardim(ci)? (olursun|olabilirsin|edersin|edebilirsin)\\b"),
    )
    private val KIMLIK_K = listOf(
        r("\\bkimsin(iz)?\\b"),
        r("\\b(adin|ismin|adiniz|isminiz) (ne|nedir|neydi)\\b"),
        r("\\bkendini tanit"),
        r("^(sen|siz) ne(sin|siniz)$"),
        r("^nesin$"),
        r("^tanisalim\\b"),
    )

    private val TR = Locale.forLanguageTag("tr")

    /** Küçük harf, Türkçe harfler ASCII'ye, noktalama atılır, boşluklar teke iner. */
    internal fun duzle(s: String): String {
        val k = s.lowercase(TR)
        val b = StringBuilder(k.length)
        for (c in k) {
            b.append(
                when (c) {
                    'ı', 'î', 'ì', 'í' -> 'i'
                    'ş' -> 's'
                    'ğ' -> 'g'
                    'ü', 'û' -> 'u'
                    'ö' -> 'o'
                    'ç' -> 'c'
                    'â', 'à', 'á' -> 'a'
                    '\'', '’', '`' -> ' '
                    else -> if (c.isLetterOrDigit()) c else ' '
                },
            )
        }
        return b.toString().trim().replace(Regex("\\s+"), " ")
    }
}
