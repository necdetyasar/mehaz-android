package tr.mehaz.app.yz

import android.app.ActivityManager
import android.content.Context
import tr.mehaz.app.ag.Ag
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.nuqta.Ceviri
import java.io.File
import java.io.IOException
import java.net.URLEncoder

/** Hugging Face'te telefon modeli arar ve inmeden önce telefona uyup uymadığını söyler (4.3.0, K106). İşlevler bekletir. */
object ModelArama {
    /** [YER_YOK]: telefonda boş yer açılırsa iner. [SIGMAZ]: bellek yetmez; listede gösterilmez (K107). */
    enum class Uygunluk(val yazi: String) { UYGUN("Uygun"), YAVAS("Yavaş olabilir"), YER_YOK("Yer yetmiyor"), SIGMAZ("Sığmaz"); val iner get() = this <= YAVAS }

    /** [bayt]: Q4 dosyasının yaklaşık boyu. */
    class Bulunan(val depo: String, val bayt: Long, val uygunluk: Uygunluk) { val ad = adi(depo); val sahip = depo.substringBefore('/') }
    class Secenek(val dosya: TelefonDosyasi, val tur: String, val uygunluk: Uygunluk)

    /** Telefonun belleği ve boş yeri (bayt). */
    class Telefon(val bellek: Long, val yer: Long) {
        fun uygunluk(bayt: Long) = if (bayt > bellek * 0.8) Uygunluk.SIGMAZ else if (bayt > yer) Uygunluk.YER_YOK else if (bayt > bellek * 0.5) Uygunluk.YAVAS else Uygunluk.UYGUN
    }

    fun telefon(c: Context): Telefon {
        val b = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        return Telefon(b.totalMem, File(c.filesDir.path).usableSpace - 300_000_000)
    }

    /** [soru] boşsa Türkçe ve Arapça bilen çeviri modelleri; çok inenden aza, yalnız bu telefonda çalışacak olanlar. */
    fun ara(c: Context, soru: String): List<Bulunan> {
        val s = soru.trim().substringAfter("${Ag.HF}/")
        val suz = if (s.isEmpty()) "pipeline_tag=translation&filter=tr&filter=ar" else "search=" + URLEncoder.encode(s, "UTF-8")
        return bulunanlar(oku("?$suz&filter=gguf&sort=downloads&direction=-1&limit=100" + ALANLAR.joinToString("") { "&expand%5B%5D=$it" }), telefon(c), degismisler = s.isNotEmpty(), Ceviri::tanir)
    }

    /** Depodaki model dosyaları, indirilecek olan başta. */
    fun dosyalar(c: Context, depo: String): List<Secenek> = secenekler(depo, oku("/$depo?blobs=true"), telefon(c))

    private fun oku(yol: String): String {
        val y = Ag.bilgi("https://${Ag.HF}/api/models$yol")
        if (y.durum in 200..299) return y.metin
        throw IOException(when (y.durum) { Ag.AG_YOK -> "İnternet yok."; 429 -> "Hugging Face yoğun; biraz sonra dene."; else -> "Hugging Face'e ulaşılamadı." })
    }

    /** Aynı modeli birçok kişi yükler: adı başına bir kez, en çok inen. [degismisler]: denetimi kaldırılmış türevler de ("uncensored"). */
    internal fun bulunanlar(json: String, t: Telefon, degismisler: Boolean, tanir: (String, String) -> Boolean): List<Bulunan> = (MiniJson.oku(json) as List<*>).mapNotNull { o ->
        val m = o as Map<*, *>
        val depo = m["id"] as? String ?: return@mapNotNull null
        // Girişle verilen depo inmez; ses ve görüntü modeli bu işin değildir.
        if (m["gated"] != false || m["pipeline_tag"].let { it != null && it !in ISLER }) return@mapNotNull null
        val g = m["gguf"] as? Map<*, *> ?: return@mapNotNull null
        // En küçük çeviri modelinden de küçükse tek başına çalışmayan ek dosyadır (LoRA).
        val agirlik = (g["total"] as? Number)?.toLong()?.takeIf { it >= EN_AZ_AGIRLIK } ?: return@mapNotNull null
        val bayt = (agirlik * Q4_BAYT).toLong()
        val u = t.uygunluk(bayt)
        if (u == Uygunluk.SIGMAZ || !degismisler && DEGISMIS.containsMatchIn(depo)) return@mapNotNull null
        // Motorun açamadığı model de listeye girmez.
        if (!tanir(g["architecture"] as? String ?: "", g["chat_template"] as? String ?: "")) return@mapNotNull null
        Bulunan(depo, bayt, u)
    }.distinctBy { anahtar(it.ad) }

    /** Ad karşılaştırması: "Hy-MT3 7B" ile "HY-MT3-7B" aynıdır. */
    fun anahtar(ad: String): String = ad.lowercase(java.util.Locale.ROOT).filter(Char::isLetterOrDigit)

    internal fun secenekler(depo: String, json: String, t: Telefon): List<Secenek> {
        val l = ((MiniJson.oku(json) as Map<*, *>)["siblings"] as List<*>).mapNotNull { o ->
            val d = o as Map<*, *>
            val ad = d["rfilename"] as String
            val lfs = d["lfs"] as? Map<*, *> ?: return@mapNotNull null
            if (!ad.endsWith(".gguf", ignoreCase = true) || ATLA.containsMatchIn(ad)) return@mapNotNull null
            val bayt = (lfs["size"] as Number).toLong()
            Secenek(TelefonDosyasi(adi(depo), depo, ad, bayt, lfs["sha256"] as String), TUR.findAll(ad).lastOrNull()?.value?.uppercase() ?: ad.substringAfterLast('/').substringBeforeLast('.'), t.uygunluk(bayt))
        }.sortedByDescending { it.dosya.bayt }
        // Q4_K_M boy ile doğruluğun en iyi dengesidir; sığmıyorsa sığanların en büyüğü.
        val ilk = l.firstOrNull { it.tur == "Q4_K_M" && it.uygunluk.iner } ?: l.filter { it.uygunluk.iner }.let { s -> s.firstOrNull { it.tur.startsWith("Q4") } ?: s.firstOrNull() } ?: l.lastOrNull()
        return listOfNotNull(ilk) + l.filter { it !== ilk && it.uygunluk != Uygunluk.SIGMAZ }
    }

    private fun adi(depo: String) = depo.substringAfter('/').replace(SON, "")

    private const val Q4_BAYT = 0.65
    private const val EN_AZ_AGIRLIK = 200_000_000L
    private val DEGISMIS = Regex("uncensored|abliterat|heretic|heresy", RegexOption.IGNORE_CASE)
    private val ALANLAR = listOf("gguf", "gated", "pipeline_tag")
    private val ISLER = setOf("translation", "text-generation", "image-text-to-text", "any-to-any", "text2text-generation")
    /** Adın sonundaki dosya türü ve sıkıştırma: aynı model başka başka adlarla görünmesin. */
    private val SON = Regex("([-_.](i1|FP8|I?Q\\d(_[A-Z0-9]+)*)|[-_.]?gguf)+$", RegexOption.IGNORE_CASE)
    private val TUR = Regex("(IQ|Q)\\d(_[A-Z0-9]+)*|BF16|F16|F32", RegexOption.IGNORE_CASE)
    /** Parçalı dosyalar, görüntü eki, ölçüm dosyası, başka modele eklenen dosya. */
    private val ATLA = Regex("-\\d{5}-of-\\d{5}|mmproj|imatrix|(^|[/_.-])(mtp|lora|adapter)[_.-]", RegexOption.IGNORE_CASE)
}
