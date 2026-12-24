package tr.mehaz.app.core.database.sohbet

import tr.mehaz.app.core.database.Veritabani
import java.util.Locale
import java.util.UUID

/**
 * Mim sohbet geçmişi (Görev 6.5, şema v7 `chat_thread` + `chat_message`). Kişisel veridir: yalnız cihazda durur,
 * yedeğe girer, kullanıcı silebilir. Sıra: sabitlenenler üstte, sonra son konuşulan.
 */
class SohbetGecmisi(private val vt: Veritabani) {

    enum class Rol(val ad: String) { BEN("user"), MODEL("assistant") }

    /** Mesajın durumu: bitti, Durdur'la kesildi, hata. */
    enum class Durum(val ad: String) { BITTI("done"), DURDURULDU("stopped"), HATA("error") }

    data class Sohbet(
        val id: String,
        val baslik: String,
        /** Açıldığı kip: sor, sohbet, vird (eski kayıtlarda tahkik, mutalaa, ayn). */
        val kip: String,
        val sabit: Boolean,
        val olusturma: Long,
        val guncelleme: Long,
        val mesajSayisi: Int,
        /** Aramada başlıkta değil bir mesajda bulunduysa o mesajdan eşleşmeyi içeren kısa parça (1.15.1). */
        val eslesme: String? = null,
    )

    data class Mesaj(
        val id: String,
        val sohbetId: String,
        val sira: Int,
        val rol: Rol,
        val kip: String,
        val metin: String,
        val durum: Durum,
        val etiket: String,
        val model: String,
        /** Kaynak kartları (JSON dizi); kod veritabanından doldurur, model yazmaz. */
        val kaynaklar: String,
        val zaman: Long,
    )

    /**
     * Sohbetler; [ara] boş değilse başlıkta ya da mesajlarda geçenler. Arama büyük/küçük harf ayırmaz
     * (Türkçe i/İ, ı/I dahil).
     */
    fun liste(ara: String = ""): List<Sohbet> {
        val hepsi = vt.sorgu(
            """SELECT t.id, t.title, t.kip, t.pinned, t.created_at, t.updated_at, (SELECT count(*) FROM chat_message m WHERE m.thread_id=t.id)
               FROM chat_thread t ORDER BY t.pinned DESC, t.updated_at DESC, t.id""",
        ) { s -> Sohbet(s.metin(0) ?: "", s.metin(1) ?: "", s.metin(2) ?: "", s.int(3) == 1, s.long(4), s.long(5), s.int(6)) }
        val q = kucuk(ara.trim())
        if (q.isEmpty()) return hepsi
        val baslikta = HashSet<String>()
        hepsi.forEach { if (kucuk(it.baslik).contains(q)) baslikta += it.id }
        val parcalar = HashMap<String, String>()
        vt.sorgu("SELECT thread_id, text FROM chat_message ORDER BY thread_id, ord") { s -> (s.metin(0) ?: "") to (s.metin(1) ?: "") }
            .forEach { (id, metin) ->
                if (id in baslikta || id in parcalar) return@forEach
                val yer = kucuk(metin).indexOf(q)
                if (yer >= 0) parcalar[id] = parca(metin, yer, q.length)
            }
        return hepsi.filter { it.id in baslikta || it.id in parcalar }.map { it.copy(eslesme = parcalar[it.id]) }
    }

    fun sohbet(id: String): Sohbet? = liste().firstOrNull { it.id == id }

    /** Yeni sohbet; başlık ilk sorudan türetilir (en çok [BASLIK_UZUNLUGU] karakter). */
    fun yeni(kip: String, ilkSoru: String, zaman: Long = System.currentTimeMillis()): Sohbet {
        val id = UUID.randomUUID().toString()
        val baslik = baslikYap(ilkSoru)
        vt.calistir(
            "INSERT INTO chat_thread(id,title,kip,pinned,created_at,updated_at) VALUES(?,?,?,0,?,?)",
            id, baslik, kip, zaman, zaman,
        )
        return Sohbet(id, baslik, kip, false, zaman, zaman, 0)
    }

    fun mesajlar(sohbetId: String): List<Mesaj> = vt.sorgu(
        """SELECT id, thread_id, ord, role, kip, text, state, label, model, sources, created_at
           FROM chat_message WHERE thread_id=? ORDER BY ord""",
        sohbetId,
    ) { s ->
        Mesaj(
            s.metin(0) ?: "", s.metin(1) ?: "", s.int(2),
            if (s.metin(3) == Rol.MODEL.ad) Rol.MODEL else Rol.BEN,
            s.metin(4) ?: "", s.metin(5) ?: "",
            Durum.entries.firstOrNull { it.ad == s.metin(6) } ?: Durum.BITTI,
            s.metin(7) ?: "", s.metin(8) ?: "", s.metin(9) ?: "[]", s.long(10),
        )
    }

