package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.MiniJson

/**
 * Sayfanın aranan metni (KITAP_BICIMI.md "Blok türleri", referans okuyucu `buildIdx`): p, q, h, h1–h3 olduğu
 * gibi; H zengin HTML'den etiketler ve dipnot numaraları atılarak; M, F, R, r, x aramaya girmez.
 * Bloklar arasına boşluk konur. Normalize edilmemiş metin döner.
 */
object SayfaMetni {
    private val ATLA = setOf("x", "r", "F", "M", "R")

    private val DIPNOT = Regex("<sup[^>]*>.*?</sup>", RegexOption.DOT_MATCHES_ALL)
    private val BLOK_ETIKET = Regex("</?(?:p|div|br|li|ul|ol|h[1-6]|aside|blockquote|tr|td|th|table|section)\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val ETIKET = Regex("<[^>]+>")
    private val VARLIK = Regex("&(#[xX]?[0-9a-fA-F]+|[a-zA-Z]+);")
    /** JavaScript `\\s` kümesi (Java'nın `\\s`'i yalnız ASCII boşlukları kapsar). */
    private val BOSLUK = Regex("[\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]+")
    private val ADLI = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ")

    /** [bloklarJson]: `page.blocks` (`[[tür, içerik], …]`). Geçersizse boş metin. */
    fun cikar(bloklarJson: String): String = bolumler(bloklarJson).joinToString(" ") { it.metin }

    /** Ekranda gösterilen hâli: kalın yazı imleri (\\u0001 \\u0002) olmadan. */
    fun duz(bloklarJson: String): String = cikar(bloklarJson).replace("\u0001", "").replace("\u0002", "")

    /** Aranan bloklar sırayla ([cikar] bunları tek boşlukla birleştirir). [tur] blok türü (ör. "p", "h2"). */
    data class Bolum(val tur: String, val metin: String) {
        val baslik: Boolean get() = tur == "h" || tur == "h1" || tur == "h2" || tur == "h3"
    }

    fun bolumler(bloklarJson: String): List<Bolum> {
        val bloklar = runCatching { MiniJson.oku(bloklarJson) as? List<*> }.getOrNull() ?: return emptyList()
        return bloklar.mapNotNull { b ->
            val l = b as? List<*> ?: return@mapNotNull null
            val tur = l.getOrNull(0) as? String ?: return@mapNotNull null
            val icerik = l.getOrNull(1) as? String ?: return@mapNotNull null
            when {
                tur in ATLA -> null
                tur == "H" -> Bolum(tur, htmlMetni(icerik))
                else -> Bolum(tur, icerik)
            }
        }
    }

    /** Referans okuyucudaki `h2t`. */
    fun htmlMetni(html: String): String {
        var t = DIPNOT.replace(html, "")
        t = BLOK_ETIKET.replace(t, " ")
        t = ETIKET.replace(t, "")
        t = VARLIK.replace(t) { m ->
            val e = m.groupValues[1]
            if (e[0] == '#') {
                // JavaScript parseInt gibi: baştaki geçerli rakamlar okunur ("#65a" → 65).
                val onaltilik = e.length > 1 && (e[1] == 'x' || e[1] == 'X')
                val rakamlar = e.substring(if (onaltilik) 2 else 1).takeWhile { if (onaltilik) it in "0123456789abcdefABCDEF" else it in '0'..'9' }
                val kod = rakamlar.takeIf { it.isNotEmpty() }?.toBigInteger(if (onaltilik) 16 else 10)
                    ?.takeIf { it <= java.math.BigInteger.valueOf(0x10FFFF) }?.toInt()
                if (kod != null && kod != 0 && Character.isValidCodePoint(kod)) String(Character.toChars(kod)) else m.value
            } else {
                ADLI[e.lowercase()] ?: m.value
            }
        }
        return BOSLUK.replace(t, " ").trim()
    }
}
