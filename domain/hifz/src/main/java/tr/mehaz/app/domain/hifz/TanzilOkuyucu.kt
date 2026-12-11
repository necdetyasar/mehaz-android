package tr.mehaz.app.domain.hifz

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest

/** Tanzil dosyasındaki bir ayet; metin dosyadaki gibidir (değiştirilmez). */
data class TanzilAyet(val sure: Int, val ayet: Int, val metin: String)

/**
 * Doğrulanmış Tanzil paketi: 6.236 ayet, Mushaf sırasıyla.
 * @property tur `uthmani` veya `simple`
 * @property lisansBildirimi dosyanın kendi telif/lisans bloğu (olduğu gibi)
 * @property sha256 dosyanın tamamının SHA-256 özeti (küçük harf onaltılık)
 */
class TanzilPaketi(
    val ayetler: List<TanzilAyet>,
    val tur: String,
    val baslik: String,
    val lisansBildirimi: String,
    val sha256: String,
)

/** Dosya Tanzil Kur'an metni olarak kabul edilmedi; [message] kullanıcıya gösterilecek Türkçe sebeptir. */
class TanzilHatasi(mesaj: String) : Exception(mesaj)

/**
 * Tanzil Kur'an metni okuyucu (Görev 5.1, HIFZ.md §1). Kabul edilen biçimler (tanzil.net/download):
 * - **Text (with aya numbers):** her satır `sure|ayet|metin`;
 * - **Text:** her satır bir ayet, Mushaf sırasıyla (6.236 satır);
 * - **XML:** `<sura index=".."><aya index=".." text=".."/>`.
 *
 * Denetim: UTF-8, 114 sure, her surenin ayet sayısı Tanzil meta verisiyle aynı, toplam 6.236, tekrar yok,
 * her ayette Arapça harf var ve Latin harf yok, Tanzil telif bloğu var. Herhangi biri tutmazsa paket bütünüyle
 * reddedilir. Metin hiçbir şekilde değiştirilmez (boşluk dahil).
 */
object TanzilOkuyucu {

    /** Tanzil dosyaları 1,5–3 MB; bundan büyüğü Kur'an metni değildir. */
    const val EN_BUYUK_BAYT = 16 * 1024 * 1024

    private val NUMARALI = Regex("^(\\d{1,3})\\|(\\d{1,3})\\|(.*)$")
    private val ARAPCA_HARF = Regex("[\\u0621-\\u064A\\u0671-\\u06D3]")
    private val LATIN_HARF = Regex("[A-Za-z]")
    private val XML_OGE = Regex("<!--(.*?)-->|<sura\\b([^>]*)>|<aya\\b([^>]*?)/?>", RegexOption.DOT_MATCHES_ALL)
    private val XML_NITELIK = Regex("([A-Za-z_:][-A-Za-z0-9_:.]*)\\s*=\\s*\"([^\"]*)\"")

