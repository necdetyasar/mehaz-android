package tr.mehaz.app.yz

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.ag.Ag
import java.time.ZoneId
import java.time.ZonedDateTime

/** Sunucuyla konuşma biçimi: OpenAI uyumlu sohbet ya da Anthropic'in kendi uç noktası. */
enum class Bicim { SOHBET, CLAUDE }

/** Sağlayıcının kendi listesindeki model. [zaman]: çıkış anı (sn), bilinmiyorsa 0. Fiyat: 1 milyon parça (token) başına dolar. */
data class SunulanModel(val ad: String, val zaman: Long = 0, val giris: Double? = null, val cikis: Double? = null, val baglam: Long = 0)

/**
 * Yapay zekâ sağlayıcısının tarifi (`assets/model/saglayicilar.json`). [modeller]: sağlayıcının listesi daha okunmadıysa bilinen adlar.
 * [isler]: her işin ([YzIsi]) model kalıpları, denenme sırasıyla; kalıpta `*` sürüm numarasıdır, baştaki `+` yalnız en yeni sürümü,
 * `-` en yeni dışındakileri alır. Böylece yeni sürüm çıkınca uygulama güncellenmeden ona geçilir. [yedek]: kalıplardan hiçbiri
 * kalmazsa alınacak modeller. [ek]: istek ayarları; [modelEk]: ayarı farklı olan modeller. [gun]: günlük hakkın yenilendiği gece
 * yarısının saat dilimi. [fiyat]: kalıp → 1 milyon parça için giriş ve çıkış doları.
 */
class SaglayiciTarifi(
    val kimlik: String, val ad: String, val adres: String, val anahtarYeri: String? = null, val modeller: List<String> = emptyList(), val ek: Map<String, Any?> = emptyMap(),
    val isler: Map<String, List<String>> = emptyMap(), val gun: ZoneId = ZoneId.of("UTC"), val modelEk: Map<String, Map<String, Any?>> = emptyMap(),
    val bicim: Bicim = Bicim.SOHBET, val ucretli: Boolean = false, val fiyat: Map<String, List<Double>> = emptyMap(), private val yedek: Pair<String, Regex>? = null,
) {
    /**
     * İşin modelleri, denenme sırasıyla. [liste]: sağlayıcının şu an sundukları; null ise daha okunmadı. Hazırlıkta yedek kullanılmaz:
     * binlerce istek yalnız onun için seçilmiş modele gider.
     */
    fun sec(i: YzIsi, liste: List<SunulanModel>?): List<String> {
        val kaliplar = isler[i.kod].orEmpty()
        fun bul(l: List<SunulanModel>) = kaliplar.flatMap { kalip(it, l) }.distinct()
        val l = liste?.let(::bul).orEmpty()
        if (l.size > 1 || i == YzIsi.HAZIRLIK && l.isNotEmpty() || liste != null && l.isNotEmpty() && yedek == null) return l
        val ek = if (liste == null || yedek == null || i == YzIsi.HAZIRLIK) emptyList() else
            liste.filter { it.ad.endsWith(yedek.first) && it.baglam >= YEDEK_BAGLAM && !yedek.second.containsMatchIn(it.ad) && !it.ad.startsWith("~") }.sortedByDescending { it.zaman }.take(3).map { it.ad }
        return (l + ek).distinct().ifEmpty { bul(modeller.map { SunulanModel(it) }) }
    }

    /** Günlük hakkın yenileneceği an (epoch ms). */
    fun yarin(): Long = ZonedDateTime.now(gun).toLocalDate().plusDays(1).atStartOfDay(gun).toInstant().toEpochMilli()

    /** Hakkın ve harcamanın sayıldığı gün. */
    fun bugun(): String = ZonedDateTime.now(gun).toLocalDate().toString()

    /** İsteğin ücreti, doların milyonda biri; ücretsizde 0. Ücretli sağlayıcıda fiyatı bilinmeyen model en pahalısından sayılır. */
    fun ucret(model: String, giren: Long, cikan: Long, liste: List<SunulanModel>?): Long {
        val m = liste?.firstOrNull { it.ad == model }
        val (g, c) = when {
            m?.giris != null && m.cikis != null -> m.giris to m.cikis
            !ucretli -> return 0
            else -> (fiyat.entries.firstOrNull { desen(it.key).matches(model) }?.value ?: fiyat.values.maxBy { it[1] }).let { it[0] to it[1] }
        }
        return Math.ceil(giren * g + cikan * c).toLong()
    }

    companion object {
        const val OZEL = "ozel"
        private const val YEDEK_BAGLAM = 32_000
        private const val EN_COK_SURUM = 4

        private fun desen(k: String) = Regex(k.trimStart('+', '-').split('*').joinToString("(\\d{1,3}(?:[.-]\\d{1,3})*)") { Regex.escape(it) })

        private fun kalip(k: String, l: List<SunulanModel>): List<String> {
            val d = desen(k)
            fun surum(ad: String) = d.matchEntire(ad)!!.groupValues.getOrNull(1).orEmpty().split('.', '-').mapNotNull { it.toIntOrNull() }
            val uyan = l.filter { d.matches(it.ad) }.sortedWith { a, b ->
                if (a.zaman > 0 && b.zaman > 0 && a.zaman != b.zaman) b.zaman.compareTo(a.zaman) else surumFarki(surum(b.ad), surum(a.ad))
            }.map { it.ad }
            return if (k[0] == '+') uyan.take(1) else if (k[0] == '-') uyan.drop(1).take(EN_COK_SURUM) else uyan.take(EN_COK_SURUM)
        }

        private fun surumFarki(a: List<Int>, b: List<Int>): Int {
            for (i in 0 until maxOf(a.size, b.size)) { val f = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 }); if (f != 0) return f }
            return 0
        }

        @Suppress("UNCHECKED_CAST")
        fun oku(json: String): List<SaglayiciTarifi> = (MiniJson.oku(json) as List<*>).map { o ->
            val m = o as Map<*, *>
            val y = m["yedek"] as? Map<*, *>
            SaglayiciTarifi(
                m["kimlik"] as String, m["ad"] as String, m["adres"] as String, m["anahtarYeri"] as? String,
                (m["modeller"] as List<*>).map { it as String }, m["ek"] as Map<String, Any?>,
                m["isler"] as Map<String, List<String>>, ZoneId.of(m["gun"] as? String ?: "UTC"),
                (m["modelEk"] as? Map<String, Map<String, Any?>>).orEmpty(),
                if (m["bicim"] == "claude") Bicim.CLAUDE else Bicim.SOHBET, m["ucretli"] == true,
                (m["fiyat"] as? Map<String, List<Number>>).orEmpty().mapValues { (_, l) -> l.map { it.toDouble() } },
                y?.let { it["son"] as String to Regex(it["haric"] as String) },
            )
        }
    }
}

