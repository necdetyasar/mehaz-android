package tr.mehaz.app.feature.hifz

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazFonts
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.domain.hifz.AyetGosterimi
import tr.mehaz.app.domain.hifz.KuranMetni
import tr.mehaz.app.domain.hifz.MushafBilgisi
import tr.mehaz.app.domain.hifz.MushafSecimi

private sealed interface Yukleme {
    data object Yukleniyor : Yukleme
    data class Hazir(val ayetler: List<KuranMetni.Ayet>, val besmele: String?) : Yukleme
    data class Hata(val mesaj: String) : Yukleme
}

/**
 * Ayet görünümü (Görev 5.1; EKRANLAR.md › Hıfz › Ezber'in metin kısmı): sure, cüz veya sayfa seçilir, ayetler
 * Amiri Quran ile sağdan sola gösterilir. Metin veritabanından gelir ve olduğu gibi gösterilir; ayet sonu
 * işareti ve besmele satırı yalnız gösterimdir ([AyetGosterimi]).
 *
 * @param ayetleriGetir verilen sıra aralığındaki ayetler; arka planda (IO) çağrılır.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyetGorunumu(
    ayetleriGetir: (IntRange) -> List<KuranMetni.Ayet>,
    modifier: Modifier = Modifier,
    altBosluk: PaddingValues = PaddingValues(0.dp),
) {
    var secimMetni by rememberSaveable { mutableStateOf(MushafSecimi.BASLANGIC.yaz()) }
    val secim = MushafSecimi.oku(secimMetni) ?: MushafSecimi.BASLANGIC
    val liste = rememberLazyListState()
    val kapsam = rememberCoroutineScope()
    // Başa kaydırma yalnız kullanıcı seçimi değiştirince (ekran döndürülünce okunan yer korunur).
    val sec: (MushafSecimi) -> Unit = {
        secimMetni = it.yaz()
        kapsam.launch { liste.scrollToItem(0) }
    }
    var seciciAcik by rememberSaveable { mutableStateOf(false) }

    val besmeleOnbellek = remember { arrayOfNulls<String>(1) }
    val yukleme by produceState<Yukleme>(Yukleme.Yukleniyor, secim) {
        value = Yukleme.Yukleniyor
        value = withContext(Dispatchers.IO) {
            try {
                val besmele = besmeleOnbellek[0] ?: ayetleriGetir(1..1).firstOrNull()?.metin?.also { besmeleOnbellek[0] = it }
                Yukleme.Hazir(ayetleriGetir(secim.aralik), besmele)
            } catch (e: KuranMetni.MetinBozukHatasi) {
                Yukleme.Hata(e.message ?: "Metin bozuk.")
            } catch (e: Exception) {
                Yukleme.Hata("Ayetler okunamadı: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }


    Column(modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val turler = MushafSecimi.Tur.entries
            turler.forEachIndexed { i, t ->
                SegmentedButton(
                    selected = secim.tur == t,
                    onClick = { sec(secim.turDegistir(t)) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = turler.size),
                ) { Text(t.ad) }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.S.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { secim.onceki?.let(sec) }, enabled = secim.onceki != null) { Text("‹ Önceki") }
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .clickable(role = Role.Button, onClickLabel = "${secim.tur.ad} seç") { seciciAcik = true },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(secim.baslik + " ▾", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(secim.altBilgi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { secim.sonraki?.let(sec) }, enabled = secim.sonraki != null) { Text("Sonraki ›") }
        }

        when (val y = yukleme) {
            Yukleme.Yukleniyor -> Text(
                "Yükleniyor…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(MehazTokens.Space.L.dp),
            )
            is Yukleme.Hata -> Text(
                y.mesaj,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(MehazTokens.Space.L.dp),
            )
            is Yukleme.Hazir -> LazyColumn(
                state = liste,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = altBosluk,
            ) {
                items(y.ayetler, key = { it.sira }) { a ->
                    Column {
                        if (a.ayet == 1) SureBasligi(a.sure, a.metin, y.besmele)
                        AyetSatiri(a, y.besmele)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }

    if (seciciAcik) {
        Secici(secim, onSec = { sec(it); seciciAcik = false }, onKapat = { seciciAcik = false })
    }
}

private val kuranYazisi = TextStyle(
    fontFamily = MehazFonts.quran,
    fontSize = 26.sp,
    lineHeight = 52.sp,
    textDirection = TextDirection.Rtl,
    textAlign = TextAlign.Start,
)

@Composable
private fun SureBasligi(sure: Int, ilkAyet: String, besmele: String?) {
    val s = MushafBilgisi.sure(sure)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(top = MehazTokens.Space.M.dp, bottom = MehazTokens.Space.S.dp),
    ) {
        Column(
            Modifier.padding(MehazTokens.Space.M.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("سورة ${s.arapcaAd}", style = kuranYazisi.copy(fontSize = 24.sp, lineHeight = 40.sp, textAlign = TextAlign.Center))
            Text(
                "${s.no}. ${s.turkceAd} Sûresi · ${s.ayetSayisi} ayet · ${if (s.medeni) "Medenî" else "Mekkî"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (besmele != null && AyetGosterimi.besmeleSatiriGoster(sure, ilkAyet, besmele)) {
        Text(
            besmele,
            style = kuranYazisi.copy(textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.S.dp),
        )
    }
}

@Composable
private fun AyetSatiri(a: KuranMetni.Ayet, besmele: String?) {
    Column(Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.S.dp)) {
        Text(
            "${a.sure}:${a.ayet} · Cüz ${a.cuz} · Sayfa ${a.sayfa}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
                buildAnnotatedString {
                    append(AyetGosterimi.metin(a.sure, a.ayet, a.metin, besmele))
                    append(" ")
                    append(AyetGosterimi.ayetSonu(a.ayet))
                },
                style = kuranYazisi.copy(color = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Sure ve cüz listeden, sayfa numarayla seçilir. */
