package tr.mehaz.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Pil tasarrufu modu; değişince güncellenir. */
@Composable
fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var powerSave by remember { mutableStateOf(power.isPowerSaveMode) }
    DisposableEffect(power) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                powerSave = power.isPowerSaveMode
            }
        }
        context.registerReceiver(
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            Context.RECEIVER_NOT_EXPORTED,
        )
        powerSave = power.isPowerSaveMode
        onDispose { context.unregisterReceiver(receiver) }
    }
    return powerSave
}

/** Isı durumu (PowerManager.THERMAL_STATUS_*); değişince güncellenir. */
@Composable
fun rememberThermalStatus(): Int {
    val context = LocalContext.current
    val power = remember { context.getSystemService(PowerManager::class.java) }
    var status by remember { mutableIntStateOf(power.currentThermalStatus) }
    DisposableEffect(power) {
        val listener = PowerManager.OnThermalStatusChangedListener { status = it }
        power.addThermalStatusListener(context.mainExecutor, listener)
        onDispose { power.removeThermalStatusListener(listener) }
    }
    return status
}

/** Sistem ayarlarında animasyonlar kapalı mı (geliştirici/erişilebilirlik "animasyonları kaldır"). */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
