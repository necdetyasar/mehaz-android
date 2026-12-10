package tr.mehaz.app.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Proposed subset. Generate from DESIGN_TOKENS.json and test parity in task 1.1.
object MehazDimens {
    val edge = 16.dp
    val gap = 12.dp
    val card = 20.dp
    val sheet = 28.dp
    val touch = 48.dp
    val dockHeight = 68.dp
    val dockMargin = 12.dp
}
private val Light = lightColorScheme(
    primary = Color(0xFF1B4332), onPrimary = Color.White,
    background = Color(0xFFF8F7F2), onBackground = Color(0xFF202820),
    surface = Color.White, onSurface = Color(0xFF202820),
    surfaceVariant = Color(0xFFEEF2EB), onSurfaceVariant = Color(0xFF526359),
    secondaryContainer = Color(0xFFDFEADB), onSecondaryContainer = Color(0xFF1B4332),
    outline = Color(0xFFD9E0D6), error = Color(0xFFA64C4C),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEEF2EB), surfaceContainerHigh = Color(0xFFEEF2EB),
    surfaceContainerHighest = Color(0xFFE1E9DF), surfaceTint = Color(0xFF1B4332),
    secondary = Color(0xFF1B4332), tertiary = Color(0xFFB89B5E), onTertiary = Color(0xFF202820),
    primaryContainer = Color(0xFFDFEADB), onPrimaryContainer = Color(0xFF202820),
    outlineVariant = Color(0xFFD9E0D6))
private val Dark = darkColorScheme(
    primary = Color(0xFF81B29A), onPrimary = Color(0xFF10271D),
    background = Color(0xFF0B2017), onBackground = Color(0xFFE8EAE6),
    surface = Color(0xFF142C20), onSurface = Color(0xFFE8EAE6),
    surfaceVariant = Color(0xFF1E382A), onSurfaceVariant = Color(0xFFB1C6B7),
    secondaryContainer = Color(0xFF2A3F2C), onSecondaryContainer = Color(0xFFD4B978),
    outline = Color(0xFF40584A), error = Color(0xFFEF8585),
    surfaceContainerLowest = Color(0xFF142C20), surfaceContainerLow = Color(0xFF142C20),
    surfaceContainer = Color(0xFF1E382A), surfaceContainerHigh = Color(0xFF1E382A),
    surfaceContainerHighest = Color(0xFF10271D), surfaceTint = Color(0xFF81B29A),
    secondary = Color(0xFF81B29A), tertiary = Color(0xFFD4B978), onTertiary = Color(0xFF142C20),
    primaryContainer = Color(0xFF2A3F2C), onPrimaryContainer = Color(0xFFE8EAE6),
    outlineVariant = Color(0xFF40584A))
private val Sepia = lightColorScheme(
    primary = Color(0xFF5A5131), onPrimary = Color.White,
    background = Color(0xFFF2E7D5), onBackground = Color(0xFF493827),
    surface = Color(0xFFF6ECD9), onSurface = Color(0xFF493827),
    surfaceVariant = Color(0xFFE9DCC5), onSurfaceVariant = Color(0xFF725A41),
    secondaryContainer = Color(0xFFE6D7BA), onSecondaryContainer = Color(0xFF493827),
    outline = Color(0xFFD1BE9F), error = Color(0xFF963A35),
    surfaceContainerLowest = Color(0xFFF6ECD9), surfaceContainerLow = Color(0xFFF6ECD9),
    surfaceContainer = Color(0xFFE9DCC5), surfaceContainerHigh = Color(0xFFE9DCC5),
    surfaceContainerHighest = Color(0xFFE3D4B8), surfaceTint = Color(0xFF5A5131),
    secondary = Color(0xFF5A5131), tertiary = Color(0xFFA48244), onTertiary = Color(0xFF302418),
    primaryContainer = Color(0xFFE6D7BA), onPrimaryContainer = Color(0xFF493827),
    outlineVariant = Color(0xFFD1BE9F))
enum class AppTheme { LIGHT, DARK, SEPIA, SYSTEM }
enum class MainDestination(val label: String) { SEARCH("Ara"), RESEARCH("Araştır"), LIBRARY("Kütüphane"), MENU("Menü") }
enum class ActionState { READY, RUNNING, SUCCESS, FAILURE, DISABLED }

@Composable
fun MehazTheme(theme: AppTheme, systemDark: Boolean, content: @Composable () -> Unit) {
    val colors = when (theme) {
        AppTheme.LIGHT -> Light
        AppTheme.DARK -> Dark
        AppTheme.SEPIA -> Sepia
        AppTheme.SYSTEM -> if (systemDark) Dark else Light
    }
    // Task 1.1 supplies locally licensed Google Sans Flex, Amiri and Amiri Quran typography.
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun MehazFloatingDock(selected: MainDestination, onSelect: (MainDestination) -> Unit,
                      icon: @Composable (MainDestination, Boolean) -> Unit, modifier: Modifier = Modifier) {
    // OPAQUE fallback, intentionally not advertised as backdrop blur.
    Surface(modifier = modifier.fillMaxWidth().padding(horizontal = MehazDimens.dockMargin),
        shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            MainDestination.values().forEach { destination ->
                val active = destination == selected
                Surface(shape = RoundedCornerShape(50),
                    color = if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    contentColor = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).heightIn(min = 60.dp)
                        .semantics { this.selected = active }
                        .clickable(role = Role.Tab) { onSelect(destination) }) {
                    Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        icon(destination, active)
                        Text(destination.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun StatusAction(label: String, state: ActionState, onClick: () -> Unit, detail: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(onClick = onClick, enabled = state != ActionState.RUNNING && state != ActionState.DISABLED,
            modifier = Modifier.heightIn(min = MehazDimens.touch),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (state == ActionState.FAILURE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)) {
            if (state == ActionState.RUNNING) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(when (state) {
                ActionState.RUNNING -> "İşleniyor"
                ActionState.SUCCESS -> "✓ $label"
                ActionState.FAILURE -> "$label · Tekrar dene"
                else -> label
            })
        }
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
fun MehazCover(title: String, author: String, volume: String?, categoryColor: Color, modifier: Modifier = Modifier) {
    // Task 1.1: use Arabic font role when appropriate; deterministic shared decorative vector.
    Surface(modifier = modifier.aspectRatio(2f / 3f), shape = RoundedCornerShape(6.dp), color = categoryColor) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Text(title, color = Color(0xFFF5E9C9), fontSize = 14.sp, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Text(author, color = Color(0xFFF5E9C9), fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            volume?.let { Text(it, color = Color(0xFFD4B978), fontSize = 11.sp) }
        }
    }
}
