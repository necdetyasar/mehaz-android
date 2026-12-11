package tr.mehaz.app.hifz

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import tr.mehaz.app.MainActivity
import java.io.File

/**
 * Tilavet oynatma servisi (Görev 5.2): Media3 ExoPlayer + MediaSession. Ekran kapanınca ve kilit ekranında
 * ses sürer (medya oynatma ön plan servisi, sistemin medya bildirimi). Başka uygulama ses odağını alınca durur,
 * kulaklık çıkınca durur. Yalnız kullanıcının eklediği insan tilaveti dosyaları çalınır.
 *
 * Oynatma listesi yalnız bu uygulamadan gelen [KOMUT] ile kurulur ([TilavetCalar]); dosya yolları uygulama
 * alanının dışındaysa reddedilir. Başka denetleyiciler (sistem medya kontrolleri, kilit ekranı) listeyi
 * değiştiremez, hızı değiştiremez; yalnız çal/duraklat/atla/durdur yapabilir.
 */
@OptIn(UnstableApi::class)
class TilavetServisi : MediaSessionService() {
    private var oturum: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val oynatici = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        val ac = PendingIntent.getActivity(
            this,
            0,
            // Başlatıcıdan açılır gibi: uygulama açıksa olduğu yere döner, yeni kopya açılmaz.
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        oturum = MediaSession.Builder(this, oynatici)
            .setSessionActivity(ac)
            .setCallback(Geri())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = oturum

    /** Uygulama son uygulamalardan kaydırılınca: çalmıyorsa servis kapanır, çalıyorsa ses sürer. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = oturum?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 || p.playbackState == Player.STATE_ENDED) stopSelf()
    }

    override fun onDestroy() {
        oturum?.run {
            player.release()
            release()
        }
        oturum = null
        super.onDestroy()
    }

    /** Denetleyici bu uygulamanın kendisi mi (paket adı taklit edilemesin diye uid ile). */
    private fun benMi(c: MediaSession.ControllerInfo) = c.uid == Process.myUid() && c.packageName == packageName

    private inner class Geri : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            if (!benMi(controller)) {
                val oynatma = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                    .removeAll(Player.COMMAND_SET_MEDIA_ITEM, Player.COMMAND_CHANGE_MEDIA_ITEMS, Player.COMMAND_SET_SPEED_AND_PITCH)
                    .build()
                return MediaSession.ConnectionResult.accept(MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS, oynatma)
            }
            val komutlar = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(SessionCommand(KOMUT, Bundle.EMPTY)).build()
            return MediaSession.ConnectionResult.accept(komutlar, MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction != KOMUT || !benMi(controller)) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
            val idler = args.getStringArrayList(IDLER)
            val yollar = args.getStringArrayList(YOLLAR)
            val basliklar = args.getStringArrayList(BASLIKLAR)
            if (idler == null || yollar == null || basliklar == null || idler.isEmpty() || idler.size != yollar.size || idler.size != basliklar.size) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
            }
            val izinli = listOf(filesDir.canonicalPath + File.separator, cacheDir.canonicalPath + File.separator)
            val dosyalar = yollar.map { File(it).canonicalFile }
            if (dosyalar.any { f -> izinli.none { f.path.startsWith(it) } }) {
                return Futures.immediateFuture(SessionResult(SessionError.ERROR_PERMISSION_DENIED))
            }
            val kari = args.getString(KARI).orEmpty()
            val ogeler = idler.indices.map { i ->
                MediaItem.Builder()
                    .setMediaId(idler[i])
                    .setUri(Uri.fromFile(dosyalar[i]))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(basliklar[i])
                            .setArtist(kari)
                            .setAlbumTitle("Me'haz · Hıfz")
                            .build(),
                    )
                    .build()
            }
            val p = session.player
            p.setMediaItems(ogeler)
            p.repeatMode = if (args.getBoolean(DONGU)) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            p.setPlaybackSpeed(args.getFloat(HIZ, 1f).coerceIn(0.5f, 2f))
            p.prepare()
            p.play()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    companion object {
        const val KOMUT = "tr.mehaz.app.TILAVET_PLANI"
        const val IDLER = "idler"
        const val YOLLAR = "yollar"
        const val BASLIKLAR = "basliklar"
        const val KARI = "kari"
        const val DONGU = "dongu"
        const val HIZ = "hiz"
    }
}
