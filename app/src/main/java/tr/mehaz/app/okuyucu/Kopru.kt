package tr.mehaz.app.okuyucu

import tr.mehaz.app.core.database.MiniJson

/**
 * Okuyucu (WebView) ile uygulama arasındaki mesajlar (ANDROID_UYARLAMA "Güvenlik": her mesaj doğrulanır).
 * Okuyucudan gelen her mesaj [cozumle] ile tür, alan ve boyut bakımından denetlenir;
 * uymayan mesaj yok sayılır.
 */
sealed interface KopruIstegi {
    /** Açılış: meta, kayıtlı durum, açılacak kitap, üst/alt boşluk. */
    data class Baslat(val id: Int) : KopruIstegi

    /** `pi` sıradaki sayfa. */
    data class Sayfa(val id: Int, val kitap: String, val pi: Int) : KopruIstegi

    /** Okuyucu durumu (ayar, konum, yer imi, vurgu); doğrulanmış ve yeniden yazılmış JSON. */
    data class Kaydet(val durumJson: String) : KopruIstegi

    data object Geri : KopruIstegi

    /** Okuyucu, uygulamanın gönderdiği geri tuşunu aldı (K28). */
    data object GeriAlindi : KopruIstegi

    data class KitaptaAra(val kitap: String) : KopruIstegi

    data class Kopyala(val metin: String) : KopruIstegi

    data object SifirlamaOnayi : KopruIstegi

    data class EkranAcik(val acik: Boolean) : KopruIstegi

    data class Tema(val koyu: Boolean) : KopruIstegi

    data class Panel(val acik: Boolean) : KopruIstegi

    /** Okuyucuda yakalanmamış JS hatası (günlüğe yazılır; okuyucu ekranda da bildirir). */
    data class Hata(val mesaj: String) : KopruIstegi
}

object Kopru {
    /** Okuyucunun sunulduğu tek köken; köprü yalnız buna açıktır. */
    const val KOKEN = "https://appassets.androidplatform.net"
    const val NESNE_ADI = "mehaz"
    const val GIRIS_ADRESI = "$KOKEN/okuyucu/index.html"

    const val EN_BUYUK_MESAJ = 4 * 1024 * 1024
    const val EN_BUYUK_KOPYA = 200_000

    private val KIMLIK = Regex("[A-Za-z0-9_-]{1,64}")
    private val DURUM_ALANLARI = setOf("prefs", "pos", "last", "marks", "hls")

    fun cozumle(ham: String?): KopruIstegi? {
        if (ham == null || ham.length > EN_BUYUK_MESAJ) return null
        val m = try {
            MiniJson.oku(ham)
        } catch (e: IllegalArgumentException) {
            return null
        } as? Map<*, *> ?: return null
        return when (m["t"]) {
            "init" -> tamsayi(m["id"])?.let { KopruIstegi.Baslat(it) }
            "page" -> {
                val id = tamsayi(m["id"]) ?: return null
                val kitap = kimlik(m["bk"]) ?: return null
                val pi = tamsayi(m["pi"])?.takeIf { it >= 0 } ?: return null
                KopruIstegi.Sayfa(id, kitap, pi)
            }
            "save" -> durum(m["state"])?.let { KopruIstegi.Kaydet(it) }
            "back" -> KopruIstegi.Geri
            "ack" -> KopruIstegi.GeriAlindi
            "search" -> kimlik(m["bk"])?.let { KopruIstegi.KitaptaAra(it) }
            "copy" -> (m["text"] as? String)
                ?.takeIf { it.isNotEmpty() && it.length <= EN_BUYUK_KOPYA }
                ?.let { KopruIstegi.Kopyala(it) }
            "confirmReset" -> KopruIstegi.SifirlamaOnayi
            "wake" -> (m["on"] as? Boolean)?.let { KopruIstegi.EkranAcik(it) }
            "theme" -> (m["dark"] as? Boolean)?.let { KopruIstegi.Tema(it) }
            "sheet" -> (m["open"] as? Boolean)?.let { KopruIstegi.Panel(it) }
            "error" -> (m["msg"] as? String)?.let { KopruIstegi.Hata(it.take(500)) }
            else -> null
        }
    }

    /** Durum yalnız bilinen alanları ve doğru türleri taşıyabilir; yeniden yazılarak saklanır. */
    fun durum(o: Any?): String? {
        val m = o as? Map<*, *> ?: return null
        if (!DURUM_ALANLARI.containsAll(m.keys)) return null
        if (m["prefs"] != null && m["prefs"] !is Map<*, *>) return null
        val pos = m["pos"]
        if (pos != null && (pos !is Map<*, *> || pos.values.any { it !is Double })) return null
        if (m["last"] != null && m["last"] !is String) return null
        for (alan in listOf("marks", "hls")) {
            val l = m[alan]
            if (l != null && (l !is List<*> || l.any { it !is Map<*, *> })) return null
        }
        return MiniJson.yaz(m)
    }

