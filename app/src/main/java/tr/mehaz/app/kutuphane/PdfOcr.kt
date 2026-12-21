package tr.mehaz.app.kutuphane

import android.content.Context
import android.os.SystemClock
import android.util.Log
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.kitap.BelgeMetni
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.core.pdf.OcrDuzeni
import tr.mehaz.app.core.pdf.PdfBelgesi
import tr.mehaz.app.core.pdf.PdfCozucu
import java.io.File

/**
 * PDF'te metni olmayan sayfaları ve okunamayan yazıyı OCR ile okur (Paket B, K75; BELGE_ISLEME "OCR").
 *
 * - Sayfa sayfa çalışır; her sayfanın sonucu önbelleğe yazılır (uygulamanın özel klasörü, dosyanın özetiyle). İş
 *   yarıda kalırsa (iptal, uygulama kapandı, telefon kapandı) aynı dosya yeniden seçilince okunmuş sayfalar atlanır.
 *   Kitap eklenince önbellek silinir.
 * - Taranmış sayfa: sayfanın tamamı okunur. Metin katmanı olan sayfaya dokunulmaz; sağlam metin iki kez yazılmaz.
 * - Okunamayan yazı (A2'nin "OCR bekliyor" dediği satır): yalnız o satırın bölgesi okunur. Motorun güveni düşükse
 *   satır olduğu gibi kalır (çöp metin yerine işaret).
 * - OCR dili kitabın ilk okunan sayfalarındaki yazıdan seçilir (yalnız Türkçe, yalnız Arapça ya da ikisi).
 * - Sonuç doğrulanmış sayılmaz: sayfa "OCR – kontrol edilmedi" işaretiyle yazılır.
 */
object PdfOcr {

    /** Yapılacak iş: tamamı okunacak sayfalar ve bölgesi okunacak satırlar (sayfa, satır sırası). */
    class Is(val sayfalar: List<Int>, val satirlar: List<Pair<Int, Int>>) {
        val bos get() = sayfalar.isEmpty() && satirlar.isEmpty()
        val toplam get() = sayfalar.size + satirlar.size
    }

    class Sonuc(
        val girdi: BelgeMetni.PdfGirdisi,
        /** OCR ile metni gelen sayfa sayısı. */
        val okunanSayfa: Int,
        /** OCR'ın okuyup metin bulamadığı sayfa (resim, boş sayfa). */
        val bosKalan: Int,
        /** Okunup yerine yazılan / güveni düşük diye işaretli bırakılan satır. */
        val okunanSatir: Int,
        val birakilanSatir: Int,
        /** OCR'lı sayfaların ortalama güveni (0–100). */
        val ortalamaGuven: Int,
        /** Önbellekten (önceki yarım işten) gelen iş sayısı. */
        val onbellekten: Int,
        val dil: String,
    )

    /** Tamamı OCR'lanacak sayfa: metin katmanında bundan az harf var. */
    private const val EN_AZ_HARF = 20
    /** Metin katmanında çözülemeyen yazının yer tutucusu (core:pdf Yazi.OKUNAMADI). */
    private const val OKUNAMADI = '\uFFFC'
    /** OCR'lı ama güven puanı olmayan sayfa (Nuqta): BelgeMetni bunu ocr=1, ocr_conf boş yazar. */
    const val GUVEN_YOK = -1
    /** Okunamayan satır ancak motor bu güvenin üstündeyse yerine yazılır. */
    private const val SATIR_GUVENI = 50
    /** Sayfa görüntüsü: 300 nokta/inç; uzun kenar en çok 4200 piksel. */
    private const val DPI = 300f
    private const val EN_UZUN_KENAR = 4200f

