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
    /**
     * Dönüştürücünün metin sürümü (book.text_revision). Aynı dosya daha düşük sürümle eklenmişse kitap yerinde
     * yenilenir (Paket A2: 2.4.0'ın PDF okuyucusuyla eklenenler).
     */
    val metinSurumu: Int = 1,
    // Şamile kitabı (3.8.0, K95): kart bilgileri listeden gelir.
    val arapcaBaslik: String? = null,
    val cilt: String? = null,
    val baski: String? = null,
    /** Sayfa yerine kullanılan birim ("sıra"); null: sayfa. */
    val birim: String? = null,
    val kurtce: Boolean = false,
    /** Kullanıcının kendi kitap deposundaki yolu. */
    val depoYolu: String? = null,
)

/**
 * Eklenen belgeyi `library.db`'ye kitap olarak yazar (K73). Kütüphane.html kitaplarıyla aynı tablolar,
 * aynı blok biçimi: okuyucu, arama ve Defterim farkı bilmez.
 *
 * - Kitap tek işlemde yazılır; hata ya da iptalde hiçbir şey kalmaz.
 * - Aynı dosya (SHA-256) daha önce eklenmişse yeni kitap oluşmaz: [KitapSonucu.Durum.ZATEN_VAR].
 * - Aynı dosya aynı türde ama eski bir dönüştürücüyle ([BelgeKitabi.metinSurumu] daha düşük) eklenmişse kitap yerinde
 *   yenilenir ([KitapSonucu.Durum.YENILENDI]): kimlik, ad, müellif, dal, yer imleri, vurgular ve notlar kalır; sayfalar,
 *   içindekiler ve arama dizini yeniden yazılır. Metin sürümü artar; eski sürümde yapılmış vurgular Defterim'de
 *   "metin değişti" olarak görünür (silinmez).
 * - Kimlik "b-" + özetin ilk 24 hanesi.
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

        class Mevcut(val id: String, val baslik: String, val arsivde: Boolean, val tur: String?, val surum: Int, val ozet: String)
        val mevcut = vt.tek("SELECT id, title, archived_at IS NOT NULL, source_kind, text_revision, source_sha256 FROM book WHERE source_sha256=? OR id=? LIMIT 1", kaynakOzeti, id) {
            Mevcut(it.metin(0) ?: "", it.metin(1) ?: "", it.int(2) == 1, it.metin(3), it.int(4), it.metin(5) ?: "")
        }
        if (mevcut != null) {
            if (mevcut.ozet == kaynakOzeti && mevcut.tur == kitap.kaynakTuru && mevcut.surum < kitap.metinSurumu) {
                return yenile(mevcut.id, mevcut.baslik, kitap, iptalMi, ilerleme)
            }
            // Elle eklenmiş kitap depoda da varsa oradaki yeri bilinsin.
            if (kitap.depoYolu != null) vt.calistir("UPDATE book SET repo_path=? WHERE id=?", kitap.depoYolu.take(1024), mevcut.id)
            val aciklama = if (mevcut.arsivde) "Zaten var; arşivde."
            else "Zaten var; kopya oluşturulmadı."
            return KitapSonucu(mevcut.id, mevcut.baslik, sayfalar.size, KitapSonucu.Durum.ZATEN_VAR, aciklama)
        }
        if (iptalMi()) throw IptalEdildi()
        vt.islem {
            vt.calistir(
                "INSERT INTO book(id,title,title_ar,author,lang,unit,hue,source_sha256,text_revision,added_at,category,source_kind,source_name,category_auto,volume,edition,kurdish,repo_path) " +
                    "VALUES(?,?,?,?,?,?,NULL,?,?,?,?,?,?,?,?,?,?,?)",
                id, baslik, kitap.arapcaBaslik?.take(KitapBilgisi.EN_UZUN_AD), kitap.muellif?.trim()?.takeIf { it.isNotEmpty() }?.take(KitapBilgisi.EN_UZUN_MUELLIF), kitap.dil, kitap.birim, kaynakOzeti, kitap.metinSurumu.coerceAtLeast(1), saat(),
                kitap.dal, kitap.kaynakTuru, kitap.kaynakAdi.take(255).ifEmpty { null }, if (kitap.dal != null && kitap.dalOtomatik) 1 else 0,
                kitap.cilt?.take(KitapBilgisi.EN_UZUN_CILT), kitap.baski?.take(KitapBilgisi.EN_UZUN_BASKI),
                if (kitap.kurtce) 1 else 0, kitap.depoYolu?.take(1024),
            )
            sayfalariYaz(id, kitap.icerik, iptalMi, ilerleme)
            // Kitap daha önce silindiyse ya da Kişisel yedekten yalnız düzeltmeleri döndüyse sayfalara geri yazılır (v13).
            SayfaDuzeltme.saklananlariUygula(vt, id)
            BekleyenKitaplar(vt).uygula(id)
            KitapSayilari.tamamla(vt, id)
            if (iptalMi()) throw IptalEdildi()
        }
        ilerleme(sayfalar.size)
        // Yedekten bekleyen bilgi uygulandıysa kitabın adı değişmiş olabilir.
        return KitapSonucu(id, vt.tek("SELECT title FROM book WHERE id=?", id) { it.metin(0) } ?: baslik, sayfalar.size, KitapSonucu.Durum.EKLENDI)
    }

    private fun sayfalariYaz(id: String, icerik: BelgeIcerigi, iptalMi: () -> Boolean, ilerleme: (Int) -> Unit) {
        vt.hazirla("INSERT INTO page(book_id,idx,no,title,blocks,searchable,ocr,ocr_conf) VALUES(?,?,?,?,?,?,?,?)").use { ekle ->
            icerik.sayfalar.forEachIndexed { i, s ->
                if (i % 50 == 0) {
                    if (iptalMi()) throw IptalEdildi()
                    ilerleme(i)
                }
                ekle.calistir(id, i, s.no, s.baslik, MiniJson.yaz(s.bloklar), if (s.aranabilir) 1 else 0, s.ocr, s.ocrGuven)
            }
        }
        vt.hazirla("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES(?,?,?,?,?)").use { ekle ->
            icerik.icindekiler.forEachIndexed { ord, t -> ekle.calistir(id, ord, t.duzey.coerceIn(1, 5), t.baslik, t.sayfaNo) }
        }
    }

    /** Eski dönüştürücüyle eklenmiş kitabın metnini tek işlemde yeniler; kitabın kendisine ve kullanıcı verisine dokunmaz. */
    private fun yenile(id: String, baslik: String, kitap: BelgeKitabi, iptalMi: () -> Boolean, ilerleme: (Int) -> Unit): KitapSonucu {
        if (iptalMi()) throw IptalEdildi()
        vt.islem {
            // Kullanıcının düzelttiği ya da özgün sayfayla kontrol ettiği sayfalar (K75) kullanıcı verisidir: yenilenen
            // kitapta aynı sıradaki sayfaya olduğu gibi geri yazılır.
            class Korunan(val sira: Int, val bloklar: String, val ocr: Int, val guven: Int?, val duzeltme: Long?)
            val korunan = vt.sorgu("SELECT idx, blocks, ocr, ocr_conf, edited_at FROM page WHERE book_id=? AND (edited_at IS NOT NULL OR ocr=2)", id) {
                Korunan(it.int(0), it.metin(1) ?: "[]", it.int(2), it.intVeyaBos(3), it.longVeyaBos(4))
            }
            vt.calistir("DELETE FROM search_index WHERE book_id=?", id)
            vt.calistir("DELETE FROM toc WHERE book_id=?", id)
            vt.calistir("DELETE FROM page WHERE book_id=?", id)
            sayfalariYaz(id, kitap.icerik, iptalMi, ilerleme)
            for (k in korunan) {
                vt.calistir(
                    "UPDATE page SET blocks=?, ocr=?, ocr_conf=?, edited_at=?, searchable=1 WHERE book_id=? AND idx=?",
                    k.bloklar, k.ocr, k.guven, k.duzeltme, id, k.sira,
                )
            }
            vt.calistir("UPDATE book SET text_revision=? WHERE id=?", kitap.metinSurumu, id)
            KitapSayilari.tamamla(vt, id)
            if (iptalMi()) throw IptalEdildi()
        }
        ilerleme(kitap.icerik.sayfalar.size)
        return KitapSonucu(
            id, baslik, kitap.icerik.sayfalar.size, KitapSonucu.Durum.YENILENDI,
            "Kitap yeni okuyucuyla yenilendi; yer imleri ve notlar korundu.",
        )
    }

    companion object {
        fun kimlik(kaynakOzeti: String) = "b-" + kaynakOzeti.take(24)
    }
}
