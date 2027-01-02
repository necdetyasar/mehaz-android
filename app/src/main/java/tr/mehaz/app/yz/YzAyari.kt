package tr.mehaz.app.yz

import android.content.Context
import android.content.SharedPreferences
import tr.mehaz.app.core.database.MiniJson

/**
 * Ayarlar › Yapay zekâ (K99, K101, K106): sağlayıcıların sırası, açık mı, adres, modeller, sınır ve anahtar. Anahtar koda ve yedeğe
 * girmez, şifreli saklanır ([Anahtarlik]); ötekiler yedeğe girer ([yedek]).
 */
object YzAyari {
    private fun kayit(c: Context) = c.getSharedPreferences("tercume", Context.MODE_PRIVATE)

    @Volatile private var tarifler: List<SaglayiciTarifi>? = null
    private fun tarifler(c: Context): List<SaglayiciTarifi> =
        tarifler ?: c.assets.open("model/saglayicilar.json").use { SaglayiciTarifi.oku(it.readBytes().decodeToString()) }.also { tarifler = it }

    /** Kullanıcının sırasıyla bütün sağlayıcılar; sıra değişmediyse eskiden seçili olan başta. */
    fun saglayicilar(c: Context): List<SaglayiciTarifi> {
        val sira = kayit(c).getString("sira", null)?.split(',') ?: listOfNotNull(kayit(c).getString("saglayici", null))
        return tarifler(c).sortedBy { t -> sira.indexOf(t.kimlik).let { if (it < 0) sira.size else it } }
    }

    fun saglayici(c: Context, kimlik: String): SaglayiciTarifi = tarifler(c).first { it.kimlik == kimlik }

    /** Sağlayıcıyı [yer]inci sıraya (0'dan) koyar. */
    fun siraYaz(c: Context, s: SaglayiciTarifi, yer: Int) {
        val l = saglayicilar(c).map { it.kimlik }.toMutableList().apply { remove(s.kimlik); add(yer.coerceIn(0, size), s.kimlik) }
        kayit(c).edit().putString("sira", l.joinToString(",")).apply()
    }

    fun adres(c: Context, s: SaglayiciTarifi): String = if (s.kimlik == SaglayiciTarifi.OZEL) kayit(c).getString("adres", "").orEmpty() else s.adres
    fun adresYaz(c: Context, adres: String) = kayit(c).edit().putString("adres", adres).apply()

    fun acik(c: Context, s: SaglayiciTarifi): Boolean = !kayit(c).getBoolean("kapali-${s.kimlik}", false)
    fun acikYaz(c: Context, s: SaglayiciTarifi, a: Boolean) = kayit(c).edit().putBoolean("kapali-${s.kimlik}", !a).apply()

