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
            // `basliklar.json`: büyük kütüphanedeki gibi çok sayıda gerçek başlık; sayfasız tek kitap olarak.
            if (File(klasor, "basliklar.json").exists()) {
                if (vt.tek("SELECT 1 FROM book WHERE id='kat'") { 1 } == null) vt.islem {
                    vt.calistir("INSERT INTO book(id,title,lang,source_sha256,added_at) VALUES('kat','kat','ar','00',2)")
                    vt.calistir("INSERT INTO page(book_id,idx,no,title,blocks,searchable) VALUES('kat',0,1,NULL,'[]',0)")
                    (oku("basliklar.json") as List<*>).forEachIndexed { i, b -> vt.calistir("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES('kat',?,1,?,1)", i, b) }
                }
                println("başlıklar ${AnlamDizini(vt).calis(gomucu, listOf("kat"), { System.currentTimeMillis() < bit })}")
            }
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

    /** Dil modelinin seçtiği başlık sıraları; llama-server'ın adresi `dil.txt`'dedir, cevaplar `secim.json`'da saklanır. */
    private fun sec(basliklar: List<AnlamDizini.Baslik>, soru: String): List<Int> {
        val b = URI(File(klasor, "dil.txt").readText().trim()).toURL().openConnection() as java.net.HttpURLConnection
        b.doOutput = true
        b.setRequestProperty("Content-Type", "application/json")
        val m = listOf(mapOf("role" to "system", "content" to Istemler.BOLUM), mapOf("role" to "user", "content" to Istemler.bolumSorusu(basliklar.map { it.baslik }, soru)))
        b.outputStream.use { it.write(MiniJson.yaz(mapOf("messages" to m, "max_tokens" to 20, "temperature" to 0, "chat_template_kwargs" to mapOf("enable_thinking" to false))).toByteArray()) }
        val y = MiniJson.oku(b.inputStream.use { it.readBytes().decodeToString() }) as Map<*, *>
        val c = ((y["choices"] as List<*>)[0] as Map<*, *>)["message"] as Map<*, *>
        return Istemler.bolumSecimi(c["content"] as String, basliklar.size)
    }

    /** `sorular.json`: s, ar, konu, dogru ("kitap:sayfa"; boşsa konu dışı). İlk koşu yalnız bölümleri seçer (`dil.txt` varken), ikincisi okur. */
    @Test fun olc() {
        assumeTrue(klasor != null && File(klasor, "sorular.json").exists() && !File(klasor, "kur").exists())
        val sorular = (oku("sorular.json") as List<*>).map { it as Map<*, *> }
        val secimDosyasi = File(klasor, "secim.json")
        val secim = LinkedHashMap<String, Any?>()
        if (secimDosyasi.exists()) (oku("secim.json") as Map<*, *>).forEach { (k, v) -> secim[k as String] = v }
        val cikti = ArrayList<Any?>()
        ac().use { vt: Veritabani ->
            val arama = SorAramasi(vt)
            fun v(m: String) = vektorler(listOf(anlam.soruMetni(m)))[0]
            fun hazirla(q: Map<*, *>): Triple<FloatArray, FloatArray?, List<AnlamDizini.Baslik>> {
                val t = v(q["s"] as String)
                val a = (q["ar"] as String?)?.let(::v)
                return Triple(t, a, arama.basliklar(ozet, listOfNotNull(t, a) + (q["konu"] as? List<*>).orEmpty().map { v(it as String) }, null))
            }
            if (File(klasor, "dil.txt").exists()) {
                for (q in sorular) if (q["s"] !in secim) {
                    val b = hazirla(q).third
                    secim[q["s"] as String] = sec(b, q["s"] as String).map { b[it].baslik }
                    secimDosyasi.writeText(MiniJson.yaz(secim))
                }
                println("bölüm seçimi bitti ${secim.size}")
                return
            }
            Okuyucu(klasor!!, 0).use { o ->
                sorular.forEachIndexed { n, q ->
                    val s = q["s"] as String
                    val konular = (q["konu"] as? List<*>).orEmpty().map { it as String }
                    val (t0, a0, b) = hazirla(q)
                    val secilen = (secim[s] as? List<*>).orEmpty().mapNotNull { x -> b.firstOrNull { it.baslik == x } }
                    val r = LinkedHashMap<String, Any?>()
                    for ((ad, bolumler) in listOf("bolumsuz" to emptyList(), "bolumlu" to secilen, "konulu" to secilen)) {
                        val bas = System.nanoTime()
                        val t = arama.topla(SorAramasi.Istek(s, q["ar"] as String?, ozet, if (a0 == null) t0 else Vektor.topla(listOf(t0, a0)), null, setOf("tr", "ar"), bolumler = bolumler, konular = if (ad == "konulu") konular.map(::v) else emptyList()))
                        val sure = (System.nanoTime() - bas) / 1_000_000
                        val once = o.okunan
                        val e = SorAramasi.ele(t, HashMap(), eleyici, { true }, o::puanla)!!
                        fun ad(y: AnlamDizini.Yer) = "${y.bulgu.kitap}:${y.bulgu.sayfaNo}"
                        r[ad] = mapOf(
                            "aday" to t.adaylar.map { ad(it.yer) }.distinct(), "okunan" to o.okunan - once, "ms" to sure, "kisa" to t.kisa,
                            "elenen" to e.elenen, "yer" to e.yerler.map { listOf(ad(it), it.puan, it.metin) },
                        )
                    }
                    cikti += mapOf("n" to n, "s" to s, "secim" to secilen.map { it.baslik }, "r" to r)
                    File(klasor, "sonuc0.json").writeText(MiniJson.yaz(cikti))
                }
            }
        }
        println("bitti ${cikti.size}")
    }
}
