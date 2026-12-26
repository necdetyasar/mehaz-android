package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.AramaDizini
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.SayfaMetni

/**
 * OCR sayfasının kontrolü ve düzeltilmesi (Paket B, K75; BELGE_ISLEME "OCR").
 *
 * - "Kontrol edildi" (ocr=2) yalnız kullanıcı özgün sayfayla karşılaştırıp onaylayınca yazılır.
 * - Düzeltme sayfanın yeni metin sürümüdür (edited_at). Kitabın text_revision'ı dönüştürücü sürümü olarak kalır;
 *   bu sayfadaki vurgu ve pasajlar bir önceki sürüme düşer ve Defterim'de "metin değişti" görünür (silinmez), öbür
 *   sayfalar etkilenmez. Arama dizini yeniden kurulmaz: yalnız bu sayfanın satırı güncellenir.
 * - Eski onay yeni metne taşınmaz: metin değişince sayfa yeniden "kontrol edilmedi" olur, kullanıcı aynı anda
 *   kontrol ettiğini işaretlemedikçe.
 */
class SayfaDuzeltme(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    /** Düzeltme ekranının gösterdiği sayfa. [ocr] 1 kontrol edilmedi, 2 kontrol edildi. */
    data class OcrSayfasi(val no: Int, val metin: String, val ocr: Int, val guven: Int?, val duzeltildi: Boolean, val baslik: String?)

    /** Kitabın OCR'lı sayfası; sayfa yoksa ya da OCR ile okunmamışsa null. */
    fun oku(kitap: String, no: Int): OcrSayfasi? =
        vt.tek("SELECT no, blocks, ocr, ocr_conf, edited_at, title FROM page WHERE book_id=? AND no=? AND ocr>0", kitap, no) {
            OcrSayfasi(it.int(0), duzeltmeMetni(it.metin(1) ?: "[]"), it.int(2), it.intVeyaBos(3), !it.bosMu(4), it.metin(5))
        }

    enum class Sonuc { KAYDEDILDI, DEGISMEDI, SAYFA_YOK, BOS_METIN }

    /**
     * [metin] düzeltme ekranındaki metin (null: metin değişmedi). [kontrolEdildi] kullanıcı özgün sayfayla
     * karşılaştırdığını işaretledi.
     */
    fun kaydet(kitap: String, no: Int, metin: String?, kontrolEdildi: Boolean): Sonuc = vt.islem {
        val satir = vt.tek("SELECT id, idx, blocks, ocr, searchable FROM page WHERE book_id=? AND no=? AND ocr>0", kitap, no) {
            arrayOf<Any?>(it.long(0), it.int(1), it.metin(2) ?: "[]", it.int(3), it.int(4))
        } ?: return@islem Sonuc.SAYFA_YOK
        val sayfaId = satir[0] as Long
        val sira = satir[1] as Int
        val eskiBloklar = satir[2] as String
        val eskiOcr = satir[3] as Int
        val yeniBloklar = metin?.let { bloklar(it) }
        if (yeniBloklar != null && yeniBloklar.isEmpty()) return@islem Sonuc.BOS_METIN
        val yeniJson = yeniBloklar?.let { MiniJson.yaz(it) }
        val metinDegisti = yeniJson != null && yeniJson != eskiBloklar
        val yeniOcr = if (kontrolEdildi) 2 else 1
        if (!metinDegisti) {
            if (yeniOcr == eskiOcr) return@islem Sonuc.DEGISMEDI
            vt.calistir("UPDATE page SET ocr=? WHERE id=?", yeniOcr, sayfaId)
            KitapSayilari.tamamla(vt, kitap)
            kisiselKaydet(kitap, no)
            return@islem Sonuc.KAYDEDILDI
        }
        val surum = vt.tek("SELECT text_revision FROM book WHERE id=?", kitap) { it.int(0) } ?: return@islem Sonuc.SAYFA_YOK
        vt.calistir("UPDATE page SET blocks=?, ocr=?, edited_at=?, searchable=1 WHERE id=?", yeniJson, yeniOcr, saat(), sayfaId)
        kisiselKaydet(kitap, no)
        // Bu sayfadaki vurgu ve pasajların yeri eski metne göreydi: bir önceki sürüme düşer, Defterim'de "metin değişti"
        // görünür (silinmez). Kitabın metin sürümü (dönüştürücü sürümü) değişmez; öbür sayfalar etkilenmez.
        vt.calistir("UPDATE highlight SET text_revision=? WHERE book_id=? AND page_no=? AND text_revision=?", surum - 1, kitap, no, surum)
        vt.calistir("UPDATE saved_passage SET text_revision=? WHERE book_id=? AND page_no=? AND text_revision=?", surum - 1, kitap, no, surum)
        dizinSatiri(vt, kitap, sayfaId, sira, yeniJson!!)
        KitapSayilari.tamamla(vt, kitap)
        Sonuc.KAYDEDILDI
    }

    /** Sayfanın kullanıcıdaki hâli ayrıca saklanır (v13): kitap silinse de kalır, Kişisel yedeğe girer. */
    private fun kisiselKaydet(kitap: String, no: Int) {
        vt.calistir("DELETE FROM page_edit WHERE book_id=? AND page_no=?", kitap, no)
        vt.calistir(
            "INSERT INTO page_edit(book_id,page_no,blocks,ocr,ocr_conf,edited_at,updated_at) " +
                "SELECT book_id,no,blocks,ocr,ocr_conf,edited_at,? FROM page WHERE book_id=? AND no=? AND ocr>0 AND (edited_at IS NOT NULL OR ocr=2)",
            saat(), kitap, no,
        )
    }

    /** Kitabın OCR'lı sayfa sayısı ve özgün sayfayla kontrol edilmiş olanları. */
    data class Ilerleme(val ocr: Int, val kontrol: Int) { val kalan: Int get() = ocr - kontrol }

    fun ilerleme(kitap: String): Ilerleme =
        vt.tek("SELECT count(*), coalesce(sum(ocr=2),0) FROM page WHERE book_id=? AND ocr>0", kitap) { Ilerleme(it.int(0), it.int(1)) }
            ?: Ilerleme(0, 0)

    enum class Sira { SAYFA, GUVEN }

    /**
     * [no]'dan sonraki kontrol edilmemiş OCR sayfası; yoksa null. [Sira.SAYFA]: sayfa sırasıyla (sona gelince baştan);
     * [Sira.GUVEN]: güveni en düşük olandan başlayarak. [no] hiçbir zaman dönmez.
     */
    fun siradakiKontrolsuz(kitap: String, no: Int, sira: Sira): Int? = when (sira) {
        Sira.SAYFA -> vt.tek("SELECT no FROM page WHERE book_id=?1 AND ocr=1 AND no<>?2 ORDER BY no<?2, no LIMIT 1", kitap, no) { it.int(0) }
        Sira.GUVEN -> {
            // Açık sayfadan sonrakiler önce: "Atla" aynı iki sayfa arasında gidip gelmesin.
            val g = vt.tek("SELECT coalesce(ocr_conf,0) FROM page WHERE book_id=? AND no=?", kitap, no) { it.int(0) } ?: -1
            vt.tek(
                "SELECT no FROM page WHERE book_id=?1 AND ocr=1 AND no<>?2 ORDER BY (coalesce(ocr_conf,0), no)<(?3, ?2), coalesce(ocr_conf,0), no LIMIT 1",
                kitap, no, g,
            ) { it.int(0) }
        }
    }

    companion object {
        /**
         * Saklanan düzeltmeleri (page_edit) kitabın sayfalarına uygular: kitap yeniden eklenince ve geri yüklemeden sonra.
         * Yalnız OCR'lı sayfaya yazılır; sayfanın metni zaten aynıysa dokunulmaz. Metni değişen sayfanın arama satırı da
         * yenilenir. İşlem içinde çağrılır; uygulanan sayfa sayısı döner.
         */
        internal fun saklananlariUygula(vt: Veritabani, kitap: String? = null): Int {
            class Y(val kimlik: Long, val kitap: String, val no: Int, val sira: Int, val bloklar: String, val ocr: Int, val guven: Int?, val an: Long?, val metinFarkli: Boolean)
            val l = vt.sorgu(
                "SELECT p.id,p.book_id,p.no,p.idx,e.blocks,e.ocr,e.ocr_conf,e.edited_at,p.blocks<>e.blocks FROM page_edit e JOIN page p ON p.book_id=e.book_id AND p.no=e.page_no " +
                    "WHERE p.ocr>0 AND (p.blocks<>e.blocks OR p.ocr<>e.ocr OR p.edited_at IS NOT e.edited_at)" + (if (kitap != null) " AND p.book_id=?" else ""),
                *(if (kitap != null) arrayOf(kitap) else emptyArray()),
            ) { Y(it.long(0), it.metin(1) ?: "", it.int(2), it.int(3), it.metin(4) ?: "[]", it.int(5), it.intVeyaBos(6), it.longVeyaBos(7), it.int(8) == 1) }
            for (y in l) {
                vt.calistir("UPDATE page SET blocks=?, ocr=?, ocr_conf=?, edited_at=?, searchable=1 WHERE id=?", y.bloklar, y.ocr, y.guven, y.an, y.kimlik)
                if (y.metinFarkli) dizinSatiri(vt, y.kitap, y.kimlik, y.sira, y.bloklar)
            }
            return l.size
        }

        /** Dizin kitabın bu metin sürümüyle geçerliyse yalnız bu sayfanın satırını yeniler (dizin baştan kurulmaz). */
        private fun dizinSatiri(vt: Veritabani, kitap: String, sayfaId: Long, sira: Int, bloklar: String) {
            val sonraki = vt.tek(
                "SELECT s.next_idx FROM search_index s JOIN book b ON b.id=s.book_id WHERE s.book_id=? AND s.text_revision=b.text_revision AND s.norm_version=?",
                kitap, AramaNormu.SURUM,
            ) { it.int(0) } ?: return
            vt.calistir("DELETE FROM page_fts WHERE rowid=?", sayfaId)
            if (sira < sonraki) vt.calistir("INSERT INTO page_fts(rowid,text) VALUES(?,?)", sayfaId, AramaDizini.dizinMetni(AramaNormu.normallestir(SayfaMetni.cikar(bloklar))))
            vt.calistir("UPDATE search_index SET total_pages=(SELECT count(*) FROM page WHERE book_id=?1 AND searchable=1) WHERE book_id=?1", kitap)
        }

        /** Okunamadı işaretinin ekranda görünen hali (kalınlık denetim karakterleri olmadan). */
        private val ISARET_GORUNEN = BelgeMetni.OKUNAMADI_ISARETI.trim('\u0001', '\u0002')

        /** Sayfa blokları → düzeltme metni: paragraflar boş satırla ayrılır, başlıklar "## " ile başlar. */
        fun duzeltmeMetni(bloklarJson: String): String {
            val l = runCatching { MiniJson.oku(bloklarJson) as? List<*> }.getOrNull() ?: return ""
            return l.mapNotNull { b ->
                val bl = b as? List<*> ?: return@mapNotNull null
                val tur = bl.getOrNull(0) as? String ?: return@mapNotNull null
                val icerik = (bl.getOrNull(1) as? String)?.replace("\u0001", "")?.replace("\u0002", "") ?: return@mapNotNull null
                when (tur) {
                    "h1" -> "# $icerik"
                    "h2", "h" -> "## $icerik"
                    "h3" -> "### $icerik"
                    "p", "q" -> icerik
                    else -> null
                }
            }.joinToString("\n\n")
        }

        /** Düzeltme metni → sayfa blokları (boş satır paragraf ayırır; "#", "##", "###" başlık). */
        fun bloklar(metin: String): List<List<String>> {
            val sonuc = ArrayList<List<String>>()
            val temiz = metin.replace("\r\n", "\n").replace('\r', '\n').replace("\u0001", "").replace("\u0002", "")
            for (parca in temiz.split(Regex("\\n\\s*\\n"))) {
                val p = parca.trim()
                if (p.isEmpty()) continue
                val (tur, icerik) = when {
                    p.startsWith("### ") -> "h3" to p.removePrefix("### ")
                    p.startsWith("## ") -> "h2" to p.removePrefix("## ")
                    p.startsWith("# ") -> "h1" to p.removePrefix("# ")
                    else -> "p" to p
                }
                val tek = icerik.replace(Regex("\\s*\\n\\s*"), " ").trim()
                if (tek.isEmpty()) continue
                sonuc += listOf(tur, tek.replace(ISARET_GORUNEN, BelgeMetni.OKUNAMADI_ISARETI))
            }
            return sonuc
        }
    }
}
