package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Veritabani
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
            return@islem Sonuc.KAYDEDILDI
        }
        val surum = vt.tek("SELECT text_revision FROM book WHERE id=?", kitap) { it.int(0) } ?: return@islem Sonuc.SAYFA_YOK
        vt.calistir("UPDATE page SET blocks=?, ocr=?, edited_at=?, searchable=1 WHERE id=?", yeniJson, yeniOcr, saat(), sayfaId)
        // Bu sayfadaki vurgu ve pasajların yeri eski metne göreydi: bir önceki sürüme düşer, Defterim'de "metin değişti"
        // görünür (silinmez). Kitabın metin sürümü (dönüştürücü sürümü) değişmez; öbür sayfalar etkilenmez.
        vt.calistir("UPDATE highlight SET text_revision=? WHERE book_id=? AND page_no=? AND text_revision=?", surum - 1, kitap, no, surum)
        vt.calistir("UPDATE saved_passage SET text_revision=? WHERE book_id=? AND page_no=? AND text_revision=?", surum - 1, kitap, no, surum)
        // Dizin bu sürümle geçerliyse yalnız bu sayfanın satırı yenilenir (dizin baştan kurulmaz).
        val dizin = vt.tek("SELECT text_revision, norm_version, next_idx FROM search_index WHERE book_id=?", kitap) {
            Triple(it.int(0), it.int(1), it.int(2))
        }
        if (dizin != null && dizin.first == surum && dizin.second == AramaNormu.SURUM) {
            vt.calistir("DELETE FROM page_fts WHERE rowid=?", sayfaId)
            if (sira < dizin.third) {
                vt.calistir("INSERT INTO page_fts(rowid,text) VALUES(?,?)", sayfaId, AramaNormu.normallestir(SayfaMetni.cikar(yeniJson!!)))
            }
            vt.calistir(
                "UPDATE search_index SET total_pages=(SELECT count(*) FROM page WHERE book_id=? AND searchable=1), updated_at=? WHERE book_id=?",
                kitap, saat(), kitap,
            )
        }
        Sonuc.KAYDEDILDI
    }

    companion object {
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
