package tr.mehaz.app.core.database.kitap

import java.text.Normalizer
import java.util.Locale

/**
 * Eklenen belgenin künye ve ilim dalı tahmini (2.4.0, K73; BELGE_ISLEME.md "Tasnif" sırası).
 *
 * Yapay zekâ yok, ağ yok, uydurma yok: yalnız dosya adı, Markdown'daki ilk başlık, içindekiler başlıkları
 * ve küçük bir yerel sözlük (anahtar kelimeler ve tanınmış müellifler) kullanılır.
 * - Eser adı: Markdown'da ilk # başlık; yoksa dosya adı (uzantısız, alt çizgiler boşluk).
 * - Müellif: dosya adı "A - B" biçimindeyse ve bir taraf sözlükteki bir müellifse o taraf; değilse boş.
 * - İlim dalı: puanlanır; en yüksek ana dal en az [ESIK] puan alır ve ikinciden açıkça öndeyse
 *   kendiliğinden seçilir ("otomatik" işaretiyle, kullanıcı değiştirebilir). Zayıfsa yalnız öneri döner, dal boş kalır.
 */
object KunyeTahmini {

    data class Kunye(
        val baslik: String,
        val muellif: String?,
        /** Kendiliğinden seçilen dal (cat-NN veya cat-NN-MM) ya da null. */
        val dal: String?,
        /** Dal seçilmediyse en güçlü aday (yalnız gösterim için) ya da null. */
        val dalOnerisi: String?,
        /** Kısa gerekçe (ör. "başlıkta “tefsir”"). */
        val gerekce: String?,
    )

    const val ESIK = 3
    private const val BASLIK_PUANI = 3
    private const val MUELLIF_PUANI = 3
    private const val ICINDEKILER_PUANI = 1
    private const val ICINDEKILER_EN_COK = 2

    /**
     * Anahtar kelime: katlanmış biçimde (bkz. [katla]); [tam] ise kelimenin tamamı eşleşmeli (önek yetmez).
     * [agirlik] başlıktaki puanıdır; genel kelimeler ("kuran", "tarih") daha az alır. Çok kelimeli anahtar her ek kelime için +1.
     */
    private data class Anahtar(val kelimeler: List<String>, val dal: String, val tam: Boolean, val agirlik: Int)

    private fun a(metin: String, dal: String, tam: Boolean = false, agirlik: Int = BASLIK_PUANI): Anahtar {
        val k = katla(metin).split(' ').filter { it.isNotEmpty() }
        return Anahtar(k, dal, tam, agirlik + (k.size - 1).coerceAtLeast(0))
    }