@Composable
private fun Secici(secim: MushafSecimi, onSec: (MushafSecimi) -> Unit, onKapat: () -> Unit) {
    when (secim.tur) {
        MushafSecimi.Tur.SAYFA -> {
            var yazi by rememberSaveable { mutableStateOf(secim.no.toString()) }
            val no = yazi.toIntOrNull()?.takeIf { it in 1..MushafBilgisi.SAYFA_SAYISI }
            AlertDialog(
                onDismissRequest = onKapat,
                title = { Text("Sayfaya git") },
                text = {
                    OutlinedTextField(
                        value = yazi,
                        onValueChange = { v -> yazi = v.filter { it.isDigit() }.take(3) },
                        label = { Text("Sayfa (1–${MushafBilgisi.SAYFA_SAYISI})") },
                        isError = yazi.isNotEmpty() && no == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { no?.let { onSec(MushafSecimi(MushafSecimi.Tur.SAYFA, it)) } }, enabled = no != null) { Text("Git") }
                },
                dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
            )
        }
        else -> AlertDialog(
            onDismissRequest = onKapat,
            title = { Text(if (secim.tur == MushafSecimi.Tur.SURE) "Sure seç" else "Cüz seç") },
            text = {
                val liste = rememberLazyListState(initialFirstVisibleItemIndex = (secim.no - 3).coerceAtLeast(0))
                LazyColumn(state = liste, modifier = Modifier.heightIn(max = 420.dp)) {
                    items((1..secim.tur.adet).toList()) { n ->
                        val s = MushafSecimi(secim.tur, n)
                        Text(
                            s.baslik,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (n == secim.no) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                                .clickable(role = Role.Button) { onSec(s) }
                                .padding(vertical = MehazTokens.Space.M.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = onKapat) { Text("Kapat") } },
        )
    }
}
