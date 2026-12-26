package tr.mehaz.app.yz

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Ayarlar › Yapay zekâ (K99, K101): sağlayıcı, adres, modeller ve anahtar. Anahtar koda ve yedeğe girmez; telefonun güvenli
 * donanımındaki şifreyle kapatılıp saklanır, yalnız istek anında açılır.
 */
object YzAyari {
    private const val SIFRE = "mehaz-tercume"
    private const val ETIKET = "YzAyari"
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

    fun anahtarYaz(c: Context, s: SaglayiciTarifi, anahtar: String?) {
        if (anahtar.isNullOrBlank()) { kayit(c).edit().remove("anahtar-${s.kimlik}").apply(); return }
        val sifreci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, sifre()) }
        val kapali = sifreci.iv + sifreci.doFinal(anahtar.trim().toByteArray())
        kayit(c).edit().putString("anahtar-${s.kimlik}", Base64.encodeToString(kapali, Base64.NO_WRAP)).apply()
    }

    private fun anahtar(c: Context, s: SaglayiciTarifi): String? {
        val b = kayit(c).getString("anahtar-${s.kimlik}", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, sifre(), GCMParameterSpec(128, b, 0, IV))
                String(doFinal(b, IV, b.size - IV))
            }
        } catch (e: java.security.GeneralSecurityException) {
            // Telefonun şifresi sıfırlanmışsa anahtar açılamaz; yeniden girilir.
            Log.w(ETIKET, "anahtar açılamadı", e)
            anahtarYaz(c, s, null)
            null
        }
    }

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

    private const val IV = 12

    @Synchronized
    private fun sifre(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(SIFRE, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(SIFRE, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
            )
            generateKey()
        }
    }
}
