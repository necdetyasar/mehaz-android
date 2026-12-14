package tr.mehaz.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu

/**
 * K60 yeni düzen temizliği (1.19.0, kullanıcı isteği): bu sürümün ilk açılışında bir kez, onayla, bütün sohbetler
 * (Mim, Vird, Ayn) ve eski arama geçmişi silinir. Kitaplar, Defterim, okuma yerleri ve ayarlar silinmez; eski
 * yedeklerde sohbetler durur. Silinecek bir şey yoksa sessizce işaretlenir.
 */
object YeniDuzen {
    private const val DOSYA = "yeni_duzen"
    private const val K60 = "k60_temizlik"

    fun bitti(context: Context): Boolean = context.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).getBoolean(K60, false)

    fun bitir(context: Context) {
        context.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).edit().putBoolean(K60, true).apply()
    }

    /** Silinecek sohbet sayısı (arka planda okunur); okunamazsa null (işaret konmaz, sonra yine sorulur). */
    suspend fun sohbetSayisi(context: Context): Int? = withContext(Dispatchers.IO) {
        runCatching { SohbetGecmisi(KutuphaneDeposu.vt(context.applicationContext)).liste().size }.getOrNull()
    }

    /** Eski sürümün arama geçmişi dosyası duruyor mu. */
    fun aramaGecmisiVar(context: Context): Boolean =
        context.getSharedPreferences("arama", Context.MODE_PRIVATE).all.isNotEmpty()
}

@Composable
fun YeniDuzenPenceresi(sohbetSayisi: Int, onSil: () -> Unit, onYedek: () -> Unit, onSonra: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSonra,
        title = { Text("Yeni düzen: sohbetler silinsin mi?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Araştır yenilendi (Bul · Sor · Sohbet). İsteğin üzerine bütün eski sohbetler" +
                        (if (sohbetSayisi > 0) " ($sohbetSayisi sohbet; Mim, Vird ve Ayn)" else "") +
                        " ve eski arama geçmişi silinecek. Bu geri alınamaz.",
                )
                Text(
                    "Kitapların, Defterim, okuma yerlerin ve ayarların silinmez. Eski yedeklerinde sohbetler durur.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "“Önce yedek al” ya da “Sonra” seçersen uygulama yeniden açılınca bu soru yine gelir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onSil) { Text("Sil", color = MaterialTheme.colorScheme.error) } },
        dismissButton = {
            Row {
                TextButton(onClick = onSonra) { Text("Sonra") }
                TextButton(onClick = onYedek) { Text("Önce yedek al") }
            }
        },
    )
}
