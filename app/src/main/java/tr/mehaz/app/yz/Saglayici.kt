package tr.mehaz.app.yz

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.ag.Ag
import java.time.ZoneId
import java.time.ZonedDateTime

/** Yapay zekâ sağlayıcısının tarifi (`assets/model/saglayicilar.json`); hepsi aynı istek biçimini konuşur. [isler]: işe özel modeller ([YzIsi]).
 * [ek]: istek ayarları; [modelEk]: ayarı farklı olan modeller. [gun]: günlük hakkın yenilendiği gece yarısının saat dilimi. */
class SaglayiciTarifi(val kimlik: String, val ad: String, val adres: String, val anahtarYeri: String?, val modeller: List<String>, val ek: Map<String, Any?>, val isler: Map<String, List<String>>, val gun: ZoneId, val modelEk: Map<String, Map<String, Any?>>) {
    companion object {
        const val OZEL = "ozel"
        fun oku(json: String): List<SaglayiciTarifi> = (MiniJson.oku(json) as List<*>).map { o ->
            val m = o as Map<*, *>
            @Suppress("UNCHECKED_CAST")
            SaglayiciTarifi(
                m["kimlik"] as String, m["ad"] as String, m["adres"] as String, m["anahtarYeri"] as? String,
                (m["modeller"] as List<*>).map { it as String }, m["ek"] as Map<String, Any?>,
                (m["isler"] as? Map<String, List<String>>).orEmpty(), ZoneId.of(m["gun"] as? String ?: "UTC"),
                (m["modelEk"] as? Map<String, Map<String, Any?>>).orEmpty(),
            )
        }
    }
}

/** Anahtarı girilmiş sağlayıcı: adres, sırayla denenecek modeller ve anahtar. */
class Baglanti(val adres: String, val anahtar: String, val modeller: List<String>, private val ek: Map<String, Any?>, private val gun: ZoneId, private val modelEk: Map<String, Map<String, Any?>> = emptyMap()) {
    fun ek(model: String): Map<String, Any?> = modelEk[model] ?: ek

    /** Günlük hakkın yenileneceği an (epoch ms). */
    fun yarin(): Long = ZonedDateTime.now(gun).toLocalDate().plusDays(1).atStartOfDay(gun).toInstant().toEpochMilli()
}

/** İstek ve cevabın biçimi (OpenAI uyumlu sohbet uç noktası). */
object SohbetBicimi {
    fun sohbetAdresi(kok: String) = kok.trimEnd('/') + "/chat/completions"
    fun modellerAdresi(kok: String) = kok.trimEnd('/') + "/models"

    /** Elle yazılan adres: https ister; sonundaki uç nokta yazıldıysa atılır. */
    fun adresDuzelt(ham: String): String? {
        var a = ham.trim().trimEnd('/')
        if (a.isEmpty() || a.any { it.isWhitespace() }) return null
        if ("://" !in a) a = "https://$a"
        a = a.removeSuffix("/chat/completions").removeSuffix("/models")
        return a.takeIf { Ag.izinli(Ag.Is.SOHBET, sohbetAdresi(it)) }
    }

    fun govde(model: String, sistem: String, soru: String, ek: Map<String, Any?>): String = MiniJson.yaz(
        linkedMapOf<String, Any?>(
            "model" to model,
            "messages" to listOf(mapOf("role" to "system", "content" to sistem), mapOf("role" to "user", "content" to soru)),
            "temperature" to 0,
        ) + ek,
    )

    sealed interface Sonuc {
        data class Metin(val metin: String) : Sonuc
        /** Başka model denenir. [bugunluk]: günlük hak bitti. */
        data class Gecici(val bugunluk: Boolean = false) : Sonuc
        /** Ek ayar kabul edilmedi ya da model adı yanlış. */
        data object Uymadi : Sonuc
        data object AnahtarGecersiz : Sonuc
        /** Sunucuya ulaşılamadı; [internetYok]: adres de bulunamadı. */
        data class AgYok(val internetYok: Boolean) : Sonuc
    }

    fun coz(c: Ag.Cevap): Sonuc = coz(c.durum, c.metin)

    fun coz(durum: Int, metin: String): Sonuc = when {
        durum == Ag.AG_YOK || durum == Ag.KOPTU -> Sonuc.AgYok(durum == Ag.AG_YOK)
        durum == Ag.IZINSIZ -> Sonuc.Uymadi
        durum in 200..299 -> {
            val secim = runCatching { ((MiniJson.oku(metin) as Map<*, *>)["choices"] as List<*>)[0] as Map<*, *> }.getOrNull()
            val yazi = (secim?.get("message") as? Map<*, *>)?.get("content") as? String
            // Yarıda kesilen cevap (length) eksiktir; tam sayılmaz.
            if (yazi.isNullOrBlank() || secim["finish_reason"].let { it != null && it != "stop" }) Sonuc.Gecici() else Sonuc.Metin(yazi)
        }
        durum == 401 || durum == 403 || (durum == 400 && ANAHTAR.containsMatchIn(metin)) -> Sonuc.AnahtarGecersiz
        durum == 429 || durum == 402 -> Sonuc.Gecici(bugunluk = durum == 402 || GUNLUK.containsMatchIn(metin))
        durum in 400..499 && durum != 408 -> Sonuc.Uymadi
        else -> Sonuc.Gecici()
    }

    private val ANAHTAR = Regex("api[ _-]?key", RegexOption.IGNORE_CASE)
    private val GUNLUK = Regex("per[ -]?day|daily", RegexOption.IGNORE_CASE)

    /** Sağlayıcının sunduğu modeller; okunamazsa null. */
    fun modeller(metin: String): List<String>? = runCatching {
        ((MiniJson.oku(metin) as Map<*, *>)["data"] as List<*>).mapNotNull { ((it as? Map<*, *>)?.get("id") as? String)?.removePrefix("models/") }
    }.getOrNull()
}
