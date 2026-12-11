package tr.mehaz.app.domain.hifz

import tr.mehaz.app.core.database.Veritabani
import java.security.MessageDigest
import java.util.UUID

/**
 * `hifz.db` › `recitation_asset`: kullanıcının eklediği tilavet sesleri (Görev 5.2). Dosyalar uygulama alanında
 * `tilavet/<kârî klasörü>/SSSAAA.uzantı` olarak durur; burada yalnız kayıtları tutulur. Bir kârî için bir ayetin
 * tek dosyası vardır: aynı ayet yeniden eklenirse eski kaydın yerine geçer.
 */
class Tilavetler(private val vt: Veritabani) {

    data class Kari(val ad: String, val ayetSayisi: Int, val sureSayisi: Int, val tamSureler: Int, val bayt: Long)

    /** Eklemenin sonucu. [eskiYol]: yerine geçilen dosyanın göreli yolu (yenisinden farklıysa silinmeli). */
    data class Eklenen(val yeni: Boolean, val eskiYol: String?)

    fun kariler(): List<Kari> {
        val tamlar = vt.sorgu("SELECT reciter, sura, count(*) FROM recitation_asset WHERE ayah IS NOT NULL GROUP BY reciter, sura") {
            Triple(it.metin(0) ?: "", it.int(1), it.int(2))
        }.filter { (_, sure, n) -> n == MushafBilgisi.sure(sure).ayetSayisi }.groupingBy { it.first }.eachCount()
        return vt.sorgu(
            "SELECT reciter, count(*), count(DISTINCT sura), sum(byte_size) FROM recitation_asset GROUP BY reciter ORDER BY reciter",
        ) { Kari(it.metin(0) ?: "", it.int(1), it.int(2), 0, it.long(3)) }
            .map { it.copy(tamSureler = tamlar[it.ad] ?: 0) }
    }

    /** Kaydı ekler veya aynı kârî ve ayetin önceki kaydının yerine koyar (tek işlem). */
    fun ekle(kari: String, a: TilavetDosyasi.Ayet, goreliYol: String, sha256: String, bayt: Long, simdi: Long): Eklenen = vt.islem {
        require(kari.isNotBlank() && kari.length <= EN_UZUN_AD) { "Kârî adı geçersiz" }
        val eski = vt.tek("SELECT relative_path FROM recitation_asset WHERE reciter=? AND sura=? AND ayah=?", kari, a.sure, a.ayet) {
            it.metin(0)
        }
        vt.calistir("DELETE FROM recitation_asset WHERE reciter=? AND sura=? AND ayah=?", kari, a.sure, a.ayet)
        vt.calistir(
            "INSERT INTO recitation_asset(id, reciter, sura, ayah, relative_path, sha256, byte_size, added_at) VALUES(?,?,?,?,?,?,?,?)",
            UUID.randomUUID().toString(), kari, a.sure, a.ayet, goreliYol, sha256, bayt, simdi,
        )
        Eklenen(yeni = eski == null, eskiYol = eski?.takeIf { it != goreliYol })
    }

    /** Kârînin [aralik] (ayet sırası) içindeki dosyaları: sıra → göreli yol. Sesi olmayan ayet listede yoktur. */
    fun dosyalar(kari: String, aralik: IntRange): Map<Int, String> {
        val (bs, ba) = MushafBilgisi.konum(aralik.first)
        val (ss, sa) = MushafBilgisi.konum(aralik.last)
        return vt.sorgu(
            "SELECT sura, ayah, relative_path FROM recitation_asset WHERE reciter=? AND ayah IS NOT NULL " +
                "AND (sura > ? OR (sura = ? AND ayah >= ?)) AND (sura < ? OR (sura = ? AND ayah <= ?))",
            kari, bs, bs, ba, ss, ss, sa,
        ) { MushafBilgisi.sira(it.int(0), it.int(1)) to (it.metin(2) ?: "") }.toMap()
    }

    /** Kârînin bütün kayıtlarını siler; silinecek dosyaların göreli yollarını döndürür. */
    fun sil(kari: String): List<String> = vt.islem {
        val yollar = vt.sorgu("SELECT relative_path FROM recitation_asset WHERE reciter=?", kari) { it.metin(0) ?: "" }
        vt.calistir("DELETE FROM recitation_asset WHERE reciter=?", kari)
        yollar
    }

    /** Kayıtlı bütün göreli yollar (yetim dosya temizliği için). */
    fun butunYollar(): Set<String> = vt.sorgu("SELECT relative_path FROM recitation_asset") { it.metin(0) ?: "" }.toSet()

    companion object {
        const val EN_UZUN_AD = 60
        const val KLASOR = "tilavet"

        /** Kârî adından güvenli klasör adı (adın kendisi dosya yoluna girmez). */
        fun klasor(kari: String): String =
            "k" + MessageDigest.getInstance("SHA-256").digest(kari.trim().toByteArray()).take(6).joinToString("") { "%02x".format(it) }

        fun goreliYol(kari: String, a: TilavetDosyasi.Ayet): String = "$KLASOR/${klasor(kari)}/${a.dosyaAdi}"

        /** Kârî adı: kırpılır, satır sonu ve görünmez karakter atılır; boşsa "Kârî". */
        fun adiDuzenle(ad: String): String =
            ad.filterNot { it.isISOControl() }.trim().take(EN_UZUN_AD).ifEmpty { "Kârî" }
    }
}
