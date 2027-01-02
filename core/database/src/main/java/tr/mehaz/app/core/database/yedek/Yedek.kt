package tr.mehaz.app.core.database.yedek

import tr.mehaz.app.core.database.KutuphaneSemasi
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.kitap.KitapSayilari
import tr.mehaz.app.core.database.kitap.IptalEdildi
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Yedek alma ve doğrulamada kullanıcıya gösterilecek sade Türkçe hata. */
class YedekHatasi(mesaj: String) : Exception(mesaj)

/**
 * Yedek kapsamı (VERI.md "Yedek"). [KISISEL]: kitap kataloğu (ad, müellif, ilim dalı, cilt) ve kişisel veri
 * (son konum, yer imi, vurgu, not, pasaj, düzeltilen ve kontrol edilen sayfalar, okuyucu ayarları); kitap sayfaları ve arama dizini yok, küçüktür.
 * [TAM]: kitap sayfaları, hazırlık ve orijinal dosyalar da; arama dizini geri yüklemeden sonra yeniden kurulur.
 */
enum class YedekKapsami(val ad: String) { KISISEL("kisisel"), TAM("tam") }

/** Yedeğin içindeki sayılar (deneme gösterimi ve sonuç ekranı için; gerçek veritabanından sayılır). */
data class YedekSayilari(
    val kitap: Int,
    val sayfa: Int,
    val konum: Int,
    val yerImi: Int,
    val vurgu: Int,
    val not: Int,
    val pasaj: Int,
    /** Kullanıcının düzelttiği ya da kontrol ettiği sayfalar (v13). Eski manifestte yoktur; 0 sayılır. */
    val duzeltme: Int = 0,
)

data class YedekDosyasi(val yol: String, val boyut: Long, val sha256: String)

/**
 * `manifest.json`: biçim adı ve sürümü, kapsam, uygulama sürümü, şema sürümü, zaman, sayılar ve her dosyanın
 * göreli yolu, boyutu, SHA-256 özeti.
 */
data class YedekManifesti(
    val surum: Int,
    val kapsam: YedekKapsami,
    val uygulama: String,
    val sema: Int,
    val zaman: Long,
    val sayilar: YedekSayilari,
    val dosyalar: List<YedekDosyasi>,
) {
    fun json(): String = MiniJson.yaz(
        linkedMapOf(
            "bicim" to Yedek.BICIM,
            "surum" to surum,
            "kapsam" to kapsam.ad,
            "uygulama" to uygulama,
            "sema" to sema,
            "zaman" to zaman,
            "sayilar" to linkedMapOf(
                "kitap" to sayilar.kitap, "sayfa" to sayilar.sayfa, "konum" to sayilar.konum,
                "yer_imi" to sayilar.yerImi, "vurgu" to sayilar.vurgu, "not" to sayilar.not, "pasaj" to sayilar.pasaj,
                "duzeltme" to sayilar.duzeltme,
            ),
            "dosyalar" to dosyalar.map { linkedMapOf("yol" to it.yol, "boyut" to it.boyut, "sha256" to it.sha256) },
        ),
    )
}

/** İlerleme: aşama adı ve (biliniyorsa) işlenen/toplam bayt. */
data class YedekIlerlemesi(val asama: String, val islenen: Long = 0, val toplam: Long = 0)

/**
 * Me'haz yedeği (Görev 4.2; 4.3.0, K106): sürümlü ZIP. İçinde `veri/library.db` (tutarlı kopya, [kopyala]), `veri/ayarlar.json`
 * (uygulamanın veritabanı dışındaki ayarları), tam yedekte `ozgun/` altında orijinal dosyalar ve en sonda `manifest.json`. Baştan sona
 * akış olarak yazılır ve okunur: dosyanın ikinci bir kopyası için yer istemez, boyut sınırı yoktur. 1. sürümde (4.2.1'e kadar) manifest
 * baştadır ve orijinal dosya yoktur; o da açılır.
 */
