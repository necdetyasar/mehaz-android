package tr.mehaz.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.Parcalayici
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.mim.AnlamDizinleyici
import tr.mehaz.app.mim.Karsilastirma
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.mim.SonucIsaretleri
import tr.mehaz.app.mim.TaramaDurumu
import tr.mehaz.app.okuyucu.OkuyucuActivity

/** Ayarlar › Mim › Modelleri karşılaştır (3.1.0, K81): kendi sorunu iki modele sor, sonuçları yan yana gör. */
@Composable
internal fun MimDenemeSayfasi() {
    val context = LocalContext.current
    val odak = LocalFocusManager.current
    val k = Karsilastirma
    val modeller = Modeller.liste.orEmpty().filter { it.rol == k.rol }
    var kitapSecimi by rememberSaveable { mutableStateOf(false) }
    val secim = k.secim[k.rol].orEmpty().filter { id -> modeller.any { it.id == id } }
    LaunchedEffect(k.rol, modeller.map { it.id }) {
        // İlk açılışta kullanılan model ve bir diğeri hazır gelir.
        if (secim.size != 2 && modeller.size >= 2) {
            val ilk = Modeller.secili[k.rol] ?: modeller[0].id
            k.secim = k.secim + (k.rol to listOf(ilk, modeller.first { it.id != ilk }.id))
        }
    }
    LaunchedEffect(k.secim, k.kitaplar, AnlamDizinleyici.deneme, k.rol) { k.hazirMi(context) }
    LaunchedEffect(Unit) { SonucIsaretleri.yukle(context) }

    if (kitapSecimi) {
        BackHandler { kitapSecimi = false }
        KitapSecimi("Denemede aranacak kitaplar", k.kitaplar, { k.kitaplar = it; k.temizle() }, tumu = false) { kitapSecimi = false }
        return
    }

    AyarGrubu(
        {
            AcilirSecim(
                "Ne karşılaştırılsın", k.rol,
                listOf(
                    Secenek(ModelRolu.ANLAM, "Anlam modelleri", aciklama = "Bulduğu yerler yan yana"),
                    Secenek(ModelRolu.DIL, "Dil modelleri", aciklama = "Arapça çevirileri yan yana"),
                ),
                { k.rol = it; k.temizle() }, etkin = k.calisan == null,
            )
        },
    )
    if (modeller.size < 2) {
        Not("Karşılaştırmak için Ayarlar › Mim'de iki ${k.rol.ad} modeli ekli olmalı; şimdi ${modeller.size} tane var.")
        return
    }
    val secenekler = modeller.map { Secenek(it.id, it.ad) }
    AyarGrubu(
        { AcilirSecim("Birinci model", secim.getOrNull(0) ?: "", secenekler, { sec(0, it) }, etkin = k.calisan == null) },
        { AcilirSecim("İkinci model", secim.getOrNull(1) ?: "", secenekler, { sec(1, it) }, etkin = k.calisan == null) },
        *if (k.rol == ModelRolu.ANLAM) arrayOf<@Composable () -> Unit>({
            AyarSatiri(MehazIcons.library, "Kitaplar", alt = "Birkaç kitap yeter; ne kadar az, o kadar çabuk", deger = if (k.kitaplar.isEmpty()) "Seç" else "${k.kitaplar.size} kitap", onClick = { kitapSecimi = true })
        }) else emptyArray(),
    )
    if (secim.size != 2) return
    if (secim[0] == secim[1]) { Not("İki farklı model seç."); return }

    if (k.rol == ModelRolu.ANLAM) {
        if (k.kitaplar.isEmpty()) { Not("Önce denemede aranacak birkaç kitap seç."); return }
        if (k.hazir != true) {
            val d = AnlamDizinleyici.durum
            if (AnlamDizinleyici.deneme != null) {
                Not(
                    when (d) {
                        is TaramaDurumu.Suruyor -> "Hazırlanıyor · ${d.model} · ${sayiYaz(d.hazir)} / ${sayiYaz(d.toplam)} sayfa" + (d.kalanDakika?.let { " · yaklaşık ${sureYaz(it)}" } ?: "")
                        is TaramaDurumu.Bekliyor -> d.sebep
                        is TaramaDurumu.Hata -> d.mesaj
                        is TaramaDurumu.Durduruldu -> "Tarama durduruldu; Ayarlar › Mim'den devam ettir."
                        else -> "Hazırlanıyor…"
                    },
                )
            } else {
                Button(onClick = { AnlamDizinleyici.denemeyeHazirla(context, secim, k.kitaplar.toList()) }, enabled = k.hazir != null) { Text("Kitapları iki modelle tara") }
                Not("Seçtiğin kitaplar iki modelle de bir kez taranır; sonra istediğin kadar soru sorabilirsin.")
            }
            return
        }
    }

    OutlinedTextField(
        value = k.soru, onValueChange = { k.soru = it.replace('\n', ' ') }, placeholder = { Text("Sorunu yaz") }, maxLines = 4,
        shape = RoundedCornerShape(MehazTokens.Radius.FIELD.dp), modifier = Modifier.fillMaxWidth().klavyeAlani(),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = { odak.clearFocus(); k.sor(context) }, enabled = k.calisan == null && k.soru.isNotBlank()) { Text("İkisine de sor") }
        k.calisan?.let {
            Spacer(Modifier.width(MehazTokens.Space.M.dp))
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(MehazTokens.Space.S.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp), modifier = Modifier.fillMaxWidth()) {
        for (id in secim) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Text(modeller.first { it.id == id }.ad, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (k.rol == ModelRolu.ANLAM) {
                val (iyi, kotu) = SonucIsaretleri.sayi(id)
                Text("$iyi ilgili · $kotu ilgisiz", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            k.sonuc.firstOrNull { it.model == id }?.let { TarafSonucu(it, k.sorulan) }
        }
    }
    if (k.rol == ModelRolu.ANLAM) Not("Sonuçları İlgili / İlgisiz diye işaretle; hangi modelin senin sorularında daha iyi olduğu üstteki sayılardan görünür.")
    else Not("Çeviriyi model yazar; yalnız Arapça kitaplarda arama için kullanılır.")
}

private fun sec(sira: Int, id: String) {
    val k = Karsilastirma
    k.secim = k.secim + (k.rol to k.secim[k.rol].orEmpty().toMutableList().also { it[sira] = id })
    k.temizle()
}

@Composable
private fun TarafSonucu(t: Karsilastirma.Taraf, soru: String) {
    val gri = MaterialTheme.colorScheme.onSurfaceVariant
    t.hata?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    if (t.sureMs > 0) Text("%.1f sn".format(java.util.Locale.forLanguageTag("tr"), t.sureMs / 1000.0), style = MaterialTheme.typography.bodySmall, color = gri)
    t.metin?.let { Text(it, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Rtl), modifier = Modifier.fillMaxWidth()) }
    if (t.hata == null && t.metin == null && t.yerler.isEmpty()) Text("İlgili yer bulunamadı", style = MaterialTheme.typography.bodySmall, color = gri)
    t.yerler.forEach { YerKarti(it, t.model, soru) }
}

@Composable
private fun YerKarti(y: AnlamDizini.Yer, model: String, soru: String) {
    val context = LocalContext.current
    val kitap = Kitaplar.kitap(y.bulgu.kitap)
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .clickable(role = Role.Button, onClickLabel = "Kitapta bu sayfayı aç") {
                    OkuyucuActivity.ac(context, y.bulgu.kitap, y.bulgu.sayfaNo, Parcalayici.boyamaTerimleri(y.metin))
                }
                .padding(horizontal = MehazTokens.Space.M.dp, vertical = MehazTokens.Space.S.dp),
        ) {
            Text(kitap?.baslik ?: "Kitap", style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                "${kitap?.birim ?: "s."} ${y.bulgu.sayfaNo}" + if (y.bulgu.ocr == 1) " · OCR – kontrol edilmedi" else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                y.metin,
                style = MaterialTheme.typography.bodySmall.copy(textDirection = if (y.dil == "ar") TextDirection.Rtl else TextDirection.Content),
                maxLines = 7, overflow = TextOverflow.Ellipsis,
            )
            IlgiliIsareti(model, soru, y.bulgu)
        }
    }
}
