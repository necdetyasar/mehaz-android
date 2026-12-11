package tr.mehaz.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens

/**
 * Görünürlük (K42, URUN.md): henüz çalışmayan ekran ve düğme "Önizleme · vX" etiketi taşır,
 * dokununca "Bu özellik vX'te gelir" der; örnek veri "Örnek" etiketiyle görünür ve hiçbir yere kaydedilmez.
 */
enum class Surum(val ad: String, val ekli: String) {
    V2_0("v2.0", "v2.0'da"),
    V2_5("v2.5", "v2.5'te"),
    V3_0("v3.0", "v3.0'da"),
    V3_5("v3.5", "v3.5'te"),
    ;

    val gelirMesaji: String get() = "Bu özellik $ekli gelir."
}

fun gelecekUyarisi(context: Context, surum: Surum) {
    Toast.makeText(context, surum.gelirMesaji, Toast.LENGTH_SHORT).show()
}

/** Etiket renkleri sabittir (tasarım tuvaliyle aynı); her temada okunur kalması için kendi zemini vardır. */
@Composable
private fun EtiketHapi(yazi: String, zemin: Color, renk: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(50), color = zemin, modifier = modifier) {
        Text(
            yazi,
            style = MaterialTheme.typography.labelSmall,
            color = renk,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun OnizlemeEtiketi(surum: Surum, modifier: Modifier = Modifier) =
    EtiketHapi("Önizleme · ${surum.ad}", Color(0xFFE8EEF6), Color(0xFF2C4A6E), modifier)

@Composable
fun OrnekEtiketi(modifier: Modifier = Modifier) =
    EtiketHapi("Örnek", Color(0xFFF6EAD5), Color(0xFF6B4A12), modifier)

/** Kart içinde satır: başlık, alt yazı, sağda sürüm etiketi; dokununca ya [onClick] ya "vX'te gelir". */
@Composable
fun OnizlemeSatiri(
    baslik: String,
    altYazi: String?,
    surum: Surum?,
    onClick: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .then(
                if (onClick == null && surum == null) {
                    Modifier
                } else {
                    Modifier.clickable(role = Role.Button) {
                        when {
                            onClick != null -> onClick()
                            surum != null -> gelecekUyarisi(context, surum)
                        }
                    }
                },
            )
            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(baslik, style = MaterialTheme.typography.bodyLarge)
            if (altYazi != null) {
                Text(altYazi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (surum != null) {
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            OnizlemeEtiketi(surum)
        }
        if (onClick != null) {
            Icon(
                painterResource(MehazIcons.chevronRight),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = MehazTokens.Space.XS.dp),
            )
        }
    }
}
