package tr.mehaz.app.hatirlatma

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.util.Log
import androidx.annotation.RawRes
import tr.mehaz.app.R

/** Hatırlatma bildiriminin sesi (3.3.4, K89). [ad] kayıtta durur, değişmez. Dosyalar uygulamanın içindedir, ayet yoktur. */
enum class BildirimSesi(val ad: String, val baslik: String, @param:RawRes val dosya: Int?) {
    NEY("ney", "Ney", R.raw.bildirim_ney),
    NEY_KISA("ney_kisa", "Kısa ney", R.raw.bildirim_ney_kisa),
    BENDIR("bendir", "Bendir", R.raw.bildirim_bendir),
    TESBIH("tesbih", "Tesbih", R.raw.bildirim_tesbih),
    SELAM("selam", "Selâmün aleyküm", R.raw.bildirim_selam),
    VAKIT("vakit", "Tekrar vakti geldi", R.raw.bildirim_vakit),
    TELEFON("telefon", "Telefonun sesi", null);

    /** Android kanalın sesini sonradan değiştirmez; her sesin kendi kanalı vardır. */
    val kanal: String get() = if (this == TELEFON) ESKI_KANAL else "${ESKI_KANAL}_$ad"

    companion object {
        private const val ESKI_KANAL = "hatirlatma"
        private var calan: MediaPlayer? = null

        fun of(ad: String?) = entries.firstOrNull { it.ad == ad } ?: NEY

        private fun kayit(c: Context) = c.getSharedPreferences("ezber_hatirlatma", Context.MODE_PRIVATE)
        fun secili(c: Context) = of(kayit(c).getString("ses", null))

        fun sec(c: Context, s: BildirimSesi) {
            yaz(c, s)
            cal(c.applicationContext, s)
        }

        /** Dinletmeden seçer (yedekten geri yükleme). */
        fun yaz(c: Context, s: BildirimSesi) {
            val app = c.applicationContext
            kayit(app).edit().putString("ses", s.ad).commit()
            kanal(app)
        }

        /** Seçili sesin kanalını hazırlar, öbürlerini kaldırır (telefonun ayarında tek "Hatırlatmalar" görünsün). */
        fun kanal(c: Context): String {
            val s = secili(c)
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(s.kanal, "Hatırlatmalar", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Ezber ve tekrar hatırlatmaları."
                    if (s.dosya != null) setSound(uri(c, s), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                },
            )
            entries.filter { it != s }.forEach { nm.deleteNotificationChannel(it.kanal) }
            return s.kanal
        }

        /** Dosya numarası her derlemede değişebilir; kanal adresi saklandığı için ad kullanılır. */
        private fun uri(c: Context, s: BildirimSesi): Uri =
            Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${c.packageName}/raw/bildirim_${s.ad}")

        /** Seçince dinletir. Medya sesiyle çalar: telefon sessizdeyken de duyulsun. */
        fun cal(c: Context, s: BildirimSesi) {
            sus()
            val adres = if (s.dosya != null) uri(c, s) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
            val m = MediaPlayer()
            try {
                m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                m.setDataSource(c, adres)
                m.setOnPreparedListener { it.start() }
                m.setOnCompletionListener { if (calan === it) sus() }
                m.setOnErrorListener { x, _, _ -> if (calan === x) sus(); true }
                m.prepareAsync()
                calan = m
            } catch (t: Exception) {
                Log.w("MehazHatirlatma", "Ses çalınamadı", t)
                m.release()
            }
        }

        fun sus() {
            calan?.release()
            calan = null
        }
    }
}
