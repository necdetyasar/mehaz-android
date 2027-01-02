package tr.mehaz.app

import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import tr.mehaz.app.core.designsystem.MehazMenuOgesi
import tr.mehaz.app.core.designsystem.MehazMenu
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.MehazPencere
import tr.mehaz.app.yz.ModelArama
import tr.mehaz.app.yz.ModelArama.Uygunluk
import tr.mehaz.app.yz.TelefonDosyasi
import tr.mehaz.app.yz.TelefonModeli

/** Telefondaki ya da inmekte olan modelin satırı. [etkin]: yapay zekâ sağlayıcısı yok, işi seçili model görüyor. */
@Composable
internal fun TelefonSatiri(m: TelefonDosyasi, etkin: Boolean) {
    val context = LocalContext.current
    val suren = TelefonModeli.suren?.takeIf { it.model.ozet == m.ozet }
    val hata = TelefonModeli.hata?.takeIf { it.first == m.ozet }?.second
    val secili = remember(TelefonModeli.surum) { TelefonModeli.secili(context)?.ozet == m.ozet }
    var menu by remember { mutableStateOf(false) }
    Box {
        Column {
            AyarSatiri(
                null, m.ad, tekSatir = true,
                alt = hata ?: suren?.let { TelefonModeli.yazi(it) } ?: if (m.tamam) boyutYaz(m.bayt) else "${boyutYaz(TelefonModeli.inen(context, m))} / ${boyutYaz(m.bayt)} · Duraklatıldı",
                altRenk = if (hata != null) MaterialTheme.colorScheme.error else null,
                onClick = { menu = true },
                sag = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
                        if (m.tamam) {
                            if (secili) EtkinEtiketi(etkin)
                            AnahtarDugmesi(m.ad, secili) { TelefonModeli.sec(context, if (it) m else null) }
                        } else if (suren != null) {
                            if (suren.asama == TelefonModeli.Asama.INIYOR) HapDugme("Duraklat") { TelefonModeli.duraklat() }
                        } else if (TelefonModeli.suren == null) HapDugme("Sürdür") { TelefonModeli.indir(context, m) }
                    }
                },
            )
            if (!m.tamam && suren?.asama != TelefonModeli.Asama.DENENIYOR) DuzCubuk(
                (suren?.yapilan ?: TelefonModeli.inen(context, m)).toFloat() / m.bayt.coerceAtLeast(1),
                Modifier.padding(start = MehazTokens.Space.XL.dp, end = MehazTokens.Space.XL.dp, bottom = MehazTokens.Space.M.dp),
            )
        }
        MehazMenu(menu, { menu = false }) {
            MehazMenuOgesi("Sil", { menu = false; TelefonModeli.sil(context, m) }, MehazIcons.trash, renk = MaterialTheme.colorScheme.error)
        }
    }
}

