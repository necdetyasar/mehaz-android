package tr.mehaz.app.hatirlatma

import tr.mehaz.app.core.database.MiniJson
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Bildirim denemesi (3.3.1, K85): Xiaomi'nin uygulamayı uyutması hatırlatmayı ne kadar geciktiriyor? Her deneme anı için
 * iki alarm kurulur: izinsiz (Android biraz kaydırabilir) ve izin varsa tam vaktinde. İkisinin varışı ayrı yazılır.
 */
data class DenemeAni(
    val no: Int,
    val plan: Long,
    /** İzinsiz alarmın vardığı an. */
    val esnek: Long? = null,
    /** Tam vakit alarmı kuruldu mu, vardığı an. */
    val tamKuruldu: Boolean = false,
    val tam: Long? = null,
    /** Bildirim ekranda duruyor mu diye bakıldı: true göründü, false görünmedi, null bakılmadı (gelmedi ya da sessiz saat). */
    val gorundu: Boolean? = null,
    val sessiz: Boolean = false,
    /** Kullanıcının bastığı düğme. */
    val dugme: String? = null,
) {
    val ilkVaris: Long? get() = listOfNotNull(esnek, tam).minOrNull()
}

enum class AlarmTuru { ESNEK, TAM }

object DenemeKaydi {
    /** Denemenin anları: 10 dakika, 1 saat, 3 saat sonra ve ertesi sabah 08.30. */
    fun anlar(simdi: Long, tamVar: Boolean, bolge: ZoneId = ZoneId.systemDefault()): List<DenemeAni> {
        val z = Instant.ofEpochMilli(simdi).atZone(bolge)
        val sabah = z.toLocalDate().plusDays(1).atTime(8, 30).atZone(bolge).toInstant().toEpochMilli()
        return listOf(simdi + 10 * DAKIKA, simdi + 60 * DAKIKA, simdi + 180 * DAKIKA, sabah).sorted()
            .mapIndexed { i, t -> DenemeAni(i, t, tamKuruldu = tamVar) }
    }

    /** 22.00–07.00 arasında bildirim gösterilmez; yalnız varış yazılır. */
    fun sessizMi(zaman: Long, bolge: ZoneId = ZoneId.systemDefault()): Boolean =
        Instant.ofEpochMilli(zaman).atZone(bolge).toLocalTime().let { it >= SESSIZ_BAS || it < SESSIZ_SON }

    /** Alarm vardı. İkinci dönen: bildirim gösterilsin mi (aynı an için yalnız ilk varışta, sessiz saat dışında). */
    fun vardi(l: List<DenemeAni>, no: Int, plan: Long, tur: AlarmTuru, simdi: Long, bolge: ZoneId = ZoneId.systemDefault()): Pair<List<DenemeAni>, Boolean> {
        // Eski denemeden kalan alarm (planı tutmayan) hiçbir şey yapmaz.
        val a = l.firstOrNull { it.no == no && it.plan == plan } ?: return l to false
        if ((if (tur == AlarmTuru.TAM) a.tam else a.esnek) != null) return l to false
        val ilk = a.ilkVaris == null
        val sessiz = if (ilk) sessizMi(simdi, bolge) else a.sessiz
        val yeni = (if (tur == AlarmTuru.TAM) a.copy(tam = simdi) else a.copy(esnek = simdi)).copy(sessiz = sessiz)
        return l.map { if (it.no == no) yeni else it } to (ilk && !sessiz)
    }

    /** "10 dk ertele": yeni bir an eklenir. */
    fun ertele(l: List<DenemeAni>, no: Int, simdi: Long, tamVar: Boolean): Pair<List<DenemeAni>, DenemeAni?> {
        if (l.none { it.no == no }) return l to null
        val yeni = DenemeAni(l.maxOf { it.no } + 1, simdi + 10 * DAKIKA, tamKuruldu = tamVar)
        return (l.map { if (it.no == no) it.copy(dugme = "Ertelendi") else it } + yeni) to yeni
    }

    fun gecikme(plan: Long, varis: Long): String {
        val sn = ((varis - plan) / 1000).coerceAtLeast(0)
        return when {
            sn < 60 -> "vaktinde"
            sn < 3600 -> "${sn / 60} dk geç"
            else -> "${sn / 3600} sa ${sn % 3600 / 60} dk geç"
        }
    }

    /** Bir anın ekrandaki satırı. Hiç varmadıysa ve vakti [PAY] geçtiyse "gelmedi" sayılır; geç varırsa düzelir. */
    fun sonuc(a: DenemeAni, simdi: Long): String {
        fun biri(ad: String, v: Long?) = "$ad: " + when {
            v != null -> gecikme(a.plan, v)
            simdi - a.plan > PAY -> "gelmedi"
            simdi >= a.plan -> "bekleniyor"
            else -> "sırada"
        }
        return listOfNotNull(
            biri("İzinsiz", a.esnek), if (a.tamKuruldu) biri("Tam vakit", a.tam) else null,
            if (a.sessiz) "sessiz saat, yalnız kaydedildi" else when (a.gorundu) { true -> "bildirim göründü"; false -> "bildirim gösterilemedi"; null -> null },
            a.dugme,
        ).joinToString(" · ")
    }

    private val SAAT = DateTimeFormatter.ofPattern("d MMMM HH.mm", Locale.forLanguageTag("tr"))
    fun saat(zaman: Long, bolge: ZoneId = ZoneId.systemDefault()): String = SAAT.format(Instant.ofEpochMilli(zaman).atZone(bolge))

    fun bittiMi(l: List<DenemeAni>, simdi: Long) = l.isNotEmpty() && l.all { it.ilkVaris != null || simdi - it.plan > PAY }

    fun sorunVar(l: List<DenemeAni>, simdi: Long) = l.any { a ->
        val v = a.ilkVaris
        a.gorundu == false || (if (v == null) simdi - a.plan > PAY else v - a.plan > PAY)
    }

    fun yaz(l: List<DenemeAni>): String = MiniJson.yaz(
        l.map { linkedMapOf("no" to it.no, "plan" to it.plan, "esnek" to it.esnek, "tamKuruldu" to it.tamKuruldu, "tam" to it.tam, "gorundu" to it.gorundu, "sessiz" to it.sessiz, "dugme" to it.dugme) },
    )

    fun oku(json: String?): List<DenemeAni> = runCatching {
        (MiniJson.oku(json ?: "[]") as List<*>).map { o ->
            val m = o as Map<*, *>
            fun an(k: String) = (m[k] as? Double)?.toLong()
            DenemeAni(an("no")!!.toInt(), an("plan")!!, an("esnek"), m["tamKuruldu"] == true, an("tam"), m["gorundu"] as? Boolean, m["sessiz"] == true, m["dugme"] as? String)
        }
    }.getOrDefault(emptyList())

    private const val DAKIKA = 60_000L
    /** Bu kadar geç kalan "gelmedi" sayılır. */
    const val PAY = 15 * DAKIKA
    private val SESSIZ_BAS = LocalTime.of(22, 0)
    private val SESSIZ_SON = LocalTime.of(7, 0)
}