    private val ANAHTARLAR: List<Anahtar> by lazy {
        listOf(
            // Kur'an
            a("kuran", "cat-01", agirlik = 1), a("mushaf", "cat-01-01"), a("meal", "cat-01-02"), a("mealli", "cat-01-02"),
            a("kuran ilimleri", "cat-01-03"), a("ulumul kuran", "cat-01-03"), a("ulum al kuran", "cat-01-03"), a("itkan", "cat-01-03"),
            a("kiraat", "cat-01-04"), a("tecvid", "cat-01-04"), a("tecvit", "cat-01-04"),
            a("قران", "cat-01", agirlik = 1), a("مصحف", "cat-01-01"), a("تجويد", "cat-01-04"), a("قراءات", "cat-01-04"), a("علوم القران", "cat-01-03"),
            // Tefsir
            a("tefsir", "cat-02"), a("tefsiri", "cat-02"), a("tafsir", "cat-02"), a("tefsir usulu", "cat-02-05"), a("usulu tefsir", "cat-02-05"),
            a("تفسير", "cat-02"), a("اصول التفسير", "cat-02-05"),
            // Hadis
            a("hadis", "cat-03"), a("hadisler", "cat-03"), a("sahih", "cat-03", agirlik = 2), a("sunen", "cat-03"), a("musned", "cat-03"),
            a("muvatta", "cat-03"), a("riyazus salihin", "cat-03-04"), a("riyazu s salihin", "cat-03-04"), a("kirk hadis", "cat-03-04"),
            a("hadis usulu", "cat-03-05"), a("usulu hadis", "cat-03-05"), a("mustalah", "cat-03-05"),
            a("kutubu sitte", "cat-03-01"), a("kutub i sitte", "cat-03-01"),
            a("حديث", "cat-03"), a("احاديث", "cat-03"), a("صحيح", "cat-03", agirlik = 2), a("سنن", "cat-03"), a("مسند", "cat-03"), a("موطا", "cat-03"),
            a("مصطلح الحديث", "cat-03-05"), a("رياض الصالحين", "cat-03-04"), a("اربعين", "cat-03-04"),
            // Fıkıh
            a("fikih", "cat-04"), a("fikhi", "cat-04"), a("ilmihal", "cat-04-07"), a("fetva", "cat-04-06"), a("fetava", "cat-04-06"),
            a("hanefi", "cat-04-01"), a("hidaye", "cat-04-01"), a("multeka", "cat-04-01"), a("kuduri", "cat-04-01"),
            a("durrul muhtar", "cat-04-01"), a("reddul muhtar", "cat-04-01"), a("safii", "cat-04-02"), a("maliki", "cat-04-03"), a("hanbeli", "cat-04-04"),
            a("mukayeseli", "cat-04-05"), a("fikih usulu", "cat-04-08"), a("usulu fikih", "cat-04-08"), a("usul i fikih", "cat-04-08"), a("usulul fikh", "cat-04-08"),
            a("namaz", "cat-04-07", agirlik = 2), a("oruc", "cat-04-07", agirlik = 2), a("zekat", "cat-04-07", agirlik = 2), a("abdest", "cat-04-07", agirlik = 2),
            a("فقه", "cat-04"), a("فتاوى", "cat-04-06"), a("فتاوي", "cat-04-06"), a("حنفي", "cat-04-01"), a("هداية", "cat-04-01"), a("شافعي", "cat-04-02"),
            a("مالكي", "cat-04-03"), a("حنبلي", "cat-04-04"), a("اصول الفقه", "cat-04-08"),
            // Akaid
            a("akaid", "cat-05"), a("akait", "cat-05"), a("akide", "cat-05"), a("akidesi", "cat-05"), a("iman esaslari", "cat-05"),
            a("maturidi", "cat-05-01"), a("esari", "cat-05-02"), a("esarilik", "cat-05-02"), a("selefi", "cat-05-03"), a("selefilik", "cat-05-03"),
            a("kelam", "cat-05-04"), a("firkalar", "cat-05-05"), a("mezhepler tarihi", "cat-05-05"), a("milel", "cat-05-05"),
            a("عقيدة", "cat-05"), a("عقائد", "cat-05"), a("توحيد", "cat-05"), a("ماتريدي", "cat-05-01"), a("اشعري", "cat-05-02"), a("علم الكلام", "cat-05-04"),
            a("فرق", "cat-05-05", tam = true), a("ملل", "cat-05-05"),
            // Siyer
            a("siyer", "cat-06"), a("siret", "cat-06"), a("siyeri", "cat-06"), a("semail", "cat-06-02"), a("delail", "cat-06-03"),
            a("peygamberler tarihi", "cat-06-04"), a("kisasul enbiya", "cat-06-04"), a("kisas i enbiya", "cat-06-04"),
            a("سيرة", "cat-06"), a("شمائل", "cat-06-02"), a("دلائل النبوة", "cat-06-03"), a("قصص الانبياء", "cat-06-04"),
            // Tarih
            a("tarih", "cat-07", agirlik = 2), a("tarihi", "cat-07", agirlik = 2), a("asri saadet", "cat-07-01"), a("asr i saadet", "cat-07-01"), a("osmanli", "cat-07-03", tam = true), a("osmanlilar", "cat-07-03"),
            a("medeniyet", "cat-07-04", agirlik = 2), a("medeniyeti", "cat-07-04", agirlik = 2),
            a("تاريخ", "cat-07", agirlik = 2),
            // Tasavvuf
            a("tasavvuf", "cat-08"), a("mesnevi", "cat-08-01"), a("mektubat", "cat-08-01"), a("ihya", "cat-08-02"), a("ahlak", "cat-08-02", agirlik = 2),
            a("adab", "cat-08-03", agirlik = 2), a("evrad", "cat-08-04"), a("ezkar", "cat-08-04"), a("zikir", "cat-08-04"), a("menakib", "cat-08-05"), a("menkibe", "cat-08-05"),
            a("تصوف", "cat-08"), a("اخلاق", "cat-08-02", agirlik = 2), a("اداب", "cat-08-03"), a("اذكار", "cat-08-04"), a("اوراد", "cat-08-04"), a("مناقب", "cat-08-05"),
            // Arapça
            a("arapca", "cat-09"), a("sarf", "cat-09-01", tam = true), a("nahiv", "cat-09-02"), a("nahv", "cat-09-02", tam = true),
            a("belagat", "cat-09-03"), a("mantik", "cat-09-04"), a("emsile", "cat-09-01"), a("bina", "cat-09-01", tam = true), a("avamil", "cat-09-02"),
            a("صرف", "cat-09-01", tam = true), a("نحو", "cat-09-02", tam = true), a("بلاغة", "cat-09-03"), a("منطق", "cat-09-04"),
            // Sözlük
            a("sozluk", "cat-10"), a("sozlugu", "cat-10"), a("lugat", "cat-10"), a("lugati", "cat-10"), a("kamus", "cat-10-01"),
            a("osmanlica", "cat-10-02"), a("istilah", "cat-10-03"), a("istilahlar", "cat-10-03"), a("ansiklopedi", "cat-10-04"), a("ansiklopedisi", "cat-10-04"),
            a("معجم", "cat-10"), a("قاموس", "cat-10-01"), a("لسان العرب", "cat-10-01"), a("مصطلحات", "cat-10-03"),
            // Biyografi
            a("biyografi", "cat-11"), a("tezkire", "cat-11-02"), a("tabakat", "cat-11-04"), a("sahabe", "cat-11-01"), a("sahabiler", "cat-11-01"),
            a("ricali", "cat-11-03"), a("rical", "cat-11-03"),
            a("طبقات", "cat-11-04"), a("تراجم", "cat-11"), a("رجال", "cat-11-03"), a("صحابة", "cat-11-01"),
            // Diğer
            a("felsefe", "cat-12-01"), a("felsefesi", "cat-12-01"), a("dinler tarihi", "cat-12-02"), a("vaaz", "cat-12-03"), a("hutbe", "cat-12-03"),
            a("hutbeler", "cat-12-03"), a("dua", "cat-12-04", tam = true), a("dualar", "cat-12-04"), a("tez", "cat-12-05", tam = true), a("makale", "cat-12-05"),
            a("makaleler", "cat-12-05"),
            a("فلسفة", "cat-12-01"), a("خطب", "cat-12-03"), a("دعاء", "cat-12-04"), a("ادعية", "cat-12-04"),
        )
    }