    fun oku(baytlar: ByteArray): TanzilPaketi {
        if (baytlar.isEmpty()) throw TanzilHatasi("Dosya boş.")
        if (baytlar.size > EN_BUYUK_BAYT) throw TanzilHatasi("Dosya çok büyük; Tanzil Kur'an metni değil.")
        val metin = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(baytlar)).toString()
        } catch (_: CharacterCodingException) {
            throw TanzilHatasi("Dosya UTF-8 metin değil; Tanzil'den metin (txt) veya XML olarak indir.")
        }.removePrefix("\uFEFF")

        val ham = if (metin.trimStart().startsWith("<")) xmlOku(metin) else metinOku(metin)
        val ayetler = denetle(ham.ayetler)
        val bildirim = ham.bildirim.trim('\n')
        if (!bildirim.contains("Tanzil", ignoreCase = true)) {
            throw TanzilHatasi("Tanzil telif ve lisans bildirimi dosyada yok. Dosyayı tanzil.net'ten değiştirmeden indir.")
        }
        val tur = when {
            bildirim.contains("Uthmani", ignoreCase = true) -> "uthmani"
            bildirim.contains("Simple", ignoreCase = true) -> "simple"
            ayetler.any { it.metin.contains('\u0671') } -> "uthmani"
            else -> "simple"
        }
        val baslik = bildirim.lineSequence().map { it.trim() }
            .firstOrNull { it.startsWith("Tanzil Quran Text", ignoreCase = true) }
            ?: "Tanzil Quran Text (${if (tur == "uthmani") "Uthmani" else "Simple"})"
        return TanzilPaketi(ayetler, tur, baslik, bildirim, ozet(baytlar))
    }

    fun ozet(baytlar: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(baytlar).joinToString("") { "%02x".format(it) }

    private class Ham(val ayetler: List<TanzilAyet>, val bildirim: String)

    private fun metinOku(metin: String): Ham {
        val bildirim = StringBuilder()
        val numarali = ArrayList<TanzilAyet>()
        val duz = ArrayList<String>()
        metin.split('\n').forEachIndexed { i, satirHam ->
            val satir = satirHam.removeSuffix("\r")
            when {
                satir.startsWith("#") -> bildirim.append(satir.removePrefix("#").removePrefix(" ").trimEnd()).append('\n')
                satir.isBlank() -> Unit
                else -> {
                    val m = NUMARALI.matchEntire(satir)
                    if (m != null) {
                        numarali += TanzilAyet(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3])
                    } else {
                        if (satir.firstOrNull()?.isDigit() == true) throw TanzilHatasi("${i + 1}. satır okunamadı (beklenen: sure|ayet|metin).")
                        duz += satir
                    }
                }
            }
        }
        if (numarali.isNotEmpty() && duz.isNotEmpty()) {
            throw TanzilHatasi("Dosyada numaralı ve numarasız satırlar karışık; Tanzil biçimi değil.")
        }
        if (numarali.isEmpty() && duz.isEmpty()) throw TanzilHatasi("Dosyada ayet yok.")
        val ayetler = if (numarali.isNotEmpty()) {
            numarali
        } else {
            if (duz.size != MushafBilgisi.AYET_SAYISI) {
                throw TanzilHatasi("Dosyada ${duz.size} satır var; ${MushafBilgisi.AYET_SAYISI} ayet olmalı.")
            }
            duz.mapIndexed { i, t -> MushafBilgisi.konum(i + 1).let { (s, a) -> TanzilAyet(s, a, t) } }
        }
        return Ham(ayetler, bildirim.toString())
    }

    private fun xmlOku(metin: String): Ham {
        val bildirim = StringBuilder()
        val ayetler = ArrayList<TanzilAyet>()
        var sure: Int? = null
        for (m in XML_OGE.findAll(metin)) {
            when {
                m.groups[1] != null -> bildirim.append(
                    m.groupValues[1].lines().joinToString("\n") { it.trim().removePrefix("#").trimStart() },
                ).append('\n')
                m.groups[2] != null -> sure = nitelikler(m.groupValues[2])["index"]?.toIntOrNull()
                    ?: throw TanzilHatasi("XML'de numarasız sure var.")
                else -> {
                    val n = nitelikler(m.groupValues[3])
                    val s = sure ?: throw TanzilHatasi("XML'de sure dışında ayet var.")
                    val a = n["index"]?.toIntOrNull() ?: throw TanzilHatasi("XML'de numarasız ayet var ($s. sure).")
                    val t = n["text"] ?: throw TanzilHatasi("XML'de metni olmayan ayet var ($s:$a).")
                    ayetler += TanzilAyet(s, a, t)
                }
            }
        }
        if (ayetler.isEmpty()) throw TanzilHatasi("XML'de ayet yok; Tanzil biçimi değil.")
        return Ham(ayetler, bildirim.toString())
    }

    private fun nitelikler(s: String): Map<String, String> =
        XML_NITELIK.findAll(s).associate { it.groupValues[1] to xmlCoz(it.groupValues[2]) }

    private fun xmlCoz(s: String): String {
        if ('&' !in s) return s
        return Regex("&(#x[0-9A-Fa-f]+|#\\d+|amp|lt|gt|quot|apos);").replace(s) { m ->
            when (val v = m.groupValues[1]) {
                "amp" -> "&"
                "lt" -> "<"
                "gt" -> ">"
                "quot" -> "\""
                "apos" -> "'"
                else -> {
                    val kod = if (v.startsWith("#x")) v.drop(2).toInt(16) else v.drop(1).toInt()
                    if (!Character.isValidCodePoint(kod)) throw TanzilHatasi("XML'de geçersiz karakter kodu.")
                    String(Character.toChars(kod))
                }
            }
        }
    }

    /** Sayıları ve metinleri denetler; ayetleri Mushaf sırasıyla döndürür. */
    private fun denetle(ayetler: List<TanzilAyet>): List<TanzilAyet> {
        val sirali = arrayOfNulls<TanzilAyet>(MushafBilgisi.AYET_SAYISI)
        for (a in ayetler) {
            if (a.sure !in 1..MushafBilgisi.SURE_SAYISI) throw TanzilHatasi("${a.sure}. sure yok (1–114 olmalı).")
            if (!MushafBilgisi.gecerliMi(a.sure, a.ayet)) {
                throw TanzilHatasi(
                    "${a.sure}:${a.ayet} geçersiz; ${MushafBilgisi.sure(a.sure).turkceAd} suresinde " +
                        "${MushafBilgisi.sure(a.sure).ayetSayisi} ayet var.",
                )
            }
            val i = MushafBilgisi.sira(a.sure, a.ayet) - 1
            if (sirali[i] != null) throw TanzilHatasi("${a.sure}:${a.ayet} iki kez var.")
            if (a.metin.isBlank()) throw TanzilHatasi("${a.sure}:${a.ayet} boş.")
            if (a.metin.any { it.isISOControl() }) throw TanzilHatasi("${a.sure}:${a.ayet} içinde denetim karakteri var.")
            if (!ARAPCA_HARF.containsMatchIn(a.metin)) throw TanzilHatasi("${a.sure}:${a.ayet} Arapça değil.")
            if (LATIN_HARF.containsMatchIn(a.metin)) {
                throw TanzilHatasi("${a.sure}:${a.ayet} içinde Latin harf var; bu dosya meal veya başka bir metin olabilir.")
            }
            sirali[i] = a
        }
        val eksik = sirali.indexOfFirst { it == null }
        if (eksik >= 0) {
            val (s, a) = MushafBilgisi.konum(eksik + 1)
            val toplam = sirali.count { it != null }
            throw TanzilHatasi("Dosyada $toplam ayet var, ${MushafBilgisi.AYET_SAYISI} olmalı; ilk eksik: $s:$a.")
        }
        @Suppress("UNCHECKED_CAST")
        return (sirali as Array<TanzilAyet>).asList()
    }
}
