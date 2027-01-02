package tr.mehaz.app.yz

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Girilen anahtarlar: telefonun güvenli donanımındaki şifreyle kapatılıp saklanır, yalnız istek anında açılır. Yedeğe ve kayıtlara girmez. */
internal object Anahtarlik {
    private const val SIFRE = "mehaz-tercume"
    private const val ETIKET = "Anahtarlik"
    private const val IV = 12

    /** [deger] boşsa kayıt silinir. */
    fun yaz(kayit: SharedPreferences, ad: String, deger: String?) {
        if (deger.isNullOrBlank()) { kayit.edit().remove(ad).apply(); return }
        val sifreci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, sifre()) }
        kayit.edit().putString(ad, Base64.encodeToString(sifreci.iv + sifreci.doFinal(deger.trim().toByteArray()), Base64.NO_WRAP)).apply()
    }

    fun oku(kayit: SharedPreferences, ad: String): String? {
        val b = kayit.getString(ad, null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return null
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").run {
                init(Cipher.DECRYPT_MODE, sifre(), GCMParameterSpec(128, b, 0, IV))
                String(doFinal(b, IV, b.size - IV))
            }
        } catch (e: java.security.GeneralSecurityException) {
            // Telefonun şifresi sıfırlanmışsa anahtar açılamaz; yeniden girilir.
            Log.w(ETIKET, "anahtar açılamadı", e)
            yaz(kayit, ad, null)
            null
        }
    }

    /** Yapıştırılan anahtar: satır sonu ve boşluk atılır; anahtara benzemiyorsa null. */
    fun duzelt(yazi: String): String? = yazi.filterNot { it.isWhitespace() }.takeIf { a -> a.length >= 8 && a.all { it.code in 33..126 } }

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
