package tr.mehaz.app.ezber

import tr.mehaz.app.core.database.ezber.Sureler
import tr.mehaz.app.mim.KonusKurallari

/** "Mülk'ü tekrar ettim" (3.4.0, K90): Mim'e yazılan sözden defterdeki yer bulunur. Kaydı yine kullanıcı yapar. */
object EzberSozu {
    private val YAPTI = Regex("\\b(tekrar (ettim|yaptim|okudum|ettik)|tekrarladim|ezberledim|ezber(imi|e)? (okudum|yaptim|verdim|bitirdim)|hocaya (okudum|verdim)|(tekrarini|tekrarimi|ezberini|dersini|dersimi) (yaptim|bitirdim|okudum|verdim))\\b")
    private const val EK = "(yi|yu|i|u|nin|nun|in|un|si|sini|suresi|suresini|suresinin)?"

    /** [bolumler]: defterdeki kimlik, sure numarası ve ad. Dönen: sözde adı geçenlerin kimlikleri. */
    fun bul(metin: String, bolumler: List<Triple<String, Int?, String>>): List<String> {
        val s = KonusKurallari.sade(metin)
        if ('?' in metin || !YAPTI.containsMatchIn(s)) return emptyList()
        return bolumler.filter { (_, sure, baslik) ->
            val ad = KonusKurallari.sade(if (sure != null) Sureler.hepsi[sure - 1].ad else baslik)
            val cuz = Regex("^(\\d+)\\. cuz$").find(ad)?.groupValues?.get(1)
            if (cuz != null) Regex("(?<!\\d)$cuz\\.? ?(inci|uncu|nci|ncu)? cuz").containsMatchIn(s)
            // Tireli adlar ("Âl-i İmrân") boşlukla da yazılır.
            else ad.length > 1 && Regex("\\b${ad.split('-', ' ').joinToString("[- ]?") { Regex.escape(it) }}$EK\\b").containsMatchIn(s)
        }.map { it.first }
    }
}
