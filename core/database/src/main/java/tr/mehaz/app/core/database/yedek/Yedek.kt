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
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Yedek alma ve doğrulamada kullanıcıya gösterilecek sade Türkçe hata. */
class YedekHatasi(mesaj: String) : Exception(mesaj)

/**
 * Yedek kapsamı (VERI.md "Yedek"). [KISISEL]: kitap kataloğu (ad, müellif, ilim dalı, cilt) ve kişisel veri
 * (son konum, yer imi, vurgu, not, pasaj, düzeltilen ve kontrol edilen sayfalar, okuyucu ayarları); kitap sayfaları ve arama dizini yok, küçüktür.
 * [TAM]: kitap sayfaları da; arama dizini geri yüklemeden sonra yeniden kurulur.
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
 * Me'haz yedeği (Görev 4.2): sürümlü ZIP. İçinde `manifest.json`, `veri/library.db` (tutarlı kopya,
 * [kopyala]) ve `veri/ayarlar.json` (uygulamanın veritabanı dışındaki ayarları). Yedek önce geçici dosyaya
 * yazılır, baştan sona doğrulanır, sonra yerine konur; yarım yedek "başarılı" görünmez.
 */
object Yedek {
    const val BICIM = "mehaz-yedek"
    const val SURUM = 1
    const val VT_YOLU = "veri/library.db"
    const val AYAR_YOLU = "veri/ayarlar.json"
    const val MANIFEST = "manifest.json"
    private val IZINLI_YOLLAR = setOf(VT_YOLU, AYAR_YOLU)
    private const val EN_BUYUK_MANIFEST = 64 * 1024
    private const val EN_BUYUK_AYAR = 1024 * 1024L
    private const val EN_BUYUK_VT = 16L * 1024 * 1024 * 1024
    private val SHA = Regex("[0-9a-f]{64}")

    /** Türetilmiş veri: hiçbir kopyaya girmez, kitap metninden yeniden kurulur. */
    private val TURETILMIS = Regex("sem_.*|page_fts|page_word|ask_page|ask_one|search_index|word_todo|book_stat")
    private val KITAP_ICERIGI = setOf("toc", "page")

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

