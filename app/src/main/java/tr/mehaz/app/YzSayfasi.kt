package tr.mehaz.app

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.kalin
import tr.mehaz.app.core.designsystem.MehazPencere
import tr.mehaz.app.yz.Anahtarlik
import tr.mehaz.app.yz.SaglayiciHali
import tr.mehaz.app.yz.YzKullanim
import tr.mehaz.app.yz.SaglayiciTarifi
import tr.mehaz.app.yz.SohbetBicimi
import tr.mehaz.app.yz.TelefonModeli
import tr.mehaz.app.yz.YzAyari
import tr.mehaz.app.yz.YapayZeka

/** Ayarlar › Yapay zekâ (K99, K106, K107): anahtarı girilmiş sağlayıcılar kullanılma sırasıyla, telefondaki model, Sor'un iyileştirmesi. */
@Composable
internal fun YzSayfasi(onSaglayici: (String) -> Unit, onEkle: () -> Unit, onModelBul: () -> Unit) {
    val context = LocalContext.current
    var surum by remember { mutableIntStateOf(0) }
    val haller = remember(surum, YapayZeka.surum) { YapayZeka.haller(context) }
    @Composable fun satir(g: YapayZeka.Gorunen) {
        val ad = g.tarif.ad
        val sorun = when (g.hal) { SaglayiciHali.HATALI -> "Anahtar hatalı"; SaglayiciHali.BAKIYE -> "Bakiye yok"; else -> null }
        AyarSatiri(
            null, ad,
            alt = sorun ?: if (g.kullanim.istek > 0) "Bugün " + YzKullanim.yazi(g.kullanim) else null,
            altRenk = if (sorun != null) MaterialTheme.colorScheme.error else null,
            onClick = { onSaglayici(g.tarif.kimlik) },
            sag = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
                    HalEtiketi(g)
                    AnahtarDugmesi(ad, g.hal != SaglayiciHali.KAPALI) { YzAyari.acikYaz(context, g.tarif, it); ayarDegisti(context); surum++ }
                }
            },
        )
    }
    val (eklenmemis, ekli) = haller.partition { it.hal == SaglayiciHali.ANAHTAR_YOK }
    AyarGrubu(
        *ekli.map { g -> @Composable { satir(g) } }.toTypedArray(),
        *listOfNotNull<@Composable () -> Unit>(
            if (eklenmemis.isNotEmpty()) ({ AyarSatiri(MehazIcons.plus, MenuSayfa.SAGLAYICI_EKLE.title, onClick = onEkle, ileri = true) }) else null,
        ).toTypedArray(),
    )
    AyarBasligi("Telefon modeli")
    val modeller = remember(TelefonModeli.surum) { TelefonModeli.liste(context) }
    val etkin = haller.none { it.hal == SaglayiciHali.ETKIN }
    AyarGrubu(
        *modeller.map { m -> @Composable { TelefonSatiri(m, etkin) } }.toTypedArray(),
        { AyarSatiri(MehazIcons.search, "Model bul", onClick = onModelBul, ileri = true) },
    )
    val hazirlik = tr.mehaz.app.sor.Hazirlayici.durum
    if (hazirlik != tr.mehaz.app.sor.HazirlikDurumu.Yok) {
        AyarBasligi("Sor")
        AyarGrubu({ HazirlikSatiri(hazirlik) })
    }
    Not("Kitap sayfaları ve soruların açık sağlayıcılara gider; notların gitmez", modifier = Modifier)
}

/** Yapay zekâ › Sağlayıcı ekle (4.3.1, K107): anahtarı henüz girilmemiş olanlar. */
@Composable
internal fun SaglayiciEkleSayfasi(onSaglayici: (String) -> Unit) {
    val context = LocalContext.current
    val haller = remember(YapayZeka.surum) { YapayZeka.haller(context) }
    AyarGrubuListe(haller.filter { it.hal == SaglayiciHali.ANAHTAR_YOK }) { g ->
        AyarSatiri(null, g.tarif.ad, deger = if (g.tarif.ucretli) "Ücretli" else null, onClick = { onSaglayici(g.tarif.kimlik) }, ileri = true)
    }
}

/** Aç-kapa düğmesi; [onDegis] null ise satırın kendisi değiştirir. */
@Composable
internal fun AnahtarDugmesi(ad: String, acik: Boolean, onDegis: ((Boolean) -> Unit)?) = Switch(
    checked = acik, onCheckedChange = onDegis,
    modifier = if (onDegis == null) Modifier else Modifier.semantics { contentDescription = ad; stateDescription = if (acik) "Açık" else "Kapalı" },
    // Kapalı hâli de zeminden seçilsin.
    colors = MaterialTheme.colorScheme.onSurfaceVariant.let { SwitchDefaults.colors(uncheckedThumbColor = it, uncheckedBorderColor = it.copy(alpha = 0.6f), uncheckedTrackColor = Color.Transparent) },
)