object Yedek {
    const val BICIM = "mehaz-yedek"
    const val SURUM = 2
    const val VT_YOLU = "veri/library.db"
    const val AYAR_YOLU = "veri/ayarlar.json"
    const val MANIFEST = "manifest.json"
    private val TEMEL = setOf(VT_YOLU, AYAR_YOLU)
    /** Orijinal dosya: `<özet>.<uzantı>`, `<özet>.json` ya da `<özet>.foto/<sıra>`. */
    private val OZGUN = Regex("ozgun/[0-9a-f]{64}\\.(?:(?!tmp$)[a-z0-9]{1,10}|foto/[0-9]{4,6})")
    private const val EN_BUYUK_MANIFEST = 64 * 1024 * 1024
    private const val EN_BUYUK_AYAR = 1024 * 1024
    /** Yedek açılırken telefonda boş kalması gereken yer. */
    private const val YER_PAYI = 64L * 1024 * 1024
    private val SHA = Regex("[0-9a-f]{64}")

    /** Türetilmiş veri: hiçbir kopyaya girmez, kitap metninden yeniden kurulur. */
    private val TURETILMIS = Regex("sem_.*|page_fts|page_word|ask_page|ask_one|search_index|word_todo|book_stat")
    /** Yalnız tam kopyaya girer: kitap metni ve kitaplardan yeniden üretilebilen hazırlık. */
    private val KITAP_ICERIGI = setOf("toc", "page", "page_ask")

    /**
     * Küçük ve tutarlı kopya (K97): şema aynen, içinde kişisel kayıtlar ve kitap bilgisi; [sayfalar] ise kitap metni de. Arama ve anlam
     * dizini kopyalanmaz. Bütün dosyayı kopyalamadığı için onlarca GB'lık kütüphanede de çalışır. Şemanın hangi sürüm olduğuna bakmaz.
     */
    fun kopyala(kaynak: File, hedef: File, sayfalar: Boolean, iptal: () -> Boolean = { false }) {
        if (hedef.exists()) throw YedekHatasi("Hedef dosya zaten var.")
        hedef.absoluteFile.parentFile?.mkdirs()
        val yarim = File(hedef.path + ".yaziliyor")
        fun temizle() = listOf("", "-wal", "-shm").forEach { File(yarim.path + it).delete() }
        temizle()
        try {
            Veritabani.ac(yarim).use { h ->
                h.betik("PRAGMA foreign_keys=OFF")
                h.calistir("ATTACH DATABASE ? AS k", kaynak.absolutePath)
                // Düz BEGIN: kaynakta yazma kilidi alınmaz; ilk okumadan sonra görülen veri işlem boyunca aynıdır.
                h.betik("BEGIN")
                val golge = h.sorgu("PRAGMA k.table_list") { Triple(it.metin(0), it.metin(1)!!, it.metin(2)) }.filter { it.first == "k" && it.third == "shadow" }.map { it.second }.toSet()
                class Oge(val tur: String, val ad: String, val sql: String)
                val ogeler = h.sorgu("SELECT type,name,sql FROM k.sqlite_master WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%' ORDER BY rowid") { Oge(it.metin(0)!!, it.metin(1)!!, it.metin(2)!!) }
                    .filter { it.ad !in golge }
                val tablolar = ogeler.filter { it.tur == "table" }
                for (t in tablolar) h.calistir(t.sql)
                for (t in tablolar) {
                    if (iptal()) throw IptalEdildi()
                    if (TURETILMIS.matches(t.ad) || (!sayfalar && t.ad in KITAP_ICERIGI)) continue
                    h.calistir("INSERT INTO main.\"${t.ad}\" SELECT * FROM k.\"${t.ad}\"")
                }
                if (sayfalar && tablolar.any { it.ad == "word_todo" }) h.calistir("INSERT INTO word_todo SELECT id FROM page")
                for (o in ogeler) if (o.tur != "table") h.calistir(o.sql)
                val surum = h.tek("PRAGMA k.user_version") { it.int(0) } ?: 0
                h.semaSurumu = surum
                h.betik("COMMIT")
                h.betik("DETACH DATABASE k; PRAGMA wal_checkpoint(TRUNCATE)")
            }
            if (!yarim.renameTo(hedef)) throw YedekHatasi("Kopya yerine konamadı.")
        } finally {
            temizle()
        }
    }

    /** Tam yedeğe giren orijinal dosya; [yol] `ozgun/` ile başlar. */
    class Ek(val yol: String, val dosya: File)

    /** Yedekteki bir yol orijinal dosya mı; öyleyse `ozgun/` altındaki adı. */
    fun ozgunAdi(yol: String): String? = if (OZGUN.matches(yol)) yol.removePrefix("ozgun/") else null

