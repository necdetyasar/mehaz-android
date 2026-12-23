package tr.mehaz.app.hatirlatma

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Ezber hatırlatmasının ayarı (3.3.2, K87). Saatler gün içindeki dakikadır; kapalı başlar. */
data class HatirlatmaAyari(
    val acik: Boolean = false,
    val saatler: List<Int> = listOf(8 * 60 + 30, 17 * 60),
    val sessizBas: Int = 22 * 60,
    val sessizSon: Int = 7 * 60,
)

/** Ne zaman hatırlatılır? Saf kurallar; alarm ve bildirim [Hatirlatma]'da. */
object HatirlatmaPlani {
    /** Günde en çok bu kadar saat seçilir. */
    const val EN_COK = 3
    /** İki hatırlatma arasında en az bu kadar dakika. */
    const val ARA = 30
    const val ERTELE_DK = 30

    fun saat(dk: Int): String = "%02d.%02d".format(dk / 60, dk % 60)

    fun sessizMi(dk: Int, a: HatirlatmaAyari): Boolean = when {
        a.sessizBas == a.sessizSon -> false
        a.sessizBas < a.sessizSon -> dk in a.sessizBas until a.sessizSon
        else -> dk >= a.sessizBas || dk < a.sessizSon
    }

    /** Saat eklenebiliyorsa null, yoksa sebebi. [haric]: değiştirilen saat. */
    fun engel(a: HatirlatmaAyari, dk: Int, haric: Int? = null): String? {
        val diger = a.saatler.filter { it != haric }
        return when {
            diger.size >= EN_COK -> "Günde en çok $EN_COK"
            sessizMi(dk, a) -> "Sessiz saate denk geliyor"
            diger.any { kotlin.math.abs(it - dk).let { f -> minOf(f, 24 * 60 - f) } < ARA } -> "Öbür saate çok yakın"
            else -> null
        }
    }

    /** Sıradaki an; [susGun]: "Tamamlandı" denen gün, o gün yeniden gelmez. Kapalıysa ya da bütün saatler sessizse null. */
    fun sonraki(simdi: Long, a: HatirlatmaAyari, susGun: Long?, bolge: ZoneId = ZoneId.systemDefault()): Long? {
        if (!a.acik) return null
        val bugun = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        for (i in 0L..2L) {
            val g = bugun.plusDays(i)
            if (g.toEpochDay() == susGun) continue
            a.saatler.filter { !sessizMi(it, a) }.sorted().map { an(g, it, bolge) }.firstOrNull { it > simdi }?.let { return it }
        }
        return null
    }

    /**
     * Ayar değişince: yeni eklenen (ya da bildirim yeni açılınca duran) bir saat şu an ya da az önceyse onun anı. Yoksa
     * "09.55"i 09.55'te seçen, ertesi günü beklerdi (3.3.3, K88).
     */
    fun hemen(simdi: Long, eski: HatirlatmaAyari, yeni: HatirlatmaAyari, bolge: ZoneId = ZoneId.systemDefault()): Long? {
        if (!yeni.acik) return null
        val g = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        return yeni.saatler.filter { (it !in eski.saatler || !eski.acik) && !sessizMi(it, yeni) }.map { an(g, it, bolge) }
            .filter { it <= simdi && simdi - it < HEMEN }.maxOrNull()
    }

    /** Ayar sayfasındaki satır: sıradaki bildirim ne zaman, gelmeyecekse neden. [bolum]: defterdeki yer, [kalan]: bugün kalan. */
    fun siradaki(simdi: Long, a: HatirlatmaAyari, susGun: Long?, bolum: Int, kalan: Int, bolge: ZoneId = ZoneId.systemDefault()): String {
        if (bolum == 0) return "Defter boş, bildirim gelmez"
        val s = sonraki(simdi, a, susGun, bolge) ?: return "Saatler sessizde, bildirim gelmez"
        val z = Instant.ofEpochMilli(s).atZone(bolge)
        val bugunMu = z.toLocalDate() == Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        if (bugunMu && kalan == 0) return "Bugünün işi bitti, bildirim gelmez"
        return "Sıradaki: ${if (bugunMu) "bugün" else if (gun(s, bolge) == gun(simdi, bolge) + 1) "yarın" else "öbür gün"} ${saat(z.hour * 60 + z.minute)}"
    }

    private const val HEMEN = 2 * 60_000L

    private fun an(g: LocalDate, dk: Int, bolge: ZoneId) = g.atTime(LocalTime.of(dk / 60, dk % 60)).atZone(bolge).toInstant().toEpochMilli()

    /** "Ertele": yarım saat sonrası; sessiz saate denk gelirse null (o gün bir daha gelmez). */
    fun ertele(simdi: Long, a: HatirlatmaAyari, bolge: ZoneId = ZoneId.systemDefault()): Long? =
        (simdi + ERTELE_DK * 60_000L).takeIf { !sessizMi(dakika(it, bolge), a) }

    /**
     * Varan alarm gösterilsin mi? Eski ayardan kalan alarm (planı tutmayan), başka güne sarkan, sessiz saate düşen ve
     * iş kalmamışken varan alarm hiçbir şey göstermez. [kalan]: bugün kalan iş sayısı.
     */
    fun goster(plan: Long, kurulu: Long?, simdi: Long, a: HatirlatmaAyari, susGun: Long?, kalan: Int, bolge: ZoneId = ZoneId.systemDefault()): Boolean {
        val bugun = gun(simdi, bolge)
        return a.acik && plan == kurulu && kalan > 0 && gun(plan, bolge) == bugun && bugun != susGun && !sessizMi(dakika(simdi, bolge), a)
    }

    /** Bildirimin iki satırı. Sure adı yazılmaz: kilit ekranında da görünebilir. */
    fun metin(yeniDersVar: Boolean, tekrarVar: Boolean, yarinHoca: Boolean, dakika: Int): Pair<String, String> {
        val bas = when {
            yeniDersVar && yarinHoca -> "Yarın hocaya ders var."
            yeniDersVar && !tekrarVar -> "Bugünün dersi duruyor."
            else -> "Bugünün tekrarı duruyor."
        }
        return bas to "$dakika dakikan var mı?"
    }

    private fun gun(t: Long, bolge: ZoneId) = Instant.ofEpochMilli(t).atZone(bolge).toLocalDate().toEpochDay()
    private fun dakika(t: Long, bolge: ZoneId) = Instant.ofEpochMilli(t).atZone(bolge).toLocalTime().let { it.hour * 60 + it.minute }
}
