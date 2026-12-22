package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.Ogretmen
import tr.mehaz.app.core.pdf.OgretmenSatiri
import tr.mehaz.app.core.pdf.PdfBelgesi
import kotlin.math.max

/**
 * Yazı tipi öğrenmenin öğretmeni (Görev 11.4): sayfayı çizer, Waraqa ile okur, satır kutularını PDF koordinatına
 * (nokta, y yukarı) çevirir. Döndürülmüş sayfa (Waraqa yönü kendisi düzelttiyse) öğretmen olmaz: kutular eşleşmez.
 */
class WaraqaOgretmen(
    private val belge: PdfBelgesi,
    private val wq: Waraqa,
    private val dpi: Float = 200f,
    private val enUzunKenar: Int = 3000,
) : Ogretmen {
    override fun satirlar(sayfaNo: Int): List<OgretmenSatiri>? {
        val (w, h) = belge.boyut(sayfaNo) ?: return null
        var o = dpi / 72f
        val uzun = max(w, h) * o
        if (uzun > enUzunKenar) o *= enUzunKenar / uzun
        val g = belge.goruntu(sayfaNo, o) ?: return null
        val s = wq.sayfa(g, duzelt = false)
        if (s.donus != 0) return null
        return s.satirlar.map { r ->
            OgretmenSatiri(r.tanima.metin, r.kutu.x0 / o, h - r.kutu.y1 / o, r.kutu.x1 / o, h - r.kutu.y0 / o)
        }
    }
}