/** "Etkin" dolu hap, "Sırada" gri hap; hakkı dolan sağlayıcıda yeniden açılacağı saat. */
@Composable
private fun HalEtiketi(g: YapayZeka.Gorunen) {
    when (g.hal) {
        SaglayiciHali.DOLU -> Text("Doldu · ${YapayZeka.saat(g.kadar!!)}", style = MaterialTheme.typography.bodyMedium, color = LocalMehazColors.current.warning)
        SaglayiciHali.ETKIN, SaglayiciHali.SIRADA -> EtkinEtiketi(g.hal == SaglayiciHali.ETKIN)
        else -> Unit
    }
}

@Composable
internal fun EtkinEtiketi(etkin: Boolean) {
    val renk = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(50), color = if (etkin) renk.primary else renk.onSurface.copy(alpha = 0.08f)) {
        Text(if (etkin) "Etkin" else "Sırada", style = MaterialTheme.typography.labelLarge.kalin(), color = if (etkin) renk.onPrimary else renk.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
    }
}

private fun ayarDegisti(c: android.content.Context) { YapayZeka.ayarDegisti(); tr.mehaz.app.sor.Hazirlayici.baslat(c) }

private val SINIRLAR = listOf(10 to "10 sent", 50 to "50 sent", 100 to "1 dolar", 500 to "5 dolar", 2000 to "20 dolar", 0 to "Sınırsız")

/** Bir sağlayıcının ayarları: anahtar, modeller, sıra; ücretlide günlük sınır ve iyileştirme. */
@Composable
internal fun SaglayiciSayfasi(kimlik: String) {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val baglanti = LocalUriHandler.current
    var surum by remember { mutableIntStateOf(0) }
    val s = remember(kimlik) { YzAyari.saglayici(context, kimlik) }
    val adres = remember(surum) { YzAyari.adres(context, s) }
    val anahtarVar = remember(surum) { YzAyari.anahtarVar(context, s) }
    val modeller = remember(surum) { YzAyari.modeller(context, s) }
    val sunulan = remember(surum) { YzAyari.liste(context, s)?.modeller.orEmpty() }
    var adresAcik by rememberSaveable { mutableStateOf(false) }
    var anahtarAcik by rememberSaveable { mutableStateOf(false) }
    var modelAcik by rememberSaveable { mutableStateOf(false) }
    var deneniyor by remember { mutableStateOf(false) }
    /** Son denemenin sonucu; boşsa çalışıyor. */
    var sonuc by rememberSaveable { mutableStateOf<String?>(null) }

    fun degisti() { ayarDegisti(context); surum++ }
    fun dene(sonra: () -> Unit = {}) {
        if (deneniyor) return
        deneniyor = true
        kapsam.launch {
            sonuc = withContext(Dispatchers.IO) { YapayZeka.dene(context, s) }.orEmpty()
            deneniyor = false
            surum++
            sonra()
        }
    }

    AyarGrubu(
        *listOfNotNull<@Composable () -> Unit>(
            if (kimlik == SaglayiciTarifi.OZEL) ({ AyarSatiri(null, "Adres", alt = adres.ifEmpty { "Yok" }, onClick = { adresAcik = true }) }) else null,
            { AyarSatiri(null, "Anahtar", alt = if (anahtarVar) "Kayıtlı" else "Yok", onClick = { anahtarAcik = true }) },
            if (!anahtarVar && s.anahtarYeri != null) ({ AyarSatiri(null, "Anahtar al", alt = s.anahtarYeri.substringAfter("://").substringBefore('/'), onClick = { runCatching { baglanti.openUri(s.anahtarYeri) } }, ileri = true) }) else null,
            if (anahtarVar) ({
                AyarSatiri(null, "Modeller", alt = modeller.joinToString(", ").ifEmpty { if (kimlik == SaglayiciTarifi.OZEL) "Seç" else "Kendiliğinden" }, onClick = if (deneniyor) null else ({ if (sunulan.isEmpty()) dene { modelAcik = true } else modelAcik = true }))
            }) else null,
            if (anahtarVar) ({ AyarSatiri(MehazIcons.pulse, "Dene", alt = if (deneniyor) "Deneniyor…" else sonuc?.ifEmpty { "Çalışıyor" }, altRenk = if (!sonuc.isNullOrEmpty() && !deneniyor) MaterialTheme.colorScheme.error else null, onClick = { dene() }) }) else null,
        ).toTypedArray(),
    )
    if (anahtarVar) {
        val sira = remember(surum) { YzAyari.saglayicilar(context).filter { YzAyari.anahtarVar(context, it) } }
        val paraAlir = s.ucretli || modeller.any { m -> sunulan.any { it.ad == m && (it.cikis ?: 0.0) > 0 } }
        AyarGrubu(
            *listOfNotNull<@Composable () -> Unit>(
                if (sira.size > 1) ({
                    AcilirSecim("Sıra", sira.indexOf(s), sira.indices.map { Secenek(it, "${it + 1}") }, onSec = { y ->
                        // Anahtarı olmayanlar araya girmesin diye yer, o sıradaki sağlayıcıya göre bulunur.
                        YzAyari.siraYaz(context, s, YzAyari.saglayicilar(context).indexOf(sira[y])); degisti()
                    })
                }) else null,
                if (paraAlir) ({ AcilirSecim("Günlük sınır", YzAyari.sinir(context, s), SINIRLAR.map { Secenek(it.first, it.second) }, onSec = { YzAyari.sinirYaz(context, s, it); degisti() }) }) else null,
                if (s.ucretli) ({ AyarSatiri(null, "İyileştirme", sag = { AnahtarDugmesi("İyileştirme", remember(surum) { YzAyari.hazirlik(context, s) }) { YzAyari.hazirlikYaz(context, s, it); degisti() } }) }) else null,
            ).toTypedArray(),
        )
    }

    if (adresAcik) YaziPenceresi("Adres", adres, "https://…/v1", gizli = false, onKapat = { adresAcik = false }) { y ->
        val d = SohbetBicimi.adresDuzelt(y) ?: return@YaziPenceresi "Adres geçersiz"
        YzAyari.adresYaz(context, d); adresAcik = false; degisti(); null
    }
    if (anahtarAcik) YaziPenceresi(
        "${s.ad} anahtarı", "", "Yapıştır", gizli = true,
        sil = if (anahtarVar) ({ YzAyari.anahtarYaz(context, s, null); anahtarAcik = false; sonuc = null; degisti() }) else null,
        onKapat = { anahtarAcik = false },
    ) { y ->
        val a = Anahtarlik.duzelt(y) ?: return@YaziPenceresi "Anahtar eksik"
        YzAyari.anahtarYaz(context, s, a); anahtarAcik = false; degisti(); dene(); null
    }
    if (modelAcik && sunulan.isNotEmpty()) ModelSirasi(sunulan.map { it.ad }, modeller, onKapat = { modelAcik = false }) { YzAyari.modellerYaz(context, s, it); modelAcik = false; degisti() }
}

