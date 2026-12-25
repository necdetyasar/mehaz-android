package tr.mehaz.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.hatirlatma.BildirimIzni
import tr.mehaz.app.hatirlatma.MimHatirlatma
import tr.mehaz.app.hatirlatma.SozHatirlatma
import tr.mehaz.app.mim.MimIsKurali

/** Ayarlar › Bildirimler (3.3.1, K86; 3.5.0, K92: deneme kaldırıldı): izinler ve Söz bildirimi. */
@Composable
internal fun BildirimlerSayfasi() {
    val context = LocalContext.current
    var acik by remember { mutableStateOf(BildirimIzni.acik(context)) }
    var tam by remember { mutableStateOf(BildirimIzni.tamVakit(context)) }
    LaunchedEffect(Unit) {
        // İzin ayarından dönünce satırlar yenilenir.
        while (true) {
            acik = BildirimIzni.acik(context)
            tam = BildirimIzni.tamVakit(context)
            delay(1_000)
        }
    }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        acik = verildi
        // İki kez reddedilince Android pencereyi göstermez: ayar sayfası açılır.
        if (!verildi) git(context, bildirimAyari(context))
    }
    val izinler = buildList<@Composable () -> Unit> {
        add {
            AyarSatiri(
                MehazIcons.info, "Bildirim",
                // Açılan izni yalnız telefon kapatabilir: kapatırken telefonun sayfası açılır (3.7.0, K94).
                onClick = { if (acik) git(context, bildirimAyari(context)) else izin.launch(android.Manifest.permission.POST_NOTIFICATIONS) },
                sag = { Switch(checked = acik, onCheckedChange = null) },
            )
        }
        add {
            AyarSatiri(
                MehazIcons.history, "Tam vakit", sag = { Switch(checked = tam, onCheckedChange = null) },
                onClick = { git(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) },
            )
        }
        // Xiaomi bu ikisi kapalıyken uygulamayı uyutur, bildirim geç gelir. Telefon durumlarını uygulamaya söylemez.
        if (Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)) {
            add {
                AyarSatiri(MehazIcons.refresh, "Otomatik başlatma", onClick = {
                    val xiaomi = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
                    if (!dene(context, xiaomi)) uygulamaBilgisi(context)
                }, ileri = true)
            }
            add { AyarSatiri(MehazIcons.pulse, "Pil kısıtı", onClick = { uygulamaBilgisi(context) }, ileri = true) }
        }
    }
    AyarBasligi("İzinler")
    AyarGrubu(*izinler.toTypedArray())
    val kurulu = MimHatirlatma.liste
    if (kurulu.isNotEmpty()) {
        AyarBasligi("Hatırlatmalar")
        AyarGrubu(*kurulu.map<MimHatirlatma.Kayit, @Composable () -> Unit> { k ->
            {
                AyarSatiri(
                    if (k.uyandir) MehazIcons.history else MehazIcons.info, k.ne.ifEmpty { if (k.uyandir) "Uyandırma" else "Hatırlatma" }, alt = MimIsKurali.vakitYazisi(k.an, k.tekrar),
                    sag = { MehazIconButton(MehazIcons.trash, "Sil") { MimHatirlatma.sil(context, k.id) } },
                )
            }
        }.toTypedArray())
    }
    AyarBasligi("Mim")
    AyarGrubu({
        AyarSatiri(null, "Söz bildirimi", alt = "Söz verdiğin günün akşamı", onClick = { SozHatirlatma.degistir(context, !SozHatirlatma.acik) }, sag = { Switch(checked = SozHatirlatma.acik, onCheckedChange = null) })
    })
}

private fun bildirimAyari(c: Context) = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)

private fun dene(c: Context, i: Intent): Boolean = runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

private fun uygulamaBilgisi(c: Context) = dene(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))

private fun git(c: Context, i: Intent) { if (!dene(c, i)) uygulamaBilgisi(c) }
