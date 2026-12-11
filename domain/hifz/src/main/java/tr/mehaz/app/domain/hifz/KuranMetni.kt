package tr.mehaz.app.domain.hifz

import tr.mehaz.app.core.database.Veritabani
import java.security.MessageDigest

/**
 * `hifz.db` içindeki kanonik Kur'an metni (Görev 5.1, HIFZ.md §1). Uygulama metni değiştirmez ve üretmez;
 * her ayet özetiyle (SHA-256) saklanır ve okunurken özet yeniden denetlenir.
 */
class KuranMetni(private val vt: Veritabani) {

    data class Baski(
        val id: String,
        val baslik: String,
        val tur: String,
        val kaynak: String,
        val lisansBildirimi: String,
        val paketSha256: String,
        val ayetSayisi: Int,
        val eklendi: Long,
    )

    data class Ayet(val sure: Int, val ayet: Int, val sira: Int, val cuz: Int, val sayfa: Int, val metin: String)

    sealed interface Sonuc {
        val baski: Baski
        /** Yeni metin yüklendi; [oncekiVardi] true ise eskisinin yerine geçti. */
        data class Eklendi(override val baski: Baski, val oncekiVardi: Boolean) : Sonuc
        /** Aynı dosya zaten yüklüydü; hiçbir şey değişmedi. */
        data class ZatenVar(override val baski: Baski) : Sonuc
    }

    /** Kayıtlı ayet metni özetiyle uyuşmuyor; metin gösterilmez. */
    class MetinBozukHatasi(val sure: Int, val ayet: Int) :
        IllegalStateException("$sure:$ayet ayetinin özeti tutmuyor; Kur'an metnini yeniden yükle.")

    fun etkin(): Baski? = vt.tek(
        "SELECT id, title, variant, source, license_notice, package_sha256, verse_count, imported_at " +
            "FROM quran_edition WHERE active=1 ORDER BY imported_at DESC LIMIT 1",
    ) { Baski(it.metin(0)!!, it.metin(1)!!, it.metin(2)!!, it.metin(3)!!, it.metin(4)!!, it.metin(5)!!, it.int(6), it.long(7)) }

    /**
     * Paketi tek işlemde yükler: önceki metin (varsa) silinir, yenisi etkin olur. Herhangi bir adım başarısız
     * olursa işlem bütünüyle geri alınır, önceki metin olduğu gibi kalır. Ezber kayıtları ayet sırasına
     * (`ordinal`) bağlıdır, metne değil; metin değişse de etkilenmez.
     */
    fun iceAktar(paket: TanzilPaketi, simdi: Long): Sonuc = vt.islem {
        val onceki = etkin()
        if (onceki != null && onceki.paketSha256 == paket.sha256) return@islem Sonuc.ZatenVar(onceki)
        require(paket.ayetler.size == MushafBilgisi.AYET_SAYISI) { "Paket denetlenmemiş" }
        val id = "tanzil-${paket.tur}-${paket.sha256.take(16)}"
        val oncekiVardi = vt.tek("SELECT count(*) FROM quran_edition") { it.int(0) }!! > 0
        vt.calistir("DELETE FROM quran_edition")
        vt.calistir(
            "INSERT INTO quran_edition(id, title, variant, source, license_notice, package_sha256, verse_count, imported_at, active) " +
                "VALUES(?,?,?,?,?,?,?,?,1)",
            id, paket.baslik, paket.tur, KAYNAK, paket.lisansBildirimi, paket.sha256, MushafBilgisi.AYET_SAYISI, simdi,
        )
        vt.hazirla(
            "INSERT INTO verse(edition_id, sura, ayah, ordinal, juz, page, text, text_sha256) VALUES(?,?,?,?,?,?,?,?)",
        ).use { ifade ->
            paket.ayetler.forEachIndexed { i, a ->
                val sira = i + 1
                check(MushafBilgisi.sira(a.sure, a.ayet) == sira) { "Paket sırası bozuk: ${a.sure}:${a.ayet}" }
                ifade.calistir(id, a.sure, a.ayet, sira, MushafBilgisi.cuzu(sira), MushafBilgisi.sayfasi(sira), a.metin, ozet(a.metin))
            }
        }
        val sayi = vt.tek("SELECT count(*) FROM verse WHERE edition_id=?", id) { it.int(0) }
        check(sayi == MushafBilgisi.AYET_SAYISI) { "Yazılan ayet sayısı $sayi" }
        Sonuc.Eklendi(etkin()!!, oncekiVardi)
    }

    /** Etkin metinden, sırası [aralik] içindeki ayetler (Mushaf sırasıyla). Özet tutmazsa [MetinBozukHatasi]. */
    fun ayetler(aralik: IntRange): List<Ayet> = vt.sorgu(
        "SELECT v.sura, v.ayah, v.ordinal, v.juz, v.page, v.text, v.text_sha256 FROM verse v " +
            "JOIN quran_edition e ON e.id = v.edition_id WHERE e.active=1 AND v.ordinal BETWEEN ? AND ? ORDER BY v.ordinal",
        aralik.first, aralik.last,
    ) {
        val a = Ayet(it.int(0), it.int(1), it.int(2), it.int(3), it.int(4), it.metin(5)!!)
        if (ozet(a.metin) != it.metin(6)) throw MetinBozukHatasi(a.sure, a.ayet)
        a
    }

    /** Bütün metni denetler: 6.236 ayet var mı ve her özet tutuyor mu. Bozuk ayet sayısını döndürür (metin yoksa null). */
    fun denetle(): Int? {
        etkin() ?: return null
        var bozuk = 0
        var sayi = 0
        vt.sorgu(
            "SELECT v.text, v.text_sha256 FROM verse v JOIN quran_edition e ON e.id = v.edition_id WHERE e.active=1",
        ) { if (ozet(it.metin(0)!!) != it.metin(1)) bozuk++; sayi++ }
        return bozuk + (MushafBilgisi.AYET_SAYISI - sayi).coerceAtLeast(0)
    }

    companion object {
        const val KAYNAK = "Tanzil Project (tanzil.net)"

        fun ozet(metin: String): String =
            MessageDigest.getInstance("SHA-256").digest(metin.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
