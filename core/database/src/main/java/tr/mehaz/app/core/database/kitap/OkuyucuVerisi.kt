package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani

/**
 * Okuyucunun kişisel verisi `library.db`'de (Görev 2.4; ANDROID_UYARLAMA madde 3: "ayar, konum, yer imi,
 * vurgu ve not veritabanındadır"):
 * - okuma ayarları → `pref` (anahtar `okuyucu.<ad>`, değer JSON),
 * - yer imleri → `bookmark`, vurgu ve notlar → `highlight`.
 *
 * Okuyucu her kayıtta durumun tamamını gönderir (`{prefs, marks, hls}`); [yaz] veritabanını bu duruma
 * eşitler ve yalnız değişen satırlara dokunur. Kitap silinse de işaretler kalır (yabancı anahtar yok).
 * Geçersiz alan veya öğe yazılmaz (sahte değer üretilmez); okuyucu eksik ayarı varsayılanla tamamlar.
 */
class OkuyucuVerisi(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    data class YerImi(val id: String, val kitap: String, val sayfa: Int, val zaman: Long) {
        /** Okuyucu `ts` göndermediyse true (eşitlemede var olan zaman korunur). Karşılaştırmaya girmez. */
        var zamanYok: Boolean = false
    }

    data class Vurgu(
        val id: String,
        val kitap: String,
        val sayfa: Int,
        val blok: Int,
        val bas: Int,
        val son: Int,
        val renk: Int,
        val alinti: String,
        val not: String,
        val zaman: Long,
    ) {
        var zamanYok: Boolean = false
    }

    /** Okuyucunun beklediği durum: `{"prefs":{…},"marks":[…],"hls":[…]}`. */
    fun oku(): String {
        val m = LinkedHashMap<String, Any?>()
        m["prefs"] = ayarlar()
        m["marks"] = yerImleri().map { y ->
            linkedMapOf("id" to kimlikDegeri(y.id), "bk" to y.kitap, "n" to y.sayfa, "ts" to y.zaman)
        }
        m["hls"] = vurgular().map { v ->
            linkedMapOf(
                "id" to kimlikDegeri(v.id), "bk" to v.kitap, "n" to v.sayfa, "b" to v.blok, "s" to v.bas, "e" to v.son,
                "c" to v.renk, "t" to v.alinti, "note" to v.not, "ts" to v.zaman,
            )
        }
        return MiniJson.yaz(m)
    }

    fun ayarlar(): Map<String, Any?> {
        val m = LinkedHashMap<String, Any?>()
        vt.sorgu("SELECT key, value FROM pref WHERE key LIKE 'okuyucu.%' ORDER BY key") { s ->
            val ad = (s.metin(0) ?: "").removePrefix(ONEK)
            val deger = runCatching { MiniJson.oku(s.metin(1) ?: "") }.getOrNull()
            ayarDegeri(ad, deger)?.let { m[ad] = it }
        }
        return m
    }

    fun yerImleri(): List<YerImi> =
        vt.sorgu("SELECT id, book_id, page_no, created_at FROM bookmark ORDER BY created_at, id") {
            YerImi(it.metin(0) ?: "", it.metin(1) ?: "", it.int(2), it.long(3))
        }

    fun vurgular(): List<Vurgu> =
        vt.sorgu("SELECT id, book_id, page_no, block, start, \"end\", color, quote, note, created_at FROM highlight ORDER BY created_at, id") {
            Vurgu(it.metin(0) ?: "", it.metin(1) ?: "", it.int(2), it.int(3), it.int(4), it.int(5), it.int(6), it.metin(7) ?: "", it.metin(8) ?: "", it.long(9))
        }

    /**
     * Veritabanını okuyucunun gönderdiği duruma eşitler (tek işlem): durumda olmayan işaret silinir,
     * yeni olan eklenir, değişen güncellenir. [durumJson] alanı olmayan kısım (ör. `prefs` yok) değiştirilmez.
     */
    fun yaz(durumJson: String) {
        val m = MiniJson.oku(durumJson) as? Map<*, *> ?: throw IllegalArgumentException("durum nesne değil")
        vt.islem {
            (m["prefs"] as? Map<*, *>)?.let { ayarlariEsitle(it) }
            (m["marks"] as? List<*>)?.let { l -> yerImleriniEsitle(l.mapNotNull(::yerImi), hamKimlikler(l)) }
            (m["hls"] as? List<*>)?.let { l -> vurgulariEsitle(l.mapNotNull(::vurgu), hamKimlikler(l)) }
        }
    }

    /** Gelen listedeki bütün kimlikler (geçersiz öğeninki dahil): bunların satırı silinmez. */
    private fun hamKimlikler(l: List<*>): Set<String> = l.mapNotNull { kimlik((it as? Map<*, *>)?.get("id")) }.toSet()

    /**
     * Eski `durum.json`'daki veriyi (Görev 2.1–2.3) bir kez taşır. Var olan hiçbir şeyin üzerine yazmaz:
     * işaretler kimliği veya sayfası zaten varsa atlanır; ayarlar yalnız veritabanında hiç ayar yoksa alınır.
     * Tekrar çağrılması zararsızdır. Taşınan yer imi ve vurgu sayısını döndürür.
     */
    fun dosyadanTasi(durumJson: String): Pair<Int, Int> {
        val m = MiniJson.oku(durumJson) as? Map<*, *> ?: throw IllegalArgumentException("durum nesne değil")
        return vt.islem {
            if (tasindiMi()) return@islem 0 to 0
            // Ayarlar anahtar anahtar: veritabanında olan ayarın üzerine yazılmaz, eksik olan alınır.
            (m["prefs"] as? Map<*, *>)?.forEach { (k, v) ->
                val ad = k as? String ?: return@forEach
                val d = ayarDegeri(ad, v) ?: return@forEach
                vt.calistir("INSERT OR IGNORE INTO pref(key,value) VALUES(?,?)", ONEK + ad, MiniJson.yaz(d))
            }
            var y = 0
            (m["marks"] as? List<*>)?.mapNotNull(::yerImi)?.forEach { b ->
                y += vt.calistir(
                    "INSERT OR IGNORE INTO bookmark(id,book_id,page_no,created_at) VALUES(?,?,?,?)",
                    b.id, b.kitap, b.sayfa, b.zaman,
                )
            }
            var v = 0
            (m["hls"] as? List<*>)?.mapNotNull(::vurgu)?.forEach { h ->
                v += vt.calistir(VURGU_EKLE.replace("INSERT OR REPLACE", "INSERT OR IGNORE"), *vurguDegerleri(h))
            }
            // Bir kez: dosya kenara konamasa bile bir daha taşınmaz (silinen işaretler geri gelmesin).
            vt.calistir("INSERT OR REPLACE INTO pref(key,value) VALUES(?,?)", TASINDI, "true")
            y to v
        }
    }

    /** Eski dosya daha önce taşındı mı? */
    fun tasindiMi(): Boolean = vt.tek("SELECT 1 FROM pref WHERE key=?", TASINDI) { true } ?: false

    private fun ayarlariEsitle(gelen: Map<*, *>) {
        val mevcut = ayarlar()
        val yeni = LinkedHashMap<String, Any?>()
        for ((k, v) in gelen) {
            val ad = k as? String ?: continue
            ayarDegeri(ad, v)?.let { yeni[ad] = it }
        }
        for (ad in mevcut.keys - yeni.keys) vt.calistir("DELETE FROM pref WHERE key=?", ONEK + ad)
        for ((ad, v) in yeni) {
            if (mevcut[ad] == v) continue
            vt.calistir(
                "INSERT INTO pref(key,value) VALUES(?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value",
                ONEK + ad, MiniJson.yaz(v),
            )
        }
    }

    /**
     * [gelenKimlikler]: gelen listede adı geçen bütün kimlikler. Öğe doğrulamadan geçemediyse yazılmaz,
     * ama veritabanındaki satırı da silinmez (kullanıcı verisi kaybolmasın).
     */
    private fun yerImleriniEsitle(gelen: List<YerImi>, gelenKimlikler: Set<String>) {
        val mevcut = yerImleri().associateBy { it.id }
        // Aynı sayfaya iki yer imi olamaz (okuyucu da izin vermez); ilk gelen kalır.
        val yeni = LinkedHashMap<String, YerImi>()
        val sayfalar = HashSet<Pair<String, Int>>()
        for (b in gelen) if (b.id !in yeni && sayfalar.add(b.kitap to b.sayfa)) yeni[b.id] = b
        for (id in mevcut.keys - gelenKimlikler) vt.calistir("DELETE FROM bookmark WHERE id=?", id)
        for (b0 in yeni.values) {
            // ts gelmediyse var olan zaman korunur.
            val b = if (b0.zamanYok) b0.copy(zaman = mevcut[b0.id]?.zaman ?: b0.zaman) else b0
            if (mevcut[b.id] == b) continue
            vt.calistir("DELETE FROM bookmark WHERE book_id=? AND page_no=? AND id<>?", b.kitap, b.sayfa, b.id)
            vt.calistir(
                "INSERT OR REPLACE INTO bookmark(id,book_id,page_no,created_at) VALUES(?,?,?,?)",
                b.id, b.kitap, b.sayfa, b.zaman,
            )
        }
    }

    private fun vurgulariEsitle(gelen: List<Vurgu>, gelenKimlikler: Set<String>) {
        val mevcut = vurgular().associateBy { it.id }
        val yeni = LinkedHashMap<String, Vurgu>()
        for (h in gelen) if (h.id !in yeni) yeni[h.id] = h
        for (id in mevcut.keys - gelenKimlikler) vt.calistir("DELETE FROM highlight WHERE id=?", id)
        for (h0 in yeni.values) {
            val eski = mevcut[h0.id]
            val h = if (h0.zamanYok && eski != null) h0.copy(zaman = eski.zaman) else h0
            if (eski == h) continue
            if (eski == null) {
                vt.calistir(VURGU_EKLE, *vurguDegerleri(h))
            } else {
                // Güncellemede metin sürümü (text_revision) korunur: konum, vurgunun yapıldığı metne bağlıdır.
                vt.calistir(
                    "UPDATE highlight SET book_id=?,page_no=?,block=?,start=?,\"end\"=?,color=?,quote=?,note=? WHERE id=?",
                    h.kitap, h.sayfa, h.blok, h.bas, h.son, h.renk, h.alinti, h.not, h.id,
                )
            }
        }
    }

    private fun vurguDegerleri(h: Vurgu): Array<Any?> {
        // Vurgu konumu metnin o sürümüne bağlıdır (VERI.md); kitap yoksa 1.
        val surum = vt.tek("SELECT text_revision FROM book WHERE id=?", h.kitap) { it.int(0) } ?: 1
        return arrayOf(h.id, h.kitap, h.sayfa, h.blok, h.bas, h.son, h.renk, h.alinti, h.not, surum, h.zaman)
    }

    private fun yerImi(o: Any?): YerImi? {
        val m = o as? Map<*, *> ?: return null
        val id = kimlik(m["id"]) ?: return null
        val kitap = (m["bk"] as? String)?.takeIf { KITAP.matches(it) } ?: return null
        val sayfa = tamsayi(m["n"]) ?: return null
        return YerImi(id, kitap, sayfa, zaman(m["ts"])).also { it.zamanYok = m["ts"] !is Double }
    }

    private fun vurgu(o: Any?): Vurgu? {
        val m = o as? Map<*, *> ?: return null
        val id = kimlik(m["id"]) ?: return null
        val kitap = (m["bk"] as? String)?.takeIf { KITAP.matches(it) } ?: return null
        val sayfa = tamsayi(m["n"]) ?: return null
        val blok = tamsayi(m["b"])?.takeIf { it >= 0 } ?: return null
        val bas = tamsayi(m["s"])?.takeIf { it >= 0 } ?: return null
        val son = tamsayi(m["e"])?.takeIf { it > bas } ?: return null
        val renk = tamsayi(m["c"])?.takeIf { it in 1..3 } ?: return null
        val alinti = (m["t"] as? String)?.take(EN_UZUN_ALINTI) ?: ""
        // Çok uzun not reddedilmez, kesilir (vurgu ve notun kendisi kaybolmasın).
        val not = ((m["note"] as? String) ?: "").take(EN_UZUN_NOT)
        return Vurgu(id, kitap, sayfa, blok, bas, son, renk, alinti, not, zaman(m["ts"])).also { it.zamanYok = m["ts"] !is Double }
    }

    private fun zaman(o: Any?): Long = (o as? Double)?.takeIf { it > 0 && it < 1e15 }?.toLong() ?: saat()

    companion object {
        private const val ONEK = "okuyucu."
        private const val TASINDI = "sistem.eskiOkuyucuDosyasiTasindi"
        const val EN_UZUN_ALINTI = 2_000
        const val EN_UZUN_NOT = 100_000
        private val KITAP = Regex("[A-Za-z0-9_-]{1,64}")
        private val KIMLIK = Regex("[A-Za-z0-9_-]{1,64}")
        private const val VURGU_EKLE =
            "INSERT OR REPLACE INTO highlight(id,book_id,page_no,block,start,\"end\",color,quote,note,text_revision,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?)"

        /** Okuyucu kimliği sayı (yer imi: zaman damgası) veya metin ("h…") olabilir; metin olarak saklanır. */
        private fun kimlik(o: Any?): String? = when (o) {
            is String -> o.takeIf { KIMLIK.matches(it) }
            is Double -> if (o == Math.rint(o) && o >= 0 && o < 1e15) o.toLong().toString() else null
            else -> null
        }

        /**
         * Saklanan sayısal kimlik okuyucuya yine sayı olarak gider (okuyucu kimlikleri `===` ile karşılaştırır).
         * Varsayım (reader.js): yer imi kimliği sayıdır (`Date.now()`), vurgu kimliği "h" ile başlayan metindir;
         * yalnız rakamdan oluşan metin kimlik üretilmez.
         */
        private fun kimlikDegeri(id: String): Any = if (id.isNotEmpty() && id.length < 16 && id.all { it.isDigit() }) id.toLong() else id

        private fun tamsayi(o: Any?): Int? {
            val d = o as? Double ?: return null
            if (d != Math.rint(d) || d < Int.MIN_VALUE || d > Int.MAX_VALUE) return null
            return d.toInt()
        }

        /**
         * Okuma ayarları ve geçerli değerleri (OKUYUCU.md "Okuma ayarları", reader.js DEF). Geçersizse null:
         * okuyucu o ayarı varsayılanla açar.
         */
        fun ayarDegeri(ad: String, o: Any?): Any? {
            fun sayi(min: Double, max: Double, adim: Double): Double? {
                val d = (o as? Double) ?: return null
                if (d < min - 1e-9 || d > max + 1e-9) return null
                val k = (d - min) / adim
                return if (kotlin.math.abs(k - Math.rint(k)) < 1e-6) d else null
            }
            return when (ad) {
                "theme" -> (o as? String)?.takeIf { it in setOf("auto", "paper", "sepia", "night", "oled") }
                "fsTr" -> sayi(14.0, 30.0, 1.0)
                "fsAr" -> sayi(20.0, 48.0, 1.0)
                "lh" -> sayi(1.3, 2.4, 0.05)
                "wt" -> sayi(300.0, 600.0, 25.0)
                "mx" -> (o as? String)?.takeIf { it in setOf("s", "m", "l") }
                "al" -> (o as? String)?.takeIf { it in setOf("justify", "start") }
                "swipe", "swap", "cite", "wake" -> o as? Boolean
                else -> null
            }
        }
    }
}
