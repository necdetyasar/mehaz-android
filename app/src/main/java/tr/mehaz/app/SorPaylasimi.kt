package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.sor.SorSonucu

/** Sor'un cevabının paylaşılan yazısı (4.2.0, K104): soru, cümleler, her birinin kitabı ve sayfası. */
object SorPaylasimi {
    /** Paylaşılacak cümle yoksa null. */
    fun metin(s: SorSonucu, kitaplar: List<KitapKaydi>): String? {
        val l = s.yerler.mapNotNull { y ->
            val k = kitaplar.firstOrNull { it.id == y.bulgu.kitap } ?: return@mapNotNull null
            if (y.cumleler.isEmpty()) return@mapNotNull null
            // Arapça ad satırın yönünü değiştirmesin.
            val eser = listOfNotNull(k.baslik, k.muellif, k.cilt).joinToString(", ") { "\u2068$it\u2069" }
            y.cumleler.joinToString(" ") + "\n($eser, ${k.birim ?: "s."} ${y.bulgu.sayfaNo})"
        }
        return if (l.isEmpty()) null else (listOf(s.soru) + l + "Me'haz · Yapay zekâ yazdı, yanılabilir.").joinToString("\n\n")
    }
}
