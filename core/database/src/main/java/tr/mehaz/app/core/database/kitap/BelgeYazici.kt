package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani

/** Veritabanına yazılacak hâliyle eklenen bir belge (2.4.0, K73). */
data class BelgeKitabi(
    val baslik: String,
    val muellif: String?,
    /** "tr" veya "ar". */
    val dil: String,
    /** İlim dalı (cat-NN veya cat-NN-MM) ya da null. */
    val dal: String?,
    /** Dal içe aktarmada kendiliğinden seçildiyse true. */
    val dalOtomatik: Boolean,
    /** "txt", "md" veya "pdf". */
    val kaynakTuru: String,
    /** Seçilen dosyanın adı (gösterim için). */
    val kaynakAdi: String,
    val icerik: BelgeIcerigi,
)

/**
 * Eklenen belgeyi `library.db`'ye kitap olarak yazar (K73). Kütüphane.html kitaplarıyla aynı tablolar,
 * aynı blok biçimi: okuyucu, arama ve Defterim farkı bilmez.
 *
 * - Kitap tek işlemde yazılır; hata ya da iptalde hiçbir şey kalmaz.
 * - Aynı dosya (SHA-256) daha önce eklenmişse yeni kitap oluşmaz: [KitapSonucu.Durum.ZATEN_VAR].
 * - Kimlik "b-" + özetin ilk 24 hanesi; kitap metni sürümü 1.
 */
class BelgeYazici(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    fun yaz(kitap: BelgeKitabi, kaynakOzeti: String, iptalMi: () -> Boolean = { false }, ilerleme: (Int) -> Unit = {}): KitapSonucu {
        require(kaynakOzeti.matches(Regex("^[0-9a-f]{64}$"))) { "SHA-256 özeti geçersiz" }
        require(kitap.dil == "tr" || kitap.dil == "ar") { "Dil geçersiz" }
        require(kitap.kaynakTuru in setOf("txt", "md", "pdf")) { "Kaynak türü geçersiz" }
        require(kitap.dal == null || KitapBilgisi.DAL.matches(kitap.dal)) { "İlim dalı geçersiz" }
        val sayfalar = kitap.icerik.sayfalar
        if (sayfalar.isEmpty()) throw KitapDosyasiHatasi("Belgede okunabilir metin bulunamadı.")
        val id = kimlik(kaynakOzeti)
        val baslik = kitap.baslik.trim().ifEmpty { "Adsız belge" }.take(KitapBilgisi.EN_UZUN_AD)

        val mevcut = vt.tek("SELECT id, title, archived_at IS NOT NULL FROM book WHERE source_sha256=? OR id=? LIMIT 1", kaynakOzeti, id) {
            Triple(it.metin(0) ?: "", it.metin(1) ?: "", it.int(2) == 1)
        }
        if (mevcut != null) {
            val aciklama = if (mevcut.third) "Bu dosya daha önce eklenmiş ve arşivde; Ayarlar › Kütüphane › Arşiv'den rafa alabilirsin."
            else "Bu dosya daha önce eklenmiş; kopya oluşturulmadı."
            return KitapSonucu(mevcut.first, mevcut.second, sayfalar.size, KitapSonucu.Durum.ZATEN_VAR, aciklama)
        }
        if (iptalMi()) throw IptalEdildi()
        vt.islem {
            vt.calistir(
                "INSERT INTO book(id,title,title_ar,author,lang,unit,hue,source_sha256,text_revision,added_at,category,source_kind,source_name,category_auto) " +
                    "VALUES(?,?,NULL,?,?,NULL,NULL,?,1,?,?,?,?,?)",
                id, baslik, kitap.muellif?.trim()?.takeIf { it.isNotEmpty() }?.take(KitapBilgisi.EN_UZUN_MUELLIF), kitap.dil, kaynakOzeti, saat(),
                kitap.dal, kitap.kaynakTuru, kitap.kaynakAdi.take(255).ifEmpty { null }, if (kitap.dal != null && kitap.dalOtomatik) 1 else 0,
            )
            vt.hazirla("INSERT INTO page(book_id,idx,no,title,blocks,searchable) VALUES(?,?,?,NULL,?,?)").use { ekle ->
                sayfalar.forEachIndexed { i, s ->
                    if (i % 50 == 0) {
                        if (iptalMi()) throw IptalEdildi()
                        ilerleme(i)
                    }
                    ekle.calistir(id, i, s.no, MiniJson.yaz(s.bloklar), if (s.aranabilir) 1 else 0)
                }
            }
            vt.hazirla("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES(?,?,?,?,?)").use { ekle ->
                kitap.icerik.icindekiler.forEachIndexed { ord, t -> ekle.calistir(id, ord, t.duzey.coerceIn(1, 5), t.baslik, t.sayfaNo) }
            }
            if (iptalMi()) throw IptalEdildi()
        }
        ilerleme(sayfalar.size)
        return KitapSonucu(id, baslik, sayfalar.size, KitapSonucu.Durum.EKLENDI)
    }

    companion object {
        fun kimlik(kaynakOzeti: String) = "b-" + kaynakOzeti.take(24)
    }
}
