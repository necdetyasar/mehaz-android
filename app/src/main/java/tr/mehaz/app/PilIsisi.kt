package tr.mehaz.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons

/** Pilin ısı durumu (3.3.1, K86): 38 dereceye kadar serin, 42'ye kadar ılık, üstü sıcak. */
enum class IsiDurumu(val ad: String) {
    SERIN("serin"), ILIK("ılık"), SICAK("sıcak");

    companion object {
        fun of(derece: Int): IsiDurumu = if (derece <= 38) SERIN else if (derece <= 42) ILIK else SICAK
    }
}

object PilIsisi {
    /** Pil bildiriminden derece; telefon vermiyorsa ya da değer anlamsızsa null. */
    fun derece(onda: Int): Int? = if (onda in 1..999) (onda + 5) / 10 else null

    internal fun oku(i: Intent?): Int? = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)?.let(::derece)

    fun oku(c: Context): Int? = runCatching { oku(c.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))) }.getOrNull()

    /** Bildirim metninin sonuna: " · 34°". */
    fun ek(c: Context): String = oku(c)?.let { " · $it°" } ?: ""
}

/** Ağır iş sürerken yanında duran küçük ısı işareti: termometre ve derece. İş yokken gösterilmez (çağıran karar verir). */
@Composable
fun PilIsisi(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var derece by remember { mutableStateOf(PilIsisi.oku(context)) }
    DisposableEffect(context) {
        val alici = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { derece = PilIsisi.oku(i) }
        }
        context.registerReceiver(alici, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(alici) }
    }
    val d = derece ?: return
    val durum = IsiDurumu.of(d)
    val renk = when (durum) {
        IsiDurumu.SERIN -> LocalMehazColors.current.success
        IsiDurumu.ILIK -> LocalMehazColors.current.warning
        IsiDurumu.SICAK -> MaterialTheme.colorScheme.error
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .background(renk.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = "Pil $d derece, ${durum.ad}" },
    ) {
        Icon(painterResource(MehazIcons.termometre), contentDescription = null, tint = renk, modifier = Modifier.size(14.dp))
        Text("$d°", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = renk, maxLines = 1, softWrap = false)
    }
}