    /** Tanınmış müellif → ilim dalı (yalnız eseri çoğunlukla tek dalda olanlar; çok dallı müellifler yok). */
    private val MUELLIFLER: List<Anahtar> by lazy {
        listOf(
            a("ibn kesir", "cat-02"), a("ibni kesir", "cat-02"), a("elmalili", "cat-02"), a("hamdi yazir", "cat-02"), a("kurtubi", "cat-02"),
            a("zemahseri", "cat-02"), a("beyzavi", "cat-02"), a("fahreddin razi", "cat-02"), a("fahrettin razi", "cat-02"), a("alusi", "cat-02"),
            a("ebussuud", "cat-02"), a("seyyid kutub", "cat-02"), a("mevdudi", "cat-02"),
            a("buhari", "cat-03-01", tam = true), a("tirmizi", "cat-03-01", tam = true), a("ebu davud", "cat-03-01"), a("nesai", "cat-03-01", tam = true),
            a("ibn mace", "cat-03-01"), a("ibni mace", "cat-03-01"), a("nevevi", "cat-03"), a("askalani", "cat-03-03"), a("ibn hacer", "cat-03-03"),
            a("serahsi", "cat-04-01"), a("kasani", "cat-04-01"), a("merginani", "cat-04-01"), a("ibn abidin", "cat-04-01"), a("ibni abidin", "cat-04-01"),
            a("mevsili", "cat-04-01"), a("halebi", "cat-04-01", tam = true),
            a("nesefi", "cat-05"), a("teftazani", "cat-05-04"), a("pezdevi", "cat-05"),
            a("imam gazali", "cat-08"), a("gazali", "cat-08", tam = true), a("mevlana", "cat-08"), a("imam rabbani", "cat-08-01"), a("ibn arabi", "cat-08"),
            a("ibnul arabi", "cat-08"), a("kuseyri", "cat-08"), a("hucviri", "cat-08"), a("abdulkadir geylani", "cat-08"),
            a("ibn hisam", "cat-06"), a("ibni hisam", "cat-06"), a("ibn ishak", "cat-06"), a("kadi iyaz", "cat-06-02"),
            a("ibn haldun", "cat-07"), a("ibni haldun", "cat-07"),
            a("البخاري", "cat-03-01"), a("الترمذي", "cat-03-01"), a("النسائي", "cat-03-01"), a("ابن ماجه", "cat-03-01"), a("ابو داود", "cat-03-01"),
            a("النووي", "cat-03"), a("ابن حجر", "cat-03-03"), a("ابن كثير", "cat-02"), a("القرطبي", "cat-02"), a("الزمخشري", "cat-02"),
            a("البيضاوي", "cat-02"), a("الالوسي", "cat-02"), a("السرخسي", "cat-04-01"), a("الكاساني", "cat-04-01"), a("ابن عابدين", "cat-04-01"),
            a("الغزالي", "cat-08"), a("القشيري", "cat-08"), a("ابن هشام", "cat-06"), a("ابن خلدون", "cat-07"), a("النسفي", "cat-05"), a("التفتازاني", "cat-05-04"),
        )
    }

