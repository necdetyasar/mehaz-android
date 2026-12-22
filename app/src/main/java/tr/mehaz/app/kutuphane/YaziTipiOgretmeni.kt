package tr.mehaz.app.kutuphane

import android.content.Context
import tr.mehaz.app.core.pdf.Ogretmen
import tr.mehaz.app.core.pdf.OgretmenSatiri
import tr.mehaz.app.core.pdf.PdfBelgesi
import tr.mehaz.app.core.pdf.waraqa.Waraqa
import tr.mehaz.app.core.pdf.waraqa.WaraqaOgretmen
import java.io.Closeable

/**
 * Yazı tipi öğrenmenin (Görev 11.4) uygulamadaki öğretmeni: Waraqa yalnız gerektiğinde (kitapta denetlenecek Arapça
 * yazı tipi varsa) açılır. [bildir] okunan örnek sayfa sayısıyla çağrılır (ekrandaki adım için).
 */
class YaziTipiOgretmeni(
    private val context: Context,
    private val belge: PdfBelgesi,
    private val bildir: (Int) -> Unit,
) : Ogretmen, Closeable {
    private var wq: Waraqa? = null
    private var denendi = false
    private var sayac = 0

    override fun satirlar(sayfaNo: Int): List<OgretmenSatiri>? {
        if (!denendi) {
            denendi = true
            wq = WaraqaMotoru.ac(context)?.also { w -> PdfOcr.calisan { w.durdur() } }
        }
        val w = wq ?: return null
        bildir(sayac)
        return WaraqaOgretmen(belge, w).satirlar(sayfaNo).also { bildir(++sayac) }
    }

    /** Okunan örnek sayfa (0: öğrenme gerekmedi). */
    val okunanSayfa get() = sayac

    override fun close() {
        PdfOcr.calisan(null)
        wq?.close()
        wq = null
    }
}
