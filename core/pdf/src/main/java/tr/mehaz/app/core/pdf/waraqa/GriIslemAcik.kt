package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu

/** Modül dışına açılan görüntü işlemleri (Nuqta girdisi, yazı tipi öğrenme). */
object GriIslemAcik {
    /** Küçültmede alan ortalaması, büyütmede kübik. */
    fun boyutlandir(g: GriGoruntu, w: Int, h: Int): GriGoruntu = when {
        w == g.genislik && h == g.yukseklik -> g
        w <= g.genislik && h <= g.yukseklik -> GriIslem.alanKucult(g, w, h)
        else -> GriIslem.kubik(g, w, h)
    }

    fun kirp(g: GriGoruntu, x0: Int, y0: Int, x1: Int, y1: Int): GriGoruntu =
        GriIslem.kirp(g, x0.coerceIn(0, g.genislik), y0.coerceIn(0, g.yukseklik), x1.coerceIn(0, g.genislik), y1.coerceIn(0, g.yukseklik))
}