/** Ayarlar › Yapay zekâ › Model bul: önerilen model, Hugging Face'te arama, dosyadan ekleme. */
@Composable
internal fun ModelBulSayfasi() {
    val context = LocalContext.current
    val telefon = remember { ModelArama.telefon(context) }
    val modeller = remember(TelefonModeli.surum) { TelefonModeli.liste(context) }
    val oneri = remember { TelefonModeli.tarif(context).oneri }
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { TelefonModeli.ekle(context, it) } }
    var soru by rememberSaveable { mutableStateOf("") }
    var bulunan by remember { mutableStateOf<List<ModelArama.Bulunan>?>(null) }
    var hata by remember { mutableStateOf<String?>(null) }
    var deneme by remember { mutableIntStateOf(0) }
    /** İndirme penceresi açık olan depo ya da önerilen model. */
    var acik by rememberSaveable { mutableStateOf<String?>(null) }
    val bos = TelefonModeli.suren == null

    LaunchedEffect(soru, deneme) {
        // Yazarken her harfte sorulmaz.
        if (bulunan != null) delay(500)
        hata = null
        try {
            bulunan = withContext(Dispatchers.IO) { ModelArama.ara(context, soru) }
        } catch (e: java.io.IOException) {
            hata = e.message
        }
    }

    MehazSearchField(soru, { soru = it }, "Model ara", onSearch = {}, onClear = { soru = "" })
    val araniyor = soru.isNotBlank()
    val oneriInen = modeller.firstOrNull { it.ozet == oneri.ozet }
    val oneriVar = !araniyor && (oneriInen != null || telefon.uygunluk(oneri.bayt) != Uygunluk.SIGMAZ)
    if (oneriVar) AyarBasligi("Önerilen")
    // Arama sırasında yalnız bulunanlar görünür.
    if (!araniyor) AyarGrubu(*listOfNotNull<@Composable () -> Unit>(
        if (oneriVar) ({
            oneriInen?.let { TelefonSatiri(it, etkin = false) }
                ?: BulunanSatiri(oneri.ad, oneri.depo.substringBefore('/'), oneri.bayt, telefon.uygunluk(oneri.bayt), bos) { acik = oneri.depo }
        }) else null,
        { AyarSatiri(MehazIcons.dosya, "Dosyadan ekle", alt = TelefonModeli.suren?.takeIf { it.model.ozet.isEmpty() }?.let { TelefonModeli.yazi(it) } ?: TelefonModeli.hata?.takeIf { it.first.isEmpty() }?.second, onClick = if (bos) ({ secici.launch(arrayOf("*/*")) }) else null) },
    ).toTypedArray())
    AyarBasligi(if (araniyor) "Bulunan" else "Türkçe ve Arapça bilen")
    val l = bulunan?.filter { !oneriVar || ModelArama.anahtar(it.ad) != ModelArama.anahtar(oneri.ad) }
    when {
        hata != null -> AyarGrubu({ AyarSatiri(null, hata!!, sag = { TextButton(onClick = { deneme++ }) { Text("Yenile") } }) })
        l == null -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        l.isEmpty() -> Not("Bulunamadı")
        else -> AyarGrubuListe(l) { b ->
            modeller.firstOrNull { it.depo == b.depo }?.let { TelefonSatiri(it, etkin = false) } ?: BulunanSatiri(b.ad, b.sahip, b.bayt, b.uygunluk, bos) { acik = b.depo }
        }
    }
    acik?.let { depo -> IndirmePenceresi(depo, oneri.takeIf { it.depo == depo }, telefon, onKapat = { acik = null }) { acik = null; TelefonModeli.indir(context, it) } }
}

@Composable
private fun BulunanSatiri(ad: String, sahip: String, bayt: Long, u: Uygunluk, bos: Boolean, onAl: () -> Unit) = AyarSatiri(
    null, ad, alt = listOfNotNull(sahip, boyutYaz(bayt), u.yazi.takeIf { u != Uygunluk.UYGUN }).joinToString(" · "), tekSatir = true,
    sag = if (u.iner && bos) ({ MehazIconButton(MehazIcons.indir, "$ad indir", onClick = onAl) }) else null,
)

@Composable
private fun HapDugme(ad: String, onClick: () -> Unit) = Surface(onClick = onClick, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)) {
    Text(ad, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
}

/** İndirmeden önce: dosyanın gerçek boyu ve uygunluğu; deponun başka boyları da seçilebilir. */
@Composable
private fun IndirmePenceresi(depo: String, oneri: TelefonDosyasi?, telefon: ModelArama.Telefon, onKapat: () -> Unit, onIndir: (TelefonDosyasi) -> Unit) {
    val context = LocalContext.current
    var l by remember { mutableStateOf(oneri?.let { listOf(ModelArama.Secenek(it, "", telefon.uygunluk(it.bayt))) }) }
    var hata by remember { mutableStateOf<String?>(null) }
    var secili by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(depo) {
        if (l == null) try {
            l = withContext(Dispatchers.IO) { ModelArama.dosyalar(context, depo) }
        } catch (e: java.io.IOException) {
            hata = e.message
        }
    }
    val s = l?.let { x -> x.firstOrNull { it.dosya.ozet == secili } ?: x.firstOrNull() }
    MehazPencere(
        onKapat = onKapat,
        baslik = s?.dosya?.ad ?: depo.substringAfter('/'),
        icerik = {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                if (s != null && l!!.size > 1) AcilirSecim("Boy", s.dosya.ozet, l!!.sortedBy { it.dosya.bayt }.map { Secenek(it.dosya.ozet, "${it.tur} · ${boyutYaz(it.dosya.bayt)}") }, onSec = { secili = it })
                val yazi = hata ?: if (l == null) "Bakılıyor…" else s?.let { "${boyutYaz(it.dosya.bayt)} · ${it.uygunluk.yazi}" } ?: "Model dosyası bulunamadı"
                Text(yazi, color = if (hata != null || s?.uygunluk?.iner == false) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        onay = { TextButton(onClick = { onIndir(s!!.dosya) }, enabled = s?.uygunluk?.iner == true) { Text("İndir") } },
        vazgec = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}
