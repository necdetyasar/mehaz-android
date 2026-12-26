package tr.mehaz.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.ag.Yardimci
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.tercume.SaglayiciTarifi
import tr.mehaz.app.tercume.SohbetBicimi
import tr.mehaz.app.tercume.TercumeAyari
import tr.mehaz.app.tercume.TercumeServisi

/** Ayarlar › Tercüme (K99): yardımcı uygulama, sağlayıcı, anahtar ve modeller. */
@Composable
internal fun TercumeSayfasi() {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var surum by remember { mutableIntStateOf(0) }
    val saglayici = remember(surum) { TercumeAyari.secili(context) }
    val adres = remember(surum) { TercumeAyari.adres(context, saglayici) }
    val anahtarVar = remember(surum) { TercumeAyari.anahtarVar(context, saglayici) }
    val modeller = remember(surum) { TercumeAyari.modeller(context, saglayici) }
    val yardimci = remember(surum) { Yardimci.durum(context) }
    var adresAcik by remember { mutableStateOf(false) }
    var anahtarAcik by remember { mutableStateOf(false) }
    var modelAcik by remember { mutableStateOf(false) }
    var sunulan by remember(saglayici.kimlik) { mutableStateOf<List<String>?>(null) }
    var durum by remember(saglayici.kimlik) { mutableStateOf<String?>(null) }
    var hata by remember(saglayici.kimlik) { mutableStateOf(false) }
    var deneniyor by remember { mutableStateOf(false) }

    fun degisti() { TercumeServisi.ayarDegisti(); surum++ }
    fun dene(sonra: () -> Unit = {}) {
        if (deneniyor) return
        deneniyor = true
        kapsam.launch {
            val r = withContext(Dispatchers.IO) {
                TercumeAyari.baglantiDenemesi(context)?.let { (a, k) -> TercumeServisi.modelleriSor(context, a, k) } ?: Result.failure(java.io.IOException("Anahtar gir."))
            }
            deneniyor = false
            hata = r.isFailure
            durum = r.fold({ "Çalışıyor" }, { it.message ?: "Olmadı" })
            r.onSuccess { sunulan = it; sonra() }
        }
    }

    AyarGrubu({
        AyarSatiri(
            MehazIcons.dosya, "Me'haz Yardımcı",
            alt = when (yardimci) { Yardimci.Durum.HAZIR -> null; Yardimci.Durum.YOK -> "Kurulu değil"; Yardimci.Durum.YABANCI -> "Başka imzalı" },
            altRenk = MaterialTheme.colorScheme.error,
            onClick = { surum++ },
            sag = if (yardimci == Yardimci.Durum.HAZIR) ({ Icon(painterResource(MehazIcons.check), contentDescription = "Kurulu", tint = MaterialTheme.colorScheme.primary) }) else null,
        )
    })
    AyarGrubu(
        *listOfNotNull<@Composable () -> Unit>(
            {
                AcilirSecim("Sağlayıcı", saglayici.kimlik, TercumeAyari.saglayicilar(context).map { Secenek(it.kimlik, it.ad) }, onSec = { k ->
                    TercumeAyari.sec(context, TercumeAyari.saglayicilar(context).first { it.kimlik == k }); degisti()
                })
            },
            if (saglayici.kimlik == SaglayiciTarifi.OZEL) ({ AyarSatiri(null, "Adres", alt = adres.ifEmpty { "Yok" }, onClick = { adresAcik = true }) }) else null,
            { AyarSatiri(null, "Anahtar", alt = if (anahtarVar) "Kayıtlı" else "Yok", onClick = { anahtarAcik = true }) },
            { AyarSatiri(null, "Modeller", alt = modeller.joinToString(", ").ifEmpty { "Seç" }, onClick = if (anahtarVar && !deneniyor) ({ if (sunulan == null) dene { modelAcik = true } else modelAcik = true }) else null) },
            if (anahtarVar) ({ AyarSatiri(MehazIcons.pulse, "Dene", alt = if (deneniyor) "Deneniyor…" else durum, altRenk = if (hata && !deneniyor) MaterialTheme.colorScheme.error else null, onClick = { dene() }) }) else null,
        ).toTypedArray(),
    )
    Not("Okunan sayfanın metni bu sağlayıcıya gider", modifier = Modifier)

    if (adresAcik) YaziPenceresi("Adres", adres, "https://…/v1", gizli = false, not = null, onKapat = { adresAcik = false }) { y ->
        val d = SohbetBicimi.adresDuzelt(y) ?: return@YaziPenceresi "Adres geçersiz"
        TercumeAyari.adresYaz(context, d); adresAcik = false; degisti(); null
    }
    if (anahtarAcik) YaziPenceresi(
        "${saglayici.ad} anahtarı", "", "Yapıştır", gizli = true, not = saglayici.anahtarYeri,
        sil = if (anahtarVar) ({ TercumeAyari.anahtarYaz(context, saglayici, null); anahtarAcik = false; durum = null; degisti() }) else null,
        onKapat = { anahtarAcik = false },
    ) { y ->
        // Yapıştırılan anahtarda satır sonu ya da boşluk kalmasın.
        val a = y.filterNot { it.isWhitespace() }
        if (a.length < 8 || a.any { it.code !in 33..126 }) return@YaziPenceresi "Anahtar eksik"
        TercumeAyari.anahtarYaz(context, saglayici, a); anahtarAcik = false; degisti(); dene(); null
    }
    if (modelAcik) ModelSirasi(sunulan.orEmpty(), modeller, onKapat = { modelAcik = false }) { TercumeAyari.modellerYaz(context, saglayici, it); modelAcik = false; degisti() }
}

