package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani

/**
 * Sor'a yazılmış sorular ve cevapları (`asked`, v22, K104). Yalnız aynı yazılan soru aynı sayılır (büyük harf, ş/s ve noktalama farkı
 * dışında); benzer soru listede gösterilir, kullanıcı seçer. Saklanan parça gösterilmeden önce kitabın sayfasında aynen aranır.
 */
class SorGecmisi(private val vt: Veritabani) {
    /** [kapsam]: cevabın arandığı kitapların özeti ([kapsamOzeti]). */
    data class Soru(val anahtar: String, val yazi: String, val zaman: Long, val kapsam: String = "")

    /** Cevabın dayandığı yer. [terimler]: okuyucuda boyanacak ifadeler, [cumleler]: cevabın bu yere dayanan cümleleri. */
    class Yer(val bulgu: LafizArama.Bulgu, val terimler: List<String>, val cumleler: List<String>)
    class Cevap(val yerler: List<Yer>, val zaman: Long)

    /** Yeniden eskiye; aynı soru farklı kapsamlarda sorulduysa bir kez. */
    fun liste(): List<Soru> = vt.sorgu("SELECT key,question,created_at,scope FROM asked ORDER BY created_at DESC") { Soru(it.metin(0)!!, it.metin(1)!!, it.long(2), it.metin(3)!!) }.distinctBy { it.anahtar }

    /** Cevap alınamadıysa [yerler] boş verilir; o zaman eski cevabın üstüne yazılmaz. */
    fun yaz(soru: String, kapsam: Collection<String>?, yerler: List<Yer>, zaman: Long = System.currentTimeMillis()) {
        val k = anahtar(soru).ifEmpty { return }
        if (yerler.isEmpty()) {
            vt.calistir("INSERT INTO asked(key,scope,question,body,created_at) VALUES(?,?,?,'',?) ON CONFLICT(key,scope) DO UPDATE SET created_at=excluded.created_at WHERE body=''", k, kapsamOzeti(kapsam), soru, zaman)
            return
        }
        val body = MiniJson.yaz(yerler.map { y ->
            val p = y.bulgu.pasaj
            mapOf("k" to y.bulgu.kitap, "n" to y.bulgu.sayfaNo, "p" to p.metin, "v" to p.vurgular.map { listOf(it.first, it.last) }, "c" to y.cumleler, "t" to y.terimler)
        })
        vt.calistir("INSERT OR REPLACE INTO asked(key,scope,question,body,created_at) VALUES(?,?,?,?,?)", k, kapsamOzeti(kapsam), soru, body, zaman)
    }

    /**
     * Bu sorunun saklı cevabı. Kitabı kaldırılmış, arşivlenmiş ya da sayfası değişmiş yer cümleleriyle birlikte düşer; cümlesi olan
     * bir yer düştüyse cevap eksik kalacağı için null döner ve soru yeniden sorulur.
     */
    fun oku(soru: String, kapsam: Collection<String>?): Cevap? = oku(anahtar(soru), kapsamOzeti(kapsam))

    fun oku(anahtar: String, kapsam: String): Cevap? {
        val (body, zaman) = vt.tek("SELECT body,created_at FROM asked WHERE key=? AND scope=?", anahtar, kapsam) { it.metin(0)!! to it.long(1) } ?: return null
        if (body.isEmpty()) return null
        return try {
            val l = ArrayList<Yer>()
            for (o in MiniJson.oku(body) as List<*>) {
                val m = o as Map<*, *>
                @Suppress("UNCHECKED_CAST") val cumleler = m["c"] as List<String>
                val b = bulgu(m)
                if (b == null) { if (cumleler.isNotEmpty()) return null else continue }
                @Suppress("UNCHECKED_CAST") l += Yer(b, m["t"] as List<String>, cumleler)
            }
            if (l.isEmpty()) null else Cevap(l, zaman)
        } catch (e: RuntimeException) {
            // Bozuk kayıt soruyu engellemez; yeniden sorulur.
            null
        }
    }

    private fun bulgu(m: Map<*, *>): LafizArama.Bulgu? {
        val kitap = m["k"] as String
        val no = (m["n"] as Double).toInt()
        val parca = m["p"] as String
        val vurgular = (m["v"] as List<*>).map { v -> (v as List<*>).let { (it[0] as Double).toInt()..(it[1] as Double).toInt() } }
        require(parca.isNotEmpty() && vurgular.all { it.first >= 0 && it.last < parca.length })
        return vt.tek(
            "SELECT p.idx,p.title,p.blocks,p.ocr FROM page p JOIN book b ON b.id=p.book_id WHERE p.book_id=? AND p.no=? AND b.archived_at IS NULL AND p.searchable=1", kitap, no,
        ) { r ->
            val metin = SayfaMetni.duz(r.metin(2) ?: "[]")
            val yer = metin.indexOf(parca)
            if (yer < 0) null
            else LafizArama.Bulgu(kitap, r.int(0), no, r.metin(1), Pasaj(parca, vurgular, yer > 0, yer + parca.length < metin.length, 0), r.int(3))
        }?.let { b -> if (b.bolum != null) b else b.copy(bolum = LafizArama(vt).bolum(kitap, no)) }
    }

    fun sil(anahtar: String) { vt.calistir("DELETE FROM asked WHERE key=?", anahtar) }
    fun hepsiniSil() { vt.calistir("DELETE FROM asked") }

    companion object {
        fun anahtar(soru: String): String = AramaNormu.normallestir(soru).trim().take(2000)

        fun kapsamOzeti(kitaplar: Collection<String>?): String =
            if (kitaplar == null) "" else java.security.MessageDigest.getInstance("SHA-256").digest(kitaplar.sorted().joinToString("\n").toByteArray()).joinToString("") { "%02x".format(it) }

        /** [yazi]ya benzeyenler, en çok ortak kökü olan önce; yazı boşsa en yeniler. */
        fun benzer(liste: List<Soru>, yazi: String, adet: Int): List<Soru> {
            val n = anahtar(yazi)
            if (n.isEmpty()) return liste.take(adet)
            val kokler = Kelimeler.kokler(yazi).toSet()
            return liste.map { s ->
                val ortak = Kelimeler.kokler(s.yazi).toSet().count { it in kokler }
                s to if (s.anahtar.startsWith(n)) 1000 else ortak
            }.filter { it.second > 0 }.sortedByDescending { it.second }.take(adet).map { it.first }
        }
    }
}
