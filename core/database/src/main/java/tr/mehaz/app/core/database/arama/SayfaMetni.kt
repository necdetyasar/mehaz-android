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
    private val BOSLUK = Regex("\\s+")
    private val ADLI = mapOf("amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ")

    /** [bloklarJson]: `page.blocks` (`[[tür, içerik], …]`). Geçersizse boş metin. */
    fun cikar(bloklarJson: String): String {
        val bloklar = runCatching { MiniJson.oku(bloklarJson) as? List<*> }.getOrNull() ?: return ""
        return bloklar.mapNotNull { b ->
            val l = b as? List<*> ?: return@mapNotNull null
            val tur = l.getOrNull(0) as? String ?: return@mapNotNull null
            val icerik = l.getOrNull(1) as? String ?: return@mapNotNull null
            when {
                tur in ATLA -> null
                tur == "H" -> htmlMetni(icerik)
                else -> icerik
            }
        }.joinToString(" ")
    }

    /** Referans okuyucudaki `h2t`. */
    fun htmlMetni(html: String): String {
        var t = DIPNOT.replace(html, "")
        t = BLOK_ETIKET.replace(t, " ")
        t = ETIKET.replace(t, "")
        t = VARLIK.replace(t) { m ->
            val e = m.groupValues[1]
            if (e[0] == '#') {
                val kod = if (e.length > 1 && (e[1] == 'x' || e[1] == 'X')) e.substring(2).toIntOrNull(16) else e.substring(1).toIntOrNull(10)
                if (kod != null && kod != 0 && Character.isValidCodePoint(kod)) String(Character.toChars(kod)) else m.value
            } else {
                ADLI[e.lowercase()] ?: m.value
            }
        }
        return BOSLUK.replace(t, " ").trim()
    }
}
