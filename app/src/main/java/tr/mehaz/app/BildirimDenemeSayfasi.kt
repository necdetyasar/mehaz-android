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

/** Ayarlar › Mim › Bildirim denemesi (3.3.1, K85): hatırlatma vaktinde geliyor mu, telefonda ölçülür. */
@Composable
internal fun BildirimDenemeSayfasi() {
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

    Not("Hatırlatmalar vaktinde geliyor mu, önce bunu ölçelim. Dört bildirim denenir: 10 dakika, 1 saat, 3 saat sonra ve yarın sabah 08.30'da.")
    AyarBasligi("İzinler")
    AyarGrubu(
        {
            AyarSatiri(
                MehazIcons.info, "Bildirim", alt = if (acik) "Açık" else "Kapalı; deneme için gerekli, dokunup aç",
                altRenk = if (acik) null else MaterialTheme.colorScheme.error,
                onClick = if (acik) null else ({ izin.launch(android.Manifest.permission.POST_NOTIFICATIONS) }),
            )
        },
        {
            AyarSatiri(
                MehazIcons.history, "Tam vakit (alarm)", alt = if (tam) "Açık" else "Kapalı; açarsan iki yol birden ölçülür",
                onClick = { git(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) },
            )
        },
    )
    if (l.isEmpty()) {
        Button(onClick = { BildirimDenemesi.baslat(context) }, enabled = acik, modifier = Modifier.fillMaxWidth()) { Text("Denemeyi başlat") }
        Not("Başlattıktan sonra uygulamayı son uygulamalardan kapat ve telefonu her zamanki gibi kullan. Gece 22.00–07.00 arasında bildirim çıkmaz, yalnız vardığı an yazılır.")
        return
    }
    AyarBasligi(if (DenemeKaydi.bittiMi(l, simdi)) "Sonuç" else "Deneme sürüyor")
    AyarGrubuListe(l) { a -> AyarSatiri(null, DenemeKaydi.saat(a.plan), alt = DenemeKaydi.sonuc(a, simdi)) }
    if (DenemeKaydi.sorunVar(l, simdi)) {
        Not("Geç kalan ya da gelmeyen var. Xiaomi uygulamayı uyutmuş olabilir. Aşağıdaki iki ayarı aç, sonra denemeyi yeniden başlat.")
        AyarGrubu(
            {
                AyarSatiri(MehazIcons.refresh, "Otomatik başlatma", alt = "Listede Me'haz'ı bul, aç", onClick = {
                    val xiaomi = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
                    if (!dene(context, xiaomi)) uygulamaBilgisi(context)
                })
            },
            { AyarSatiri(MehazIcons.pulse, "Pil tasarrufu", alt = "Uygulama bilgisi › Pil tasarrufu › Kısıtlama yok", onClick = { uygulamaBilgisi(context) }) },
        )
    }
    OutlinedButton(
        onClick = {
            val metin = l.joinToString("\n") { "${DenemeKaydi.saat(it.plan)} · ${DenemeKaydi.sonuc(it, simdi)}" }
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Bildirim denemesi", metin))
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Sonucu kopyala") }
    OutlinedButton(onClick = { BildirimDenemesi.bitir(context) }, modifier = Modifier.fillMaxWidth()) { Text("Denemeyi bitir ve sıfırla") }
}

private fun dene(c: Context, i: Intent): Boolean = runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

private fun uygulamaBilgisi(c: Context) = dene(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))

private fun git(c: Context, i: Intent) { if (!dene(c, i)) uygulamaBilgisi(c) }
