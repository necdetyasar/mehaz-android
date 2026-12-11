package tr.mehaz.app.core.database.arama

import java.text.Normalizer

/**
 * Arama normalizasyonu (ARAMA.md 1). Kesin kural `docs/05_ARAMA_MIM/veri/normalize_reference.py`; bu nesne onun
 * adım adım aynısıdır ve `normalization-tests.json` örneklerini aynı sonuçla geçer (AramaNormuTest).
 *
 * - Türkçe: ş/s, ı/i, ğ/g, ç/c, ö/o, ü/u ve şapka farkı yok; I/İ doğru küçülür.
 * - Arapça: hareke, tatvil, elif biçimleri, yâ, tâ marbûta, kâf biçimi farkı yok; Arap rakamları 0–9 olur.
 * - Kesme işaretleri silinir (Kur'an = Kuran); harf ve rakam dışındaki her şey boşluk olur.
 * Özgün metin değişmez; normalize metin yalnız arama dizinine yazılır.
 */
object AramaNormu {
    /** Kural değişirse artırılır: bütün kitaplar yeni kuralla yeniden dizinlenir. */
    const val SURUM = 1

    /** Kesme işaretleri; NFKC'den ÖNCE silinir (NFKC "´" işaretini boşluğa çevirir). \u0001/\u0002: kalın yazı imleri. */
    private val KESME = Regex("[’‘´`'ʼʿʾ\u0001\u0002]")
    private val ISARET = Regex("[̀-ͯـً-ٰٟۖ-ۭ]")
    private val BUYUK_I = Regex("[Iİı]")

    private val KATLA: Map<Int, Int> = run {
        val kaynak = "أإآٱىئیؤةۃک٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹"
        val hedef = "ااااييي" + "و" + "هه" + "ك" + "01234567890123456789"
        check(kaynak.length == hedef.length)
        kaynak.indices.associate { kaynak[it].code to hedef[it].code }
    }