/** Tek yazı kutulu pencere; [onKaydet] hata iletisi döndürürse kutu açık kalır. */
@Composable
private fun YaziPenceresi(baslik: String, ilk: String, ipucu: String, gizli: Boolean, not: String?, sil: (() -> Unit)? = null, onKapat: () -> Unit, onKaydet: (String) -> String?) {
    var yazi by remember { mutableStateOf(ilk) }
    var hata by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text(baslik) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                not?.let { SelectionContainer { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                OutlinedTextField(
                    yazi, { yazi = it; hata = null }, singleLine = true, isError = hata != null, placeholder = { Text(ipucu) },
                    visualTransformation = if (gizli) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = if (gizli) KeyboardType.Password else KeyboardType.Uri),
                    supportingText = hata?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { hata = onKaydet(yazi) }, enabled = yazi.isNotBlank()) { Text("Kaydet") } },
        dismissButton = {
            if (sil != null) TextButton(onClick = sil) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = onKapat) { Text("Vazgeç") }
        },
    )
}

/** Denenecek modeller: dokunma sırası deneme sırasıdır; biri yoğunsa sıradakine geçilir. */
@Composable
private fun ModelSirasi(sunulan: List<String>, ilk: List<String>, onKapat: () -> Unit, onKaydet: (List<String>) -> Unit) {
    var secili by remember { mutableStateOf(ilk) }
    var ara by remember { mutableStateOf("") }
    val gorunen = remember(sunulan, ara) { (ilk + sunulan).distinct().filter { it.contains(ara.trim(), ignoreCase = true) } }
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("Modeller") },
        text = {
            Column {
                if (sunulan.size > 12) MehazSearchField(ara, { ara = it }, "Model ara", onSearch = {}, onClear = { ara = "" }, height = 48.dp)
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(gorunen, key = { it }) { m ->
                        val sira = secili.indexOf(m)
                        AyarSatiri(null, m, deger = if (sira >= 0) "${sira + 1}" else null, altRenk = MaterialTheme.colorScheme.primary, onClick = { secili = if (sira >= 0) secili - m else secili + m })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onKaydet(secili) }) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}