    fun isler(okunan: PdfMetni.Okunan): Is {
        val cozum = okunan.cozum ?: return Is(emptyList(), emptyList())
        val sayfalar = ArrayList<Int>()
        val satirlar = ArrayList<Pair<Int, Int>>()
        cozum.sayfalar.forEachIndexed { i, s ->
            val harf = s.satirlar.sumOf { st -> st.metin.count { it.isLetter() } }
            val okunamaz = s.satirlar.any { it.okunamazKutu != null }
            // Metni olmayan ya da yalnız okunamayan yazıdan oluşan sayfanın bütünü okunur; öbür sayfalarda yalnız
            // okunamayan satırların bölgesi.
            if (harf < EN_AZ_HARF) sayfalar += i
            else if (okunamaz) s.satirlar.forEachIndexed { j, st -> if (st.okunamazKutu != null) satirlar += i to j }
        }
        return Is(sayfalar, satirlar)
    }

    /**
     * İşi yapar. [ilerleme] (yapılan, toplam, kalan saniye tahmini) ile çağrılır. Motor açılamazsa null döner
     * (çağıran OCR'sız devam eder).
     */
    fun calistir(
        app: Context,
        dosya: File,
        sha: String,
        okunan: PdfMetni.Okunan,
        yapilacak: Is,
        iptalMi: () -> Boolean,
        parola: String? = null,
        ilerleme: (yapilan: Int, toplam: Int, kalanSaniye: Int?) -> Unit,
    ): Sonuc? {
        val cozum = okunan.cozum ?: return null
        eskiOnbellekleriSil(app, sha)
        val onbellek = onbellekKlasoru(app, sha).apply { mkdirs() }
        satirImzasiniDenetle(onbellek, cozum, yapilacak)
        val sayfalar = okunan.girdi.sayfalar.map { it.toMutableList() }.toMutableList()
        // Öğrenilmiş yazı tipi tablosuyla çözülen sayfalar zaten OCR türevidir (11.6): güvenleri korunur.
        val guvenler = Array(sayfalar.size) { okunan.girdi.ocrGuveni?.getOrNull(it) }
        var okunanSayfa = 0
        var bosKalan = 0
        var okunanSatir = 0
        var birakilan = 0
        var onbellekten = 0
        var yapilan = 0
        var olculenIs = 0
        var olculenSure = 0L
        val toplam = yapilacak.toplam

        fun bildir() {
            val kalan = if (olculenIs > 0) ((toplam - yapilan) * (olculenSure / olculenIs) / 1000).toInt() else null
            ilerleme(yapilan, toplam, kalan)
        }

        PdfBelgesi.ac(dosya, parola).use { belge ->
            var motor: OcrOkuyucu? = null
            var nuqta: tr.mehaz.app.nuqta.Nuqta? = null
            var nuqtaDenendi = false
            try {
                // 1) Okunamayan satırlar: karışık yazı olabilir, iki dille.
                if (yapilacak.satirlar.isNotEmpty()) {
                    motor = OcrOkuyucu.ac(app, OcrDuzeni.TURKCE_ARAPCA)?.also { calisan(it) } ?: return null
                    for ((i, j) in yapilacak.satirlar) {
                        if (iptalMi()) throw IptalEdildi()
                        val anahtar = "l${i}_$j"
                        var sonuc = onbellekOku(onbellek, anahtar)
                        if (sonuc != null) onbellekten++ else {
                            val bas = SystemClock.elapsedRealtime()
                            sonuc = satirOku(belge, motor, cozum.sayfalar[i], j, i)
                            // İptal tanımayı yarıda kestiyse yarım sonuç önbelleğe yazılmaz.
                            if (iptalMi()) throw IptalEdildi()
                            olculenSure += SystemClock.elapsedRealtime() - bas
                            olculenIs++
                            onbellekYaz(onbellek, anahtar, sonuc)
                        }
                        val metin = sonuc["m"] as? String ?: ""
                        val guven = (sonuc["g"] as? Number)?.toInt() ?: 0
                        if (guven >= SATIR_GUVENI && metin.any { it.isLetter() }) {
                            val eski = sayfalar[i][j]
                            val parcaMi = sonuc["p"] == true && eski.metin.count { it == OKUNAMADI } == 1
                            sayfalar[i][j] = eski.copy(metin = if (parcaMi) parcaYerlestir(eski.metin, metin) else metin)
                            guvenler[i] = guvenler[i].let { g -> if (g == GUVEN_YOK) g else minOf(g ?: 100, guven) }
                            okunanSatir++
                        } else {
                            birakilan++
                        }
                        yapilan++
                        bildir()
                    }
                }
                // 2) Taranmış sayfalar. Dil, ilk okunan sayfalardan seçilir (önbellekte kayıtlıysa o).
                if (yapilacak.sayfalar.isNotEmpty()) {
                    val dilDosyasi = File(onbellek, "dil.txt")
                    var dil = dilDosyasi.takeIf { it.isFile }?.readText()?.trim()?.takeIf { it in DILLER }
                    val ornekMetin = StringBuilder()
                    // Kitabın metinli sayfaları da ipucu verir.
                    val taranmis = yapilacak.sayfalar.toHashSet()
                    for (k in 0 until minOf(sayfalar.size, 200)) if (k !in taranmis) ornekMetin.append(okunan.sayfaMetni(k)).append('\n')
                    if (dil == null && ornekMetin.count { it.isLetter() } >= 500) dil = OcrDuzeni.dilSec(ornekMetin.toString())
                    var ornekSayisi = 0
                    for (i in yapilacak.sayfalar) {
                        if (iptalMi()) throw IptalEdildi()
                        val anahtar = "s$i"
                        var sonuc = onbellekOku(onbellek, anahtar)
                        if (sonuc != null) onbellekten++ else {
                            val istenen = dil ?: OcrDuzeni.TURKCE_ARAPCA
                            if (motor == null || motor.dil != istenen) {
                                calisan(null)
                                motor?.close()
                                motor = OcrOkuyucu.ac(app, istenen)?.also { calisan(it) } ?: return null
                            }
                            val bas = SystemClock.elapsedRealtime()
                            sonuc = sayfaOku(belge, motor, i)
                            // 3.0.0 (K76): Arapça sayfa, ayara göre Nuqta ile yeniden okunur (hassas okuma).
                            if (hassasGerekir(app, motor, sonuc)) {
                                if (nuqta == null && !nuqtaDenendi) {
                                    nuqtaDenendi = true
                                    nuqta = NuqtaMotoru.ac(app)
                                    calisanNuqta = nuqta
                                }
                                val nq = nuqta
                                if (nq != null) {
                                    val yeni = nuqtaOku(belge, nq, i, OcrAyarlari.boy(app).piksel, sonuc)
                                    if (iptalMi()) throw IptalEdildi()
                                    if (yeni != null) sonuc = yeni
                                }
                            }
                            if (iptalMi()) throw IptalEdildi()
                            olculenSure += SystemClock.elapsedRealtime() - bas
                            olculenIs++
                            onbellekYaz(onbellek, anahtar, sonuc)
                        }
                        @Suppress("UNCHECKED_CAST")
                        val satirlar = (sonuc["s"] as? List<Any?>).orEmpty().mapNotNull { o ->
                            val l = o as? List<*> ?: return@mapNotNull null
                            BelgeMetni.PdfSatiri(l.getOrNull(0) as? String ?: return@mapNotNull null, l.getOrNull(1) == true, l.getOrNull(2) == true)
                        }
                        val guven = (sonuc["g"] as? Number)?.toInt() ?: 0
                        val ocrHarf = satirlar.sumOf { s -> s.metin.count { it.isLetter() } }
                        val eskiHarf = sayfalar[i].sumOf { s -> s.metin.count { it.isLetter() } }
                        // OCR ancak metin katmanından belirgin fazlasını bulduysa sayfanın yerine geçer.
                        if (ocrHarf >= EN_AZ_HARF && ocrHarf > eskiHarf + EN_AZ_HARF) {
                            sayfalar[i] = satirlar.toMutableList()
                            // Nuqta güven puanı vermez: sayfa OCR'lı yazılır ama güveni gösterilmez (GUVEN_YOK).
                            guvenler[i] = if (sonuc["nq"] == true) GUVEN_YOK else guven
                            okunanSayfa++
                            if (dil == null && ornekSayisi < 3) ornekMetin.append(satirlar.joinToString("\n") { it.metin }).append('\n')
                        } else {
                            bosKalan++
                        }
                        // İlk üç sayfadan sonra dil sabitlenir (yalnız Türkçe ya da yalnız Arapça daha hızlı ve isabetli).
                        if (dil == null && ++ornekSayisi >= 3) {
                            dil = OcrDuzeni.dilSec(ornekMetin.toString())
                        }
                        if (dil != null && !dilDosyasi.isFile) dilDosyasi.writeText(dil)
                        yapilan++
                        bildir()
                    }
                }
            } catch (e: OutOfMemoryError) {
                Log.e(ETIKET, "OCR: bellek yetersiz", e)
                throw e
            } finally {
                calisan(null)
                motor?.close()
                calisanNuqta = null
                nuqta?.close()
            }
        }
        val ocrlu = guvenler.filterNotNull().filter { it >= 0 }
        val dil = File(onbellek, "dil.txt").takeIf { it.isFile }?.readText()?.trim() ?: OcrDuzeni.TURKCE_ARAPCA
        return Sonuc(
            girdi = okunan.girdi.copy(sayfalar = sayfalar, ocrGuveni = guvenler.toList()),
            okunanSayfa = okunanSayfa, bosKalan = bosKalan, okunanSatir = okunanSatir, birakilanSatir = birakilan,
            ortalamaGuven = if (ocrlu.isEmpty()) 0 else ocrlu.sum() / ocrlu.size,
            onbellekten = onbellekten, dil = dil,
        )
    }

