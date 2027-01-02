package tr.mehaz.app.yz

import android.content.Context

/**
 * Ayarlar › Yapay zekâ (K99, K101): sağlayıcı, adres, modeller ve anahtar. Anahtar koda ve yedeğe girmez, şifreli
 * saklanır ([Anahtarlik]).
 */
object YzAyari {
    private fun kayit(c: Context) = c.getSharedPreferences("tercume", Context.MODE_PRIVATE)

    @Volatile private var tarifler: List<SaglayiciTarifi>? = null
    fun saglayicilar(c: Context): List<SaglayiciTarifi> =
        tarifler ?: c.assets.open("model/saglayicilar.json").use { SaglayiciTarifi.oku(it.readBytes().decodeToString()) }.also { tarifler = it }

    fun secili(c: Context): SaglayiciTarifi {
        val l = saglayicilar(c)
        return l.firstOrNull { it.kimlik == kayit(c).getString("saglayici", null) } ?: l.first()
    }

    fun sec(c: Context, s: SaglayiciTarifi) = kayit(c).edit().putString("saglayici", s.kimlik).apply()

    fun adres(c: Context, s: SaglayiciTarifi): String = if (s.kimlik == SaglayiciTarifi.OZEL) kayit(c).getString("adres", "").orEmpty() else s.adres
    fun adresYaz(c: Context, adres: String) = kayit(c).edit().putString("adres", adres).apply()

    /** Kullanıcının sırası; seçmediyse tarifteki sıra. */
    fun modeller(c: Context, s: SaglayiciTarifi): List<String> =
        kayit(c).getString("modeller-${s.kimlik}", null)?.split('\n')?.filter { it.isNotEmpty() }?.takeIf { it.isNotEmpty() } ?: s.modeller
    fun modellerYaz(c: Context, s: SaglayiciTarifi, l: List<String>) =
        kayit(c).edit().apply { if (l.isEmpty()) remove("modeller-${s.kimlik}") else putString("modeller-${s.kimlik}", l.joinToString("\n")) }.apply()

    fun anahtarVar(c: Context, s: SaglayiciTarifi = secili(c)): Boolean = kayit(c).contains("anahtar-${s.kimlik}")

    fun anahtarYaz(c: Context, s: SaglayiciTarifi, anahtar: String?) = Anahtarlik.yaz(kayit(c), "anahtar-${s.kimlik}", anahtar)

    private fun anahtar(c: Context, s: SaglayiciTarifi): String? = Anahtarlik.oku(kayit(c), "anahtar-${s.kimlik}")

    /**
     * İşin modelleri: önce tarifteki işe özel liste, sonra kullanıcının sırası. Hazırlık binlerce istektir; yalnız tarifte onun için
     * model olan sağlayıcıda çalışır, kullanıcının seçtiği pahalı modele gitmez.
     */
    private fun modeller(c: Context, s: SaglayiciTarifi, i: YzIsi): List<String> = s.isler[i.kod].orEmpty().let { ozel ->
        when (i) {
            YzIsi.HAZIRLIK -> ozel
            YzIsi.SOR -> (ozel + modeller(c, s)).distinct()
            YzIsi.TERCUME -> modeller(c, s)
        }
    }

    /** Seçili sağlayıcı, sonra anahtarı girilmiş ötekiler; seçilinin hakkı bitince sıradaki kullanılır (K102). */
    fun anahtarlilar(c: Context): List<SaglayiciTarifi> = saglayicilar(c).sortedByDescending { it.kimlik == secili(c).kimlik }.filter { anahtarVar(c, it) }

    /** Bu iş yapılabilir mi: anahtar ve model var. */
    fun isVar(c: Context, i: YzIsi): Boolean = anahtarlilar(c).any { s -> adres(c, s).isNotEmpty() && modeller(c, s, i).isNotEmpty() }

    /** İşe hazır bağlantılar, denenecekleri sırayla. */
    fun baglantilar(c: Context, i: YzIsi): List<Baglanti> = anahtarlilar(c).mapNotNull { baglanti(c, it, i) }

    fun baglanti(c: Context, s: SaglayiciTarifi, i: YzIsi): Baglanti? {
        val a = adres(c, s).ifEmpty { return null }
        val m = modeller(c, s, i).ifEmpty { return null }
        return Baglanti(a, anahtar(c, s) ?: return null, m, s.ek, s.gun, s.modelEk)
    }

    /** "Dene" ve model listesi için adres ve anahtar; model seçilmiş olması gerekmez. */
    fun baglantiDenemesi(c: Context): Pair<String, String>? {
        val s = secili(c)
        return adres(c, s).ifEmpty { return null } to (anahtar(c, s) ?: return null)
    }
}