/** Kullanılabilir sağlayıcı: adres, sırayla denenecek modeller ve anahtar. */
class Baglanti(val tarif: SaglayiciTarifi, val adres: String, val anahtar: String, val modeller: List<String>) {
    fun ek(model: String): Map<String, Any?> = tarif.modelEk[model] ?: tarif.ek
}

/** İstek ve cevabın biçimi. */
object SohbetBicimi {
    private const val CLAUDE_SURUMU = "2023-06-01"
    /** Anthropic uç noktası cevabın üst sınırını ister. */
    private const val EN_COK_CIKTI = 16_000

    fun sohbetAdresi(kok: String, b: Bicim = Bicim.SOHBET) = kok.trimEnd('/') + if (b == Bicim.CLAUDE) "/messages" else "/chat/completions"
    fun modellerAdresi(kok: String, b: Bicim = Bicim.SOHBET) = kok.trimEnd('/') + "/models" + if (b == Bicim.CLAUDE) "?limit=100" else ""

    fun basliklar(b: Bicim, anahtar: String): Map<String, String> =
        if (b == Bicim.CLAUDE) mapOf("x-api-key" to anahtar, "anthropic-version" to CLAUDE_SURUMU) else mapOf("Authorization" to "Bearer $anahtar")

    /** Elle yazılan adres: https ister; sonundaki uç nokta yazıldıysa atılır. */
    fun adresDuzelt(ham: String): String? {
        var a = ham.trim().trimEnd('/')
        if (a.isEmpty() || a.any { it.isWhitespace() }) return null
        if ("://" !in a) a = "https://$a"
        a = a.removeSuffix("/chat/completions").removeSuffix("/models")
        return a.takeIf { Ag.izinli(Ag.Is.SOHBET, sohbetAdresi(it)) }
    }

    /** [json]: cevap JSON istenir (Anthropic'te bunun ayarı yoktur, istemde yazar). */
    fun govde(model: String, sistem: String, soru: String, ek: Map<String, Any?>, b: Bicim = Bicim.SOHBET, json: Boolean = false): String {
        val kullanici = mapOf("role" to "user", "content" to soru)
        val m = LinkedHashMap<String, Any?>()
        m["model"] = model
        if (b == Bicim.CLAUDE) {
            m["max_tokens"] = EN_COK_CIKTI
            m["system"] = sistem
            m["messages"] = listOf(kullanici)
        } else {
            m["messages"] = listOf(mapOf("role" to "system", "content" to sistem), kullanici)
            if (json) m["response_format"] = mapOf("type" to "json_object")
        }
        return MiniJson.yaz(m + ek)
    }