/** Tek yazı kutulu pencere; [onKaydet] hata iletisi döndürürse kutu açık kalır. */
@Composable
internal fun YaziPenceresi(baslik: String, ilk: String, ipucu: String, gizli: Boolean, sil: (() -> Unit)? = null, onKapat: () -> Unit, onKaydet: (String) -> String?) {
    // Anahtar ekran durumuna yazılmaz; yalnız adres saklanır.
    var yazi by if (gizli) remember { mutableStateOf(ilk) } else rememberSaveable { mutableStateOf(ilk) }
    var hata by remember { mutableStateOf<String?>(null) }
    MehazPencere(
        onKapat = onKapat,
        baslik = baslik,
        icerik = {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                OutlinedTextField(
                    yazi, { yazi = it; hata = null }, singleLine = true, isError = hata != null, placeholder = { Text(ipucu) },
                    visualTransformation = if (gizli) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(keyboardType = if (gizli) KeyboardType.Password else KeyboardType.Uri),
                    supportingText = hata?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        onay = { TextButton(onClick = { hata = onKaydet(yazi) }, enabled = yazi.isNotBlank()) { Text("Kaydet") } },
        vazgec = {
            if (sil != null) TextButton(onClick = sil) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = onKapat) { Text("Vazgeç") }
        },
    )
}

/** Denenecek modeller: dokunma sırası deneme sırasıdır, biri yoğunsa sıradakine geçilir. Hiçbiri seçilmezse uygulama seçer. */
@Composable
private fun ModelSirasi(sunulan: List<String>, ilk: List<String>, onKapat: () -> Unit, onKaydet: (List<String>) -> Unit) {
    var secili by rememberSaveable { mutableStateOf(ArrayList(ilk)) }
    var ara by rememberSaveable { mutableStateOf("") }
    val gorunen = remember(sunulan, ara) { (ilk + sunulan).distinct().filter { it.contains(ara.trim(), ignoreCase = true) } }
    MehazPencere(
        onKapat = onKapat,
        baslik = "Modeller",
        icerik = {
            Column {
                if (sunulan.size > 12) MehazSearchField(ara, { ara = it }, "Model ara", onSearch = {}, onClear = { ara = "" })
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    if (ara.isBlank()) item { AyarSatiri(null, "Kendiliğinden", sag = if (secili.isEmpty()) ({ Icon(painterResource(MehazIcons.check), contentDescription = "Seçili", tint = MaterialTheme.colorScheme.primary) }) else null, onClick = { secili = ArrayList() }) }
                    items(gorunen, key = { it }) { m ->
                        val sira = secili.indexOf(m)
                        AyarSatiri(null, m, deger = if (sira >= 0) "${sira + 1}" else null, altRenk = MaterialTheme.colorScheme.primary, onClick = { secili = ArrayList(if (sira >= 0) secili - m else secili + m) })
                    }
                }
            }
        },
        onay = { TextButton(onClick = { onKaydet(secili) }) { Text("Kaydet") } },
        vazgec = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}