    /**
     * [kaynak] veritabanının yedeğini [cikti]ya yazar (kapatmaz). [calisma] geçici klasördür, iş bitince silinir. [ayarlarJson] bir JSON
     * nesnesi olmalıdır. Yazılan dosya sonra [denetle] ile baştan sona okunmalıdır.
     */
    fun yaz(
        kaynak: File,
        kapsam: YedekKapsami,
        ayarlarJson: String,
        uygulama: String,
        calisma: File,
        cikti: OutputStream,
        ekler: List<Ek> = emptyList(),
        iptal: () -> Boolean = { false },
        zaman: Long = System.currentTimeMillis(),
        ilerleme: (YedekIlerlemesi) -> Unit = {},
    ): YedekManifesti {
        require(MiniJson.oku(ayarlarJson) is Map<*, *>) { "ayarlar bir JSON nesnesi olmalı" }
        require(ekler.all { OZGUN.matches(it.yol) } && (ekler.isEmpty() || kapsam == YedekKapsami.TAM)) { "ek dosya yolu geçersiz" }
        calisma.deleteRecursively()
        calisma.mkdirs()
        try {
            ilerleme(YedekIlerlemesi("Kitaplık kopyalanıyor"))
            val vt = File(calisma, "kopya.db")
            kopyala(kaynak, vt, sayfalar = kapsam == YedekKapsami.TAM, iptal = iptal)
            // Sayılar kütüphanenindir (kişiselde sayfa yazılmaz ama deneme gösteriminde görünür).
            val sayilar = Veritabani.ac(kaynak, salt = true).use(::say)
            val sema = Veritabani.ac(vt).use { s ->
                butunluk(s)
                s.semaSurumu
            }
            if (sema < 1 || sema > KutuphaneSemasi.GECISLER.size) throw YedekHatasi("Veritabanı sürümü tanınmadı ($sema).")
            val toplam = vt.length() + ekler.sumOf { it.dosya.length() }
            val dosyalar = ArrayList<YedekDosyasi>()
            val z = ZipOutputStream(cikti.buffered(1 shl 18))
            var onceki = 0L
            fun ekle(yol: String, girdi: InputStream) {
                z.putNextEntry(ZipEntry(yol))
                val (boyut, sha) = girdi.use { g -> olc(g, z, iptal) { n -> ilerleme(YedekIlerlemesi("Yedek yazılıyor", onceki + n, toplam)) } }
                z.closeEntry()
                onceki += boyut
                dosyalar += YedekDosyasi(yol, boyut, sha)
            }
            z.setLevel(Deflater.BEST_SPEED)
            ekle(VT_YOLU, vt.inputStream())
            vt.delete()
            ekle(AYAR_YOLU, ayarlarJson.toByteArray(Charsets.UTF_8).inputStream())
            // Orijinaller zaten sıkıştırılmıştır (PDF, EPUB, fotoğraf).
            z.setLevel(Deflater.NO_COMPRESSION)
            for (e in ekler) ekle(e.yol, e.dosya.inputStream())
            z.setLevel(Deflater.BEST_SPEED)
            val manifest = YedekManifesti(SURUM, kapsam, uygulama, sema, zaman, sayilar, dosyalar)
            z.putNextEntry(ZipEntry(MANIFEST))
            z.write(manifest.json().toByteArray(Charsets.UTF_8))
            z.closeEntry()
            z.finish()
            z.flush()
            return manifest
        } finally {
            calisma.deleteRecursively()
        }
    }

    /** Yazılan yedeği baştan sona yeniden okur; [beklenen] ile bire bir aynı değilse [YedekHatasi]. [boyut] ilerleme içindir. */
    fun denetle(girdi: InputStream, beklenen: YedekManifesti, iptal: () -> Boolean = { false }, boyut: Long = 0, ilerleme: (YedekIlerlemesi) -> Unit = {}) {
        val bulunan = ArrayList<YedekDosyasi>()
        var manifest: YedekManifesti? = null
        gez(girdi, "Yedek denetleniyor", iptal, boyut, ilerleme) { ad, z ->
            if (ad == MANIFEST) manifest = manifestOku(metinOku(z, EN_BUYUK_MANIFEST)) else olc(z, null).let { (n, sha) -> bulunan += YedekDosyasi(ad, n, sha) }
            true
        }
        if (manifest != beklenen || bulunan != beklenen.dosyalar) throw YedekHatasi("Yedek doğrulanamadı; başka klasör dene.")
    }