    /** Kayıtlı durumu okuyucuya vermeden önce aynı denetimden geçirir; bozuksa null (varsayılanlar). */
    fun kayitliDurum(json: String?): String? {
        if (json == null || json.length > EN_BUYUK_MESAJ) return null
        return try {
            durum(MiniJson.oku(json))
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Okuyucuya giden durum: ayar, yer imi, vurgu ve not (Görev 2.4) ile son konum veritabanından;
     * konum yalnız açılan kitap için. İkisi de yoksa null (okuyucu varsayılanlarla açılır).
     */
    fun okuyucuDurumu(kayitliDurum: String?, kitap: String, konum: Int?): String? {
        val kayitli = kayitliDurum?.let { runCatching { MiniJson.oku(it) as? Map<*, *> }.getOrNull() }
        if (kayitli == null && konum == null) return null
        val m = LinkedHashMap<String, Any?>()
        kayitli?.forEach { (k, v) -> if (k != "pos" && k != "last") m[k as String] = v }
        m["pos"] = if (konum != null) mapOf(kitap to konum) else emptyMap<String, Any?>()
        m["last"] = if (konum != null) kitap else null
        return MiniJson.yaz(m)
    }

    /** Okuyucunun kaydı ikiye ayrılır: açık kitabın son konumu (`position`) ve kalan durum (ayar, yer imi, vurgu, not). */
    data class AyrilmisKayit(val durumJson: String, val konum: Int?)

    /** [durumJson] önceden [durum] ile doğrulanmış olmalıdır. */
    fun kaydiAyir(durumJson: String, kitap: String): AyrilmisKayit {
        val m = MiniJson.oku(durumJson) as Map<*, *>
        val konum = ((m["pos"] as? Map<*, *>)?.get(kitap) as? Double)
            ?.takeIf { it == Math.rint(it) && it >= Int.MIN_VALUE && it <= Int.MAX_VALUE }
            ?.toInt()
        val kalan = LinkedHashMap<String, Any?>()
        m.forEach { (k, v) -> if (k != "pos" && k != "last") kalan[k as String] = v }
        return AyrilmisKayit(MiniJson.yaz(kalan), konum)
    }

    fun baslatYaniti(
        id: Int,
        metaJson: String,
        durumJson: String?,
        kitap: String,
        sayfaNo: Int?,
        ustBosluk: Int,
        altBosluk: Int,
        kitaptaAra: Boolean,
        aramaTerimleri: List<String>? = null,
        defterden: Boolean = false,
        vurguId: String? = null,
    ): String = buildString {
        append("{\"id\":").append(id).append(",\"ok\":true")
        append(",\"meta\":").append(metaJson)
        append(",\"state\":").append(durumJson ?: "null")
        append(",\"open\":{\"bk\":").append(MiniJson.tirnakla(kitap))
        append(",\"n\":").append(sayfaNo?.toString() ?: "null")
        val q = aramaTerimleri(aramaTerimleri)
        if (q != null && sayfaNo != null) append(",\"q\":").append(MiniJson.yaz(q))
        // Görev 4.1: Defterim'den açılış; geri o sayfada Defterim'e döner, vurgu varsa ona kaydırılır.
        if (defterden && sayfaNo != null) {
            append(",\"df\":true")
            kimlik(vurguId)?.let { append(",\"hl\":").append(MiniJson.tirnakla(it)) }
        }
        append('}')
        append(",\"sa\":{\"top\":").append(ustBosluk).append(",\"bottom\":").append(altBosluk).append('}')
        append(",\"features\":{\"search\":").append(kitaptaAra).append("}}")
    }

    /**
     * Okuyucuya giden arama terimleri (Görev 3.2): en çok 20 terim, her biri 1–200 karakter, yalnız normalize
     * metin (harf, rakam, tek boşluk). Uymayan terim atılır; hiç kalmazsa null.
     */
    fun aramaTerimleri(l: List<String>?): List<String>? =
        l?.filter { t -> t.length in 1..200 && t.all { it == ' ' || Character.isLetterOrDigit(it) } && t.trim() == t && "  " !in t }
            ?.take(20)
            ?.takeIf { it.isNotEmpty() }

    fun sayfaYaniti(id: Int, sayfaJson: String): String = "{\"id\":$id,\"ok\":true,\"page\":$sayfaJson}"

    fun hataYaniti(id: Int): String = "{\"id\":$id,\"ok\":false}"

    const val PANELI_KAPAT = "{\"t\":\"closeSheet\"}"
    const val SIFIRLA = "{\"t\":\"reset\"}"

    /** Okuyucu bekleyen kaydı gönderir, sonra "back" yollar. */
    const val KAPAT = "{\"t\":\"close\"}"

    /**
     * Android geri tuşu (K28). Okuyucu "ack" ile alındığını bildirir, sonra kendisi karar verir:
     * panel açıksa kapatır, önceki sayfaya veya kitap kapağına gider, kapakta ikinci basışta çıkar.
     */
    const val GERI_TUSU = "{\"t\":\"navBack\"}"

    fun bosluklar(ust: Int, alt: Int): String = "{\"t\":\"sa\",\"top\":$ust,\"bottom\":$alt}"

    private fun tamsayi(o: Any?): Int? {
        val d = o as? Double ?: return null
        if (d != Math.rint(d) || d < Int.MIN_VALUE || d > Int.MAX_VALUE) return null
        return d.toInt()
    }

    private fun kimlik(o: Any?): String? = (o as? String)?.takeIf { KIMLIK.matches(it) }
}
