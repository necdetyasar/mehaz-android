package tr.mehaz.app.sor

import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.Hazirlik
import tr.mehaz.app.core.database.arama.Kelimeler
import tr.mehaz.app.core.database.arama.SorArama
import tr.mehaz.app.core.database.arama.SorKesiti
import java.io.File

/**
 * Sor sınavı: uygulamanın arama, istek ve denetim koduyla cevapları ölçer (docs/07_KALITE/SOR_SINAVI.md). Önce [istekler]
 * `istek.json` yazar, dışarıdaki betik yapay zekâdan `yanit.json` alır, sonra [denetle] uydurma alıntıyı ve doğru sayfayı sayar.
 * Gerçek kitap gerektirir; MEHAZ_SINAV klasörü verilmezse atlanır, CI'da çalışmaz.
 */
class SorSinavi {
    @get:Rule val gecici = TemporaryFolder()
    private val klasor = System.getProperty("mehaz.sinav")?.let(::File)
    private fun oku(ad: String) = MiniJson.oku(File(klasor, ad).readText())

    @Test fun istekler() {
        assumeTrue(klasor != null && !File(klasor, "yanit.json").exists())
        val sorgu = oku("sorgu.json") as Map<*, *>
        val db = File(klasor, "sinav-cevap.db")
        KutuphaneSemasi.ac(db, gecici.root).use { v ->
            val h = Hazirlik(v)
            if (h.durum().hazir == 0) {
                val soru = File(klasor, "kunye.jsonl").readLines().map { MiniJson.oku(it) as Map<*, *> }.associate { it["y"] as String to (it["s"] as List<*>).map { s -> s.toString() } }
                for (id in h.kitaplar()) h.bekleyen(id, 0, 9999).forEach { s -> soru["$id:${s.no}"]?.let { h.yaz(s, it) } }
            }
            AramaDizini(v).calis()
            println("SINAV hazırlık ${h.durum()}")
            val l = (oku("secilen.json") as List<*>).map { s ->
                val g = sorgu[s] as Map<*, *>
                val ifade = SorIstemi.sorguCoz(MiniJson.yaz(g))!!
                val kokler = (ifade + s.toString()).flatMapTo(HashSet(), Kelimeler::kokler)
                val a = SorArama(v).ara(s.toString(), ifade, null, 40)
                mapOf(
                    "s" to s, "yer" to a.map { "${it.kitap}:${it.sayfaNo}" }, "metin" to a.map { it.metin },
                    "istek" to SorIstemi.cevapSorusu(s.toString(), a.map { y -> y.ad to Kelimeler.sade(y.metin.substring(SorKesiti.sec(y.metin, kokler, 3000))) }),
                )
            }
            File(klasor, "istek.json").writeText(MiniJson.yaz(mapOf("sistem" to SorIstemi.CEVAP, "l" to l)))
        }
    }

    @Test fun denetle() {
        assumeTrue(klasor != null && File(klasor, "yanit.json").exists())
        val yanit = oku("yanit.json") as Map<*, *>
        val dogru = (oku("ters.json") as List<*>).associate { (it as Map<*, *>)["s"] to it["dogru"] as List<*> }
        var cumle = 0; var atilan = 0; var cevapli = 0; var isabet = 0; var olculen = 0; var ilk = 0
        val yazi = StringBuilder()
        for (o in (oku("istek.json") as Map<*, *>)["l"] as List<*>) {
            val m = o as Map<*, *>
            val metin = (m["metin"] as List<*>).map { it.toString() }
            val yer = (m["yer"] as List<*>).map { it.toString() }
            val c = SorIstemi.cevapCoz(yanit[m["s"]] as? String ?: continue, metin.map(AramaNormu::esle))
            if (c == null) { yazi.append("\n# ${m["s"]}\nOKUNAMADI\n"); continue }
            cumle += c.cumleler.size + c.atilan; atilan += c.atilan
            if (c.cumleler.isNotEmpty()) cevapli++
            val d = dogru[m["s"]]
            if (d != null) { olculen++; if (c.sayfalar.any { yer[it] in d }) isabet++; if (c.sayfalar.take(3).any { yer[it] in d }) ilk++ }
            yazi.append("\n# ${m["s"]}\nbeklenen $d · seçilen ${c.sayfalar.map { yer[it] }} · atılan ${c.atilan}\n")
            c.cumleler.forEach { x -> yazi.append("- ${x.metin}  [${yer[x.sayfa]}: ${metin[x.sayfa].substring(x.yer).take(140)}]\n") }
        }
        File(klasor, "sonuc.txt").writeText(yazi.toString())
        println("SINAV cümle $cumle, alıntısı bulunamayıp atılan $atilan; cevaplı $cevapli; doğru sayfa seçildi $isabet/$olculen (ilk üçte $ilk)")
    }
}
