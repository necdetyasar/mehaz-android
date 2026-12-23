package tr.mehaz.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tr.mehaz.app.core.database.sistem.GuvenliIslem
import tr.mehaz.app.core.database.sistem.KayitTuru
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.kutuphane.Sistem.mb

private val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

@Composable
private fun Kucuk(metin: String, modifier: Modifier = bosluk) {
    Not(metin, modifier)
}

/** Ayarlar › Bakım (Görev 4.3; 3.3.1, K86): sorunlar, kayıtlar, veritabanı ve cihaz. Bütün değerler ölçülür. */
@Composable
internal fun BakimSayfasi(surum: String, onAc: (MenuSayfa) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val islem = Sistem.islem
    LaunchedEffect(islem) {
        if (islem is Sistem.Islem.Bitti && islem.basarili) {
            delay(4_000)
            Sistem.islemiKapat()
        }
    }
    var dizinOnayi by rememberSaveable { mutableStateOf(false) }
    var ayrinti by rememberSaveable { mutableStateOf(false) }

    // Süren veya biten işlem: en üstte.
    when (islem) {
        is Sistem.Islem.Suruyor -> IlerlemeDugmesi(islem.yazi, null, null)
        is Sistem.Islem.Bitti -> SonucSatiri(islem.yazi, islem.basarili)
        Sistem.Islem.Bos -> Unit
    }

    if (ozet == null) {
        Kucuk("Ölçülüyor…", Modifier)
        return
    }

    // K71: sağlık durumu en üstte şerit olarak.
    if (ozet.sorunlar.isEmpty()) {
        // K72: tema renginde sade şerit; simge tek renk.
        val ana = MaterialTheme.colorScheme.primary
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            color = ana.copy(alpha = 0.10f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.L.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    androidx.compose.ui.res.painterResource(tr.mehaz.app.core.designsystem.MehazIcons.check),
                    contentDescription = null,
                    tint = ana,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(MehazTokens.Space.M.dp))
                Text("Sorun yok", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
        }
    } else {
        AyarBasligi("Sorunlar")
        CardColumn {
            ozet.sorunlar.forEach { s ->
                Column(bosluk, verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.XS.dp)) {
                    SonucSatiri(s.kod.baslik, basarili = false)
                    Kucuk(s.kanit, Modifier)
                    Kucuk(s.kod.aciklama, Modifier)
                    s.kod.islemler.forEach { i ->
                        when (i) {
                            GuvenliIslem.DIZINI_YENIDEN_KUR ->
                                OutlinedButton(onClick = { dizinOnayi = true }, enabled = islem !is Sistem.Islem.Suruyor) { Text(i.ad) }
                            GuvenliIslem.VERITABANINI_DENETLE ->
                                OutlinedButton(onClick = { Sistem.denetle(context) }, enabled = islem !is Sistem.Islem.Suruyor) { Text("Yeniden denetle") }
                            GuvenliIslem.TEMIZLIK -> OutlinedButton(onClick = { onAc(MenuSayfa.TEMIZLIK) }) { Text(MenuSayfa.TEMIZLIK.title) }
                            GuvenliIslem.YEDEK_AL -> OutlinedButton(onClick = { onAc(MenuSayfa.YEDEKLEME) }) { Text(MenuSayfa.YEDEKLEME.title) }
                        }
                    }
                }
            }
        }
    }

    val hatalar = ozet.kayitlar.count { it.tanim?.tur == KayitTuru.HATA }
    // Sorun yoksa sayfada yalnız durum görünür; ölçüler Ayrıntı'dadır (3.6.0, K93).
    AyarGrubu({
        AyarSatiri(null, "Ayrıntı", onClick = { ayrinti = !ayrinti }, sag = {
            androidx.compose.material3.Icon(
                androidx.compose.ui.res.painterResource(MehazIcons.chevronRight), contentDescription = if (ayrinti) "Kapat" else "Aç",
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp).rotate(if (ayrinti) 90f else 0f),
            )
        })
    })
    if (hatalar > 0 || ayrinti) AyarGrubu({
        AyarSatiri(MehazIcons.history, MenuSayfa.KAYITLAR.title, deger = if (hatalar > 0) "${sayiYaz(hatalar)} hata" else "Hata yok", onClick = { onAc(MenuSayfa.KAYITLAR) }, ileri = true)
    })

    if (ayrinti) SistemAyrintisi(ozet, surum, islem)

    if (dizinOnayi) {
        AlertDialog(
            onDismissRequest = { dizinOnayi = false },
            title = { Text("Arama dizini yeniden kurulsun mu?") },
            text = {
                Text(
                    "Birkaç dakika sürer; o sırada arama eksik kalabilir. Kitaplar ve notlar etkilenmez.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dizinOnayi = false
                    Sistem.dizinYenidenKur(context)
                }) { Text("Yeniden kur") }
            },
            dismissButton = { TextButton(onClick = { dizinOnayi = false }) { Text("Vazgeç") } },
        )
    }
}

