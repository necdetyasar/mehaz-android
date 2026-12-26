package tr.mehaz.app.model

import org.junit.Assume.assumeTrue
import org.junit.Test
import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.Gomucu
import tr.mehaz.app.core.database.anlam.Vektor
import tr.mehaz.app.core.database.arama.AramaDizini
import java.io.File
import java.net.URI

/**
 * Sor sınavı: doğru sayfası bilinen sorular uygulamanın gerçek arama koduna sorulur (docs/07_KALITE/SOR_SINAVI.md).
 * Gerçek kitap ve model gerektirir; MEHAZ_SINAV klasörü verilmezse atlanır, CI'da çalışmaz.
 */
class SorSinavi {
    private val klasor = System.getProperty("mehaz.sinav")?.let(::File)
    private val tarifler by lazy { File("src/main/assets/model/tarifler.json").readText() }
    private val anlam by lazy { ModelTarifi.sec(tarifler, ModelRolu.ANLAM, listOf("embeddinggemma")) }
    private val eleyici by lazy { ModelTarifi.sec(tarifler, ModelRolu.ELEYICI, listOf("multilingual-reranker")) }
    private val ozet = "a".repeat(64)

    private fun oku(ad: String) = MiniJson.oku(File(klasor, ad).readText())

    /** llama-server'ın gömme ucu; adres klasördeki `anlam.txt`'dedir. */
    private fun vektorler(l: List<String>): List<FloatArray> {
        val b = URI(File(klasor, "anlam.txt").readText().trim()).toURL().openConnection() as java.net.HttpURLConnection
        b.doOutput = true
        b.setRequestProperty("Content-Type", "application/json")
        b.outputStream.use { it.write(MiniJson.yaz(mapOf("input" to l)).toByteArray()) }
        val y = MiniJson.oku(b.inputStream.use { it.readBytes().decodeToString() }) as Map<*, *>
        return (y["data"] as List<*>).map { d -> Vektor.normalize(((d as Map<*, *>)["embedding"] as List<*>).map { (it as Double).toFloat() }.toFloatArray())!! }
    }

    private val gomucu = object : Gomucu {
        override val ozet = this@SorSinavi.ozet
        override val boyut = 768
        override fun belgeler(parcalar: List<Pair<String?, String>>) = vektorler(parcalar.map { (b, m) -> anlam.belgeMetni(b, m) })
    }

    private fun ac() = KutuphaneSemasi.ac(File(klasor, "library.db"), File(klasor, "yedek"))

    /** `kutuphane.json`'daki kitapları gerçek kütüphane dosyasına yazar ve tarar; yarım kalırsa sürer. */
    @Test fun kur() {
        assumeTrue(klasor != null && File(klasor, "kur").exists())
        val kitaplar = (oku("kutuphane.json") as List<*>).map { it as Map<*, *> }
        ac().use { vt ->
            if (vt.tek("SELECT count(*) FROM book") { it.int(0) } == 0) vt.islem {
                for (k in kitaplar) {
                    vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES(?,?,?,'00',1)", k["id"], k["id"], k["dil"])
                    (k["sayfalar"] as List<*>).forEachIndexed { i, s ->
                        val (b, m) = s as List<*>
                        vt.calistir("INSERT INTO page(book_id,idx,no,title,blocks,searchable) VALUES(?,?,?,?,?,1)", k["id"], i, i + 1, b, MiniJson.yaz(listOf(listOf("p", m))))
                    }
                }
            }
            AramaDizini(vt).calis()
            println("kelime dizini hazır")
            var n = 0
            val bit = System.currentTimeMillis() + 540_000
            val s = AnlamDizini(vt).calis(gomucu, kitaplar.filter { it["vektor"] == true }.map { it["id"] as String }, { System.currentTimeMillis() < bit }) { if (++n % 100 == 0) println("anlam ${n * 8} sayfa") }
            println("anlam dizini $s")
        }
    }

