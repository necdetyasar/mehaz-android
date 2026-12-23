package tr.mehaz.app.mim

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.anlam.Parcalayici
import tr.mehaz.app.motor.DilModeli.Rol

/** Mim'in model yerleri (3.1.0, K81; 3.4.0 K90: dinleme ve ses). Her yere, o işi yapan herhangi bir model takılabilir. */
enum class ModelRolu(val anahtar: String, val ad: String, val aciklama: String) {
    ANLAM("anlam", "Anlam", "Sorunun anlamca yakın olduğu yerleri bulur"),
    DIL("dil", "Dil", "Mim'de seninle konuşur, okuyucuda mana verir, soruyu Arapçaya çevirir"),
    DINLEME("dinleme", "Dinleme", "Konuşmanı yazıya çevirir"),
    ARAPCA_DINLEME("dinleme_ar", "Ders dinleme", "Derslerde söylediğini yazıya çevirir"),
    EZBER("ezber", "Ezber dinleme", "Ezberini dinler, atladığın kelimeyi gösterir"),
    SES("ses", "Ses", "Yazıyı sesli okur"),
    ;

    /** GGUF değil, sherpa-onnx motoruyla çalışan, birkaç dosyalı modeller. */
    val sesli: Boolean get() = this == DINLEME || this == ARAPCA_DINLEME || this == EZBER || this == SES

    companion object {
        fun of(a: Any?): ModelRolu? = entries.firstOrNull { it.anahtar == a }
    }
}

/**
 * Modele özgü ayarlar. Kodda model adı geçmez: hazır tarifler `assets/mim/tarifler.json`'dadır, listede olmayan model
 * genel ayarla çalışır, kullanıcı da kendi tarif dosyasını ekleyebilir.
 */
data class ModelTarifi(
    /** Sorunun ve kitap parçasının modele verilişi; `{metin}` ve `{baslik}` yer tutucudur. */
    val soru: String = "{metin}",
    val belge: String = "{baslik}: {metin}",
    /** Başlık yoksa `{baslik}` yerine geçen; null ise başlık ve ardındaki ": " hiç yazılmaz. */
    val basliksiz: String? = null,
    val havuz: Havuz = Havuz.OTO,
    /** Bir parçadaki en çok belirteç (Anlam). */
    val enCok: Int = 512,
    /** Konuşma penceresi (Dil). */
    val baglam: Int = 4096,
    /** Arapçaya çeviri için sistem metni; null ise [MimIstemleri.CEVIRI]. */
    val ceviri: String? = null,
) {
    enum class Havuz(val anahtar: String, val kod: Int) { OTO("oto", -1), ORTALAMA("ortalama", 1), CLS("cls", 2), SON("son", 3) }

    fun soruMetni(s: String): String = soru.replace("{metin}", Parcalayici.modelMetni(s).trim())

    fun belgeMetni(baslik: String?, metin: String): String {
        val kalip = if (baslik == null && basliksiz == null) belge.replace("{baslik}: ", "").replace("{baslik}", "") else belge.replace("{baslik}", baslik ?: basliksiz!!)
        return kalip.replace("{metin}", metin)
    }

    fun harita(): Map<String, Any?> = linkedMapOf(
        "soru" to soru, "belge" to belge, "basliksiz" to basliksiz, "havuz" to havuz.anahtar, "enCok" to enCok, "baglam" to baglam, "ceviri" to ceviri,
    )

    companion object {
        /** Eksik alan varsayılanı alır; yanlış alan açıklamalı hata verir. */
        fun oku(m: Map<*, *>): ModelTarifi {
            val v = ModelTarifi()
            fun metin(a: String): String? = m[a]?.let { (it as? String)?.takeIf { s -> s.length <= 2000 } ?: throw IllegalArgumentException("“$a” alanı yazı olmalı.") }
            fun sayi(a: String, aralik: IntRange, varsayilan: Int): Int =
                m[a]?.let { (it as? Double)?.toInt()?.takeIf { n -> n in aralik } ?: throw IllegalArgumentException("“$a” ${aralik.first}–${aralik.last} arası sayı olmalı.") } ?: varsayilan
            val t = ModelTarifi(
                soru = metin("soru") ?: v.soru,
                belge = metin("belge") ?: v.belge,
                basliksiz = metin("basliksiz"),
                havuz = metin("havuz")?.let { h -> Havuz.entries.firstOrNull { it.anahtar == h } ?: throw IllegalArgumentException("“havuz” oto, ortalama, cls ya da son olmalı.") } ?: v.havuz,
                enCok = sayi("enCok", 64..4096, v.enCok),
                baglam = sayi("baglam", 512..32768, v.baglam),
                ceviri = metin("ceviri"),
            )
            require("{metin}" in t.soru && "{metin}" in t.belge) { "“soru” ve “belge” içinde {metin} geçmeli." }
            return t
        }

        /** Hazır tariflerden modele uyan ilk; yoksa genel ayar. [kunye]: dosya adı, GGUF adı ve mimarisi. */
        fun sec(tariflerJson: String, rol: ModelRolu, kunye: List<String>): ModelTarifi {
            val aranan = kunye.joinToString(" ").lowercase(java.util.Locale.ROOT).replace('_', '-')
            val liste = (MiniJson.oku(tariflerJson) as Map<*, *>)["tarifler"] as List<*>
            val m = liste.map { it as Map<*, *> }.firstOrNull { t ->
                ModelRolu.of(t["rol"]) == rol && (t["ara"] as List<*>).all { (it as String) in aranan }
            }
            return if (m == null) ModelTarifi() else oku(m)
        }
    }
}

