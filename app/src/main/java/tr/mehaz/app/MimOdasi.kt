package tr.mehaz.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import tr.mehaz.app.core.designsystem.MehazFonts
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.mim.KonusServisi
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.ses.Dinleyici
import tr.mehaz.app.ses.ModelGerek
import tr.mehaz.app.ses.SesMetni
import tr.mehaz.app.ses.SesliKonusma
import tr.mehaz.app.ses.mikrofonIzniyle
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import tr.mehaz.app.core.designsystem.MimRenkleri
import tr.mehaz.app.core.designsystem.MimTemasi

/** Mim'in odası (3.3.2, K87): zemin ekranın tamamını kaplar, çubuk simgeleri açık renktir. [isikli]: açılış ve ses ekranı. */
@Composable
internal fun MimOdasi(isikli: Boolean, icerik: @Composable BoxScope.() -> Unit) {
    val etkinlik = androidx.activity.compose.LocalActivity.current
    val view = LocalView.current
    DisposableEffect(etkinlik) {
        val k = etkinlik?.window?.let { WindowCompat.getInsetsController(it, view) }
        val ust = k?.isAppearanceLightStatusBars
        val alt = k?.isAppearanceLightNavigationBars
        k?.isAppearanceLightStatusBars = false
        k?.isAppearanceLightNavigationBars = false
        onDispose {
            if (ust != null) k?.isAppearanceLightStatusBars = ust
            if (alt != null) k?.isAppearanceLightNavigationBars = alt
        }
    }
    MimTemasi {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val r = MimRenkleri
                if (isikli) {
                    drawRect(Brush.verticalGradient(0f to r.ust, 0.62f to r.orta, 1f to r.alt))
                    drawRect(Brush.radialGradient(listOf(r.vurgu.copy(alpha = 0.20f), Color.Transparent), center = Offset(size.width / 2, size.height * 0.36f), radius = size.width * 0.75f))
                } else {
                    drawRect(Brush.verticalGradient(listOf(r.ust, r.sohbetAlt)))
                    drawRect(Brush.radialGradient(listOf(r.vurgu.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width / 2, 0f), radius = size.width * 0.9f))
                }
            },
            content = icerik,
        )
    }
}

/** Sesli konuşma (3.4.0, K90): girince dinler, susunca Mim cevap verir. Daireye dokunmak keser ve yeniden dinler. */
@Composable
internal fun ColumnScope.SesEkrani(onModeller: () -> Unit, onGeri: () -> Unit) {
    val context = LocalContext.current
    val r = MaterialTheme.colorScheme
    val s = SesliKonusma
    val dinle = mikrofonIzniyle { s.dokun(context) }
    val hazir = Modeller.liste != null
    val eksik = hazir && ROLLER.any { it !in Modeller.secili }
    DisposableEffect(Unit) { s.ac(); onDispose { s.kapat(sus = !s.yaziyaDon) } }
    LaunchedEffect(hazir) { if (hazir && !eksik && s.hal == SesliKonusma.Hal.BEKLIYOR) dinle() }
    val d = KonusServisi.durum
    LaunchedEffect(d) { s.izle(d) }
    LaunchedEffect(s.yaziyaDon) { if (s.yaziyaDon) onGeri() }
    if (eksik) ModelGerek(ROLLER, onModeller, onGeri)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        YuvarlakDugme(MehazIcons.arrowLeft, "Geri", onGeri)
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp, Alignment.CenterVertically)) {
        // Dinlerken halkalar sesle, Mim okurken kendiliğinden büyür.
        val hedef = when (s.hal) {
            SesliKonusma.Hal.DINLIYOR -> 0.94f + 0.12f * Dinleyici.seviye
            SesliKonusma.Hal.OKUYOR -> 1.05f
            else -> 0.94f
        }
        val olcek by animateFloatAsState(hedef, label = "ses")
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(top = MehazTokens.Space.XL.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = s.hal.ad, enabled = !eksik) { dinle() },
        ) {
            Surface(shape = CircleShape, color = MimRenkleri.vurgu.copy(alpha = 0.05f), modifier = Modifier.size(300.dp).graphicsLayer { scaleX = olcek; scaleY = olcek }) {}
            Surface(shape = CircleShape, color = MimRenkleri.vurgu.copy(alpha = 0.08f), modifier = Modifier.size(252.dp).graphicsLayer { scaleX = olcek; scaleY = olcek }) {}
            Surface(shape = CircleShape, color = r.surface, border = BorderStroke(1.dp, MimRenkleri.vurgu.copy(alpha = 0.3f)), modifier = Modifier.size(208.dp)) {}
            Icon(painterResource(MehazIcons.mimHarf), contentDescription = null, tint = r.onBackground, modifier = Modifier.size(92.dp))
        }
        val asama = KonusServisi.asama?.takeIf { s.hal == SesliKonusma.Hal.DUSUNUYOR }
        Text(s.hata ?: asama ?: s.hal.ad, style = MaterialTheme.typography.bodyMedium, color = r.onSurfaceVariant)
        val yazi = if (s.hal == SesliKonusma.Hal.DINLIYOR || s.hal == SesliKonusma.Hal.YAZIYOR) SesMetni.birlestir("", Dinleyici.metin) else s.soz
        Text(yazi, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.XL.dp), horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp, Alignment.CenterHorizontally)) {
        BuyukDugme(MehazIcons.yazi, "Yazıya dön", dolu = false, onGeri)
        BuyukDugme(if (s.hal == SesliKonusma.Hal.DINLIYOR) MehazIcons.check else MehazIcons.mic, if (s.hal == SesliKonusma.Hal.DINLIYOR) "Bitti" else "Konuş", dolu = true) { if (!eksik) dinle() }
    }
}

private val ROLLER = listOf(ModelRolu.DIL, ModelRolu.DINLEME, ModelRolu.SES)

@Composable
private fun BuyukDugme(simge: Int, ad: String, dolu: Boolean, onClick: () -> Unit) {
    val r = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape, color = if (dolu) r.primary else r.surface, border = if (dolu) null else BorderStroke(1.dp, r.outline),
        modifier = Modifier.size(64.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = ad, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(painterResource(simge), contentDescription = ad, tint = if (dolu) r.onPrimary else r.onSurface, modifier = Modifier.size(26.dp)) }
    }
}
