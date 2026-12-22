package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.arama.SayfaMetni

/**
 * Kitabı düz metin olarak dışa aktarma (3.0.3, K80): eser, müellif, sonra sayfa sayfa metin. Kullanıcının düzelttiği
 * metin yazılır; kontrol edilmemiş OCR sayfası etiketini taşır. Notlar ve vurgular yazılmaz.
 */
object KitapMetni {
    /** [cikti]'ya yazar; yazılan sayfa sayısı, kitap yoksa null. */
    fun yaz(vt: Veritabani, kitap: String, cikti: Appendable, iptalMi: () -> Boolean = { false }): Int? {
        val k = Kitaplik(vt).kitap(kitap) ?: return null
        cikti.append(k.baslik).append('\n')
        listOfNotNull(k.muellif, k.cilt, k.baski).takeIf { it.isNotEmpty() }?.let { cikti.append(it.joinToString(" · ")).append('\n') }
        val kalan = k.ocrSayfa - k.kontrolSayfa
        if (kalan > 0) cikti.append("$kalan sayfa OCR ile okundu ve özgün sayfayla kontrol edilmedi; bu sayfalarda yazıyor.\n")
        var n = 0
        // Sayfa sayfa okunur: büyük kitap belleğe birden alınmaz.
        while (true) {
            if (iptalMi()) throw IptalEdildi()
            class S(val no: Int, val baslik: String?, val bloklar: String, val ocr: Int)
            val s = vt.tek("SELECT no, title, blocks, ocr FROM page WHERE book_id=? AND idx=?", kitap, n) {
                S(it.int(0), it.metin(1), it.metin(2) ?: "[]", it.int(3))
            } ?: break
            cikti.append("\n[").append(k.birim ?: "s.").append(' ').append(s.no.toString())
            s.baslik?.let { cikti.append(" · ").append(it) }
            if (s.ocr == 1) cikti.append(" · OCR – kontrol edilmedi")
            cikti.append("]\n")
            for (b in SayfaMetni.bolumler(s.bloklar)) {
                val m = b.metin.replace("\u0001", "").replace("\u0002", "").trim()
                if (m.isNotEmpty()) cikti.append('\n').append(m).append('\n')
            }
            n++
        }
        return n
    }
}