/** Kurulu bir model: dosyanın özeti kimliğidir, dizin ona bağlıdır. */
data class ModelKaydi(
    val id: String,
    val rol: ModelRolu,
    val ad: String,
    val dosyaAdi: String,
    val bayt: Long,
    val mimari: String,
    val aciklama: String,
    /** Anlam: vektör boyutu; öbür rollerde 0. */
    val boyut: Int,
    val tarif: ModelTarifi,
    /** Eklerken denemede görülen uyarı (ör. Arapça yazamadı). */
    val uyari: String? = null,
    /** Birkaç dosyalı modelde (dinleme, ses) işlevine göre sıralı dosya adları ve boyları; GGUF'ta boş. */
    val dosyalar: List<Pair<String, Long>> = emptyList(),
) {
    fun json(): String = MiniJson.yaz(
        linkedMapOf(
            "surum" to 2, "id" to id, "rol" to rol.anahtar, "motor" to if (dosyalar.isEmpty()) "llama.cpp" else "sherpa-onnx", "ad" to ad, "dosyaAdi" to dosyaAdi, "bayt" to bayt,
            "mimari" to mimari, "aciklama" to aciklama, "boyut" to boyut, "uyari" to uyari, "tarif" to tarif.harita(),
            "dosyalar" to dosyalar.map { listOf(it.first, it.second) },
        ),
    )

    companion object {
        fun oku(json: String): ModelKaydi {
            val m = MiniJson.oku(json) as Map<*, *>
            fun y(a: String) = m[a] as? String ?: ""
            val id = y("id")
            require(id.length == 64 && id.all { it in '0'..'9' || it in 'a'..'f' }) { "kimlik" }
            // 3.3.0: Konuş için pencere büyüdü; önceki sürümün yazdığı varsayılan (2048) yenisine geçer.
            val tarif = ModelTarifi.oku(m["tarif"] as Map<*, *>).let { if ((m["surum"] as? Double) == 1.0 && it.baglam == 2048) it.copy(baglam = ModelTarifi().baglam) else it }
            return ModelKaydi(
                id, requireNotNull(ModelRolu.of(m["rol"])), y("ad"), y("dosyaAdi"), (m["bayt"] as Double).toLong(), y("mimari"), y("aciklama"),
                (m["boyut"] as Double).toInt(), tarif, m["uyari"] as? String,
                (m["dosyalar"] as? List<*>).orEmpty().map { d ->
                    val l = d as List<*>
                    // Ad yol taşıyamaz.
                    (l[0] as String).also { require(it.isNotEmpty() && '/' !in it && it != "..") { "dosya" } } to (l[1] as Double).toLong()
                },
            )
        }
    }
}

/** Dil modeline verilen değişmez sistem metinleri. Model yalnız istenen işi yapar; ürettiği metin kaynak sayılmaz. */
object MimIstemleri {
    const val CEVIRI = "Sen İslamî ilimlerin klasik Arapça terimlerini bilen bir mütercimsin. Türkçe soruyu, klasik Arapça kitaplarda geçecek " +
        "terimlerle kısa ve doğru bir Arapça soruya çevir. Soruyu cevaplama, açıklama yapma, ayet ya da hadis yazma. Yalnız Arapça soruyu yaz."

    const val DENEME_SORUSU = "Abdestin farzları nelerdir?"

    private const val EN_COK_HARF = 300