    private val DILLER = setOf(OcrDuzeni.TURKCE, OcrDuzeni.ARAPCA, OcrDuzeni.TURKCE_ARAPCA)

    private fun olcek(genislik: Float, yukseklik: Float): Float {
        val o = DPI / 72f
        val uzun = maxOf(genislik, yukseklik) * o
        return if (uzun > EN_UZUN_KENAR) o * EN_UZUN_KENAR / uzun else o
    }

    private fun sayfaOku(belge: PdfBelgesi, motor: OcrOkuyucu, i: Int): Map<String, Any?> {
        val (g, y) = belge.boyut(i) ?: return mapOf("g" to 0, "s" to emptyList<Any>())
        val goruntu = belge.goruntu(i, olcek(g, y)) ?: return mapOf("g" to 0, "s" to emptyList<Any>())
        val d = OcrDuzeni.duzenle(motor.oku(goruntu))
        return mapOf("g" to d.guven, "s" to d.satirlar.map { listOf(it.metin, it.baslik, it.paragrafBasi) })
    }

    /** Parçanın OCR'ını satırdaki tek "okunamadı" işaretinin yerine yazar (3.0.0, 11.6). */
    internal fun parcaYerlestir(satir: String, ocr: String): String =
        satir.replace(OKUNAMADI.toString(), ocr.replace('\n', ' ').trim()).replace(Regex(" {2,}"), " ").trim()