    /** Doğrulanmış yedeğin açılmış hâli: manifest, veritabanı kopyası ve ayarlar metni. Orijinal dosyalar [ekleriAl] ile alınır. */
    class AcilmisYedek(val manifest: YedekManifesti, val vt: File, val ayarlarJson: String)

    /**
     * Yedeği baştan sona denetler: biçim ve sürüm, yalnız izinli göreli yollar, her dosya bir kez, boyut ve SHA-256 özeti, veritabanının
     * bütünlüğü ve şema sürümü, ayarların JSON nesnesi olması. Geçerliyse veritabanını [hedefKlasor] içine (`library.db`) bırakır ve
     * ayarları döndürür; değilse [YedekHatasi] verir ve hiçbir şey bırakmaz. [bosYer] telefondaki boş yerdir.
     */
    fun ac(
        girdi: InputStream,
        hedefKlasor: File,
        iptal: () -> Boolean = { false },
        bosYer: () -> Long = { Long.MAX_VALUE },
        boyut: Long = 0,
        ilerleme: (YedekIlerlemesi) -> Unit = {},
    ): AcilmisYedek {
        hedefKlasor.deleteRecursively()
        hedefKlasor.mkdirs()
        val vt = File(hedefKlasor, "library.db")
        var tamam = false
        try {
            var manifest: YedekManifesti? = null
            var ayarlar = ""
            val bulunan = HashMap<String, YedekDosyasi>()
            gez(girdi, "Yedek doğrulanıyor", iptal, boyut, ilerleme) { ad, z ->
                when {
                    ad == MANIFEST -> manifest = manifestOku(metinOku(z, EN_BUYUK_MANIFEST))
                    ad == AYAR_YOLU -> {
                        ayarlar = metinOku(z, EN_BUYUK_AYAR)
                        val b = ayarlar.toByteArray(Charsets.UTF_8)
                        bulunan[ad] = YedekDosyasi(ad, b.size.toLong(), ozet(b))
                    }
                    ad == VT_YOLU -> yerliYaz(vt, bosYer).use { c -> olc(z, c).let { (n, sha) -> bulunan[ad] = YedekDosyasi(ad, n, sha) } }
                    OZGUN.matches(ad) -> olc(z, null).let { (n, sha) -> bulunan[ad] = YedekDosyasi(ad, n, sha) }
                    manifest == null && bulunan.isEmpty() -> throw YedekHatasi("Bu dosya bir Me'haz yedeği değil.")
                    else -> throw YedekHatasi("Yedek bozuk: dosya listesi manifestle uyuşmuyor.")
                }
                true
            }
            val m = manifest ?: throw YedekHatasi(if (bulunan.isEmpty()) "Bu dosya bir Me'haz yedeği değil." else "Yedek yarım kalmış; başka bir yedek seç.")
            if (bulunan.keys != m.dosyalar.map { it.yol }.toSet()) throw YedekHatasi("Yedek bozuk: dosya listesi manifestle uyuşmuyor.")
            m.dosyalar.firstOrNull { bulunan[it.yol] != it }?.let { throw YedekHatasi("Yedek bozuk: ${it.yol} doğrulanamadı (özet tutmuyor).") }
            if (runCatching { MiniJson.oku(ayarlar) }.getOrNull() !is Map<*, *>) throw YedekHatasi("Yedek bozuk: ayarlar okunamadı.")
            ilerleme(YedekIlerlemesi("Veritabanı denetleniyor"))
            try {
                Veritabani.ac(vt, salt = true).use { s ->
                    if (s.semaSurumu != m.sema) throw YedekHatasi("Yedek bozuk: veritabanı sürümü manifestle uyuşmuyor.")
                    butunluk(s)
                    val tablolar = s.sorgu("SELECT name FROM sqlite_master WHERE type='table'") { it.metin(0) }.toSet()
                    val gerekli = setOf("book", "position", "bookmark", "highlight", "pref")
                    if (!tablolar.containsAll(gerekli)) throw YedekHatasi("Yedek bozuk: veritabanında gerekli tablolar yok.")
                    kapsamDenetle(s, m)
                }
            } catch (e: tr.mehaz.app.core.database.SqliteHatasi) {
                throw YedekHatasi("Yedek bozuk: veritabanı açılamadı.")
            }
            for (ek in listOf("-wal", "-shm")) File(vt.path + ek).delete()
            tamam = true
            return AcilmisYedek(m, vt, ayarlar)
        } finally {
            if (!tamam) hedefKlasor.deleteRecursively()
        }
    }

