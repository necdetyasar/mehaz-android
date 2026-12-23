package tr.mehaz.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.hatirlatma.BildirimDenemesi
import tr.mehaz.app.hatirlatma.DenemeKaydi

/** Ayarlar › Bildirimler (3.3.1, K85, K86): izinler ve bildirim denemesi (hatırlatma vaktinde geliyor mu, telefonda ölçülür). */
@Composable
internal fun BildirimlerSayfasi() {
    val context = LocalContext.current
    var simdi by remember { mutableStateOf(System.currentTimeMillis()) }
    var acik by remember { mutableStateOf(BildirimDenemesi.bildirimAcik(context)) }
    var tam by remember { mutableStateOf(BildirimDenemesi.tamVar(context)) }
    LaunchedEffect(Unit) {
        BildirimDenemesi.yukle(context)
        // İzin ayarından dönünce ve vakit geçtikçe satırlar yenilenir.
        while (true) {
            simdi = System.currentTimeMillis()
            acik = BildirimDenemesi.bildirimAcik(context)
            tam = BildirimDenemesi.tamVar(context)
            delay(1_000)
        }
    }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        // Daha önce reddedildiyse Android pencere açmaz; ayar sayfası açılır.
        if (!verildi) git(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
    val l = BildirimDenemesi.anlar

    AyarBasligi("İzinler")
    AyarGrubu(
        {
            AyarSatiri(
                MehazIcons.info, "Bildirim", deger = if (acik) "Açık" else "Kapalı",
                altRenk = if (acik) null else MaterialTheme.colorScheme.error,
                onClick = if (acik) null else ({ izin.launch(android.Manifest.permission.POST_NOTIFICATIONS) }),
            )
        },
        {
            AyarSatiri(
                MehazIcons.history, "Tam vakit", deger = if (tam) "Açık" else "Kapalı",
                onClick = { git(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) },
            )
        },
    )
    AyarBasligi("Mim")
    val soz = tr.mehaz.app.hatirlatma.SozHatirlatma
    AyarGrubu({
        AyarSatiri(null, "Söz bildirimi", alt = "Söz verdiğin günün akşamı", onClick = { soz.degistir(context, !soz.acik) }, sag = { androidx.compose.material3.Switch(checked = soz.acik, onCheckedChange = null) })
    })
    AyarBasligi(if (l.isEmpty() || DenemeKaydi.bittiMi(l, simdi)) "Deneme" else "Deneme sürüyor")
    if (l.isEmpty()) {
        Button(onClick = { BildirimDenemesi.baslat(context) }, enabled = acik, modifier = Modifier.fillMaxWidth()) { Text("Denemeyi başlat") }
        Not("Dört bildirim, son biri yarın 08.30'da. Başlatınca uygulamayı kapat.")
        return
    }
    AyarGrubuListe(l) { a -> AyarSatiri(null, DenemeKaydi.saat(a.plan), alt = DenemeKaydi.sonuc(a, simdi)) }
    if (DenemeKaydi.sorunVar(l, simdi)) {
        Not("Geç kalan var. İkisini aç, yeniden dene.")
        AyarGrubu(
            {
                AyarSatiri(MehazIcons.refresh, "Otomatik başlatma", onClick = {
                    val xiaomi = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
                    if (!dene(context, xiaomi)) uygulamaBilgisi(context)
                })
            },
            { AyarSatiri(MehazIcons.pulse, "Pil tasarrufu", deger = "Kısıtlama yok", onClick = { uygulamaBilgisi(context) }) },
        )
    }
    OutlinedButton(
        onClick = {
            val metin = l.joinToString("\n") { "${DenemeKaydi.saat(it.plan)} · ${DenemeKaydi.sonuc(it, simdi)}" }
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Bildirim denemesi", metin))
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Sonucu kopyala") }
    OutlinedButton(onClick = { BildirimDenemesi.bitir(context) }, modifier = Modifier.fillMaxWidth()) { Text("Sıfırla") }
}

private fun dene(c: Context, i: Intent): Boolean = runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

private fun uygulamaBilgisi(c: Context) = dene(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))

private fun git(c: Context, i: Intent) { if (!dene(c, i)) uygulamaBilgisi(c) }