    private fun satirOku(belge: PdfBelgesi, motor: OcrOkuyucu, sayfa: PdfCozucu.CozulmusSayfa, j: Int, i: Int): Map<String, Any?> {
        val st = sayfa.satirlar[j]
        // 3.0.0 (11.6): okunamayan yer tek parçaysa yalnız o parça okunur ("p": parça), satırın geri kalanı korunur.
        val parca = st.okunamazParca
        val k = parca ?: st.okunamazKutu ?: return mapOf("g" to 0, "m" to "")
        val o = olcek(sayfa.genislik, sayfa.yukseklik)
        val pay = (k.ust - k.alt) * 0.35f
        // Parçada yan pay dar tutulur: komşu kelimenin harfleri okunmasın.
        val yanPay = if (parca != null) (k.ust - k.alt) * 0.12f else pay
        val kirp = intArrayOf(
            ((k.sol - yanPay) * o).toInt(),
            ((sayfa.yukseklik - k.ust - pay) * o).toInt(),
            ((k.sag - k.sol + 2 * yanPay) * o).toInt() + 1,
            ((k.ust - k.alt + 2 * pay) * o).toInt() + 1,
        )
        val goruntu = belge.goruntu(i, o, kirp) ?: return mapOf("g" to 0, "m" to "")
        val satirlar = motor.oku(goruntu, tekSatir = true)
        val metin = OcrDuzeni.temizle(satirlar.joinToString(" ") { it.metin })
        val guven = if (satirlar.isEmpty()) 0 else satirlar.map { it.guven }.average().toInt()
        return mapOf("g" to guven, "m" to metin, "p" to (parca != null))
    }

