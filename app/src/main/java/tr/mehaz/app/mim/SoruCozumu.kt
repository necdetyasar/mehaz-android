package tr.mehaz.app.mim

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Sor'un iki dilli akışının arayüzden ve Android'den bağımsız parçaları (Görev 6.6 a ve c; K59, MIM.md "Akış").
 *
 * - **Soru çözümü (a):** dil modeli sorudan yalnız arama terimleri üretir: kısa JSON, Türkçe ve Arapça terim
 *   listeleri. Kod doğrular (harf kümesi, uzunluk, sayı); izin listesi dışı her şey atılır. Terimler yalnız sorgudur,
 *   hiçbir zaman kaynak sayılmaz.
 * - Eleme 1.21.0'da (K62) modelden koda geçti: [Tahkik.sirala].
 */
object SoruCozumu {
    /** Bir dildeki en çok terim. */
    const val EN_COK_TERIM = 3
    /** Bir terimdeki en çok kelime. */
    const val EN_COK_KELIME = 3
    /** Terimin en az ve en çok harfi (normalize, boşluklar dahil). */
    const val EN_AZ_HARF = 2
    const val EN_COK_HARF = 40

    /** Çözüm çağrısının en çok belirteci (JSON kısa). */
    const val COZUM_BELIRTECI = 72

    /**
     * Arama terimleri. [tr] ve [ar]: normalize edilmiş, Tüm kelimeler sorgusu olarak aranacak terimler (her biri 1–3
     * kelime). [modelden]: model geçerli terim verdi mi (vermediyse Türkçe anahtar kelimelerle devam edildi).
     */
    data class Terimler(val tr: List<String>, val ar: List<String>, val modelden: Boolean) {
        val bos: Boolean get() = tr.isEmpty() && ar.isEmpty()
        /** "Aranan: …" satırı için. */
        fun yazi(): String = (tr + ar).joinToString(" · ")
    }

    /**
     * Çözüm sistemi (K62: kısa; telefonda model istemi ~27 belirteç/sn okur). Örnek, Sor'daki örnek sorudan başka konudadır
     * ki model örneği soruya taşırsa belli olsun.
     */
    const val COZUM_SISTEMI =
        "Yalnız arama terimi çıkar. Sorunun anahtar kavramlarını Türkçe ve klasik fıkıh/hadis Arapçasıyla (harekesiz) " +
            "tek satır JSON yaz: {\"tr\":[...],\"ar\":[...]}. Her listede en çok 3 terim, terim 1-3 kelime. Başka bir şey yazma.\n" +
            "Örnek: orucu bozan şeyler nelerdir → {\"tr\":[\"oruç bozan\"],\"ar\":[\"مفسدات الصوم\",\"ما يفسد الصوم\"]}"

    /** Çözüm isteği: yalnız soru (sınırlanmış). */
    fun cozumIstemi(soru: String): String = "Soru: " + soru.trim().take(EN_COK_SORU)
    private const val EN_COK_SORU = 600

    /** Aranacak bir şey taşımayan kelimeler (normalize): Türkçe soru/bağlaç ve Arapça edat, zamir. */
    private val DURAK: Set<String> = listOf(
        "ne", "neden", "nedir", "nasil", "nicin", "niye", "hangi", "kac", "kim", "nerede", "mi", "mu", "midir", "mudur",
        "ve", "veya", "ile", "ya", "da", "de", "ki", "bir", "bu", "su", "o", "icin", "gibi", "gore", "hakkinda", "ilgili",
        "olan", "olarak", "kadar", "uzerine", "uzerinde", "hukmu", "hukum",
        "ما", "ماذا", "هل", "كيف", "لماذا", "متي", "اين", "من", "في", "علي", "عن", "الي", "و", "او", "ثم", "هو", "هي",
        "ذلك", "هذا", "هذه", "التي", "الذي", "حكم",
    ).map { AramaNormu.normallestir(it) }.toSet()

