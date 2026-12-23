package tr.mehaz.app.mim

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Hatırlamanın telefona bağlı olmayan kuralları (3.4.0, K90). */
object HatirlamaKurali {
    const val EN_COK = 4
    const val EN_UZUN = 300
    /** Zeminin üstünde kaç sapma (uydurma 40 söz ve 45 soruyla ölçüldü): sorulunca daha gevşek. */
    const val KENDILIGINDEN = 2.5
    const val SORUNCA = 2.0

    /** Birbiriyle ilgisiz, gündelik cümleler: modelin "ilgisiz"e verdiği yakınlık bunlarla ölçülür. */
    val ZEMIN_SORU = listOf("Saat kaç oldu", "Bana yardım eder misin", "Hava nasıl olacak", "Ne düşünüyorsun", "Bu renk güzel mi", "Yolda trafik vardı", "Kapıyı kapattım", "Müzik sesi yüksek", "Ayakkabım eskidi", "Komik bir şey söyle")
    val ZEMIN_SOZ = listOf(
        "Dün pazardan elma aldım", "Toplantı iki saat sürdü", "Duvarı beyaza boyadık", "Otobüsü kaçırdım", "Çaydanlık yandı", "Teyzem Bursa'da oturuyor", "Denizde yüzdüm", "Fotoğraf makinesi bozuldu",
        "Kira arttı", "Satranç oynadık", "Pencereden kuş girdi", "Pantolonum yırtıldı", "Dolabı düzenledim", "Kargom gelmedi", "Köye yol yapılıyor", "Şapkamı kaybettim",
    )

    /** İlgisiz çiftlerin yakınlığı: ortalama ve sapma. Vektörler birim boydadır. */
    fun zemin(a: List<FloatArray>, b: List<FloatArray>): Pair<Double, Double> {
        val l = a.flatMap { x -> b.map { y -> x.indices.sumOf { (x[it] * y[it]).toDouble() } } }
        val ort = l.average()
        return ort to Math.sqrt(l.sumOf { (it - ort) * (it - ort) } / l.size)
    }

    private val SORMA = Regex(
        "\\bhatirl(iyor|a(r mi|di|mi|misin|rsin))|\\b(demis|soylemis|anlatmis|bahsetmis|konusmus|yazmis)(tim|tik|miydim|miydik|sin)?\\b|\\b(dedim|soyledim|anlattim|bahsettim) mi\\b|" +
            "\\bne (demis|soylemis|anlatmis|konusmus|soz ver)|\\b(ne|neler) (dedim|anlattim|soyledim|yazdim|konustuk)\\b|\\bsana (daha once|gecen)|\\bdaha once (ne|sana|soyle|anlat|konus)|\\bsoz (vermis|verdim mi)|\\bneydi\\b",
    )

    /** Kullanıcı eski bir sözünü soruyor. Bulunamazsa Mim "hatırlamıyorum" der. */
    fun soruyor(metin: String): Boolean = SORMA.containsMatchIn(KonusKurallari.sade(metin))

    private val AYLAR = listOf("ocak", "subat", "mart", "nisan", "mayis", "haziran", "temmuz", "agustos", "eylul", "ekim", "kasim", "aralik")