/** Bakım › Ayrıntı: veritabanı ve cihaz ölçüleri. */
@Composable
private fun SistemAyrintisi(ozet: Sistem.Ozet, surum: String, islem: Sistem.Islem) {
    val context = LocalContext.current
    AyarBasligi("Veritabanı")
    val vt = buildList {
        add("Motor" to ozet.motor)
        add("Şema" to ozet.semaSurumu.toString())
        ozet.depolama.dagilim?.let { add("Boyut" to mb(it.toplam + ozet.depolama.bekleyen)) }
    }
    AyarGrubuListe(vt) { (e, v) -> DegerSatiri(e, v) }
    OutlinedButton(onClick = { Sistem.denetle(context) }, enabled = islem !is Sistem.Islem.Suruyor, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("Denetle")
    }

    AyarBasligi("Cihaz")
    val c = ozet.cihaz
    val cihaz = buildList {
        add("Uygulama" to surum)
        add("Paket" to BuildConfig.APPLICATION_ID)
        add("İnternet izni" to "Yok")
        add("Cihaz" to c.model)
        add("Android" to c.android)
        add("Bellek" to "${mb(c.ramBos)} boş / ${mb(c.ramToplam)}")
        add("Depolama" to "${mb(c.diskBos)} boş / ${mb(c.diskToplam)}")
        if (c.pil != null) add("Pil" to "%${c.pil}" + (c.pilIsisi?.let { " · " + String.format(java.util.Locale.forLanguageTag("tr"), "%.1f °C", it) } ?: ""))
    }
    AyarGrubuListe(cihaz) { (e, v) -> DegerSatiri(e, v) }
}

