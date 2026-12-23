package tr.mehaz.app.core.database.sohbet

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.anlam.KelimeEsi
import tr.mehaz.app.core.database.anlam.Vektor

/**
 * Mim'in eski sözleri bulması (3.4.0, K90, şema v17 `recall`). Aranan yalnız kullanıcının kendi sözleridir: Mim'e yazdığı
 * mesajlar ve Hafızam. Kart açan mesajlar (dinî soru, ağır söz) aranmaz. Bulunan metin her zaman kayıttaki sözün
 * kendisidir; özet ya da model metni değildir.
 */
class Hatirlama(private val vt: Veritabani) {
    enum class Tur(val ad: String) { MESAJ("message"), HAFIZA("memory") }

    data class Soz(val tur: Tur, val id: String, val sohbetId: String?, val metin: String, val zaman: Long)

    data class Bulunan(val soz: Soz, val puan: Double)

    /** Aranabilecek sözler, en yenisi önce. [haric]: o anki konuşma (zaten modelin önündedir). */
    fun sozler(haric: String?): List<Soz> {
        val m = vt.sorgu(
            """SELECT m.id, m.thread_id, m.text, m.created_at FROM chat_message m
               WHERE m.role='user' AND m.kip='sohbet' AND length(m.text)>=$EN_KISA AND m.thread_id IS NOT ?
               AND NOT EXISTS (SELECT 1 FROM chat_message c WHERE c.thread_id=m.thread_id AND c.ord=m.ord+1 AND (c.label='sor' OR c.label LIKE 'agir:%'))
               ORDER BY m.created_at DESC LIMIT $EN_COK_SOZ""",
            haric,
        ) { s -> Soz(Tur.MESAJ, s.metin(0) ?: "", s.metin(1), s.metin(2) ?: "", s.long(3)) }
        val h = vt.sorgu("SELECT id, thread_id, text, created_at FROM memory WHERE thread_id IS NULL OR thread_id IS NOT ?", haric) { s ->
            Soz(Tur.HAFIZA, s.metin(0) ?: "", s.metin(1), s.metin(2) ?: "", s.long(3))
        }
        return (h + m).sortedByDescending { it.zaman }
    }

    /** Vektörü olmayan (ya da başka modelle yapılmış) sözler; en yenisi önce. */
    fun eksikler(model: String, adet: Int): List<Soz> {
        val var_ = vt.sorgu("SELECT kind, ref FROM recall WHERE model=?", model) { (it.metin(0) ?: "") to (it.metin(1) ?: "") }.toHashSet()
        return sozler(null).filter { (it.tur.ad to it.id) !in var_ }.take(adet)
    }

    /** Kaynağı bu arada silinmiş söz için hiçbir şey yazılmaz. */
    fun yaz(s: Soz, model: String, v: FloatArray) {
        val tablo = if (s.tur == Tur.MESAJ) "chat_message" else "memory"
        vt.calistir("INSERT OR REPLACE INTO recall(kind,ref,model,vec) SELECT ?,?,?,? WHERE EXISTS (SELECT 1 FROM $tablo WHERE id=?)", s.tur.ad, s.id, model, Vektor.blob(v), s.id)
    }

    /**
     * [soru] ile ilgili eski sözler, en ilgilisi önce. [v]: sorunun vektörü (Anlam modeli yoksa null: yalnız kelimeyle).
     * [enAzKelime]: vektörü olmayan söz için en az kaç kelime tutmalı (kullanıcı sormadan anılacaksa 2).
     * [aralik]: "geçen ay" gibi bir vakit söylendiyse yalnız o günler. [sinir]: en az anlam yakınlığı.
     */
    fun ara(soru: String, v: FloatArray?, model: String?, haric: String?, aralik: LongRange?, sinir: Double, adet: Int, enAzKelime: Int = 1): List<Bulunan> {
        val hepsi = sozler(haric).filter { aralik == null || it.zaman in aralik }
        if (hepsi.isEmpty()) return emptyList()
        val yakinlik = HashMap<Pair<String, String>, Double>()
        if (v != null && model != null) vt.sorgu("SELECT kind, ref, 1-vec_distance_cosine(vec_int8(vec), vec_int8(?)) FROM recall WHERE model=?", Vektor.blob(v), model) { s ->
            yakinlik[(s.metin(0) ?: "") to (s.metin(1) ?: "")] = s.double(2)
        }
        val kelimeler = KelimeEsi.kelimeler(soru).filter { it.length >= 4 && it !in BOS }.distinct()
        // Çok geçen kelime az şey söyler: seyrek kelimenin payı büyüktür. Hiç geçmeyen kelime ("geçmişti") sözü elemesin diye az sayılır.
        val gecen = kelimeler.associateWith { k -> hepsi.filterTo(HashSet()) { KelimeEsi.yerler(listOf(k), it.metin).isNotEmpty() } }
        val pay = kelimeler.associateWith { k -> gecen.getValue(k).size.let { if (it == 0) 0.3 else Math.log((hepsi.size + 1.0) / (it + 0.5)).coerceAtLeast(0.5) } }
        val toplam = pay.values.sum().coerceAtLeast(1e-6)
        return hepsi.mapNotNull { s ->
            val y = yakinlik[s.tur.ad to s.id]
            val kelime = kelimeler.sumOf { if (s in gecen.getValue(it)) pay.getValue(it) else 0.0 } / toplam
            val kelimeTutar = kelime >= KELIME_SINIRI && (y != null || kelimeler.count { s in gecen.getValue(it) } >= enAzKelime)
            val tutar = (y != null && y >= sinir) || (y == null || y >= sinir - KELIME_PAYI) && kelimeTutar
            if (tutar) Bulunan(s, (y ?: (sinir - KELIME_PAYI)) + KELIME_PAYI * kelime) else null
        }.sortedWith(compareByDescending<Bulunan> { it.puan }.thenByDescending { it.soz.zaman })
            // Hafızam'daki söz mesajın kendisidir; aynı metin bir kez.
            .distinctBy { SohbetGecmisi.kucuk(it.soz.metin).filter(Char::isLetterOrDigit) }.take(adet)
    }

    companion object {
        const val EN_KISA = 12
        private const val EN_COK_SOZ = 5000
        /** Sorunun kelimelerinin (seyreklikle ağırlıklı) en az bu kadarı geçerse kelime eşleşmesi sayılır. */
        private const val KELIME_SINIRI = 0.5
        private const val KELIME_PAYI = 0.15
        /** Her sözde geçebilen, konuyu göstermeyen kelimeler. */
        private val BOS = setOf(
            "sana", "bana", "beni", "seni", "benim", "senin", "demiştim", "dedim", "söylemiştim", "söyledim", "hatırlıyor", "musun", "hatırla", "geçen", "hafta", "gün", "hakkında",
            "nasıl", "neden", "niye", "bunu", "şunu", "daha", "çok", "için", "gibi", "ama", "yani", "zaman", "bugün", "yarın", "dün", "şimdi", "biraz", "bile", "kadar", "olan", "oldu", "olur", "olsun", "değil", "anlatmıştım", "konuşmuştuk",
        )
    }
}