    // ------------------------------------------------------------ önbellek

    /** Önbellek dosya özetine ve metin sürümüne bağlıdır: satır kurucu değişince eski satır sıraları kullanılmaz. */
    /** Şu an tanıma yapan motor; iptal edilince [durdur] onu sayfanın ortasında keser. */
    private var calisanMotor: OcrOkuyucu? = null
    private val motorKilidi = Any()

    private fun calisan(m: OcrOkuyucu?) = synchronized(motorKilidi) { calisanMotor = m }

    /** İçe aktarma iptal edildi: süren tanıma beklenmeden kesilir (sayfa başına onlarca saniye sürebilir). */
    fun durdur() = synchronized(motorKilidi) {
        calisanMotor?.durdur()
        calisanNuqta?.durdur()
    }

    @Volatile private var calisanNuqta: tr.mehaz.app.nuqta.Nuqta? = null

    /** Waraqa'nın bu güvenin altında okuduğu Arapça sayfa "emin olunmayan" sayılır. */
    private const val SUPHELI_GUVEN = 85

    /**
     * Sayfa Nuqta ile yeniden okunsun mu: yalnız Arapça okuyan motor (Waraqa) çalıştıysa, sayfanın bütün satırları
     * Arapça ise (Nuqta Türkçe okumaz) ve ayar izin veriyorsa.
     */
    private fun hassasGerekir(app: Context, motor: OcrOkuyucu, sonuc: Map<String, Any?>): Boolean {
        if (motor.motorAdi == "tesseract") return false
        val kip = OcrAyarlari.hassasKip(app)
        if (kip == OcrAyarlari.HassasKip.KAPALI || NuqtaMotoru.kurulu(app) == null) return false
        @Suppress("UNCHECKED_CAST")
        val satirlar = (sonuc["s"] as? List<Any?>).orEmpty().mapNotNull { (it as? List<*>)?.getOrNull(0) as? String }
        if (satirlar.any { tr.mehaz.app.core.pdf.waraqa.KarmaKarar.latinSatirMi(it) }) return false
        val harf = satirlar.sumOf { s -> s.count { it.isLetter() } }
        val guven = (sonuc["g"] as? Number)?.toInt() ?: 0
        return kip == OcrAyarlari.HassasKip.HEPSI || guven < SUPHELI_GUVEN || harf < EN_AZ_HARF
    }

