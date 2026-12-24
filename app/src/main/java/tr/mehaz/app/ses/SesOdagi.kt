package tr.mehaz.app.ses

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/** Ses odağı (3.4.0, K90): telefon çalınca ya da başka uygulama ses açınca [kayip] çağrılır; bitince müzik geri döner. */
internal class SesOdagi(c: Context, private val kayip: () -> Unit) {
    private val am = c.getSystemService(AudioManager::class.java)
    private var istek: AudioFocusRequest? = null

    @Synchronized fun al(dinleme: Boolean): Boolean {
        if (istek != null) return true
        val r = AudioFocusRequest.Builder(if (dinleme) AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE else AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(NITELIK)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ d -> if (d < 0) kayip() }, Handler(Looper.getMainLooper()))
            .build()
        if (am.requestAudioFocus(r) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        istek = r
        return true
    }

    @Synchronized fun birak() { istek?.let { am.abandonAudioFocusRequest(it) }; istek = null }

    companion object {
        /** Medya sesi: telefonun ses tuşları bunu değiştirir. Yardımcı kanalı bazı telefonlarda ayrı ve kısıktır (3.7.0, K94). */
        val NITELIK: AudioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    }
}
