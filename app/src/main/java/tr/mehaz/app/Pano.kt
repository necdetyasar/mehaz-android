package tr.mehaz.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle

/**
 * Uygulamadan panoya kopyalama (1.14.2, gizlilik): kopyalanan metin "hassas" işaretlenir
 * (ClipDescription.EXTRA_IS_SENSITIVE). Android kopyalama önizlemesinde metni göstermez; klavyeler ve pano
 * geçmişi tutan uygulamalar da bu işarete göre içeriği saklamaz ya da gizler.
 */
fun panoyaKopyala(context: Context, etiket: String, metin: String) {
    val clip = ClipData.newPlainText(etiket, metin)
    clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