    /** Kullanıcının seçtiği modeller, denenme sırasıyla; boşsa uygulama kendisi seçer. */
    fun modeller(c: Context, s: SaglayiciTarifi): List<String> = kayit(c).getString("modeller-${s.kimlik}", null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
    fun modellerYaz(c: Context, s: SaglayiciTarifi, l: List<String>) =
        kayit(c).edit().apply { if (l.isEmpty()) remove("modeller-${s.kimlik}") else putString("modeller-${s.kimlik}", l.joinToString("\n")) }.apply()

    /** Günlük harcama sınırı (sent); 0 sınırsız. */
    fun sinir(c: Context, s: SaglayiciTarifi): Int = kayit(c).getInt("sinir-${s.kimlik}", VARSAYILAN_SINIR)
    fun sinirYaz(c: Context, s: SaglayiciTarifi, sent: Int) = kayit(c).edit().putInt("sinir-${s.kimlik}", sent).apply()

    /** Kitap hazırlığı binlerce istektir: ücretli sağlayıcıda yalnız açılırsa yapılır. */
    fun hazirlik(c: Context, s: SaglayiciTarifi): Boolean = !s.ucretli || kayit(c).getBoolean("hazirlik-${s.kimlik}", false)
    fun hazirlikYaz(c: Context, s: SaglayiciTarifi, a: Boolean) = kayit(c).edit().putBoolean("hazirlik-${s.kimlik}", a).apply()

    fun anahtarVar(c: Context, s: SaglayiciTarifi): Boolean = kayit(c).contains("anahtar-${s.kimlik}")

    fun anahtarYaz(c: Context, s: SaglayiciTarifi, anahtar: String?) {
        Anahtarlik.yaz(kayit(c), "anahtar-${s.kimlik}", anahtar)
        // Yeni anahtarın modelleri farklı olabilir.
        kayit(c).edit().remove("liste-${s.kimlik}").apply()
    }

    fun anahtar(c: Context, s: SaglayiciTarifi): String? = Anahtarlik.oku(kayit(c), "anahtar-${s.kimlik}")

    // ------------------------------------------------------------ sağlayıcının model listesi

    class Liste(val zaman: Long, val modeller: List<SunulanModel>)

    fun liste(c: Context, s: SaglayiciTarifi): Liste? = runCatching {
        val m = MiniJson.oku(kayit(c).getString("liste-${s.kimlik}", null)!!) as Map<*, *>
        Liste((m["zaman"] as Number).toLong(), (m["modeller"] as List<*>).map { o ->
            val l = o as List<*>
            SunulanModel(l[0] as String, (l[1] as Number).toLong(), (l[2] as? Number)?.toDouble(), (l[3] as? Number)?.toDouble(), (l[4] as Number).toLong())
        })
    }.getOrNull()

    fun listeYaz(c: Context, s: SaglayiciTarifi, l: List<SunulanModel>) = kayit(c).edit().putString(
        "liste-${s.kimlik}", MiniJson.yaz(mapOf("zaman" to System.currentTimeMillis(), "modeller" to l.map { listOf(it.ad, it.zaman, it.giris, it.cikis, it.baglam) })),
    ).apply()

    // ------------------------------------------------------------ işe hazır bağlantılar

    /** Anahtarı girilmiş ve açık sağlayıcılar, sırayla; öndekinin hakkı bitince sıradaki kullanılır (K102). */
    fun anahtarlilar(c: Context): List<SaglayiciTarifi> = saglayicilar(c).filter { anahtarVar(c, it) && acik(c, it) }

    /** Kullanıcının seçtiği modeller; seçmediyse işin modelleri. Hazırlık kullanıcının seçtiği pahalı modele gitmez. */
    internal fun modeller(c: Context, s: SaglayiciTarifi, i: YzIsi): List<String> =
        if (i == YzIsi.HAZIRLIK) { if (hazirlik(c, s)) s.sec(i, liste(c, s)?.modeller) else emptyList() }
        else modeller(c, s).ifEmpty { s.sec(i, liste(c, s)?.modeller) }

    /** Bu iş yapılabilir mi: anahtar ve model var. */
    fun isVar(c: Context, i: YzIsi): Boolean = anahtarlilar(c).any { s -> adres(c, s).isNotEmpty() && modeller(c, s, i).isNotEmpty() }

    fun baglantilar(c: Context, i: YzIsi): List<Baglanti> = anahtarlilar(c).mapNotNull { baglanti(c, it, i) }

    fun baglanti(c: Context, s: SaglayiciTarifi, i: YzIsi): Baglanti? {
        val a = adres(c, s).ifEmpty { return null }
        val m = modeller(c, s, i).ifEmpty { return null }
        return Baglanti(s, a, anahtar(c, s) ?: return null, m)
    }

    // ------------------------------------------------------------ yedek

    private const val VARSAYILAN_SINIR = 100
    private val YEDEKLENEN = listOf("sira", "saglayici", "adres", "kapali-", "modeller-", "sinir-", "hazirlik-")

    /** Yedeğe giren ayarlar; anahtar ve model listesi girmez. */
    fun yedek(c: Context): Map<String, Any?> = yedeklenen(kayit(c).all).toSortedMap()

    internal fun yedeklenen(m: Map<*, *>): Map<String, Any?> = buildMap {
        for ((k, v) in m) if (k is String && YEDEKLENEN.any { if (it.endsWith("-")) k.startsWith(it) else k == it } && (v is Boolean || v is Number || v is String && v.length < 4000)) put(k, if (v is Number) v.toInt() else v)
    }

    fun yedektenYaz(c: Context, m: Map<*, *>) {
        val e: SharedPreferences.Editor = kayit(c).edit()
        for ((k, v) in yedeklenen(m)) runCatching { when (v) { is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is String -> e.putString(k, v) } }
        e.apply()
    }
}