    // Mana (3.2.0, K82): kullanıcının verdiği kurallar.
    private const val TOPLU = "Sen klasik Arapça İslamî ilim metinlerini Türkçeye çeviren usta bir mütercimsin. Son verilen Arapça metnin tamamını " +
        "doğru, akıcı ve doğal Türkçeyle çevir. Olumsuzluğu, şartı ve istisnayı aynen koru: \"لا … إلا\" kalıbında önce hükmü olumsuz söyle, sonra " +
        "istisnayı ayrıca belirt. Metinde olmayan bilgi, yorum ya da açıklama ekleme; Arapça yazma. Yalnız çeviriyi yaz."
    private const val KIRIK = "Sen medrese usulüyle kırık mana veren bir hocasın. Arapça metni sarf, nahiv, cümle yapısı ve anlam bütünlüğüne göre, " +
        "sırasını bozmadan anlamlı ibarelere ayır ve her ibarenin Türkçe manasını yaz.\n" +
        "- Her satır: ibare | mana\n" +
        "- İbareyi metinden aynen kopyala; hiçbir kelimeyi atlama, ekleme, tekrarlama.\n" +
        "- Kelimeleri mekanik şekilde parçalama: harf-i cer ile ismini, muzaf ile muzafun ileyhi, sıfat ile mevsufu, fiil ile failini ayırma. İbare çoğunlukla 2-4 kelimedir.\n" +
        "- Mana, ibarenin cümledeki görevine ve verilen toplu manaya uysun; terimler toplu manadakiyle aynı olsun.\n" +
        "- Metne dayanmayan yorum veya bilgi ekleme."

    /** Yalnız biçimi gösteren iki kısa cümle; kullanıcıya gösterilmez. */
    private val KIRIK_ORNEK = listOf(
        Rol.KULLANICI to "Metin: من ستر مسلما ستره الله في الدنيا والآخرة\nToplu mana: Kim bir Müslümanın kusurunu örterse Allah da onun kusurunu dünyada ve ahirette örter.",
        Rol.MODEL to "من ستر مسلما | Her kim bir Müslümanın kusurunu örterse\nستره الله | Allah da onun kusurunu örter\nفي الدنيا والآخرة | Dünyada ve ahirette",
        Rol.KULLANICI to "Metin: ولا تجوز الصلاة عند طلوع الشمس إلا عصر يومه عند غروبها\nToplu mana: Güneş doğarken namaz kılmak caiz değildir; güneş batarken de yalnız o günün ikindisi kılınabilir.",
        Rol.MODEL to "ولا تجوز الصلاة | Namaz kılmak caiz olmaz\nعند طلوع الشمس | Güneş doğarken\nإلا عصر يومه | Ancak o günün ikindisi müstesna\nعند غروبها | Güneş batarken",
    )

    fun topluMana(arapca: String): List<Pair<Rol, String>> = listOf(Rol.SISTEM to TOPLU, Rol.KULLANICI to Parcalayici.modelMetni(arapca))

    fun kirikMana(arapca: String, toplu: String): List<Pair<Rol, String>> =
        listOf(Rol.SISTEM to KIRIK) + KIRIK_ORNEK + (Rol.KULLANICI to "Metin: ${Parcalayici.modelMetni(arapca)}\nToplu mana: $toplu")

    /** Toplu mana Türkçe olmalı; boşsa ya da çoğu Arapçaysa null. */
    fun manayiDenetle(ham: String): String? {
        val t = ham.substringAfterLast("</think>").lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
            .removePrefix("Toplu mana:").trim().trim('"', '“', '”', '*', ' ')
        val harf = t.count { it.isLetter() }
        val latin = t.count { it.isLetter() && Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }
        return t.takeIf { harf >= 2 && latin * 10 >= harf * 7 }
    }

    /**
     * Model çevirisinin denetimi: ilk dolu satır, baştaki sayı ve tırnak atılır; çoğu Arapça harf değilse ya da
     * çok uzunsa kullanılmaz (null) ve yalnız Türkçe soruyla aranır.
     */
    fun ceviriyiDenetle(ham: String): String? {
        val s = ham.substringAfterLast("</think>").lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return null
        val t = s.trimStart { it.isDigit() || it in " .-–*\"“”«»)'" }.trimEnd { it in " *\"“”«»'" }
        val harf = t.count { it.isLetter() }
        val arapca = t.count { it.isLetter() && Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC }
        return t.takeIf { harf >= 3 && t.length <= EN_COK_HARF && arapca * 10 >= harf * 8 }
    }
}