    /** Arapça harf (hemze ve elif biçimleri dahil; Farsça/Urduca ek harfler de). Harekeler normalleştirmede atılır. */
    private fun arapHarfi(c: Char) = c in 'ء'..'ي' || c in 'ٱ'..'ۓ' || c in 'ً'..'ٟ' || c == 'ٰ'
    private val TURK_HARFLERI = "abcçdefgğhıijklmnoöprsştuüvyzâîûqwx'’".toSet()
    private fun turkHarfi(c: Char) = c.lowercaseChar() in TURK_HARFLERI || c == 'İ' || c == 'I'

    /**
     * Arapça kelimede baştaki "ال" (ve "وال", "بال", "فال", "لل") atılır: arama alt dizeyle eşleşir, kök biçim
     * belirlili ve belirsiz yazılışı birlikte bulur. Kalan en az 3 harf değilse kelime olduğu gibi kalır ("الله").
     */
    internal fun arapKok(k: String): String {
        for (on in listOf("وال", "بال", "فال", "كال", "لل", "ال")) {
            if (k.startsWith(on) && k.length - on.length >= 3) return k.substring(on.length)
        }
        return k
    }

    /**
     * Tek terimi doğrular ve arama biçimine çevirir; uygun değilse null. Harf kümesi: Arapça terim yalnız Arapça harf,
     * Türkçe terim yalnız Latin (Türkçe) harf ve boşluk taşır; rakam, işaret, kod, bağlantı reddedilir.
     */
    internal fun terim(ham: String, arapca: Boolean): String? {
        val t = ham.trim()
        if (t.isEmpty() || t.length > EN_COK_HARF * 2) return null
        val uygun = t.all { it == ' ' || if (arapca) arapHarfi(it) else turkHarfi(it) }
        if (!uygun) return null
        val kelimeler = AramaNormu.normallestir(t).split(' ').filter { it.isNotEmpty() }
        if (kelimeler.isEmpty() || kelimeler.size > EN_COK_KELIME + 2) return null // edatlar atılınca en çok 3 kalır
        val anlamli = kelimeler
            .filter { it !in DURAK && it.length >= 2 }
            .map { if (arapca) arapKok(it) else Tahkik.kok(it) }
            .distinct()
            .take(EN_COK_KELIME)
        if (anlamli.isEmpty()) return null
        val s = anlamli.joinToString(" ")
        return s.takeIf { it.length in EN_AZ_HARF..EN_COK_HARF }
    }

    /** Modelin cevabındaki ilk "{" ile son "}" arası (kod çiti ```json … ``` olsa da); yoksa null. */
    internal fun jsonParcasi(cevap: String): String? {
        val b = cevap.indexOf('{')
        val z = cevap.lastIndexOf('}')
        return if (b >= 0 && z > b) cevap.substring(b, z + 1) else null
    }

    /**
     * Modelin çözüm cevabından terimler. JSON okunamazsa, alanlar liste değilse ya da hiç geçerli terim kalmazsa null
     * (çağıran Türkçe anahtar kelimelere düşer). Fazla terim kesilir; tekrar atılır.
     */
    fun coz(cevap: String): Terimler? {
        val j = jsonParcasi(cevap) ?: return null
        val m = runCatching { MiniJson.oku(j) as? Map<*, *> }.getOrNull() ?: return null
        fun liste(ad: String, arapca: Boolean): List<String> =
            (m[ad] as? List<*>).orEmpty().filterIsInstance<String>().mapNotNull { terim(it, arapca) }.distinct().take(EN_COK_TERIM)
        val tr = liste("tr", arapca = false)
        val ar = liste("ar", arapca = true)
        if (tr.isEmpty() && ar.isEmpty()) return null
        return Terimler(tr, ar, modelden = true)
    }

    /** Model yoksa ya da çıktısı bozuksa: sorunun Türkçe anahtar kelimeleri (tek terim; 6.5c'deki gibi). */
    fun yedek(soru: String): Terimler {
        val a = Tahkik.cozumle(soru).zorunlu
        return Terimler(if (a.isEmpty()) emptyList() else listOf(a.joinToString(" ")), emptyList(), modelden = false)
    }
}
