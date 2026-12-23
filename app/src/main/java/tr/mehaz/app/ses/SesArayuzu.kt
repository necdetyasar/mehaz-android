package tr.mehaz.app.ses

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller

/** Uygulamadan çıkılınca: mikrofon ve ses kapanır. Yarım kalan söz kutuya yazılır, kaybolmaz. */
internal fun sesiKapat() {
    SesliKonusma.dur()
    Dinleyici.bitir()
    Seslendirici.sus()
}

/** Ses açıkken ekran kapanmaz (3.4.0, K90). Ana ekranda bir kez durur. */
@Composable
internal fun SesBekcisi() {
    val context = LocalContext.current
    val view = LocalView.current
    val acik = Dinleyici.hal != Dinleyici.Hal.KAPALI || Seslendirici.okunan != null || SesliKonusma.acik
    DisposableEffect(view, acik) {
        view.keepScreenOn = acik
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(Unit) { Modeller.yukle(context) }
    val h = Seslendirici.hata
    LaunchedEffect(h) { if (h != null) Toast.makeText(context, h, Toast.LENGTH_SHORT).show() }
}

/** Mikrofon ilk kez basılınca izin istenir; [is_] izin varsa çalışır. */
@Composable
internal fun mikrofonIzniyle(is_: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val guncel by rememberUpdatedState(is_)
    var ret by remember { mutableStateOf(false) }
    val iste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) guncel() else ret = true }
    if (ret) AlertDialog(
        onDismissRequest = { ret = false }, title = { Text("Mikrofon izni kapalı") }, text = { Text("Söylediğini yazabilmek için mikrofon izni gerekir. Ses kaydedilmez.") },
        confirmButton = {
            TextButton(onClick = {
                ret = false
                runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))) }
            }) { Text("İzni aç") }
        },
        dismissButton = { TextButton(onClick = { ret = false }) { Text("Vazgeç") } },
    )
    return { if (Dinleyici.izinVar(context)) guncel() else iste.launch(Manifest.permission.RECORD_AUDIO) }
}

/** Gerekli model eklenmemiş ya da pasifse: düğme Modeller'i açar. */
@Composable
internal fun ModelGerek(roller: List<ModelRolu>, onModeller: () -> Unit, onKapat: () -> Unit) {
    val eksik = roller.filter { it !in Modeller.secili }
    val ekli = Modeller.liste.orEmpty().map { it.rol }
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text(if (eksik.all { it in ekli }) "Model pasif" else "Model gerekli") },
        text = { Text(eksik.joinToString("\n") { it.ad }) },
        confirmButton = { TextButton(onClick = { onKapat(); onModeller() }) { Text("Modeller") } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}

/**
 * Yazı kutusunun mikrofonu (3.4.0, K90): bas, konuş, yeniden bas. Söylenen kutuya yazılır; gönderen kullanıcıdır.
 * Dinlerken simge dolar ve sesle büyür.
 */
@Composable
internal fun MikrofonDugmesi(sahip: Any, boy: Dp, yazi: String, onYazi: (String) -> Unit, onModeller: () -> Unit, rol: ModelRolu = ModelRolu.DINLEME, dil: String? = null) {
    val context = LocalContext.current
    val r = MaterialTheme.colorScheme
    val guncel by rememberUpdatedState(onYazi)
    val simdiki by rememberUpdatedState(yazi)
    var once by remember { mutableStateOf("") }
    var gerek by remember { mutableStateOf(false) }
    val benim = Dinleyici.sahip == sahip
    val metin = Dinleyici.metin
    LaunchedEffect(benim, metin) { if (benim && metin.isNotEmpty()) guncel(SesMetni.birlestir(once, metin)) }
    DisposableEffect(sahip) { onDispose { Dinleyici.iptal(sahip) } }
    val basla = mikrofonIzniyle {
        once = simdiki
        Dinleyici.basla(context, rol, sahip, kendiBitsin = false, dil = dil) { soz, hata ->
            if (soz.isNotBlank()) guncel(SesMetni.birlestir(once, soz))
            if (hata != null) Toast.makeText(context, hata, Toast.LENGTH_SHORT).show()
        }
    }
    Box(
        Modifier.size(boy)
            .drawBehind { if (benim && Dinleyici.hal == Dinleyici.Hal.DINLIYOR) drawCircle(r.primary.copy(alpha = 0.25f), radius = size.minDimension / 2 * (0.75f + 0.4f * Dinleyici.seviye)) }
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                when {
                    benim -> Dinleyici.bitir()
                    Modeller.liste != null && rol !in Modeller.secili -> gerek = true
                    else -> basla()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (benim && Dinleyici.hal == Dinleyici.Hal.YAZIYOR) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Icon(painterResource(MehazIcons.mic), contentDescription = if (benim) "Dinlemeyi bitir" else "Konuşarak yaz", tint = if (benim) r.primary else r.onSurface, modifier = Modifier.size(22.dp))
    }
    if (gerek) ModelGerek(listOf(rol), onModeller) { gerek = false }
}

/** Metnin yanındaki "Dinle" / "Sus". Okunmaya hazırlanırken döner. */
@Composable
internal fun DinleDugmesi(kimlik: Any, metin: String, dil: String, onModeller: () -> Unit) {
    val context = LocalContext.current
    val r = MaterialTheme.colorScheme
    var gerek by remember { mutableStateOf(false) }
    val benim = Seslendirici.okunan == kimlik
    Box(
        Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button) {
            if (Modeller.liste != null && ModelRolu.SES !in Modeller.secili) gerek = true else Seslendirici.oku(context, kimlik, metin, dil)
        },
        contentAlignment = Alignment.Center,
    ) {
        if (benim && Seslendirici.hazirlaniyor) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        else Icon(painterResource(if (benim) MehazIcons.close else MehazIcons.ses), contentDescription = if (benim) "Sus" else "Dinle", tint = if (benim) r.primary else r.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
    if (gerek) ModelGerek(listOf(ModelRolu.SES), onModeller) { gerek = false }
}