    // ---------------------------------------------------------------- katlama

    private val TR = Locale.forLanguageTag("tr")
    private val BIRLESIK_IZ = Regex("\\p{Mn}+")
    private val ARAPCA_HAREKE = Regex("[\\u064B-\\u065F\\u0670\\u0640\\u06D6-\\u06ED]")
    private val KESME = Regex("[’'‘`ʼʿʾ]")
    private val HARF_DISI = Regex("[^\\p{L}\\p{Nd}]+")

    /**
     * Karşılaştırma biçimi: Türkçe küçük harf, şapka ve noktalar atılır (â→a, ı→i, ş→s…), kesme atılır,
     * Arapçada hareke ve uzatma atılır, elif/ye/te-merbuta biçimleri birleşir, kelime başındaki "ال" atılır.
     */
    fun katla(s: String): String {
        var t = s.lowercase(TR).replace('ı', 'i')
        t = KESME.replace(t, "")
        t = ARAPCA_HAREKE.replace(t, "")
        t = Normalizer.normalize(t, Normalizer.Form.NFD)
        t = BIRLESIK_IZ.replace(t, "")
        t = t.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
            .replace('ؤ', 'و').replace('ئ', 'ي')
        t = HARF_DISI.replace(t, " ").trim()
        return t.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { k ->
            // Arapça belirlilik takısı: "الفقه" → "فقه", "والحديث" → "حديث".
            when {
                k.length > 4 && (k.startsWith("وال") || k.startsWith("بال") || k.startsWith("فال")) -> k.substring(3)
                k.length > 3 && k.startsWith("ال") -> k.substring(2)
                k.length > 3 && k.startsWith("لل") -> k.substring(2)
                else -> k
            }
        }
    }

    // ---------------------------------------------------------------- eşleştirme

    private fun eslesir(kelimeler: List<String>, ak: Anahtar): Boolean {
        val n = ak.kelimeler.size
        if (n == 0 || kelimeler.size < n) return false
        for (i in 0..kelimeler.size - n) {
            var tamam = true
            for (j in 0 until n) {
                val k = kelimeler[i + j]
                val h = ak.kelimeler[j]
                val uyar = if (ak.tam || j < n - 1) k == h else k.startsWith(h)
                if (!uyar) { tamam = false; break }
            }
            if (tamam) return true
        }
        return false
    }

