package tr.mehaz.app.core.pdf.waraqa

import tr.mehaz.app.core.pdf.GriGoruntu
import tr.mehaz.app.core.pdf.OcrSatiri
import tr.mehaz.app.core.pdf.Yazi

/**
 * Dili bilinmeyen ya da karışık sayfa (3.0.0, K76): Arapça satır Waraqa'dan, Latin yazılı satır Tesseract'tan (Türkçe).
 * İki yazının birlikte geçtiği satır bölünür, her bölümü kendi motoru okur (3.0.3, K80). Güvenilir tek Arapça satırı
 * olmayan sayfa Türkçedir: bütünü Tesseract ile okunur, araya yanlış Arapça harf girmez (3.0.2).
 */
class KarmaSayfa(private val wq: Waraqa, private val turkce: (GriGoruntu, tekSatir: Boolean) -> List<OcrSatiri>) {

    private class Okunan(val metin: String, val guven: Float)

    fun oku(g: GriGoruntu): List<OcrSatiri> {
        val s = wq.sayfa(g)
        val arap = wq.ocrSatirlari(s)
        if (KarmaKarar.turkceSayfaMi(arap)) return turkce(s.goruntu, false)
        val latinSatir = arap.count { KarmaKarar.latinSatirMi(it.metin) }
        return arap.mapIndexed { i, satir ->
            val latin = KarmaKarar.latinSatirMi(satir.metin)
            val o = bolerekOku(s, i, turkceAkis = latin || latinSatir * 2 >= arap.size) ?: when {
                latin -> isaretliOku(s.satirlar[i].tanima, wq.satirGoruntusu(s, i))
                // Güveni düşük "Arapça" satır Türkçe olabilir: Tesseract emin biçimde Latin okursa o alınır.
                latinSatir > 0 && satir.guven < KarmaKarar.GUVENLI_ARAPCA ->
                    latinOku(wq.satirGoruntusu(s, i)).takeIf { it.guven >= 70f && KarmaKarar.latinSatirMi(it.metin) }
                else -> null
            }
            if (o == null) satir else satir.copy(metin = o.metin, guven = o.guven)
        }
    }

    private fun latinOku(g: GriGoruntu): Okunan {
        val t = turkce(g, true)
        return if (t.isEmpty()) Okunan("", 0f) else Okunan(t.joinToString(" ") { it.metin }, t.map { it.guven }.average().toFloat())
    }

    /** Satır başındaki madde işaretini Tesseract « » * diye okuyor: işaret görüntüden ayrılır, metne "•" olarak konur. */
    private fun isaretliOku(t: Waraqa.Tanima, g: GriGoruntu): Okunan {
        val x = KarmaKarar.maddeSonu(t, g) ?: return latinOku(g)
        val o = latinOku(GriIslem.kirp(g, x, 0, g.genislik, g.yukseklik))
        return if (o.metin.isBlank()) latinOku(g) else Okunan("• " + o.metin, o.guven)
    }

    /** İki yazılı satır: bölümler ayrı okunur ve okuma sırasıyla birleştirilir. Tek yazılı satırda null. */
    private fun bolerekOku(s: Waraqa.SayfaSonucu, i: Int, turkceAkis: Boolean): Okunan? {
        val t = s.satirlar[i].tanima
        val harfler = t.gorsel.filter { Character.isLetter(it) }
        if (harfler.none { Yazi.arapHarfMi(it.code) } || harfler.none { Yazi.latinHarfMi(it.code) }) return null
        val g = wq.satirGoruntusu(s, i)
        val parcalar = KarmaKarar.parcala(t, g) ?: return null
        val renk = GriIslem.yuzdelik(g.piksel, 90f).toInt()
        val pay = g.yukseklik / 5
        val okunan = parcalar.map { p ->
            // Satırın ucundaki parçada kırpıntının kendi payı vardır; yalnız kesilen kenar doldurulur.
            val k = GriIslem.dolgula(GriIslem.kirp(g, p.x0, 0, p.x1, g.yukseklik), 0, 0, if (p.x0 == 0) 0 else pay, if (p.x1 == g.genislik) 0 else pay, renk)
            p to if (p.arap) wq.satir(k).let { Okunan(it.metin, it.guven * 100f) } else if (p.x0 == 0) isaretliOku(wq.satir(k), k) else latinOku(k)
        }.filter { it.second.metin.isNotBlank() }
        if (okunan.isEmpty()) return null
        val sirali = KarmaKarar.okumaSirasi(okunan, turkceAkis)
        val harf = sirali.sumOf { it.metin.length }
        return Okunan(sirali.joinToString(" ") { it.metin.trim() }, (sirali.sumOf { (it.guven * it.metin.length).toDouble() } / harf).toFloat())
    }
}
