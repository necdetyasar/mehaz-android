package tr.mehaz.app.model

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.AyniMetin
import tr.mehaz.app.core.database.anlam.KelimeEsi
import tr.mehaz.app.core.database.anlam.KelimeKapisi
import tr.mehaz.app.core.database.anlam.Parcalayici
import tr.mehaz.app.core.database.arama.KelimeArama

/**
 * Sor'un Eleyici'li araması: adayları toplar, okutur, seçer. Android'e ve modellere bağlı değildir; Sor sınavı (SorSinavi)
 * bilgisayarda aynı kodu ölçer.
 */
internal class SorAramasi(private val vt: Veritabani) {
    /** [vektor] yoksa yalnız kelimeyle aranır. [hepsi]: kullanıcı "yine de göster" dedi. */
    class Istek(
        val soru: String, val arapca: String?, val modelId: String?, val vektor: FloatArray?, val kapsam: List<String>?, val diller: Set<String>,
        val adet: Int = SorServisi.ADIM, val hepsi: Boolean = false,
        /** Sorunun başka söylenişleri ve vektörleri; yalnız aday bulur, Eleyici'ye özgün soru verilir. */
        val ekler: List<Pair<String, FloatArray?>> = emptyList(), val ekAdet: Int = 5,
    )

    class Toplanan(
        val soru: String, val arapca: String?, val adaylar: List<EleyiciKurali.Aday>, val kisa: Boolean, val hepsi: Boolean, val dahaVar: Boolean,
        val eksik: List<String>, val durum: AnlamDizini.Durum?, val kopyalar: Map<Pair<String, Int>, List<AnlamDizini.Yer>>,
    )

    class Elenen(val yerler: List<AnlamDizini.Yer>, val elenen: Int)

    fun topla(i: Istek): Toplanan {
        val dizin = AnlamDizini(vt)
        val metinler = listOfNotNull(i.soru, i.arapca)
        val d = i.modelId?.let { dizin.durum(it, i.kapsam) }
        val kapi = if (i.hepsi) null else KelimeKapisi(vt).bak(i.soru, i.arapca, i.kapsam)
        // Bir iki kelimelik yazıda ölçü kelimenin kendisidir (K83): geçmiyorsa "bulunamadı", geçiyorsa yalnız geçtiği yerler.
        val kisa = kapi?.kisa == true
        val eksik = kapi?.eksik.orEmpty()
        if (kisa && !kapi.gecti) return Toplanan(i.soru, i.arapca, emptyList(), kisa = true, i.hepsi, false, eksik, d, emptyMap())
        fun kelimeli(l: List<AnlamDizini.Yer>) = if (!kisa) l else l.mapNotNull { y ->
            KelimeEsi.yerler(kapi.kelimeler, y.metin).takeIf { it.isNotEmpty() }?.let { r -> y.copy(bulgu = y.bulgu.copy(pasaj = y.bulgu.pasaj.copy(vurgular = r))) }
        }
        var dahaVar = false
        val kopyalar = HashMap<Pair<String, Int>, List<AnlamDizini.Yer>>()
        fun tekil(l: List<AnlamDizini.Yer>, adet: Int): List<AnlamDizini.Yer> {
            val t = AyniMetin.birlestir(l)
            if (t.size > adet) dahaVar = true
            return t.take(adet).map { (y, k) -> if (k.isNotEmpty()) kopyalar[y.bulgu.kitap to y.bulgu.sira] = k; y }
        }
        val kelime = KelimeArama(vt)
        val l = i.vektor?.let { v ->
            i.diller.flatMap { dil -> tekil(kelimeli(dizin.ara(i.modelId!!, v, dil, i.kapsam, if (kisa) SorServisi.KISA_HAVUZ else i.adet * 3)), i.adet) }
        }.orEmpty() + tekil(kelimeli(kelime.ara(metinler, i.diller, i.kapsam, i.adet * 3)), i.adet)
        val ek = if (kisa) emptyList() else i.ekler.flatMap { (m, v) ->
            v?.let { x -> i.diller.flatMap { dil -> tekil(dizin.ara(i.modelId!!, x, dil, i.kapsam, i.ekAdet * 3), i.ekAdet) } }.orEmpty() +
                tekil(kelime.ara(listOf(m), i.diller, i.kapsam, i.ekAdet * 3), i.ekAdet)
        }
        val basliklar = tekil(kelime.ara(metinler, i.diller, i.kapsam, BASLIK_ADEDI * 2, baslikta = true), BASLIK_ADEDI)
        val adaylar = (l + ek).map { EleyiciKurali.Aday(it, false, null) } + basliklar.map { EleyiciKurali.Aday(it, true, null) }
        return Toplanan(i.soru, i.arapca, adaylar, kisa, i.hepsi, dahaVar && i.adet < SorServisi.EN_COK, eksik, d, kopyalar)
    }

    companion object {
        private const val BASLIK_ADEDI = 6
        /** Eleyici bu kadar yeri bir seferde okur; aralarda yeni soru gelirse bırakır. */
        private const val ELEME_GRUBU = 4

        /**
         * [puanlar]: önceden okunanlar, (Arapça soru mu, kitap, sayfa, parça) → puan; yeniler eklenir. [oku]: soru ve metinler → puanlar.
         * [gecerli] false olunca bırakılır, null döner.
         */
        fun ele(
            t: Toplanan, puanlar: MutableMap<List<Any>, Double>, tarif: ModelTarifi, gecerli: () -> Boolean, oku: (String, List<String>) -> List<Double>,
        ): Elenen? {
            fun anahtar(y: AnlamDizini.Yer, arapca: Boolean) = listOf(arapca, y.bulgu.kitap, y.bulgu.sira, y.bas)
            for ((soru, ar) in listOfNotNull(t.soru to false, t.arapca?.let { it to true })) {
                // Türkçe metin Türkçe soruyla, Arapça metin iki soruyla da okunur.
                t.adaylar.map { it.yer }.filter { (!ar || it.dil == "ar") && anahtar(it, ar) !in puanlar }.distinctBy { anahtar(it, ar) }.chunked(ELEME_GRUBU).forEach { g ->
                    if (!gecerli()) return null
                    oku(Parcalayici.modelMetni(soru), g.map { tarif.belgeMetni(it.bulgu.bolum, Parcalayici.modelMetni(it.metin)) })
                        .forEachIndexed { k, p -> puanlar[anahtar(g[k], ar)] = p }
                }
            }
            val okunan = t.adaylar.map { a -> a.copy(puan = listOf(false, true).mapNotNull { puanlar[anahtar(a.yer, it)] }.maxOrNull()) }
            val yerler = if (t.kisa || t.hepsi) EleyiciKurali.sirala(okunan.filter { !t.kisa || !it.baslik }) else EleyiciKurali.sec(okunan, tarif.esik, tarif.baslikEsik)
            return Elenen(yerler, if (t.kisa) 0 else okunan.distinctBy { it.yer.bulgu.kitap to it.yer.bulgu.sira }.size - yerler.size)
        }
    }
}
