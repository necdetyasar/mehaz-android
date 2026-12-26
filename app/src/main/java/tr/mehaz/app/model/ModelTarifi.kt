package tr.mehaz.app.model

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.anlam.Parcalayici

/** Model yerleri (3.1.0, K81). Her yere, o işi yapan herhangi bir model takılabilir. */
enum class ModelRolu(val anahtar: String, val ad: String, val aciklama: String) {
    ANLAM("anlam", "Anlam", "Sorunun anlamca yakın olduğu yerleri bulur"),
    ELEYICI("eleyici", "Eleyici", "Bulunan yerleri soruyla karşılaştırır, ilgisizleri atar"),
    DIL("dil", "Dil", "Soruyu Arapçaya çevirir, cevabın aranacağı bölümleri seçer"),
    ;

    companion object {
        fun of(a: Any?): ModelRolu? = entries.firstOrNull { it.anahtar == a }
    }
}

/**
 * Modele özgü ayarlar. Kodda model adı geçmez: hazır tarifler `assets/model/tarifler.json`'dadır, listede olmayan model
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
    /** Yazı penceresi (Dil). */
    val baglam: Int = 4096,
    /** Arapçaya çeviri için sistem metni; null ise [Istemler.CEVIRI]. */
    val ceviri: String? = null,
    /** Eleyici: bu puandan (0–1) düşük yer gösterilmez; [baslikEsik] başlığı tutan sayfa içindir (3.7.0, K94). */
    val esik: Double = 0.5,
    val baslikEsik: Double = 0.1,
) {
    enum class Havuz(val anahtar: String, val kod: Int) { OTO("oto", -1), ORTALAMA("ortalama", 1), CLS("cls", 2), SON("son", 3) }

    fun soruMetni(s: String): String = soru.replace("{metin}", Parcalayici.modelMetni(s).trim())

    fun belgeMetni(baslik: String?, metin: String): String {
        val kalip = if (baslik == null && basliksiz == null) belge.replace("{baslik}: ", "").replace("{baslik}", "") else belge.replace("{baslik}", baslik ?: basliksiz!!)
        return kalip.replace("{metin}", metin)
    }

    fun harita(): Map<String, Any?> = linkedMapOf(
        "soru" to soru, "belge" to belge, "basliksiz" to basliksiz, "havuz" to havuz.anahtar, "enCok" to enCok, "baglam" to baglam, "ceviri" to ceviri,
        "esik" to esik, "baslikEsik" to baslikEsik,
    )

    companion object {
        /** Eksik alan varsayılanı alır; yanlış alan açıklamalı hata verir. */
        fun oku(m: Map<*, *>): ModelTarifi {
            val v = ModelTarifi()
            fun metin(a: String): String? = m[a]?.let { (it as? String)?.takeIf { s -> s.length <= 2000 } ?: throw IllegalArgumentException("“$a” alanı yazı olmalı.") }
            fun sayi(a: String, aralik: IntRange, varsayilan: Int): Int =
                m[a]?.let { (it as? Double)?.toInt()?.takeIf { n -> n in aralik } ?: throw IllegalArgumentException("“$a” ${aralik.first}–${aralik.last} arası sayı olmalı.") } ?: varsayilan
            fun puan(a: String, varsayilan: Double): Double =
                m[a]?.let { (it as? Double)?.takeIf { n -> n in 0.0..1.0 } ?: throw IllegalArgumentException("“$a” 0–1 arası sayı olmalı.") } ?: varsayilan
            val t = ModelTarifi(
                soru = metin("soru") ?: v.soru,
                belge = metin("belge") ?: v.belge,
                basliksiz = metin("basliksiz"),
                havuz = metin("havuz")?.let { h -> Havuz.entries.firstOrNull { it.anahtar == h } ?: throw IllegalArgumentException("“havuz” oto, ortalama, cls ya da son olmalı.") } ?: v.havuz,
                enCok = sayi("enCok", 64..4096, v.enCok),
                baglam = sayi("baglam", 512..32768, v.baglam),
                ceviri = metin("ceviri"),
                esik = puan("esik", v.esik),
                baslikEsik = puan("baslikEsik", v.baslikEsik),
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
) {
    fun json(): String = MiniJson.yaz(
        linkedMapOf(
            "surum" to 2, "id" to id, "rol" to rol.anahtar, "ad" to ad, "dosyaAdi" to dosyaAdi, "bayt" to bayt,
            "mimari" to mimari, "aciklama" to aciklama, "boyut" to boyut, "uyari" to uyari, "tarif" to tarif.harita(),
        ),
    )

    companion object {
        fun oku(json: String): ModelKaydi {
            val m = MiniJson.oku(json) as Map<*, *>
            fun y(a: String) = m[a] as? String ?: ""
            val id = y("id")
            require(id.length == 64 && id.all { it in '0'..'9' || it in 'a'..'f' }) { "kimlik" }
            return ModelKaydi(
                id, requireNotNull(ModelRolu.of(m["rol"])), y("ad"), y("dosyaAdi"), (m["bayt"] as Double).toLong(), y("mimari"), y("aciklama"),
                (m["boyut"] as Double).toInt(), ModelTarifi.oku(m["tarif"] as Map<*, *>), m["uyari"] as? String,
            )
        }
    }
}

/** Dil modeline verilen değişmez sistem metinleri. Model yalnız istenen işi yapar; ürettiği metin kaynak sayılmaz. */
object Istemler {
    const val CEVIRI = "Sen İslamî ilimlerin klasik Arapça terimlerini bilen bir mütercimsin. Türkçe soruyu, klasik Arapça kitaplarda geçecek " +
        "terimlerle kısa ve doğru bir Arapça soruya çevir. Soruyu cevaplama, açıklama yapma, ayet ya da hadis yazma. Yalnız Arapça soruyu yaz."

    const val DENEME_SORUSU = "Abdestin farzları nelerdir?"

    private const val EN_COK_HARF = 300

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
