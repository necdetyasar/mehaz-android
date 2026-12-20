package tr.mehaz.app.core.pdf

/**
 * Bir metin parçasının gerçek Arapça ya da Türkçe/Latin yazı gibi görünüp görünmediğini ölçer (Paket A2).
 * Sözlük gerektirmez; dilin genel kurallarına bakar: sık geçen edatlar, "ال" takısının kelime başında olması,
 * "ة/ى" harflerinin yalnız kelime sonunda bulunması, harekenin bir harfin ardından gelmesi. Ters dizilmiş ya da
 * yanlış kodlanmış metin bu kuralları bozar. Hiçbir PDF ya da yazı tipine göre ayarlanmamıştır.
 */
object DilOlcer {

    /** Arapça ölçüm sonucu. [puan] karşılaştırma içindir (yüksek = daha düzgün); [duz]/[ters] yön işaretleri. */
    data class ArapOlcum(val kelime: Int, val puan: Double, val duz: Int, val ters: Int) {
        /** Metin, iki yönden birinde gerçek Arapça kurallarına uyuyor mu (sıra ne olursa olsun)? */
        val arapcaGibi get() = kelime >= 6 && (duz + ters).toDouble() / kelime >= 0.06
    }

    private val ARAP_EDAT = setOf(
        "من", "في", "علي", "الي", "عن", "ان", "ما", "لا", "هو", "هي", "الله", "قال", "كان", "التي", "الذي", "هذا", "ذلك",
        "مع", "ثم", "او", "بن", "عليه", "صلي", "وسلم", "وهو", "وهي", "ولا", "فان", "لم", "قد", "كل", "بعد", "قبل", "بين",
        "اذا", "حتي", "غير", "عند", "ابن", "رضي", "تعالي", "عنه", "به", "له", "فيه", "منه", "انه", "لان", "الا", "ام", "بل",
        "هذه", "تلك", "الذين", "اما", "وان", "وقال", "واذا", "فلا", "كما", "ايضا", "عز", "وجل", "رسول", "النبي", "يوم",
        "وفي", "ومن", "وما", "لما", "فقال", "يا", "لو", "اي", "عليهم", "عليها", "منها", "فيها", "بها", "لها", "كانت",
    )

    private val TURK_EDAT = setOf(
        "ve", "bir", "bu", "da", "de", "ile", "için", "olarak", "olan", "gibi", "ki", "ne", "çok", "daha", "en", "o", "şu",
        "her", "ama", "veya", "kadar", "sonra", "önce", "göre", "ise", "mi", "değil", "var", "yok", "olduğu", "olur",
        "allah", "the", "and", "of", "to", "in", "is", "et", "la", "le", "der", "die", "und",
    )

    /** Karşılaştırma için kelime biçimi: harekesiz, tatvilsiz, elif/ye/te birleşik. */
    internal fun katla(kelime: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < kelime.length) {
            val c = kelime.codePointAt(i)
            i += Character.charCount(c)
            if (Yazi.isaretMi(c) || c == 0x0640) continue
            val n = java.text.Normalizer.normalize(String(Character.toChars(c)), java.text.Normalizer.Form.NFKC)
            for (ch in n) {
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                    'ى' -> sb.append('ي')
                    'ة' -> sb.append('ه')
                    else -> if (Yazi.arapHarfMi(ch.code)) sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun kelimeler(metin: String): List<String> = metin.split(AYRAC).filter { it.isNotEmpty() }

    private val AYRAC = Regex("[\\s\\p{P}\\p{S}\\d٠-٩۰-۹]+")

    fun arapca(metin: String): ArapOlcum {
        var n = 0
        var duz = 0
        var ters = 0
        var kotu = 0
        var iyi = 0
        for (ham in kelimeler(metin)) {
            if (ham.none { Yazi.arapHarfMi(it.code) }) continue
            n++
            val k = katla(ham)
            // Kelime başında hareke: harekenin taban harfi yok (dağılmış metin).
            if (Yazi.isaretMi(ham.codePointAt(0))) kotu += 2
            if (k.isEmpty()) continue
            if (k in ARAP_EDAT) { duz++; iyi += 2 }
            else if (k.length >= 2 && k.reversed() in ARAP_EDAT) { ters++; kotu += 2 }
            if (k.length >= 3 && k.startsWith("ال")) { duz++; iyi++ }
            else if (k.length >= 3 && k.endsWith("لا")) { ters++; kotu++ }
            // ة ve ى yalnız kelime sonunda olur (ardından yalnız hareke gelebilir).
            val yalin = ham.filter { !Yazi.isaretMi(it.code) && it != '\u0640' }
            val sonOlmayan = yalin.dropLast(1)
            if (sonOlmayan.any { it == 'ة' || it == 'ى' || it == 'ﺔ' || it == 'ﺓ' }) kotu += 2
            if (k.length == 1 && k != "و") kotu++
        }
        val puan = if (n == 0) 0.0 else (iyi - kotu).toDouble() / n
        return ArapOlcum(n, puan, duz, ters)
    }

    /** Latin yazı ölçümü: [cop] bozuk karakter oranı, [edat] sık kelime oranı, [kelime] kelime sayısı. */
    data class LatinOlcum(val kelime: Int, val cop: Double, val edat: Double, val harf: Int)

    fun latin(metin: String): LatinOlcum {
        var harf = 0
        var copSayi = 0.0
        var kelime = 0
        var edat = 0
        for (ham in metin.split(Regex("\\s+"))) {
            if (ham.isEmpty()) continue
            var buKelimeHarf = 0
            var i = 0
            while (i < ham.length) {
                val c = ham.codePointAt(i)
                i += Character.charCount(c)
                when {
                    copMu(c) -> copSayi += 1.0
                    Character.isLetter(c) -> {
                        buKelimeHarf++
                        if (c in 0xC0..0xFF && c !in TURK_LATIN1 && c != 0xD7 && c != 0xF7) copSayi += 0.5
                    }
                }
            }
            if (buKelimeHarf > 0) {
                kelime++
                harf += buKelimeHarf
                val sade = ham.trim { !Character.isLetter(it) }.lowercase(java.util.Locale.forLanguageTag("tr"))
                if (sade in TURK_EDAT) edat++
            }
        }
        val toplam = harf + copSayi
        return LatinOlcum(kelime, if (toplam == 0.0) 0.0 else copSayi / toplam, if (kelime == 0) 0.0 else edat.toDouble() / kelime, harf)
    }

    // Türkçe metinde olağan: « » ° § · ¿ ¡ değil.
    private val LATIN_NOKTALAMA = setOf(0xAB, 0xBB, 0xB0, 0xA7, 0xB7)

    private val TURK_LATIN1 = setOf(0xC7, 0xE7, 0xD6, 0xF6, 0xDC, 0xFC, 0xC2, 0xE2, 0xCE, 0xEE, 0xDB, 0xFB)

    private val CP1252_EK = setOf(0x0152, 0x0153, 0x0160, 0x0161, 0x0178, 0x017D, 0x017E, 0x0192, 0x02C6, 0x02DC, 0x2020, 0x2021, 0x2030, 0x2039, 0x203A, 0x2122)

    /** Latin metinde neredeyse hiç bulunmayan, eski kodlamanın Latin yuvalarından sızan karakterler. */
    fun copMu(c: Int) = c in 0x80..0x9F || (c in 0xA1..0xBF && c !in LATIN_NOKTALAMA) || c == 0xD7 || c == 0xF7 || c in CP1252_EK ||
        c in 0xE000..0xF8FF || c == 0xFFFD || c in 0xF0000..0x10FFFF
}