    /**
     * [kaynak] veritabanının yedeğini [hedef] ZIP dosyasına yazar. [calisma] geçici dosyalar içindir; iş bitince
     * boşaltılır. [ayarlarJson] bir JSON nesnesi olmalıdır. Hata olursa [hedef] oluşmaz.
     */
    fun al(
        kaynak: File,
        kapsam: YedekKapsami,
        ayarlarJson: String,
        uygulama: String,
        calisma: File,
        hedef: File,
        iptal: () -> Boolean = { false },
        zaman: Long = System.currentTimeMillis(),
        ilerleme: (YedekIlerlemesi) -> Unit = {},
    ): YedekManifesti {
        require(MiniJson.oku(ayarlarJson) is Map<*, *>) { "ayarlar bir JSON nesnesi olmalı" }
        if (hedef.exists()) throw YedekHatasi("Hedef dosya zaten var.")
        calisma.deleteRecursively()
        calisma.mkdirs()
        hedef.absoluteFile.parentFile?.mkdirs()
        val yarim = File(hedef.absoluteFile.parentFile, hedef.name + ".yaziliyor")
        yarim.delete()
        try {
            ilerleme(YedekIlerlemesi("Veritabanının anlık görüntüsü alınıyor"))
            val vt = File(calisma, "kopya.db")
            kopyala(kaynak, vt, sayfalar = kapsam == YedekKapsami.TAM, iptal = iptal)
            // Sayılar kütüphanenindir (kişiselde sayfa yazılmaz ama deneme gösteriminde görünür).
            val sayilar = Veritabani.ac(kaynak, salt = true).use(::say)
            val sema = Veritabani.ac(vt).use { s ->
                butunluk(s)
                s.semaSurumu
            }
            if (sema < 1 || sema > KutuphaneSemasi.GECISLER.size) throw YedekHatasi("Veritabanı sürümü tanınmadı ($sema).")
            if (iptal()) throw IptalEdildi()
            val ayarBaytlari = ayarlarJson.toByteArray(Charsets.UTF_8)
            ilerleme(YedekIlerlemesi("Özet hesaplanıyor", 0, vt.length()))
            val vtOzeti = vt.inputStream().use { ozetle(it, null, iptal) { n -> ilerleme(YedekIlerlemesi("Özet hesaplanıyor", n, vt.length())) } }
            val manifest = YedekManifesti(
                SURUM, kapsam, uygulama, sema, zaman, sayilar,
                listOf(
                    YedekDosyasi(VT_YOLU, vt.length(), vtOzeti),
                    YedekDosyasi(AYAR_YOLU, ayarBaytlari.size.toLong(), ozet(ayarBaytlari)),
                ),
            )
            ZipOutputStream(yarim.outputStream().buffered(1 shl 16)).use { z ->
                z.setLevel(Deflater.BEST_SPEED)
                z.putNextEntry(ZipEntry(MANIFEST))
                z.write(manifest.json().toByteArray(Charsets.UTF_8))
                z.closeEntry()
                z.putNextEntry(ZipEntry(VT_YOLU))
                vt.inputStream().use { kopyala(it, z, iptal) { n -> ilerleme(YedekIlerlemesi("Yedek dosyası yazılıyor", n, vt.length())) } }
                z.closeEntry()
                z.putNextEntry(ZipEntry(AYAR_YOLU))
                z.write(ayarBaytlari)
                z.closeEntry()
            }
            vt.delete()
            // Yazılan dosya baştan sona yeniden okunup doğrulanır.
            val dogru = dogrula(yarim, File(calisma, "dogrula"), iptal, ilerleme)
            if (dogru != manifest) throw YedekHatasi("Yedek doğrulanamadı: yazılan dosya beklenenle aynı değil.")
            if (!yarim.renameTo(hedef)) throw YedekHatasi("Yedek dosyası yerine konamadı.")
            return manifest
        } finally {
            yarim.delete()
            calisma.deleteRecursively()
        }
    }

    /**
     * Yedek dosyasını açar ve baştan sona denetler: biçim ve sürüm, yalnız izinli göreli yollar, her dosya bir kez,
     * boyut ve SHA-256 özeti, veritabanının bütünlüğü ve şema sürümü, ayarların JSON nesnesi olması. Geçerliyse
     * manifest döner, değilse [YedekHatasi]. [calisma] geçici klasördür, iş bitince silinir.
     */
    fun dogrula(
        zip: File,
        calisma: File,
        iptal: () -> Boolean = { false },
        ilerleme: (YedekIlerlemesi) -> Unit = {},
    ): YedekManifesti = dogrula(zip, calisma, null, iptal, ilerleme).manifest

    /** Doğrulanmış yedeğin açılmış hâli: manifest, veritabanı kopyası ve ayarlar metni. */
    class AcilmisYedek(val manifest: YedekManifesti, val vt: File, val ayarlarJson: String)

    /**
     * [dogrula] gibi denetler; geçerliyse veritabanı kopyasını [hedefKlasor] içine (`library.db`) bırakır ve
     * ayarları döndürür (geri yükleme için). Geçersizse hiçbir şey bırakmaz.
     */
    fun ac(
        zip: File,
        calisma: File,
        hedefKlasor: File,
        iptal: () -> Boolean = { false },
        bosYer: Long = Long.MAX_VALUE,
        ilerleme: (YedekIlerlemesi) -> Unit = {},
    ): AcilmisYedek = dogrula(zip, calisma, hedefKlasor, iptal, ilerleme, bosYer)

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

