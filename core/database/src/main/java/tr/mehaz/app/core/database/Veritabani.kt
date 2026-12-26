package tr.mehaz.app.core.database

import java.io.File

/**
 * Tek SQLite bağlantısı (Görev 2.2a). Room yok (K07); ince ve açık bir katman.
 *
 * - Sorgular her zaman parametrelidir (`?`); değerler bağlanır, SQL'e metin olarak eklenmez (VERI.md).
 * - Bağlantı bir kilitle korunur; aynı anda tek iş parçacığı kullanır.
 * - Dosya veritabanı WAL kipinde, yabancı anahtarlar açık, 5 sn meşgul bekleme ile açılır.
 */
class Veritabani private constructor(@Volatile private var db: Long, val dosya: File?) : AutoCloseable {

    private val kilit = Any()
    private var islemDerinligi = 0

    companion object {
        /** Paketli SQLite sürümü (ör. "3.54.1"). */
        val motorSurumu: String get() = YerelSqlite.surum()

        /** Derlemede bir ayar açık mı (ör. "ENABLE_FTS5"). */
        fun derlemeAyariVar(ad: String): Boolean = YerelSqlite.derlemeAyari(ad)

        /** Dosyayı açar, yoksa oluşturur. */
        fun ac(dosya: File, salt: Boolean = false): Veritabani {
            dosya.parentFile?.mkdirs()
            val bayrak = (if (salt) YerelSqlite.ACIK_OKU else YerelSqlite.ACIK_YAZ or YerelSqlite.ACIK_OLUSTUR) or
                YerelSqlite.ACIK_COK_ISPARCACIGI or YerelSqlite.ACIK_OZEL_ONBELLEK
            val v = Veritabani(YerelSqlite.ac(yolBaytlari(dosya.absolutePath), bayrak), dosya)
            try {
                // Son ikisi: dışarıdan gelen yedekteki veritabanı da burada açılır.
                v.betik("PRAGMA foreign_keys=ON; PRAGMA busy_timeout=5000; PRAGMA trusted_schema=OFF; PRAGMA cell_size_check=ON;")
                // Yeni dosyada: silinen kitabın yeri, bütün dosya yeniden yazılmadan geri verilebilsin (K97).
                if (!salt && v.tek("PRAGMA page_count") { it.int(0) } == 0) v.betik("PRAGMA auto_vacuum=INCREMENTAL")
                if (!salt) {
                    val kip = v.tek("PRAGMA journal_mode=WAL") { it.metin(0) }
                    check(kip.equals("wal", ignoreCase = true)) { "WAL kipi açılamadı: $kip" }
                }
            } catch (t: Throwable) {
                v.close()
                throw t
            }
            return v
        }

        private fun yolBaytlari(yol: String): ByteArray {
            require('\u0000' !in yol) { "Geçersiz dosya yolu" }
            return (yol + '\u0000').toByteArray(Charsets.UTF_8)
        }

        /** Bellekte geçici veritabanı (testler ve geçici işler için). */
        fun bellekte(): Veritabani {
            val bayrak = YerelSqlite.ACIK_YAZ or YerelSqlite.ACIK_OLUSTUR or YerelSqlite.ACIK_COK_ISPARCACIGI
            return Veritabani(YerelSqlite.ac(yolBaytlari(":memory:"), bayrak), null).also {
                it.betik("PRAGMA foreign_keys=ON;")
            }
        }
    }

    private fun tut(): Long {
        check(db != 0L) { "Veritabanı kapalı" }
        return db
    }

    /**
     * Parametresiz, bir veya birden çok SQL komutu (şema betikleri). Kullanıcı verisi buradan geçmez;
     * veri her zaman [calistir] veya [sorgu] ile bağlanır.
     */
    fun betik(sql: String) = synchronized(kilit) { YerelSqlite.betik(tut(), sql) }

    /** Tek komut çalıştırır; değişen satır sayısını döndürür. */
    fun calistir(sql: String, vararg degerler: Any?): Int = synchronized(kilit) {
        hazirla(sql).use { it.calistir(*degerler) }
    }

    /** Sorgunun her satırını [oku] ile dönüştürür. */
    fun <T> sorgu(sql: String, vararg degerler: Any?, oku: (Satir) -> T): List<T> = synchronized(kilit) {
        hazirla(sql).use { it.sorgu(*degerler, oku = oku) }
    }