    /**
     * Doğrulanmış yedekteki orijinal dosyaları çıkarır. [hedef] dosyanın yazılacağı yeri, telefonda zaten varsa null döndürür. Her dosya
     * önce yanına yazılır, özeti tutarsa yerine konur. Çıkarılan dosya sayısı döner.
     */
    fun ekleriAl(girdi: InputStream, manifest: YedekManifesti, iptal: () -> Boolean = { false }, boyut: Long = 0, bosYer: () -> Long = { Long.MAX_VALUE }, ilerleme: (YedekIlerlemesi) -> Unit = {}, hedef: (YedekDosyasi) -> File?): Int {
        val istenen = manifest.dosyalar.filter { OZGUN.matches(it.yol) }.mapNotNull { d -> hedef(d)?.let { d.yol to (d to it) } }.toMap(HashMap())
        var n = 0
        if (istenen.isEmpty()) return 0
        gez(girdi, "Orijinal dosyalar alınıyor", iptal, boyut, ilerleme) { ad, z ->
            istenen.remove(ad)?.let { (d, f) ->
                f.absoluteFile.parentFile?.mkdirs()
                val yarim = File(f.path + ".tmp")
                try {
                    val (boy, sha) = yerliYaz(yarim, bosYer).use { olc(z, it) }
                    if (boy != d.boyut || sha != d.sha256) throw YedekHatasi("Yedek bozuk: ${d.yol} doğrulanamadı (özet tutmuyor).")
                    if (!yarim.renameTo(f)) throw YedekHatasi("Orijinal dosya yerine konamadı.")
                    n++
                } finally {
                    yarim.delete()
                }
            }
            istenen.isNotEmpty()
        }
        return n
    }