    private class Okuyucu(klasor: File, pay: Int) : AutoCloseable {
        private val s = ProcessBuilder(File(klasor, "eleyici.sh").path).start()
        private val yaz = s.outputStream.bufferedWriter()
        private val oku = s.inputStream.bufferedReader()
        private val hafiza = HashMap<Pair<String, String>, Double>()
        /** Okunan puanlar saklanır; sınav yinelenince yalnız yeni çiftler okunur. */
        private val kayit = File(klasor, "puanlar$pay.tsv")
        init {
            klasor.listFiles { f -> f.name.startsWith("puanlar") }!!.forEach { f -> f.forEachLine { l -> l.split('\t').let { if (it.size == 3) hafiza[it[0] to it[1]] = it[2].toDouble() } } }
        }
        private val ek = java.io.FileWriter(kayit, true).buffered()
        private fun duz(s: String) = s.replace(Regex("\\s+"), " ")
        var okunan = 0
        fun puanla(ham: String, hamMetinler: List<String>): List<Double> {
            val soru = duz(ham)
            val metinler = hamMetinler.map(::duz)
            val yeni = metinler.filter { soru to it !in hafiza }.distinct()
            okunan += metinler.size
            if (yeni.isNotEmpty()) {
                for (m in yeni) yaz.write("$soru\t$m\n")
                yaz.write("\n"); yaz.flush()
                for (m in yeni) (1 / (1 + Math.exp(-oku.readLine().toDouble()))).let { hafiza[soru to m] = it; ek.write("$soru\t$m\t$it\n") }
            }
            return metinler.map { hafiza.getValue(soru to it) }
        }
        override fun close() { ek.close(); yaz.close(); s.waitFor() }
    }

    /** `sorular.json`: s, ar, ekler, dogru ("kitap:sayfa"; boşsa konu dışı). Sonuç `sonuc.json`'a yazılır. */
    @Test fun olc() {
        assumeTrue(klasor != null && File(klasor, "sorular.json").exists() && !File(klasor, "kur").exists())
        val sorular = (oku("sorular.json") as List<*>).map { it as Map<*, *> }
        val (pay, bolen) = (System.getenv("MEHAZ_SINAV_PAY") ?: "0/1").split('/').map { it.toInt() }
        val cikti = ArrayList<Any?>()
        ac().use { vt: Veritabani ->
            Okuyucu(klasor!!, pay).use { o ->
                val arama = SorAramasi(vt)
                fun v(m: String) = vektorler(listOf(anlam.soruMetni(m)))[0]
                sorular.forEachIndexed { n, q ->
                    if (n % bolen != pay) return@forEachIndexed
                    val s = q["s"] as String
                    val ar = q["ar"] as String?
                    val dogru = q["dogru"] as List<*>
                    val temel = v(s).let { t -> if (ar == null) t else Vektor.topla(listOf(t, v(ar))) }
                    val yontemler = linkedMapOf<String, List<String>>("simdi" to emptyList())
                    (q["ekler"] as? Map<*, *>)?.forEach { (ad, l) -> yontemler[ad as String] = (l as List<*>).map { it as String } }
                    val r = LinkedHashMap<String, Any?>()
                    for ((ad, ekler) in yontemler) {
                        val bas = System.nanoTime()
                        val t = arama.topla(SorAramasi.Istek(s, ar, ozet, temel, null, setOf("tr", "ar"), ekler = ekler.map { it to v(it) }))
                        val sure = (System.nanoTime() - bas) / 1_000_000
                        val once = o.okunan
                        val e = SorAramasi.ele(t, HashMap(), eleyici, { true }, o::puanla)!!
                        fun ad(y: AnlamDizini.Yer) = "${y.bulgu.kitap}:${y.bulgu.sayfaNo}"
                        // Aday başına: kendi sorusunun puanı ve her söylenişin puanı (yalnız aynı dilde; yoksa null).
                        fun metin(y: AnlamDizini.Yer) = eleyici.belgeMetni(y.bulgu.bolum, tr.mehaz.app.core.database.anlam.Parcalayici.modelMetni(y.metin))
                        val puanlar = if (t.kisa) emptyList() else t.adaylar.distinctBy { listOf(ad(it.yer), it.yer.bas, it.baslik) }.let { l ->
                            val sutun = listOf(s to null, ar to "ar").plus(ekler.map { it to tr.mehaz.app.core.database.anlam.Parcalayici.dil(it) }).map { (m, d) ->
                                val g = l.filter { m != null && (d == null || it.yer.dil == d) }
                                g.chunked(4).flatMap { k -> k.zip(o.puanla(tr.mehaz.app.core.database.anlam.Parcalayici.modelMetni(m!!), k.map { metin(it.yer) })) }.toMap()
                            }
                            l.map { a -> listOf(ad(a.yer), a.baslik, a.yer.bas) + sutun.map { it[a] } }
                        }
                        r[ad] = mapOf(
                            "puanlar" to puanlar,
                            "aday" to t.adaylar.any { ad(it.yer) in dogru }, "okunan" to o.okunan - once, "ms" to sure,
                            "yer" to e.yerler.map { listOf(ad(it), it.puan, it.metin) },
                        )
                    }
                    cikti += mapOf("n" to n, "s" to s, "r" to r)
                }
            }
        }
        File(klasor, "sonuc$pay.json").writeText(MiniJson.yaz(cikti))
        println("bitti ${cikti.size}")
    }
}
