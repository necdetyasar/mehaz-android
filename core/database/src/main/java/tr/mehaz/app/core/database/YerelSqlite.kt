package tr.mehaz.app.core.database

/** SQLite'ın hata kodu (genişletilmiş) ve iletisi. */
class SqliteHatasi(val kod: Int, mesaj: String) : RuntimeException(mesaj) {
    /** Birincil kod (genişletilmiş kodun alt 8 biti). */
    val birincilKod: Int get() = kod and 0xFF
}

/**
 * Paketli SQLite'a JNI erişimi (Görev 2.2a, K07). Yalnız bu modülün içinden kullanılır; dışarıya
 * [Veritabani] açılır. Kütüphane Android'de `libmehaz_sqlite.so` olarak APK içindedir; bilgisayardaki
 * birim testlerinde Gradle aynı C kaynaklarını derler ve yolunu `mehaz.sqlite.yerel` ile verir.
 */
internal object YerelSqlite {
    const val ACIK_OKU = 0x00000001
    const val ACIK_YAZ = 0x00000002
    const val ACIK_OLUSTUR = 0x00000004
    const val ACIK_COK_ISPARCACIGI = 0x00008000 // SQLITE_OPEN_NOMUTEX
    const val ACIK_OZEL_ONBELLEK = 0x00040000 // SQLITE_OPEN_PRIVATECACHE

    const val TUR_TAM = 1
    const val TUR_ONDALIK = 2
    const val TUR_METIN = 3
    const val TUR_BLOB = 4
    const val TUR_BOS = 5

    init {
        val yerel = System.getProperty("mehaz.sqlite.yerel")
        if (yerel != null) System.load(yerel) else System.loadLibrary("mehaz_sqlite")
    }

    @JvmStatic external fun surum(): String
    @JvmStatic external fun derlemeAyari(ad: String): Boolean
    /** [yol]: UTF-8, sonu 0 baytlı. */
    @JvmStatic external fun ac(yol: ByteArray, bayraklar: Int): Long
    @JvmStatic external fun kapat(db: Long)
    /** Bir veya birden çok komut; satır döndürenlerin satırları atlanır. */
    @JvmStatic external fun betik(db: Long, sql: String)
    @JvmStatic external fun hazirla(db: Long, sql: String): Long
    @JvmStatic external fun bitir(st: Long)
    @JvmStatic external fun sifirla(st: Long)
    @JvmStatic external fun parametreSayisi(st: Long): Int
    @JvmStatic external fun baglaBos(st: Long, i: Int)
    @JvmStatic external fun baglaTam(st: Long, i: Int, v: Long)
    @JvmStatic external fun baglaOndalik(st: Long, i: Int, v: Double)
    @JvmStatic external fun baglaMetin(st: Long, i: Int, v: String)
    @JvmStatic external fun baglaBlob(st: Long, i: Int, v: ByteArray)
    @JvmStatic external fun adim(st: Long): Int
    @JvmStatic external fun sutunSayisi(st: Long): Int
    @JvmStatic external fun sutunAdi(st: Long, i: Int): String?
    @JvmStatic external fun sutunTuru(st: Long, i: Int): Int
    @JvmStatic external fun sutunTam(st: Long, i: Int): Long
    @JvmStatic external fun sutunOndalik(st: Long, i: Int): Double
    @JvmStatic external fun sutunMetin(st: Long, i: Int): String?
    @JvmStatic external fun sutunBlob(st: Long, i: Int): ByteArray?
    @JvmStatic external fun degisen(db: Long): Int
    @JvmStatic external fun sonEklenen(db: Long): Long
    @JvmStatic external fun otomatikIslem(db: Long): Boolean
    @JvmStatic external fun kes(db: Long)
}