    /** "dün", "geçen hafta", "3 gün önce", "kasımda": o günlerin aralığı; vakit söylenmediyse null. */
    fun aralik(metin: String, simdi: Long, bolge: ZoneId = ZoneId.systemDefault()): LongRange? {
        val s = KonusKurallari.sade(metin)
        val bugun = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        fun gunler(ilk: LocalDate, son: LocalDate) = ilk.atStartOfDay(bolge).toInstant().toEpochMilli()..son.plusDays(1).atStartOfDay(bolge).toInstant().toEpochMilli() - 1
        Regex("\\b(\\d{1,3}|bir|iki|uc|dort|bes|alti|yedi|on) (gun|hafta|ay) once\\b").find(s)?.let { m ->
            val n = (m.groupValues[1].toIntOrNull() ?: mapOf("bir" to 1, "iki" to 2, "uc" to 3, "dort" to 4, "bes" to 5, "alti" to 6, "yedi" to 7, "on" to 10).getValue(m.groupValues[1])).toLong()
            // "İki hafta önce" tam bir gün değildir; iki yanına pay bırakılır.
            return when (m.groupValues[2]) {
                "gun" -> gunler(bugun.minusDays(n), bugun.minusDays(n))
                "hafta" -> gunler(bugun.minusWeeks(n).minusDays(4), bugun.minusWeeks(n).plusDays(4).coerceAtMost(bugun))
                else -> gunler(bugun.minusMonths(n).minusDays(15), bugun.minusMonths(n).plusDays(15).coerceAtMost(bugun))
            }
        }
        val pazartesi = bugun.minusDays(bugun.dayOfWeek.value - 1L)
        return when {
            Regex("\\bevvelsi gun\\b").containsMatchIn(s) -> gunler(bugun.minusDays(2), bugun.minusDays(2))
            Regex("\\bdun\\b").containsMatchIn(s) -> gunler(bugun.minusDays(1), bugun.minusDays(1))
            Regex("\\b(bugun|bu sabah)\\b").containsMatchIn(s) -> gunler(bugun, bugun)
            Regex("\\bbu hafta\\b").containsMatchIn(s) -> gunler(pazartesi, bugun)
            Regex("\\bgecen hafta\\b").containsMatchIn(s) -> gunler(pazartesi.minusWeeks(1), pazartesi.minusDays(1))
            Regex("\\bbu ay\\b").containsMatchIn(s) -> gunler(bugun.withDayOfMonth(1), bugun)
            Regex("\\bgecen ay\\b").containsMatchIn(s) -> bugun.withDayOfMonth(1).let { gunler(it.minusMonths(1), it.minusDays(1)) }
            Regex("\\bgecen yil\\b").containsMatchIn(s) -> bugun.withDayOfYear(1).let { gunler(it.minusYears(1), it.minusDays(1)) }
            else -> {
                val ay = AYLAR.indexOfFirst { Regex("\\b$it(ta|te|da|de)\\b|\\b$it ayinda\\b").containsMatchIn(s) }
                if (ay < 0) null else {
                    val ilk = LocalDate.of(bugun.year, ay + 1, 1).let { if (it > bugun) it.minusYears(1) else it }
                    gunler(ilk, ilk.plusMonths(1).minusDays(1))
                }
            }
        }
    }

    /** Kullanıcının mesajının önüne konan not. Sözler aynen kayıttandır; tarihi kod yazar. */
    fun not(sozler: List<Pair<String, Long>>, soruyor: Boolean, simdi: Long, bolge: ZoneId = ZoneId.systemDefault()): String? {
        if (sozler.isEmpty()) return if (soruyor) "[Uygulamanın notu: Eski konuşmalarında bununla ilgili bir söz bulunamadı. Bu konuşmada da geçmediyse hatırlamadığını açıkça söyle, uydurma.]" else null
        return buildString {
            append("[Uygulamanın notu: Kullanıcının daha önce sana söylediği sözler. ")
            append(if (soruyor) "Sorduğuna bunlarla, tarihini söyleyerek cevap ver; burada olmayanı uydurma, cevabı burada yoksa hatırlamadığını söyle." else "Şimdi yazdığıyla gerçekten ilgiliyse birini tarihiyle an; değilse hiç anma.")
            for ((m, z) in sozler) append("\n- ").append(tarih(z, simdi, bolge)).append(": \"").append(m.replace('"', '\'').replace('[', '(').replace(']', ')').replace('\n', ' ').let { if (it.length > EN_UZUN) it.take(EN_UZUN) + "…" else it }).append('"')
            append(']')
        }
    }

    private fun tarih(z: Long, simdi: Long, bolge: ZoneId): String {
        val g = Instant.ofEpochMilli(z).atZone(bolge).toLocalDate()
        val b = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        val ad = KonusIstemi.tarih(z, bolge) + if (g.year != b.year) " ${g.year}" else ""
        return when (b.toEpochDay() - g.toEpochDay()) { 0L -> "$ad (bugün)"; 1L -> "$ad (dün)"; in 2L..30L -> "$ad (${b.toEpochDay() - g.toEpochDay()} gün önce)"; else -> ad }
    }
}