    /** Satırları biriktirmeden gezer (milyonlarca satır olabilir); [oku] false dönünce durur. */
    fun gez(sql: String, vararg degerler: Any?, oku: (Satir) -> Boolean) = synchronized(kilit) {
        hazirla(sql).use { it.gez(*degerler, oku = oku) }
    }

    /** İlk satır (yoksa null). */
    fun <T> tek(sql: String, vararg degerler: Any?, oku: (Satir) -> T): T? = synchronized(kilit) {
        hazirla(sql).use { it.tek(*degerler, oku = oku) }
    }

    /** Tekrar tekrar kullanılacak ifade (ör. toplu ekleme). Kapatılmalıdır (`use`). */
    fun hazirla(sql: String): Ifade = synchronized(kilit) { Ifade(this, kilit, YerelSqlite.hazirla(tut(), sql)) }

    /**
     * İşlem: blok hatasız biterse kaydedilir, hata olursa tamamı geri alınır. İç içe çağrılar
     * SAVEPOINT kullanır.
     */
    fun <T> islem(blok: () -> T): T = synchronized(kilit) {
        val derinlik = islemDerinligi
        val ad = "m$derinlik"
        if (derinlik == 0) YerelSqlite.betik(tut(), "BEGIN IMMEDIATE") else YerelSqlite.betik(tut(), "SAVEPOINT $ad")
        islemDerinligi++
        try {
            val sonuc = blok()
            if (derinlik == 0) YerelSqlite.betik(tut(), "COMMIT") else YerelSqlite.betik(tut(), "RELEASE $ad")
            sonuc
        } catch (t: Throwable) {
            runCatching {
                if (derinlik == 0) {
                    if (!YerelSqlite.otomatikIslem(tut())) YerelSqlite.betik(tut(), "ROLLBACK")
                } else {
                    YerelSqlite.betik(tut(), "ROLLBACK TO $ad; RELEASE $ad")
                }
            }.exceptionOrNull()?.let { t.addSuppressed(it) }
            throw t
        } finally {
            islemDerinligi = derinlik
        }
    }

    val islemde: Boolean get() = synchronized(kilit) { !YerelSqlite.otomatikIslem(tut()) }

    internal val acik: Boolean get() = db != 0L

    internal fun degisenSatir(): Int = synchronized(kilit) { YerelSqlite.degisen(tut()) }


    /** `PRAGMA user_version`: şema sürümü. */
    var semaSurumu: Int
        get() = tek("PRAGMA user_version") { it.int(0) } ?: 0
        set(v) {
            require(v >= 0)
            betik("PRAGMA user_version=$v")
        }

    /**
     * Uzun süren sorguyu durdurur; sorgu SqliteHatasi ile biter. Başka iş parçacığından çağrılabilir,
     * ancak yalnız bağlantı açıkken: kapatmayla aynı anda çağrılmamalıdır.
     */
    fun kes() {
        val h = db
        if (h != 0L) YerelSqlite.kes(h)
    }

    /**
     * Tutarlı bir kopya yazar (`VACUUM INTO`). Hedef varsa hata verir; önce geçici ada yazılıp
     * sonra yerine taşınır, yarım yedek kalmaz.
     */
    fun yedekle(hedef: File) = synchronized(kilit) {
        require(!hedef.exists()) { "Yedek dosyası zaten var: ${hedef.name}" }
        hedef.parentFile?.mkdirs()
        val gecici = File(hedef.parentFile, hedef.name + ".yaziliyor")
        gecici.delete()
        try {
            hazirla("VACUUM INTO ?").use { it.calistir(gecici.absolutePath) }
            if (!gecici.renameTo(hedef)) throw java.io.IOException("Yedek yerine taşınamadı")
        } finally {
            gecici.delete()
        }
    }

    override fun close() = synchronized(kilit) {
        val h = db
        if (h != 0L) {
            YerelSqlite.kapat(h)
            db = 0L
        }
    }
}

