package tr.mehaz.app.model

import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.anlam.Vektor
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
    /**
     * [vektor] yoksa yalnız kelimeyle aranır. [bolumler]: Dil modelinin kitapların kendi başlıkları arasından seçtikleri, en uygunu
     * önce (K98). [hepsi]: kullanıcı "yine de göster" dedi.
     */
    class Istek(
        val soru: String, val arapca: String?, val modelId: String?, val vektor: FloatArray?, val kapsam: List<String>?, val diller: Set<String>,
        val adet: Int = SorServisi.ADIM, val hepsi: Boolean = false, val bolumler: List<AnlamDizini.Baslik> = emptyList(),
        /** Sorunun konusunun kitaplardaki adının vektörleri. */
        val konular: List<FloatArray> = emptyList(),
    )

    /** [bolum]: seçilen başlıkların yazısı, Eleyici'ye üçüncü soru olarak verilir. [esikli]: sınırı geçen yoksa "bulunamadı". */
    class Toplanan(
        val soru: String, val arapca: String?, val bolum: String?, val adaylar: List<EleyiciKurali.Aday>, val esikli: Boolean, val kisa: Boolean,
        val adet: Int, val dahaVar: Boolean, val eksik: List<String>, val durum: AnlamDizini.Durum?, val kopyalar: Map<Pair<String, Int>, List<AnlamDizini.Yer>>,
    )

    class Elenen(val yerler: List<AnlamDizini.Yer>, val elenen: Int, val dahaVar: Boolean)

    /** Dil modeline gösterilecek başlıklar: Türkçe ve Arapça sorunun her birine en yakın olanlar. */
    fun basliklar(modelId: String, vektorler: List<FloatArray>, kapsam: List<String>?): List<AnlamDizini.Baslik> =
        vektorler.flatMap { AnlamDizini(vt).basliklar(modelId, it, kapsam, BOLUM_ADAYI) }.distinctBy { AramaNormu.normallestir(it.baslik) }

    fun topla(i: Istek): Toplanan {
        val dizin = AnlamDizini(vt)
        val metinler = listOfNotNull(i.soru, i.arapca)
        val d = i.modelId?.let { dizin.durum(it, i.kapsam) }
        val kapi = if (i.hepsi) null else KelimeKapisi(vt).bak(i.soru, i.arapca, i.kapsam)
        // Bir iki kelimelik yazıda ölçü kelimenin kendisidir (K83): geçmiyorsa "bulunamadı", geçiyorsa yalnız geçtiği yerler.
        val kisa = kapi?.kisa == true
        val eksik = kapi?.eksik.orEmpty()
        if (kisa && !kapi.gecti) return Toplanan(i.soru, i.arapca, null, emptyList(), true, true, i.adet, false, eksik, d, emptyMap())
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
        // Seçilen başlıkların anlamı soruya eklenir: günlük dille sorulan soru kitabın kendi terimine yaklaşır.
        val bolumler = if (kisa) emptyList() else i.bolumler
        val ek = if (kisa) emptyList() else listOf(bolumler.map { it.vektor }, i.konular).filter { it.isNotEmpty() }.map(Vektor::topla)
        val bolumlu = i.vektor?.takeIf { ek.isNotEmpty() }?.let { v -> Vektor.topla((listOf(v) + ek).map { Vektor.normalize(it) ?: it }) }
        val anlam = listOfNotNull(i.vektor, bolumlu).flatMap { v ->
            i.diller.flatMap { dil -> tekil(kelimeli(dizin.ara(i.modelId!!, v, dil, i.kapsam, if (kisa) SorServisi.KISA_HAVUZ else i.adet * 3)), i.adet) }
        }
        val kelime = KelimeArama(vt)
        val yerler = anlam + tekil(kelimeli(kelime.ara(metinler, i.diller, i.kapsam, i.adet * 3)), i.adet) +
            tekil(kelimeli(kelime.ara(metinler, i.diller, i.kapsam, BASLIK_ADEDI * 2, baslikta = true)), BASLIK_ADEDI)
        val olcu = bolumlu ?: i.vektor
        val adaylar = yerler.distinctBy { Triple(it.bulgu.kitap, it.bulgu.sira, it.bas) }
            .map { y -> EleyiciKurali.Aday(y, olcu?.let { dizin.uzaklik(i.modelId!!, it, y) }, null) }
        // "Kelbir" gibi yalın yazıda kelimenin geçmesi yeter; "Ofsayt nedir?" bir sorudur, cevabı da olmalı.
        val yalin = kisa && i.soru.trim().split(Regex("\\s+")).size <= 2 && !i.soru.trim().endsWith('?')
        return Toplanan(
            i.soru, i.arapca, bolumler.take(2).joinToString(" ") { it.baslik }.ifEmpty { null }, adaylar, esikli = !yalin && !i.hepsi, kisa, i.adet,
            dahaVar && i.adet < SorServisi.EN_COK, eksik, d, kopyalar,
        )
    }

    companion object {
        private const val BASLIK_ADEDI = 6
        private const val BOLUM_ADAYI = 20
        /** Eleyici bu kadar yeri bir seferde okur; aralarda yeni soru gelirse bırakır. */
        private const val ELEME_GRUBU = 4

        /**
         * [puanlar]: önceden okunanlar, (soru metni, kitap, sayfa, parça) → puan; yeniler eklenir. [oku]: soru ve metinler → puanlar.
         * [gecerli] false olunca bırakılır, null döner.
         */
        fun ele(
            t: Toplanan, puanlar: MutableMap<List<Any>, Double>, tarif: ModelTarifi, gecerli: () -> Boolean, oku: (String, List<String>) -> List<Double>,
        ): Elenen? {
            fun anahtar(y: AnlamDizini.Yer, soru: String) = listOf(soru, y.bulgu.kitap, y.bulgu.sira, y.bas)
            // Türkçe metin Arapça soruyla okunmaz; en yüksek puan sayılır.
            val sorular = listOfNotNull(t.soru to null, t.arapca?.let { it to "ar" }, t.bolum?.let { it to null })
            for ((soru, dil) in sorular) {
                t.adaylar.map { it.yer }.filter { (dil == null || it.dil == dil) && anahtar(it, soru) !in puanlar }.chunked(ELEME_GRUBU).forEach { g ->
                    if (!gecerli()) return null
                    oku(Parcalayici.modelMetni(soru), g.map { tarif.belgeMetni(it.bulgu.bolum, Parcalayici.modelMetni(it.metin)) })
                        .forEachIndexed { k, p -> puanlar[anahtar(g[k], soru)] = p }
                }
            }
            val okunan = t.adaylar.map { a -> a.copy(puan = sorular.mapNotNull { puanlar[anahtar(a.yer, it.first)] }.maxOrNull()) }
            val l = if (t.esikli) EleyiciKurali.sec(okunan, tarif.esik, if (t.kisa) 0.0 else tarif.altEsik) else EleyiciKurali.sirala(okunan)
            val sayfa = okunan.distinctBy { it.yer.bulgu.kitap to it.yer.bulgu.sira }.size
            return Elenen(l.take(t.adet), if (t.kisa && l.isNotEmpty()) 0 else sayfa - l.size, l.size > t.adet || (l.isNotEmpty() && t.dahaVar))
        }
    }
}