    sealed interface Sonuc {
        /** [giren], [cikan]: sunucunun saydığı parçalar (token). */
        data class Metin(val metin: String, val giren: Long = 0, val cikan: Long = 0) : Sonuc
        /** Başka model denenir. [bugunluk]: günlük hak bitti. */
        data class Gecici(val bugunluk: Boolean = false) : Sonuc
        /** Ek ayar kabul edilmedi ya da model adı yanlış. */
        data object Uymadi : Sonuc
        data object AnahtarGecersiz : Sonuc
        /** Hesapta para yok. */
        data object BakiyeYok : Sonuc
        /** Sunucuya ulaşılamadı; [internetYok]: adres de bulunamadı. */
        data class AgYok(val internetYok: Boolean) : Sonuc
    }

    fun coz(c: Ag.Cevap): Sonuc = coz(c.durum, c.metin)

    fun coz(durum: Int, metin: String): Sonuc = when {
        durum == Ag.AG_YOK || durum == Ag.KOPTU -> Sonuc.AgYok(durum == Ag.AG_YOK)
        durum == Ag.IZINSIZ -> Sonuc.Uymadi
        durum in 200..299 -> metin(metin) ?: Sonuc.Gecici()
        durum == 402 || (durum == 429 && "insufficient_quota" in metin) || (durum in 400..403 && BAKIYE.containsMatchIn(metin)) -> Sonuc.BakiyeYok
        durum == 401 || durum == 403 || (durum == 400 && ANAHTAR.containsMatchIn(metin)) -> Sonuc.AnahtarGecersiz
        durum == 429 -> Sonuc.Gecici(bugunluk = GUNLUK.containsMatchIn(metin))
        durum in 400..499 && durum != 408 -> Sonuc.Uymadi
        else -> Sonuc.Gecici()
    }

    /** Cevabın yazısı; boş ya da yarıda kesilmişse null (eksik cevap tam sayılmaz). */
    private fun metin(json: String): Sonuc.Metin? = runCatching {
        val m = MiniJson.oku(json) as Map<*, *>
        val k = m["usage"] as? Map<*, *>
        fun say(vararg ad: String) = ad.firstNotNullOfOrNull { (k?.get(it) as? Number)?.toLong() } ?: 0
        val secim = (m["choices"] as? List<*>)?.firstOrNull() as? Map<*, *>
        val (yazi, tam) = if (secim != null) {
            (secim["message"] as Map<*, *>)["content"] as? String to (secim["finish_reason"].let { it == null || it == "stop" })
        } else {
            // Düşünme bölümleri de gelir; yalnız yazı alınır. Reddedilen cevap (refusal) da yarım sayılır.
            (m["content"] as List<*>).mapNotNull { b -> (b as? Map<*, *>)?.takeIf { it["type"] == "text" }?.get("text") as? String }.joinToString("") to (m["stop_reason"] == "end_turn")
        }
        if (yazi.isNullOrBlank() || !tam) null else Sonuc.Metin(yazi, say("prompt_tokens", "input_tokens"), say("completion_tokens", "output_tokens"))
    }.getOrNull()

    private val ANAHTAR = Regex("api[ _-]?key", RegexOption.IGNORE_CASE)
    private val GUNLUK = Regex("per[ -]?day|daily", RegexOption.IGNORE_CASE)
    private val BAKIYE = Regex("credit|insufficient[ _](balance|funds)", RegexOption.IGNORE_CASE)

    /** Sağlayıcının sunduğu modeller; okunamazsa null. */
    fun modeller(metin: String): List<SunulanModel>? = runCatching {
        ((MiniJson.oku(metin) as Map<*, *>)["data"] as List<*>).mapNotNull { o ->
            val m = o as? Map<*, *> ?: return@mapNotNull null
            val f = m["pricing"] as? Map<*, *>
            fun dolar(ad: String) = (f?.get(ad) as? String)?.toDoubleOrNull()?.takeIf { it >= 0 }?.let { it * 1_000_000 }
            SunulanModel(
                (m["id"] as? String)?.removePrefix("models/") ?: return@mapNotNull null,
                (m["created"] as? Number)?.toLong() ?: (m["created_at"] as? String)?.let { runCatching { java.time.Instant.parse(it).epochSecond }.getOrNull() } ?: 0,
                dolar("prompt"), dolar("completion"), (m["context_length"] as? Number)?.toLong() ?: 0,
            )
        }
    }.getOrNull()
}
