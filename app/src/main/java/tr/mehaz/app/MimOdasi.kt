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

/** Sesli konuşmanın önizlemesi: ses alınmaz, hiçbir şey kaydedilmez. 3.4'te çalışır. */
@Composable
internal fun ColumnScope.SesOnizlemesi(onGeri: () -> Unit) {
    val context = LocalContext.current
    val r = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        YuvarlakDugme(MehazIcons.arrowLeft, "Geri", onGeri)
        Spacer(Modifier.weight(1f))
        OnizlemeEtiketi(Surum.V3_4)
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp, Alignment.CenterVertically)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = MehazTokens.Space.XL.dp)) {
            Surface(shape = CircleShape, color = MimRenkleri.vurgu.copy(alpha = 0.05f), modifier = Modifier.size(300.dp)) {}
            Surface(shape = CircleShape, color = MimRenkleri.vurgu.copy(alpha = 0.08f), modifier = Modifier.size(252.dp)) {}
            Surface(shape = CircleShape, color = r.surface, border = BorderStroke(1.dp, MimRenkleri.vurgu.copy(alpha = 0.3f)), modifier = Modifier.size(208.dp)) {}
            Icon(painterResource(MehazIcons.mimHarf), contentDescription = null, tint = r.onBackground, modifier = Modifier.size(92.dp))
        }
        Text("Dinliyor", style = MaterialTheme.typography.bodyMedium, color = r.onSurfaceVariant)
        OrnekEtiketi()
        Text("Bugün biraz yorgunum, nereden başlasak bilmiyorum", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 300.dp))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.XL.dp), horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.XL.dp, Alignment.CenterHorizontally)) {
        BuyukDugme(MehazIcons.yazi, "Yazıya dön", dolu = false, onGeri)
        BuyukDugme(MehazIcons.mic, "Dinle", dolu = true) { gelecekUyarisi(context, Surum.V3_4) }
        BuyukDugme(MehazIcons.close, "Kapat", dolu = false, onGeri)
    }
}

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

/** Arapça dersinin önizlemesi: sabit örnek konuşma. 3.5'te hazır ders ve kullanıcının kendi kitabıyla çalışır. */
@Composable
internal fun ColumnScope.DersOnizlemesi(onGeri: () -> Unit) {
    val r = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), modifier = Modifier.fillMaxWidth()) {
        YuvarlakDugme(MehazIcons.arrowLeft, "Geri", onGeri)
        Text("Arapça", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        OnizlemeEtiketi(Surum.V3_5)
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = MehazTokens.Space.XL.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp, Alignment.Bottom)) {
        OrnekEtiketi()
        Text("Dün selamlaşmayı bitirdik. Bugün “bu kimin?” demeyi öğrenelim. Şunu oku:", style = MaterialTheme.typography.bodyLarge)
        Surface(shape = RoundedCornerShape(MehazTokens.Radius.CARD.dp), color = r.surface, border = BorderStroke(1.dp, r.outline), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(MehazTokens.Space.L.dp)) {
                Text("هٰذَا كِتَابُ الطَّالِبِ", style = ARAPCA, modifier = Modifier.fillMaxWidth())
                Text("Bu, öğrencinin kitabıdır.", style = MaterialTheme.typography.bodyMedium, color = r.onSurfaceVariant)
            }
        }
        Text("Şimdi sen “Bu, öğretmenin kitabıdır” de.", style = MaterialTheme.typography.bodyLarge)
        Surface(shape = RoundedCornerShape(20.dp), color = r.surface, border = BorderStroke(1.dp, r.outline), modifier = Modifier.align(Alignment.End)) {
            Text("هٰذَا كِتَابُ الْمُعَلِّمُ", style = ARAPCA, modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp))
        }
        Text("Çok yaklaştın, son hareke esre olacak:", style = MaterialTheme.typography.bodyLarge)
        Text("الْمُعَلِّمِ", style = ARAPCA, modifier = Modifier.fillMaxWidth())
    }
}

private val ARAPCA = TextStyle(fontFamily = MehazFonts.arabic, fontSize = 28.sp, lineHeight = 48.sp, textDirection = TextDirection.Rtl)