    /** ZIP'i baştan sona gezer; [oge] false döndürünce durur. Aynı ad iki kez, klasör ve bozuk ZIP kabul edilmez. */
    private fun gez(girdi: InputStream, asama: String, iptal: () -> Boolean, boyut: Long, ilerleme: (YedekIlerlemesi) -> Unit, oge: (String, InputStream) -> Boolean) {
        val sayan = object : java.io.FilterInputStream(girdi) {
            var okunan = 0L
            var son = 0L
            override fun read(): Int { val b = ByteArray(1); return if (read(b, 0, 1) < 0) -1 else b[0].toInt() and 0xFF }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (iptal()) throw IptalEdildi()
                val n = super.read(b, off, len)
                if (n > 0) okunan += n
                if (okunan - son >= 4L * 1024 * 1024) { son = okunan; ilerleme(YedekIlerlemesi(asama, okunan, boyut)) }
                return n
            }
        }
        ilerleme(YedekIlerlemesi(asama, 0, boyut))
        val adlar = HashSet<String>()
        try {
            val z = ZipInputStream(sayan.buffered(1 shl 18))
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) throw YedekHatasi("Yedek bozuk: ${e.name} bir klasör.")
                if (!adlar.add(e.name)) throw YedekHatasi("Yedek bozuk: aynı adla iki dosya var.")
                if (!oge(e.name, z)) return
                z.closeEntry()
            }
        } catch (e: ZipException) {
            throw YedekHatasi("Yedek bozuk ya da yarım.")
        } catch (e: java.io.EOFException) {
            throw YedekHatasi("Yedek bozuk ya da yarım.")
        }
    }

    /** Yazdıkça boş yere bakan çıktı. */
    private fun yerliYaz(f: File, bosYer: () -> Long): OutputStream = object : java.io.FilterOutputStream(f.outputStream()) {
        var bakilan = 0L
        init { bak() }
        private fun bak() { if (bosYer() < YER_PAYI) { close(); throw YedekHatasi("Telefonda yeterli boş yer yok.") } }
        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            bakilan += len
            if (bakilan >= YER_PAYI / 2) { bakilan = 0; bak() }
        }
    }

    /** Manifestteki kapsam içerikle tutmalı: kişiselde sayfa yok; tamda her kitabın sayfası var ve sayı beyanla aynı. */
    private fun kapsamDenetle(s: Veritabani, m: YedekManifesti) {
        val sayfa = s.tek("SELECT count(*) FROM page") { it.int(0) } ?: 0
        val sayfasiz = s.tek("SELECT count(*) FROM book b WHERE NOT EXISTS (SELECT 1 FROM page p WHERE p.book_id=b.id)") { it.int(0) } ?: 0
        val tutar = when (m.kapsam) {
            YedekKapsami.KISISEL -> sayfa == 0
            YedekKapsami.TAM -> sayfasiz == 0 && sayfa == m.sayilar.sayfa
        }
        if (!tutar) throw YedekHatasi("Yedek bozuk: içerik yedeğin türüyle (${m.kapsam.ad}) uyuşmuyor.")
    }

    /** Manifest metnini denetleyerek okur; eksik/yanlış alan veya yeni sürüm sade Türkçe hata verir. */
    fun manifestOku(metin: String): YedekManifesti {
        val m = runCatching { MiniJson.oku(metin) }.getOrNull() as? Map<*, *>
            ?: throw YedekHatasi("Bu dosya bir Me'haz yedeği değil (manifest okunamadı).")
        if (m["bicim"] != BICIM) throw YedekHatasi("Bu dosya bir Me'haz yedeği değil.")
        val surum = tamsayi(m["surum"]) ?: throw YedekHatasi("Yedek bozuk: manifest sürümü yok.")
        if (surum > SURUM) throw YedekHatasi("Bu yedek daha yeni bir Me'haz sürümüyle alınmış. Uygulamayı güncelleyip yeniden deneyin.")
        if (surum < 1) throw YedekHatasi("Yedek bozuk: manifest sürümü geçersiz.")
        val kapsam = YedekKapsami.entries.firstOrNull { it.ad == m["kapsam"] } ?: throw YedekHatasi("Yedek bozuk: kapsam tanınmadı.")
        val sema = tamsayi(m["sema"]) ?: throw YedekHatasi("Yedek bozuk: veritabanı sürümü yok.")
        if (sema > KutuphaneSemasi.GECISLER.size) {
            throw YedekHatasi("Bu yedek daha yeni bir Me'haz sürümüyle alınmış. Uygulamayı güncelleyip yeniden deneyin.")
        }
        if (sema < 1) throw YedekHatasi("Yedek bozuk: veritabanı sürümü geçersiz.")
        val s = m["sayilar"] as? Map<*, *> ?: throw YedekHatasi("Yedek bozuk: sayılar yok.")
        fun say(k: String) = tamsayi(s[k])?.takeIf { it >= 0 } ?: throw YedekHatasi("Yedek bozuk: sayılar okunamadı.")
        val sayilar = YedekSayilari(say("kitap"), say("sayfa"), say("konum"), say("yer_imi"), say("vurgu"), say("not"), say("pasaj"), if (s.containsKey("duzeltme")) say("duzeltme") else 0)
        val dosyalar = (m["dosyalar"] as? List<*>)?.map { o ->
            val d = o as? Map<*, *> ?: throw YedekHatasi("Yedek bozuk: dosya listesi okunamadı.")
            val yol = d["yol"] as? String ?: throw YedekHatasi("Yedek bozuk: dosya yolu yok.")
            // Yalnız bilinen göreli yollar: "../", mutlak yol, ters bölü vb. hiç kabul edilmez.
            if (yol !in TEMEL && !(surum >= 2 && kapsam == YedekKapsami.TAM && OZGUN.matches(yol))) throw YedekHatasi("Yedek bozuk: izinsiz dosya yolu.")
            val boyut = (d["boyut"] as? Double)?.takeIf { it >= 0 && it == Math.rint(it) }?.toLong()
                ?: throw YedekHatasi("Yedek bozuk: dosya boyutu okunamadı.")
            val sha = (d["sha256"] as? String)?.takeIf { SHA.matches(it) } ?: throw YedekHatasi("Yedek bozuk: dosya özeti okunamadı.")
            YedekDosyasi(yol, boyut, sha)
        } ?: throw YedekHatasi("Yedek bozuk: dosya listesi yok.")
        val yollar = dosyalar.map { it.yol }.toSet()
        if (!yollar.containsAll(TEMEL) || dosyalar.size != yollar.size) {
            throw YedekHatasi("Yedek bozuk: dosya listesi eksik veya fazla.")
        }
        val zaman = (m["zaman"] as? Double)?.toLong() ?: 0L
        return YedekManifesti(surum, kapsam, m["uygulama"] as? String ?: "", sema, zaman, sayilar, dosyalar)
    }

    /** Kütüphane veritabanındaki gerçek sayılar. */
    fun say(v: Veritabani): YedekSayilari {
        fun n(sql: String) = v.tek(sql) { it.int(0) } ?: 0
        fun varMi(t: String) = v.tek("SELECT 1 FROM sqlite_master WHERE name=?", t) { 1 } != null
        val pasaj = if (varMi("saved_passage")) n("SELECT count(*) FROM saved_passage") else 0
        return YedekSayilari(
            kitap = n("SELECT count(*) FROM book"),
            sayfa = if (varMi("book_stat")) n("SELECT coalesce(sum(${KitapSayilari.sutun("pages")}),0) FROM book b LEFT JOIN book_stat bs ON bs.book_id=b.id") else n("SELECT count(*) FROM page"),
            konum = n("SELECT count(*) FROM position"),
            yerImi = n("SELECT count(*) FROM bookmark"),
            vurgu = n("SELECT count(*) FROM highlight"),
            not = n("SELECT count(*) FROM highlight WHERE note<>''"),
            pasaj = pasaj,
            duzeltme = if (varMi("page_edit")) n("SELECT count(*) FROM page_edit") else 0,
        )
    }

    /**
     * Yalnız düz tablolar denetlenir: yedek dışarıdan gelen dosyadır, içindeki arama dizini (FTS5) hiç okunmaz. Bozuk dizin SQLite'ta
     * bellek hatasına yol açabiliyor (CVE-2026-154740); dizin zaten geri yüklemeden sonra yeniden kurulur.
     */
    private fun butunluk(v: Veritabani) {
        if (v.tek("SELECT 1 FROM sqlite_master WHERE type='view'") { 1 } != null) throw YedekHatasi("Yedek bozuk: beklenmeyen veritabanı öğesi.")
        val duz = v.sorgu("PRAGMA main.table_list") { Triple(it.metin(0), it.metin(1)!!, it.metin(2)) }.filter { it.first == "main" && it.third == "table" }.map { it.second }
        for (t in duz) {
            val sonuc = v.sorgu("PRAGMA integrity_check(\"${t.replace("\"", "\"\"")}\")") { it.metin(0) }
            if (sonuc != listOf("ok")) throw YedekHatasi("Veritabanı bütünlük denetiminden geçmedi.")
        }
    }

    private fun tamsayi(o: Any?): Int? = (o as? Double)?.takeIf { it == Math.rint(it) && it >= Int.MIN_VALUE && it <= Int.MAX_VALUE }?.toInt()

    fun ozet(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Akışın boyutunu ve SHA-256 özetini ölçer; [cikti] verilirse aynı baytları oraya da yazar. */
    private fun olc(girdi: InputStream, cikti: OutputStream?, iptal: () -> Boolean = { false }, ilerleme: (Long) -> Unit = {}): Pair<Long, String> {
        val md = MessageDigest.getInstance("SHA-256")
        val tampon = ByteArray(1 shl 16)
        var toplam = 0L
        var son = 0L
        while (true) {
            val n = girdi.read(tampon)
            if (n < 0) break
            md.update(tampon, 0, n)
            cikti?.write(tampon, 0, n)
            toplam += n
            if (toplam - son >= 4L * 1024 * 1024) {
                if (iptal()) throw IptalEdildi()
                ilerleme(toplam)
                son = toplam
            }
        }
        return toplam to md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun metinOku(girdi: InputStream, sinir: Int): String {
        val b = girdi.readNBytes(sinir + 1)
        if (b.size > sinir) throw YedekHatasi("Yedek bozuk: dosya çok büyük.")
        return String(b, Charsets.UTF_8)
    }
}