    /**
     * Sayfayı Nuqta ile okur. Döngüye giren ya da boş dönen okuma alınmaz (Waraqa'nınki kalır). Nuqta güven puanı
     * vermez: "nq" işaretli sayfanın güveni gösterilmez (Waraqa'nın puanı Nuqta'nın metnine ait değildir).
     */
    private fun nuqtaOku(belge: PdfBelgesi, nq: tr.mehaz.app.nuqta.Nuqta, i: Int, piksel: Int, waraqa: Map<String, Any?>): Map<String, Any?>? {
        val (g, y) = belge.boyut(i) ?: return null
        val goruntu = belge.goruntu(i, olcek(g, y)) ?: return null
        val r = try {
            nq.oku(goruntu, piksel)
        } catch (e: Exception) {
            Log.w(ETIKET, "Nuqta sayfa ${i + 1} okunamadı", e)
            return null
        }
        if (r.dongu || r.metin.count { it.isLetter() } < EN_AZ_HARF) return null
        val satirlar = r.metin.split('\n').map { OcrDuzeni.temizle(it) }.filter { s -> s.any { it.isLetter() } }
        return mapOf(
            "g" to waraqa["g"],
            "s" to satirlar.mapIndexed { k, s -> listOf(s, false, k == 0) },
            "nq" to true,
        )
    }

    /**
     * Satır önbelleği ("l{sayfa}_{satır}") satır sırasına bağlıdır. İki çalışma arasında satırlar değiştiyse (ör. yazı
     * tipi öğrenme bir kez yapılamadı, sonra yapıldı) eski satır sonuçları yanlış satıra düşmesin diye silinir
     * (denetçi, 11.6). Sayfa sonuçları ("s{sayfa}") görüntüden okunduğu için kalır.
     */
    private fun satirImzasiniDenetle(onbellek: File, cozum: PdfCozucu.Sonuc, yapilacak: Is) {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        for ((i, j) in yapilacak.satirlar) md.update("$i:$j:${cozum.sayfalar[i].satirlar[j].metin}\n".toByteArray())
        val imza = md.digest().joinToString("") { "%02x".format(it) }
        val dosya = File(onbellek, "satir-imzasi.txt")
        val eski = dosya.takeIf { it.isFile }?.readText()?.trim()
        if (eski != imza) {
            onbellek.listFiles()?.filter { it.name.startsWith("l") }?.forEach { it.delete() }
            dosya.writeText(imza)
        }
    }

    fun onbellekKlasoru(app: Context, sha: String) =
        // Klasör metin sürümünü taşır (3.0.0: v4, Waraqa); 2.6.0'ın Tesseract ile okuduğu bozuk Arapça önbellekten gelmesin.
        File(app.filesDir, "ocr-onbellek/${sha.take(32)}-v${tr.mehaz.app.core.database.kitap.BelgeMetni.PDF_METIN_SURUMU}")

    /** Kitap eklenince (ya da iş tamamen bırakılınca) önbellek silinir. */
    fun onbellegiSil(app: Context, sha: String) {
        onbellekKlasoru(app, sha).deleteRecursively()
        eskiOnbellekleriSil(app, sha)
    }

    /** Aynı dosyanın eski sürümlü önbelleği (2.6.0'dan kalan) yer kaplamasın. */
    fun eskiOnbellekleriSil(app: Context, sha: String) {
        val guncel = onbellekKlasoru(app, sha).name
        File(app.filesDir, "ocr-onbellek").listFiles { f -> f.name.startsWith(sha.take(32) + "-") && f.name != guncel }
            ?.forEach { it.deleteRecursively() }
    }

    /** Önbellekte okunmuş iş var mı (İçe aktarma ekranı "kaldığı yerden" der). */
    fun onbellekSayisi(app: Context, sha: String): Int =
        onbellekKlasoru(app, sha).listFiles { f -> f.name.endsWith(".json") }?.size ?: 0

    private fun onbellekOku(klasor: File, anahtar: String): Map<String, Any?>? {
        val f = File(klasor, "$anahtar.json")
        if (!f.isFile) return null
        @Suppress("UNCHECKED_CAST")
        return runCatching { MiniJson.oku(f.readText()) as? Map<String, Any?> }.getOrNull()
    }

    private fun onbellekYaz(klasor: File, anahtar: String, deger: Map<String, Any?>) {
        val gecici = File(klasor, "$anahtar.tmp")
        gecici.writeText(MiniJson.yaz(deger))
        gecici.renameTo(File(klasor, "$anahtar.json"))
    }

    private const val ETIKET = "MehazPdfOcr"
}