    fun normallestir(metin: String): String {
        var t = Normalizer.normalize(KESME.replace(metin, ""), Normalizer.Form.NFKC)
        t = kucult(BUYUK_I.replace(t, "i"))
        t = ISARET.replace(Normalizer.normalize(t, Normalizer.Form.NFD), "")
        t = Normalizer.normalize(t, Normalizer.Form.NFC)
        val sb = StringBuilder(t.length)
        var bosluk = true // baştaki boşluklar yazılmaz
        var i = 0
        while (i < t.length) {
            val cp0 = t.codePointAt(i)
            i += Character.charCount(cp0)
            val cp = KATLA[cp0] ?: cp0
            if (harfVeyaRakam(cp)) {
                sb.appendCodePoint(cp)
                bosluk = false
            } else if (!bosluk) {
                sb.append(' ')
                bosluk = true
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') sb.setLength(sb.length - 1)
        return sb.toString()
    }

    /**
     * Python `str.lower()`: harf harf küçültme; tek bağlama bağlı kural Yunanca Σ'nın kelime sonunda ς olmasıdır
     * (Unicode Final_Sigma). Java'nın `lowercase()` bu kuralda bazı karakterleri farklı saydığı için elle yazıldı.
     * Çok harfli tek küçültme İ'dir; o daha önce i yapılır.
     */
    private fun kucult(t: String): String {
        val sb = StringBuilder(t.length)
        var i = 0
        while (i < t.length) {
            val cp = t.codePointAt(i)
            if (cp == 0x03A3) {
                sb.append(if (sonSigma(t, i)) '\u03C2' else '\u03C3')
            } else {
                sb.appendCodePoint(Character.toLowerCase(cp))
            }
            i += Character.charCount(cp)
        }
        return sb.toString()
    }

    /** Final_Sigma: önünde (yok sayılanlar atlanarak) harfli bir karakter var, arkasında yok. */
    private fun sonSigma(t: String, konum: Int): Boolean {
        var j = konum
        var onceHarfli = false
        while (j > 0) {
            val cp = t.codePointBefore(j)
            j -= Character.charCount(cp)
            if (buyukKucukYokSayilir(cp)) continue
            onceHarfli = buyukKucuklu(cp)
            break
        }
        if (!onceHarfli) return false
        j = konum + 1
        while (j < t.length) {
            val cp = t.codePointAt(j)
            j += Character.charCount(cp)
            if (buyukKucukYokSayilir(cp)) continue
            return !buyukKucuklu(cp)
        }
        return true
    }

    /** Unicode "Cased". */
    private fun buyukKucuklu(cp: Int): Boolean =
        Character.isLowerCase(cp) || Character.isUpperCase(cp) || Character.getType(cp).toByte() == Character.TITLECASE_LETTER

    /** Unicode "Case_Ignorable": Mn, Me, Cf, Lm, Sk ve kelime içi noktalama (Word_Break MidLetter, MidNumLet, Single_Quote). */
    private fun buyukKucukYokSayilir(cp: Int): Boolean = when (Character.getType(cp).toByte()) {
        Character.NON_SPACING_MARK, Character.ENCLOSING_MARK, Character.FORMAT, Character.MODIFIER_LETTER, Character.MODIFIER_SYMBOL -> true
        else -> cp in KELIME_ICI
    }

    private val KELIME_ICI = setOf(
        0x0027, 0x002E, 0x003A, 0x00B7, 0x0387, 0x055F, 0x05F4, 0x2018, 0x2019, 0x2024, 0x2027,
        0xFE13, 0xFE52, 0xFE55, 0xFF07, 0xFF0E, 0xFF1A,
    )

    /** Python `unicodedata.category(c)[0] in "LN"`. */
    private fun harfVeyaRakam(cp: Int): Boolean = when (Character.getType(cp).toByte()) {
        Character.UPPERCASE_LETTER, Character.LOWERCASE_LETTER, Character.TITLECASE_LETTER,
        Character.MODIFIER_LETTER, Character.OTHER_LETTER,
        Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER,
        -> true
        else -> false
    }

    enum class Kip { TAM_IFADE, TUM_KELIMELER }

    /**
     * Başvuru uygulamasındaki `matches`: tam ifade alt dizi olarak geçer; tüm kelimeler kipinde her kelime
     * sayfada bir yerde geçer. Sorgu normalize edildikten sonra en az iki harf olmalıdır.
     */
    fun eslesir(sayfa: String, sorgu: String, kip: Kip = Kip.TAM_IFADE): Boolean {
        val p = normallestir(sayfa)
        val q = normallestir(sorgu)
        if (q.length < 2) return false
        return if (kip == Kip.TAM_IFADE) q in p else q.split(' ').all { it in p }
    }

    /**
     * Normalize metin ve özgün metindeki yeri (Görev 3.2: pasajda eşleşmeyi boyamak için). [metin]'in her
     * normalize karakteri için özgün metindeki başlangıç ([bas]) ve bitiş ([son], hariç) konumu tutulur.
     * Metin karakter karakter normalize edilir; sonuç [normallestir] ile aynıdır (tek fark: Yunanca Σ kelime
     * sonunda σ kalabilir, boyamayı etkilemez). Silinen karakterler (hareke, kesme) önceki harfin yerine katılır;
     * böylece boyama harfin harekesini de kapsar.
     */
    class Esli(val metin: String, val bas: IntArray, val son: IntArray)

    fun esle(orjinal: String): Esli {
        val sb = StringBuilder(orjinal.length)
        var bas = IntArray(orjinal.length + 8)
        var son = IntArray(orjinal.length + 8)
        fun ekle(c: Char, a: Int, z: Int) {
            if (sb.length == bas.size) {
                bas = bas.copyOf(bas.size * 2)
                son = son.copyOf(son.size * 2)
            }
            bas[sb.length] = a
            son[sb.length] = z
            sb.append(c)
        }
        var boslukBas = -1 // bekleyen ayırıcının özgün konumu
        var boslukSon = -1
        var i = 0
        while (i < orjinal.length) {
            val j = i + Character.charCount(orjinal.codePointAt(i))
            val n = kumeNormu(orjinal, i, j)
            when {
                // Hareke, tatvil, kesme işareti: silinir, kelime bölünmez; önceki harfin yerine katılır.
                n == null -> if (sb.isNotEmpty() && boslukBas < 0 && son[sb.length - 1] == i) {
                    var k = sb.length - 1
                    while (k >= 0 && son[k] == i) son[k--] = j
                }
                n.isEmpty() -> if (sb.isNotEmpty() && boslukBas < 0) {
                    boslukBas = i
                    boslukSon = j
                }
                else -> {
                    if (boslukBas >= 0) {
                        ekle(' ', boslukBas, boslukSon)
                        boslukBas = -1
                    }
                    for (c in n) ekle(c, i, j)
                }
            }
            i = j
        }
        return Esli(sb.toString(), bas.copyOf(sb.length), son.copyOf(sb.length))
    }

    /** Bir karakterin normali: null = silinir (kelimeyi bölmez), "" = ayırıcı (boşluk), aksi halde metin. */
    private fun kumeNormu(t: String, i: Int, j: Int): String? {
        if (j == i + 1) {
            val c = t[i]
            if (c < '\u0080') {
                return when (c) {
                    in 'a'..'z', in '0'..'9' -> c.toString()
                    in 'A'..'Z' -> (c + 32).toString()
                    '\'', '`', '\u0001', '\u0002' -> null
                    else -> ""
                }
            }
        }
        val cp = t.codePointAt(i)
        val onbellek = TEK[cp]
        if (onbellek != null) return onbellek.takeIf { it !== SILINIR }
        val kume = t.substring(i, j)
        val n = normallestir(kume).ifEmpty {
            // Boş çıktı: yalnız kesme ve işaretlerden oluşuyorsa silinir, yoksa ayırıcıdır.
            var k = Normalizer.normalize(KESME.replace(kume, ""), Normalizer.Form.NFKC)
            k = ISARET.replace(Normalizer.normalize(k, Normalizer.Form.NFD), "")
            if (k.isEmpty()) SILINIR else ""
        }
        if (TEK.size < 20_000) TEK[cp] = n
        return n.takeIf { it !== SILINIR }
    }

    /** Tek karakterin normali bağlamdan bağımsızdır (Σ hariç; o da tek başına σ olur); sonuç saklanır. */
    private val TEK = java.util.concurrent.ConcurrentHashMap<Int, String>()
    private val SILINIR = String(charArrayOf('\u0000'))
}
