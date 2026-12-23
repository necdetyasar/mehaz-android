package tr.mehaz.app

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Mim kilidi (3.5.0, K92): Mim ve Hafızam parmak izi, yüz ya da telefonun ekran kilidiyle açılır; uygulamadan çıkınca
 * yeniden kapanır. Uygulamanın kalanı kilitlenmez. Parmak izini telefon denetler, uygulama görmez.
 */
object Kilit {
    var acik by mutableStateOf(false)
        private set
    /** Bu oturumda açıldı. */
    var gecildi by mutableStateOf(false)
        private set
    /** Uygulamadan çıkış anı; [PAY] içinde dönülürse yeniden sorulmaz. */
    private var cikis = 0L
    private const val PAY = 60_000L
    private const val IZINLI = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private fun ayar(c: Context) = c.applicationContext.getSharedPreferences("mim", Context.MODE_PRIVATE)

    fun yukle(c: Context) { acik = ayar(c).getBoolean("kilit", false) }

    val kapali: Boolean get() = acik && !gecildi

    fun cikildi() { cikis = SystemClock.elapsedRealtime() }
    fun donuldu() { if (cikis > 0 && SystemClock.elapsedRealtime() - cikis > PAY) gecildi = false; cikis = 0 }

    /** Ayarı açmak da kapatmak da kilidi geçmeyi ister: telefonu eline alan başkası kapatamasın. */
    fun degistir(a: Activity) = sor(a) {
        acik = !acik
        ayar(a).edit().putBoolean("kilit", acik).apply()
    }

    fun sor(a: Activity, tamam: () -> Unit = {}) {
        if (a.getSystemService(BiometricManager::class.java).canAuthenticate(IZINLI) != BiometricManager.BIOMETRIC_SUCCESS) {
            // Telefonda kilit kalmadıysa Mim'e bir daha hiç girilemezdi; içerik zaten kilitsiz telefondadır.
            if (acik) { acik = false; ayar(a).edit().putBoolean("kilit", false).apply() }
            Toast.makeText(a, "Önce telefona ekran kilidi koy", Toast.LENGTH_LONG).show()
            return
        }
        BiometricPrompt.Builder(a).setTitle("Mim").setAllowedAuthenticators(IZINLI).build()
            .authenticate(CancellationSignal(), a.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { gecildi = true; tamam() }
            })
    }
}