    /** Sohbetin sonuna mesaj ekler ve sohbetin son konuşma zamanını günceller. Sohbet yoksa hata. */
    fun ekle(
        sohbetId: String,
        rol: Rol,
        kip: String,
        metin: String,
        durum: Durum = Durum.BITTI,
        etiket: String = "",
        model: String = "",
        kaynaklar: String = "[]",
        zaman: Long = System.currentTimeMillis(),
    ): Mesaj = vt.islem {
        val sira = vt.tek("SELECT coalesce(max(ord)+1,0) FROM chat_message WHERE thread_id=?", sohbetId) { it.int(0) } ?: 0
        val id = UUID.randomUUID().toString()
        val kirpik = metin.take(EN_UZUN_MESAJ)
        vt.calistir(
            "INSERT INTO chat_message(id,thread_id,ord,role,kip,text,state,label,model,sources,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
            id, sohbetId, sira, rol.ad, kip, kirpik, durum.ad, etiket, model, kaynaklar, zaman,
        )
        vt.calistir("UPDATE chat_thread SET updated_at=max(updated_at,?) WHERE id=?", zaman, sohbetId)
        Mesaj(id, sohbetId, sira, rol, kip, kirpik, durum, etiket, model, kaynaklar, zaman)
    }

    /** Mesajın kartını (etiket ve kart verisi) değiştirir; konuşma sırası değişmez (3.3.0). */
    fun isaretle(mesajId: String, etiket: String, kaynaklar: String) {
        vt.calistir("UPDATE chat_message SET label=?, sources=? WHERE id=?", etiket, kaynaklar, mesajId)
    }

    /** Mesajın metnini ve durumunu değiştirir ("Devam et": yarım cevabın sonuna eklenen devam). Yoksa false. */
    fun guncelle(mesajId: String, metin: String, durum: Durum, zaman: Long = System.currentTimeMillis()): Boolean = vt.islem {
        val sohbetId = vt.tek("SELECT thread_id FROM chat_message WHERE id=?", mesajId) { it.metin(0) } ?: return@islem false
        vt.calistir("UPDATE chat_message SET text=?, state=? WHERE id=?", metin.take(EN_UZUN_MESAJ), durum.ad, mesajId)
        vt.calistir("UPDATE chat_thread SET updated_at=max(updated_at,?) WHERE id=?", zaman, sohbetId)
        true
    }

    /**
     * Sohbette [sira] ve sonrasındaki mesajları siler ("Düzenle": düzenlenen soru ve sonrası; "Yeniden yaz": son cevap).
     * Silinen mesaj sayısı döner.
     */
    fun kes(sohbetId: String, sira: Int): Int = vt.calistir("DELETE FROM chat_message WHERE thread_id=? AND ord>=?", sohbetId, sira)

    /** Tek tek mesaj siler (uzun bas › Sil, 3.7.0). Silinen mesaj sayısı döner. */
    fun mesajSil(idler: List<String>): Int = vt.islem { idler.sumOf { vt.calistir("DELETE FROM chat_message WHERE id=?", it) } }

    /** Başlığı değiştirir; boş başlık kabul edilmez (false döner). */
    fun yenidenAdlandir(id: String, baslik: String): Boolean {
        val b = baslik.trim().replace(Regex("\\s+"), " ").take(BASLIK_UZUNLUGU)
        if (b.isEmpty()) return false
        return vt.calistir("UPDATE chat_thread SET title=? WHERE id=?", b, id) > 0
    }

    fun sabitle(id: String, sabit: Boolean) {
        vt.calistir("UPDATE chat_thread SET pinned=? WHERE id=?", if (sabit) 1 else 0, id)
    }

    /** Sohbeti mesajlarıyla birlikte siler. */
    fun sil(id: String): Boolean = vt.calistir("DELETE FROM chat_thread WHERE id=?", id) > 0

    /**
     * Bütün sohbetleri mesajlarıyla siler (K60 yeni düzen temizliği, kullanıcı onayıyla). Yalnız `chat_thread` ve
     * `chat_message`; kitaplar, Defterim, okuma yerleri ve ayarlar dokunulmaz. Silinen sohbet sayısı döner.
     */
    fun hepsiniSil(): Int = vt.islem {
        vt.calistir("DELETE FROM chat_message")
        vt.calistir("DELETE FROM chat_thread")
    }

    companion object {
        const val BASLIK_UZUNLUGU = 60
        const val EN_UZUN_MESAJ = 200_000
        private val TR = Locale.forLanguageTag("tr")

        fun baslikYap(soru: String): String {
            val tek = soru.trim().replace(Regex("\\s+"), " ")
            if (tek.isEmpty()) return "Yeni sohbet"
            return if (tek.length <= BASLIK_UZUNLUGU) tek else tek.take(BASLIK_UZUNLUGU - 1).trimEnd() + "…"
        }

        internal fun kucuk(s: String): String = s.lowercase(TR).replace('ı', 'i')

        /** Eşleşmenin biraz öncesinden başlayan, tek satırlık kısa parça (çekmece aramasında gösterilir). */
        internal fun parca(metin: String, yer: Int, uzunluk: Int): String {
            val bas = (yer - PARCA_ONCE).coerceAtLeast(0).let { b -> if (b == 0) 0 else metin.indexOf(' ', b).takeIf { it in b until yer }?.plus(1) ?: b }
            val son = (yer + uzunluk + PARCA_SONRA).coerceAtMost(metin.length)
            val p = metin.substring(bas, son).replace(Regex("\\s+"), " ").trim()
            return (if (bas > 0) "…" else "") + p + (if (son < metin.length) "…" else "")
        }
        private const val PARCA_ONCE = 24
        private const val PARCA_SONRA = 60
    }
}