/** Hazırlanmış SQL ifadesi. Bağlantının kilidini kullanır. */
class Ifade internal constructor(
    private val vt: Veritabani,
    private val kilit: Any,
    private var st: Long,
) : AutoCloseable {

    private fun tut(): Long {
        check(st != 0L) { "İfade kapalı" }
        check(vt.acik) { "Veritabanı kapalı" }
        return st
    }

    private fun bagla(degerler: Array<out Any?>) {
        val s = tut()
        YerelSqlite.sifirla(s)
        val beklenen = YerelSqlite.parametreSayisi(s)
        require(degerler.size == beklenen) { "Parametre sayısı ${degerler.size}, beklenen $beklenen" }
        degerler.forEachIndexed { k, d ->
            val i = k + 1
            when (d) {
                null -> YerelSqlite.baglaBos(s, i)
                is String -> YerelSqlite.baglaMetin(s, i, d)
                is Int -> YerelSqlite.baglaTam(s, i, d.toLong())
                is Long -> YerelSqlite.baglaTam(s, i, d)
                is Short -> YerelSqlite.baglaTam(s, i, d.toLong())
                is Byte -> YerelSqlite.baglaTam(s, i, d.toLong())
                is Boolean -> YerelSqlite.baglaTam(s, i, if (d) 1L else 0L)
                is Double -> YerelSqlite.baglaOndalik(s, i, d)
                is Float -> YerelSqlite.baglaOndalik(s, i, d.toDouble())
                is ByteArray -> YerelSqlite.baglaBlob(s, i, d)
                else -> throw IllegalArgumentException("Desteklenmeyen değer türü: ${d::class.java.simpleName}")
            }
        }
    }

    /** Çalıştırır; değişen satır sayısı. Satır döndüren komutların satırları atlanır. */
    fun calistir(vararg degerler: Any?): Int = synchronized(kilit) {
        bagla(degerler)
        val s = tut()
        try {
            while (YerelSqlite.adim(s) == 1) Unit
        } finally {
            YerelSqlite.sifirla(s)
        }
        vt.degisenSatir()
    }

    fun <T> sorgu(vararg degerler: Any?, oku: (Satir) -> T): List<T> = synchronized(kilit) {
        bagla(degerler)
        val s = tut()
        val satir = Satir(s)
        val sonuc = ArrayList<T>()
        try {
            while (YerelSqlite.adim(s) == 1) sonuc += oku(satir)
        } finally {
            satir.gecerli = false
            YerelSqlite.sifirla(s)
        }
        sonuc
    }

    fun gez(vararg degerler: Any?, oku: (Satir) -> Boolean) = synchronized(kilit) {
        bagla(degerler)
        val s = tut()
        val satir = Satir(s)
        try {
            while (YerelSqlite.adim(s) == 1 && oku(satir)) Unit
        } finally {
            satir.gecerli = false
            YerelSqlite.sifirla(s)
        }
    }

    fun <T> tek(vararg degerler: Any?, oku: (Satir) -> T): T? = synchronized(kilit) {
        bagla(degerler)
        val s = tut()
        val satir = Satir(s)
        try {
            if (YerelSqlite.adim(s) == 1) oku(satir) else null
        } finally {
            satir.gecerli = false
            YerelSqlite.sifirla(s)
        }
    }

    override fun close() = synchronized(kilit) {
        val s = st
        if (s != 0L) {
            YerelSqlite.bitir(s)
            st = 0L
        }
    }
}

/** Sorgunun o anki satırı; yalnız okuma bloğunun içinde geçerlidir. Sütunlar 0'dan sayılır. */
class Satir internal constructor(private val ifade: Long) {
    /** Okuma bloğu bitince false olur; dışarı taşınan Satir kullanılamaz (yerel bellek güvenliği). */
    internal var gecerli = true

    private val st: Long
        get() {
            check(gecerli) { "Satır yalnız okuma bloğunun içinde kullanılabilir" }
            return ifade
        }

    val sutunSayisi: Int get() = YerelSqlite.sutunSayisi(st)
    fun ad(i: Int): String = YerelSqlite.sutunAdi(st, i) ?: ""
    fun bosMu(i: Int): Boolean = YerelSqlite.sutunTuru(st, i) == YerelSqlite.TUR_BOS
    fun long(i: Int): Long = YerelSqlite.sutunTam(st, i)
    fun int(i: Int): Int = YerelSqlite.sutunTam(st, i).toInt()
    fun double(i: Int): Double = YerelSqlite.sutunOndalik(st, i)
    fun metin(i: Int): String? = YerelSqlite.sutunMetin(st, i)
    fun blob(i: Int): ByteArray? = YerelSqlite.sutunBlob(st, i)
    fun longVeyaBos(i: Int): Long? = if (bosMu(i)) null else long(i)
    fun intVeyaBos(i: Int): Int? = if (bosMu(i)) null else int(i)
}
