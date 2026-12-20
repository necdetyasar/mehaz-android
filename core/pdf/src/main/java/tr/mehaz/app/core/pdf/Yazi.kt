package tr.mehaz.app.core.pdf

import java.text.Normalizer

/** Unicode sınıflandırma ve son temizlik (Paket A2). Yazı tipine ya da belirli bir PDF'e bağlı kural yoktur. */
internal object Yazi {

    /** Okunamayan bölgenin satırdaki yer tutucusu (BelgeMetni bunu işaretli nota çevirir). */
    const val OKUNAMADI = '\uFFFC'

    fun isaretMi(c: Int): Boolean = when (Character.getType(c)) {
        Character.NON_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }

    /** Arapça yazıdaki harf (hareke değil): temel blok, ek bloklar ve sunum biçimleri. */
    fun arapHarfMi(c: Int): Boolean {
        val arapBlok = c in 0x0600..0x06FF || c in 0x0750..0x077F || c in 0x08A0..0x08FF ||
            c in 0xFB50..0xFDFF || c in 0xFE70..0xFEFF
        return arapBlok && Character.isLetter(c)
    }

    fun arapMi(c: Int) = arapHarfMi(c) || (isaretMi(c) && (c in 0x0610..0x061A || c in 0x064B..0x065F || c == 0x0670 || c in 0x06D6..0x06ED || c in 0x08D3..0x08FF))

    fun latinHarfMi(c: Int) = Character.isLetter(c) && Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN

    fun bosluk(c: Int) = c == 0x20 || c == 0xA0 || c == 0x3000 || (c in 0x2000..0x200A)

    /** Yön denetim ve görünmez karakterleri (ZWNJ/ZWJ korunur; Farsçada anlamlıdır). */
    fun gorunmezMi(c: Int) = c in 0x200E..0x200F || c in 0x202A..0x202E || c in 0x2066..0x2069 || c == 0x200B || c == 0xFEFF || c == 0x00AD

    /**
     * Yalnız hareke taşıyan sunum biçimi (ﱣ şedde+üstün elif, ﹼ tek başına şedde, ﹽ tatvilli şedde…) → hareke(ler).
     * NFKC bu biçimleri "boşluk + hareke" ya da "tatvil + hareke" yapar; boşluk kelimeyi böler, harekeyi boşa
     * düşürür (ekranda kutu ya da noktalı daire, sonraki harf ayrık görünür: "الل ّٰه"). Harf değilse null.
     */
    fun isaretBicimi(c: Int): IntArray? {
        if (c !in 0xFB50..0xFDEF && c !in 0xFE70..0xFEFF) return null
        val n = Normalizer.normalize(String(Character.toChars(c)), Normalizer.Form.NFKC)
        val kalan = n.codePoints().filter { it != 0x20 && it != 0x0640 }.toArray()
        if (kalan.isEmpty() || kalan.size == n.codePointCount(0, n.length) || !kalan.all { isaretMi(it) }) return null
        return kalan
    }

    private val AYNA = mapOf(
        '(' to ')', ')' to '(', '[' to ']', ']' to '[', '{' to '}', '}' to '{', '<' to '>', '>' to '<',
        '«' to '»', '»' to '«', '‹' to '›', '›' to '‹', '﴾' to '﴿', '﴿' to '﴾',
    )

    fun aynala(s: String): String = buildString(s.length) { for (ch in s) append(AYNA[ch] ?: ch) }

    /**
     * Satırın son hali: sunum biçimleri (FB50–FDEF, FE70–FEFF) temel harflere katlanır (sıralamadan SONRA;
     * önce katlanırsa lam-elif ters döner). ﷲ ﷺ gibi kelime bağları (FDF0–FDFF) korunur. Kelime içindeki tatvil
     * (yaslama uzatması) silinir; kelime sonundaki (هـ gibi kısaltma) kalır. Görünmez karakterler atılır, NFC.
     */
    fun sonHal(s: String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s.codePointAt(i)
            i += Character.charCount(c)
            if (gorunmezMi(c)) continue
            val isaret = isaretBicimi(c)
            if (isaret != null) {
                for (k in isaret) sb.appendCodePoint(k)
            } else if ((c in 0xFB50..0xFDEF) || (c in 0xFE70..0xFEFF)) {
                sb.append(Normalizer.normalize(String(Character.toChars(c)), Normalizer.Form.NFKC))
            } else {
                sb.appendCodePoint(c)
            }
        }
        // Tatvil: iki Arapça harf (ya da hareke) arasında ise yaslamadır.
        val t = StringBuilder(sb.length)
        for (j in sb.indices) {
            val ch = sb[j]
            if (ch == '\u0640') {
                val once = sb.getOrNull(j - 1)?.code ?: 0
                var k = j + 1
                while (k < sb.length && sb[k] == '\u0640') k++
                val sonra = sb.getOrNull(k)?.code ?: 0
                if ((arapHarfMi(once) || isaretMi(once)) && arapHarfMi(sonra)) continue
            }
            t.append(ch)
        }
        return Normalizer.normalize(t.toString(), Normalizer.Form.NFC).replace(COK_BOSLUK, " ").trim()
    }

    private val COK_BOSLUK = Regex("[ \\u00A0]{2,}")
}