    private fun eslesenler(metin: String, liste: List<Anahtar>): List<Anahtar> {
        val kelimeler = katla(metin).split(' ').filter { it.isNotEmpty() }
        if (kelimeler.isEmpty()) return emptyList()
        val bulunan = liste.filter { eslesir(kelimeler, it) }
        // Çok kelimeli eşleşme, içindeki tek kelimelik genel eşleşmeyi (aynı ana dalda) gölgeler.
        return bulunan.filterNot { tek ->
            tek.kelimeler.size == 1 && bulunan.any { cok -> cok.kelimeler.size > 1 && cok.kelimeler.contains(tek.kelimeler[0]) && cok.dal.take(6) == tek.dal.take(6) }
        }
    }

    // ---------------------------------------------------------------- dosya adı

    private val UZANTI = Regex("\\.(txt|md|markdown|pdf|text)$", RegexOption.IGNORE_CASE)
    private val KOPYA_EKI = Regex("\\s*[(\\[]\\s*\\d{1,3}\\s*[)\\]]\\s*$")
    private val AYRAC = Regex("\\s+[-–—]\\s+")

    /** Dosya adından eser adı: uzantı, "(1)" gibi kopya eki atılır; alt çizgi ve fazla boşluk tek boşluk olur. */
    fun dosyaAdindanBaslik(dosyaAdi: String): String {
        var t = UZANTI.replace(dosyaAdi.substringAfterLast('/').trim(), "")
        t = t.replace('_', ' ')
        t = KOPYA_EKI.replace(t, "")
        t = t.replace(Regex("\\s+"), " ").trim()
        return t.ifEmpty { "Adsız belge" }
    }

    /** Cilt, ders notu, baskı gibi kelimeler ya da rakam içeren taraf müellif sayılmaz ("Kur'an Tefsiri - Cilt 1"). */
    private val MUELLIF_OLMAYAN = setOf(
        "cilt", "c", "vol", "volume", "cuz", "kisim", "bolum", "ders", "dersleri", "not", "notlar", "notlari", "notu",
        "baski", "tercume", "tercumesi", "serh", "serhi", "ozet", "ozeti", "kitap", "kitabi", "risale", "makale", "tez", "sunum",
        "ve", "ile", "icin", "uzerine", "hakkinda", "giris", "mukaddime", "sorular", "cevaplar", "metin", "metni", "tam", "yeni",
    )

    private fun kisiAdiOlabilir(taraf: String): Boolean {
        if (taraf.any { it.isDigit() }) return false
        val k = katla(taraf).split(' ').filter { it.isNotEmpty() }
        return k.size in 2..4 && k.none { it in MUELLIF_OLMAYAN } && taraf.split(Regex("\\s+")).all { w ->
            // Her kelime büyük harfle başlar; "el-", "bin", "ibn" gibi ekler küçük olabilir.
            val c = w.firstOrNull() ?: return@all true
            !c.isLetter() || c.isUpperCase() || w.contains('-') || katla(w) in setOf("bin", "ibn", "b", "bnt", "binti")
        }
    }

    // ---------------------------------------------------------------- tahmin

