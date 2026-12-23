package tr.mehaz.app.arac

import tr.mehaz.app.KutuphaneListesi
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.ezber.EzberMetni

/** Ana ekran aracının iki satırı (3.6.0, K93). Saf kural; ezber ve kitap dışında bir şey göstermez. */
internal object AracMetni {
    data class Satir(val baslik: String, val alt: String?)

    /** Ezber defteri boşsa null: satır görünmez. */
    fun ezber(g: Ezber.Gun, defterBos: Boolean, bugun: Long): Satir? = when {
        defterBos -> null
        g.kalan.isEmpty() -> Satir(EzberMetni.baslik(g), "Ezber defteri")
        else -> Satir(
            g.kalan.first().baslik + if (g.kalan.size > 1) " +${g.kalan.size - 1}" else "",
            EzberMetni.tur(g.kalan.first().tur(bugun)) + " · yaklaşık ${EzberMetni.toplamDakika(g.kalan, bugun)} dakika",
        )
    }

    /** Hiç kitap açılmadıysa null. */
    fun kitap(kitaplar: List<KitapKaydi>): Pair<String, Satir>? = KutuphaneListesi.devam(kitaplar.filter { it.arsivlenme == null })?.let { k ->
        k.id to Satir(k.baslik, listOfNotNull("${k.birim ?: "s."} ${k.konum}", k.yuzde?.let { "%$it" }).joinToString(" · "))
    }
}