@Composable
internal fun TemizlikKarti(ozet: Sistem.Ozet, islem: Sistem.Islem) {
    val context = LocalContext.current
    // Seçim: kategori kimliği → seçili. Yoksa kategorinin varsayılanı.
    var secim by rememberSaveable { mutableStateOf(mapOf<String, Boolean>()) }
    var onay by rememberSaveable { mutableStateOf(false) }
    val secilen = ozet.kategoriler.filter { secim[it.kimlik] ?: it.varsayilan }
    val toplam = secilen.sumOf { it.bayt }

    CardColumn {
        if (ozet.kategoriler.isEmpty()) {
            SonucSatiri("Temizlenecek dosya yok", basarili = true, modifier = bosluk)
        }
        ozet.kategoriler.forEach { k ->
            val secili = secim[k.kimlik] ?: k.varsayilan
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                    .toggleable(value = secili, role = Role.Checkbox, onValueChange = { secim = secim + (k.kimlik to it) })
                    .padding(horizontal = MehazTokens.Space.S.dp, vertical = MehazTokens.Space.XS.dp),
            ) {
                Checkbox(checked = secili, onCheckedChange = null)
                Spacer(Modifier.width(MehazTokens.Space.S.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(k.ad, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(mb(k.bayt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(k.aciklama, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (ozet.isSuruyor) Kucuk("Bir iş sürüyor; liste eksik olabilir.")
        if (ozet.kategoriler.isNotEmpty()) {
            Row(bosluk) {
                OutlinedButton(
                    onClick = { onay = true },
                    enabled = secilen.isNotEmpty() && islem !is Sistem.Islem.Suruyor,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (secilen.isEmpty()) "Temizle" else "Temizle · ${mb(toplam)}") }
            }
        }
        Kucuk("Kitaplar ve notlar korunur.")
    }

    if (onay) {
        AlertDialog(
            onDismissRequest = { onay = false },
            title = { Text("Temizlensin mi?") },
            text = {
                Text(
                    secilen.joinToString("\n") { "• ${it.ad}: ${it.dosyalar.size} dosya, ${mb(it.bayt)}" } +
                        "\n\nKitaplar ve notlar etkilenmez.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onay = false
                    Sistem.temizle(context, secilen.map { it.kimlik }.toSet())
                    secim = emptyMap()
                }) { Text("Temizle") }
            },
            dismissButton = { TextButton(onClick = { onay = false }) { Text("Vazgeç") } },
        )
    }
}

/** Ayarlar › Bakım › Kayıtlar (3.0.3, K80): son 14 günün olayları; dokununca ayrıntı ve Kopyala. */
@Composable
internal fun KayitlarSayfasi() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Sistem.yenile(context) }
    val ozet = Sistem.ozet
    val islem = Sistem.islem
    var hepsi by rememberSaveable { mutableStateOf(false) }
    var secili by remember { mutableStateOf<tr.mehaz.app.core.database.sistem.KayitOlayi?>(null) }
    var temizle by remember { mutableStateOf(false) }
    val disari = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) Sistem.disaAktar(context, uri)
    }
    val bicim = remember { java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale.forLanguageTag("tr")) }
    if (islem is Sistem.Islem.Bitti) SonucSatiri(islem.yazi, islem.basarili)
    if (ozet == null) {
        Kucuk("Okunuyor…", Modifier)
        return
    }
    val hatalar = ozet.kayitlar.filter { it.tanim?.tur == KayitTuru.HATA }
    val gorunen = if (hepsi) ozet.kayitlar else hatalar
    AyarGrubu({
        AcilirSecim(
            "Göster", hepsi,
            listOf(Secenek(false, "Yalnız hatalar (${sayiYaz(hatalar.size)})"), Secenek(true, "Bütün kayıtlar (${sayiYaz(ozet.kayitlar.size)})")),
            { hepsi = it },
            icon = MehazIcons.filter,
        )
    })
    if (gorunen.isEmpty()) {
        SonucSatiri(if (hepsi) "Henüz kayıt yok" else "Son 14 günde hata yok", basarili = true, modifier = bosluk)
    } else {
        AyarGrubuListe(gorunen.take(200)) { o ->
            AyarSatiri(
                if (o.tanim?.tur == KayitTuru.HATA) MehazIcons.close else MehazIcons.check,
                o.tanim?.baslik ?: o.kod,
                (listOf(bicim.format(java.util.Date(o.zaman))) + o.ayrintilar().filter { it.first == "Adım" || it.first == "Dosya türü" }.map { it.second }).joinToString(" · "),
                onClick = { secili = o },
            )
        }
    }
    if (ozet.kayitlar.isNotEmpty()) {
        OutlinedButton(onClick = {
            val gun = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(java.util.Date())
            disari.launch("mehaz-sistem-kaydi-$gun.txt")
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Dosyaya kaydet") }
        TextButton(onClick = { temizle = true }, modifier = Modifier.fillMaxWidth()) { Text("Kayıtları temizle") }
    }

    secili?.let { o ->
        val metin = remember(o) { kayitMetni(o) }
        AlertDialog(
            onDismissRequest = { secili = null },
            title = { Text(o.tanim?.baslik ?: o.kod) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                    o.tanim?.let { Text(it.aciklama) }
                    Text(metin, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    panoyaKopyala(context, "Me'haz kaydı", metin)
                    android.widget.Toast.makeText(context, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
                    secili = null
                }) { Text("Kopyala") }
            },
            dismissButton = { TextButton(onClick = { secili = null }) { Text("Kapat") } },
        )
    }
    if (temizle) {
        AlertDialog(
            onDismissRequest = { temizle = false },
            title = { Text("Kayıtlar silinsin mi?") },
            text = { Text("Kitaplar ve notlar kalır.") },
            confirmButton = { TextButton(onClick = { temizle = false; Sistem.kayitlariTemizle(context) }) { Text("Temizle") } },
            dismissButton = { TextButton(onClick = { temizle = false }) { Text("Vazgeç") } },
        )
    }
}

/** Kopyalanan ayrıntı: sürüm, zaman, kod, sayılar, hata türü ve kodun yeri. Kişisel bilgi yoktur. */
private fun kayitMetni(o: tr.mehaz.app.core.database.sistem.KayitOlayi): String = buildString {
    append("Me'haz ").append(BuildConfig.VERSION_NAME).append(" · Android ").append(android.os.Build.VERSION.RELEASE).append('\n')
    append(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date(o.zaman))).append('\n')
    append("Kod: ").append(o.kod)
    o.ayrintilar().forEach { (ad, deger) -> append('\n').append(ad).append(": ").append(deger) }
    o.iz?.let { append('\n').append(it) }
}