    private fun dogrula(
        zip: File,
        calisma: File,
        hedefKlasor: File?,
        iptal: () -> Boolean,
        ilerleme: (YedekIlerlemesi) -> Unit,
        bosYer: Long = Long.MAX_VALUE,
    ): AcilmisYedek {
        calisma.deleteRecursively()
        calisma.mkdirs()
        try {
            val zf = try {
                ZipFile(zip)
            } catch (e: java.io.IOException) {
                throw YedekHatasi("Bu dosya bir Me'haz yedeği değil ya da bozuk (ZIP açılamadı).")
            }
            zf.use { z ->
                val adlar = ArrayList<String>()
                for (e in z.entries()) adlar += e.name
                if (adlar.size != adlar.toSet().size) throw YedekHatasi("Yedek bozuk: aynı adla iki dosya var.")
                val m = z.getEntry(MANIFEST) ?: throw YedekHatasi("Bu dosya bir Me'haz yedeği değil (manifest yok).")
                val manifest = manifestOku(z.getInputStream(m).use { oku(it, EN_BUYUK_MANIFEST) })
                var ayarlar = ""
                // Açılmış veritabanı ve sonraki yükseltme kopyası için yer: manifestteki beyana göre, açmadan önce.
                val vtBoyutu = manifest.dosyalar.firstOrNull { it.yol == VT_YOLU }?.boyut ?: 0L
                if (vtBoyutu > bosYer / 2) {
                    throw YedekHatasi("Telefonda yeterli boş yer yok: yaklaşık ${vtBoyutu * 2 / 1048576 + 1} MB gerekir.")
                }
                val beklenen = manifest.dosyalar.map { it.yol }.toSet() + MANIFEST
                if (adlar.toSet() != beklenen) throw YedekHatasi("Yedek bozuk: dosya listesi manifestle uyuşmuyor.")
                for (d in manifest.dosyalar) {
                    val e = z.getEntry(d.yol)!!
                    if (e.isDirectory) throw YedekHatasi("Yedek bozuk: ${d.yol} bir klasör.")
                    val hedef = if (d.yol == VT_YOLU) File(calisma, "library.db") else null
                    val bulunan = z.getInputStream(e).use { girdi ->
                        val cikti = hedef?.outputStream()?.buffered(1 shl 16)
                        try {
                            ozetle(sinirli(girdi, d.boyut), cikti, iptal) { n -> ilerleme(YedekIlerlemesi("Yedek doğrulanıyor", n, d.boyut)) }
                        } finally {
                            cikti?.close()
                        }
                    }
                    val boyut = hedef?.length() ?: d.boyut
                    if (bulunan != d.sha256 || boyut != d.boyut) {
                        throw YedekHatasi("Yedek bozuk: ${d.yol} doğrulanamadı (özet tutmuyor).")
                    }
                    if (d.yol == AYAR_YOLU) {
                        val metin = z.getInputStream(e).use { oku(it, EN_BUYUK_AYAR.toInt()) }
                        val o = runCatching { MiniJson.oku(metin) }.getOrNull()
                        if (o !is Map<*, *>) throw YedekHatasi("Yedek bozuk: ayarlar okunamadı.")
                        ayarlar = metin
                    }
                }
                ilerleme(YedekIlerlemesi("Veritabanı denetleniyor"))
                try {
                    Veritabani.ac(File(calisma, "library.db"), salt = true).use { s ->
                        if (s.semaSurumu != manifest.sema) throw YedekHatasi("Yedek bozuk: veritabanı sürümü manifestle uyuşmuyor.")
                        butunluk(s)
                        val tablolar = s.sorgu("SELECT name FROM sqlite_master WHERE type='table'") { it.metin(0) }.toSet()
                        val gerekli = setOf("book", "position", "bookmark", "highlight", "pref")
                        if (!tablolar.containsAll(gerekli)) throw YedekHatasi("Yedek bozuk: veritabanında gerekli tablolar yok.")
                        kapsamDenetle(s, manifest)
                    }
                } catch (e: tr.mehaz.app.core.database.SqliteHatasi) {
                    throw YedekHatasi("Yedek bozuk: veritabanı açılamadı.")
                }
                File(calisma, "library.db-wal").delete()
                File(calisma, "library.db-shm").delete()
                val vt = if (hedefKlasor != null) {
                    hedefKlasor.deleteRecursively()
                    hedefKlasor.mkdirs()
                    val h = File(hedefKlasor, "library.db")
                    if (!File(calisma, "library.db").renameTo(h)) throw YedekHatasi("Yedek açılamadı (geçici dosya taşınamadı).")
                    h
                } else {
                    File(calisma, "library.db")
                }
                return AcilmisYedek(manifest, vt, ayarlar)
            }
        } finally {
            calisma.deleteRecursively()
        }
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
            if (yol !in IZINLI_YOLLAR) throw YedekHatasi("Yedek bozuk: izinsiz dosya yolu.")
            val boyut = (d["boyut"] as? Double)?.takeIf { it >= 0 && it == Math.rint(it) }?.toLong()
                ?: throw YedekHatasi("Yedek bozuk: dosya boyutu okunamadı.")
            val sinir = if (yol == VT_YOLU) EN_BUYUK_VT else EN_BUYUK_AYAR
            if (boyut > sinir) throw YedekHatasi("Yedek bozuk: dosya boyutu sınırı aşıyor.")
            val sha = (d["sha256"] as? String)?.takeIf { SHA.matches(it) } ?: throw YedekHatasi("Yedek bozuk: dosya özeti okunamadı.")
            YedekDosyasi(yol, boyut, sha)
        } ?: throw YedekHatasi("Yedek bozuk: dosya listesi yok.")
        if (dosyalar.map { it.yol }.toSet() != IZINLI_YOLLAR || dosyalar.size != IZINLI_YOLLAR.size) {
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

    /** Akışın SHA-256 özetini hesaplar; [cikti] verilirse aynı baytları oraya da yazar. */
    fun ozetle(girdi: InputStream, cikti: OutputStream?, iptal: () -> Boolean = { false }, ilerleme: (Long) -> Unit = {}): String {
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
        ilerleme(toplam)
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun kopyala(girdi: InputStream, cikti: OutputStream, iptal: () -> Boolean, ilerleme: (Long) -> Unit) {
        val tampon = ByteArray(1 shl 16)
        var toplam = 0L
        var son = 0L
        while (true) {
            val n = girdi.read(tampon)
            if (n < 0) break
            cikti.write(tampon, 0, n)
            toplam += n
            if (toplam - son >= 4L * 1024 * 1024) {
                if (iptal()) throw IptalEdildi()
                ilerleme(toplam)
                son = toplam
            }
        }
        ilerleme(toplam)
    }

    /** Manifestteki boyuttan fazlasını okumaz (sıkıştırma bombasına karşı); fazlası varsa hata. */
    private fun sinirli(girdi: InputStream, sinir: Long): InputStream = object : InputStream() {
        var okunan = 0L
        override fun read(): Int {
            val b = ByteArray(1)
            return if (read(b, 0, 1) < 0) -1 else b[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (okunan >= sinir) {
                // Sınıra gelindi: dosya bitmiş olmalı.
                if (girdi.read() >= 0) throw YedekHatasi("Yedek bozuk: dosya beklenenden büyük.")
                return -1
            }
            val n = girdi.read(b, off, minOf(len.toLong(), sinir - okunan).toInt())
            if (n > 0) okunan += n
            return n
        }
    }

    private fun oku(girdi: InputStream, sinir: Int): String {
        val b = girdi.readNBytes(sinir + 1)
        if (b.size > sinir) throw YedekHatasi("Yedek bozuk: dosya çok büyük.")
        return String(b, Charsets.UTF_8)
    }
}