    /**
     * @param dosyaAdi seçilen dosyanın adı
     * @param ilkBaslik Markdown'daki ilk # başlık (varsa)
     * @param basliklar içindekiler başlıkları (ilk 40'ı kullanılır)
     */
    fun tahmin(dosyaAdi: String, ilkBaslik: String?, basliklar: List<String>): Kunye {
        val adBasligi = dosyaAdindanBaslik(dosyaAdi)
        var baslik = ilkBaslik?.trim()?.takeIf { it.length in 2..KitapBilgisi.EN_UZUN_AD } ?: adBasligi
        var muellif: String? = null

        // "Eser - Müellif" ya da "Müellif - Eser": sözlükteki müellif tarafı müellif olur.
        val taraflar = AYRAC.split(adBasligi).map { it.trim() }.filter { it.isNotEmpty() }
        if (taraflar.size == 2) {
            val m0 = eslesenler(taraflar[0], MUELLIFLER).isNotEmpty() && katla(taraflar[0]).split(' ').size <= 5
            val m1 = eslesenler(taraflar[1], MUELLIFLER).isNotEmpty() && katla(taraflar[1]).split(' ').size <= 5
            // Sözlükte yoksa: bir tarafta konu kelimesi (tefsir, ilmihal…) var, öbürü 2–4 kelimelik ve konu kelimesi
            // içermiyorsa öbürü müellif sayılır ("Ömer Nasuhi Bilmen - Büyük İslam İlmihali"). Kullanıcı değiştirebilir.
            val k0 = eslesenler(taraflar[0], ANAHTARLAR).isNotEmpty()
            val k1 = eslesenler(taraflar[1], ANAHTARLAR).isNotEmpty()
            val muellifTarafi: Int? = when {
                m0 != m1 -> if (m0) 0 else 1
                !m0 && k0 != k1 -> (if (k0) 1 else 0).takeIf { kisiAdiOlabilir(taraflar[it]) }
                else -> null
            }
            if (muellifTarafi != null) {
                muellif = taraflar[muellifTarafi]
                if (ilkBaslik.isNullOrBlank()) baslik = taraflar[1 - muellifTarafi]
            }
        }
        baslik = baslik.take(KitapBilgisi.EN_UZUN_AD)
        muellif = muellif?.take(KitapBilgisi.EN_UZUN_MUELLIF)

        // puan: ana dal (cat-NN) → toplam; altPuan: alt dal → en güçlü işaret. Bir kaynakta (başlık, müellif,
        // içindekiler satırı) aynı ana dala uyan birden çok kelime tek sayılır (en ağırı): "Hadis Tarihi"nde
        // "tarih" ve "tarihi" Tarih'e iki kez puan vermez.
        val puan = HashMap<String, Int>()
        val altPuan = HashMap<String, Int>()
        val neden = HashMap<String, String>()
        fun kaynak(eslesen: List<Anahtar>, agirlik: (Anahtar) -> Int, gerekce: (Anahtar) -> String) {
            for ((ana, grup) in eslesen.groupBy { it.dal.take(6) }) {
                val enAgir = grup.maxBy { agirlik(it) }
                puan[ana] = (puan[ana] ?: 0) + agirlik(enAgir)
                neden.putIfAbsent(ana, gerekce(enAgir))
                for (ak in grup) if (ak.dal.length == 9) altPuan[ak.dal] = (altPuan[ak.dal] ?: 0) + agirlik(ak)
            }
        }
        val baslikMetni = listOfNotNull(baslik, adBasligi.takeIf { it != baslik }).joinToString(" ")
        kaynak(eslesenler(baslikMetni, ANAHTARLAR), { it.agirlik }) { "başlıkta “${it.kelimeler.joinToString(" ")}”" }
        kaynak(eslesenler("$baslikMetni ${muellif.orEmpty()}", MUELLIFLER), { MUELLIF_PUANI }) { "müellif" }
        val icPuan = HashMap<String, Int>()
        for (b in basliklar.take(40)) {
            val uygun = eslesenler(b, ANAHTARLAR).filter { (icPuan[it.dal.take(6)] ?: 0) < ICINDEKILER_EN_COK }
            uygun.map { it.dal.take(6) }.toSet().forEach { icPuan[it] = (icPuan[it] ?: 0) + ICINDEKILER_PUANI }
            kaynak(uygun, { ICINDEKILER_PUANI }) { "içindekilerde “${it.kelimeler.joinToString(" ")}”" }
        }
        if (puan.isEmpty()) return Kunye(baslik, muellif, null, null, null)

        val sirali = puan.entries.sortedByDescending { it.value }
        val ilk = sirali[0]
        val ikinci = sirali.getOrNull(1)?.value ?: 0
        // Alt dal: o ana dalın içinde en çok puanı alan alt dal (en az eşik); yoksa ana dal.
        val altDal = altPuan.entries.filter { it.key.startsWith(ilk.key) }.maxByOrNull { it.value }
        val secilen = if (altDal != null && altDal.value >= ESIK) altDal.key else ilk.key
        val guclu = ilk.value >= ESIK && ilk.value > ikinci
        return if (guclu) {
            Kunye(baslik, muellif, secilen, null, neden[ilk.key])
        } else {
            Kunye(baslik, muellif, null, secilen, neden[ilk.key])
        }
    }
}
