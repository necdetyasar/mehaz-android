package tr.mehaz.app.okuyucu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import tr.mehaz.app.ManaKutusu
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.mim.MimSohbet

/**
 * Okuyucuda seçilen Arapça metnin Manası (1.24.0, K66): alttan açılan panel. Üstte seçilen asıl metin (kitaptan),
 * altında Mana kutusu (kaynak kartındakiyle aynı; "Mim tercümesi · kaynak değil" etiketli, kaydedilmez).
 * [anahtar] Mana sonucunu tutar; sonuç kapanınca ([MimSohbet.aracKapat]) panel de kapanır.
 */
@Composable
fun OkuyucuManaPaneli(anahtar: String, secilen: String, onKapat: () -> Unit) {
    val yukseklik = LocalConfiguration.current.screenHeightDp
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().heightIn(max = (yukseklik * 0.6f).dp),
        ) {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(MehazTokens.Space.L.dp),
                verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Seçilen metin", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        if (MimSohbet.aracAnahtari == anahtar) MimSohbet.aracDurdur()
                        MimSohbet.aracKapat(anahtar)
                        onKapat()
                    }) { Text("Kapat") }
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(secilen, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                }
                ManaKutusu(anahtar, okuyucuda = true)
            }
        }
    }
}
