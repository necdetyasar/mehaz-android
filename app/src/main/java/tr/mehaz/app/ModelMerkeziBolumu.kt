package tr.mehaz.app

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.res.painterResource
import tr.mehaz.app.core.designsystem.MehazIcons
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.model.CihazOlcumu
import tr.mehaz.app.model.DenemeRaporu
import tr.mehaz.app.model.merkez.BellekPlanlayici.Plan
import tr.mehaz.app.model.merkez.ModelKaydi
import tr.mehaz.app.model.merkez.ModelMerkezi
import tr.mehaz.app.model.merkez.ModelMerkezi.Is
import java.io.File

/**
 * Kurulum › Modeller (1.23.0, K64): tek "Model ekle" düğmesi (türü dosyadan anlaşılır), altında dil ve anlam
 * modelleri. Her modelin işlemleri "⋯" menüsünde. Çalışan özelliktir (Görev 6.2), önizleme değildir.
 * Telefonun canlı ölçümü yalnız bellek planı için alınır; ekranda Sistem › Telefon'da görünür.
 */
@Composable
fun ColumnScope.ModellerBolumu() {
    val context = LocalContext.current
    val m = ModelMerkezi
    var cihaz by remember { mutableStateOf<CihazOlcumu?>(null) }
    var acik by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { m.yenile(context) }
    LaunchedEffect(Unit) {
        val app = context.applicationContext
        while (true) {
            cihaz = withContext(Dispatchers.Default) { runCatching { CihazOlcumu.olc(app) }.getOrNull() }
            delay(3000)
        }
    }
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uriler ->
        if (uriler.isNotEmpty()) m.modelEkle(context, uriler)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)
    val ac: (String) -> Unit = { id -> acik = if (acik == id) null else id }

    m.mesaj?.let { SonucSatiri(it.metin, basarili = !it.hata, modifier = Modifier.clickable { m.mesajiKapat() }) }
    CardColumn {
        val calisan = m.calisan
        if (m.modeller.isEmpty() && m.anlamModelleri.isEmpty()) {
            Not(
                "Dil modeli (.gguf · .litertlm) Mim'in yazması, anlam modeli (EmbeddingGemma .gguf ya da .onnx + tokenizer.model) anlamca arama içindir.",
                bosluk,
            )
        }
        if (m.modeller.isNotEmpty()) {
            AltBaslik("Dil modeli · Mim ve Vird")
            val yuva = ModelMerkezi.ROL
            val yuvaDurumu = m.yuvaDurumu(yuva)
            m.modeller.forEach { k ->
                val id = k.manifest.modelId
                ModelSatiri(k, yuva, yuvaDurumu.etkin == id, acik == id, cihaz, calisan != null) { ac(id) }
            }
            m.modeller.firstOrNull { it.manifest.modelId == yuvaDurumu.onceki }?.let { onceki ->
                TextButton(onClick = { m.geriDon(context, yuva) }, enabled = calisan == null, modifier = Modifier.padding(start = MehazTokens.Space.S.dp)) {
                    Text("Önceki modele dön · ${onceki.manifest.name}")
                }
            }
            // 1.24.0 (K66): isteğe bağlı Mana modeli (Arapça → Türkçe kırık mana; ör. TranslateGemma). Seçilmezse Mana
            // Mim'in dil modelini kullanır. Aynı yüklü dil modellerinden seçilir; ayrı dosya eklenmez.
            AltBaslik("Mana modeli · Arapça tercüme")
            val mana = m.yuvaDurumu(ModelKaydi.YUVA_TERCUME).etkin?.let { e -> m.modeller.firstOrNull { it.manifest.modelId == e } }
            Not(
                if (mana == null) "Seçilmedi: Mana, Mim'in dil modelini kullanır. Bir modelin ⋯ menüsünden “Mana için kullan”."
                else "Mana: ${mana.manifest.name}",
                Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp),
            )
            if (mana != null) {
                TextButton(onClick = { m.manaModeliniKaldir(context) }, enabled = calisan == null, modifier = Modifier.padding(start = MehazTokens.Space.S.dp)) {
                    Text("Devre dışı bırak (varsayılana dön)")
                }
            }
        }
        if (m.anlamModelleri.isNotEmpty()) {
            AltBaslik("Anlam modeli · anlamca arama")
            m.anlamModelleri.forEach { k ->
                val id = k.manifest.modelId
                AnlamModelSatiri(k, etkin = m.anlamRol.etkin == id, acik = acik == id, isVar = calisan != null) { ac(id) }
            }
            m.anlamModelleri.firstOrNull { it.manifest.modelId == m.anlamRol.onceki }?.let { onceki ->
                TextButton(onClick = { m.anlamGeriDon(context) }, enabled = calisan == null, modifier = Modifier.padding(start = MehazTokens.Space.S.dp)) {
                    Text("Önceki anlam modeline dön · ${onceki.manifest.name}")
                }
            }
        }
        Column(bosluk) {
            if (calisan != null) {
                IsGostergesi(calisan)
            } else {
                Button(onClick = { secici.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Model ekle") }
                Not("Dosya uygulamaya kopyalanır, özeti doğrulanır; türü kendiliğinden anlaşılır.", Modifier.padding(top = MehazTokens.Space.XS.dp))
            }
        }
    }

    if (m.denemeDosyalari.isNotEmpty()) {
        SectionTitle("Model denemesindeki dosyalar")
        CardColumn {
            Not("Yeniden kopyalamadan modellere taşınır.", bosluk)
            m.denemeDosyalari.forEach { f -> DenemeSatiri(f, m.calisan == null) }
        }
    }
    if (m.bozuk.isNotEmpty()) {
        SectionTitle("Okunamayan kayıtlar")
        CardColumn {
            m.bozuk.forEach { f -> BozukSatiri(f, m.calisan == null) }
        }
    }
}

/** Kart içindeki küçük bölüm başlığı. */
@Composable
private fun AltBaslik(yazi: String) {
    Text(
        yazi,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.L.dp, top = MehazTokens.Space.S.dp),
    )
}

/** Model satırının başı: ad, kısa bilgi; dokununca ayrıntı açılır; sağda "⋯" işlem menüsü. */
@Composable
private fun ModelBasligi(
    ad: String,
    bilgi: String,
    etkin: Boolean,
    acik: Boolean,
    isVar: Boolean,
    onAc: () -> Unit,
    islemler: List<Pair<String, () -> Unit>>,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
            .clickable(role = Role.Button, onClickLabel = if (acik) "Ayrıntıyı gizle" else "Ayrıntıyı göster", onClick = onAc)
            .padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.XS.dp, top = MehazTokens.Space.S.dp, bottom = MehazTokens.Space.S.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(ad, style = MaterialTheme.typography.bodyLarge, fontWeight = if (etkin) FontWeight.SemiBold else FontWeight.Normal)
            Text(
                bilgi + if (etkin) " · etkin" else "",
                style = MaterialTheme.typography.bodySmall,
                color = if (etkin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            IconButton(onClick = { menu = true }, enabled = !isVar) {
                Icon(painterResource(MehazIcons.more), contentDescription = "$ad işlemleri", modifier = Modifier.size(22.dp))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                islemler.forEach { (yazi, is_) ->
                    DropdownMenuItem(text = { Text(yazi) }, onClick = { menu = false; is_() })
                }
            }
        }
    }
}

@Composable
private fun IsGostergesi(i: Is) {
    val m = ModelMerkezi
    when (i) {
        is Is.Kopyalaniyor -> IlerlemeDugmesi(
            "Kopyalanıyor · ${DenemeRaporu.gb(i.okunan)}" + (i.toplam?.let { " / ${DenemeRaporu.gb(it)}" } ?: ""),
            i.toplam?.takeIf { it > 0 }?.let { i.okunan.toFloat() / it },
            { m.iptal() },
        )
        is Is.Dogrulaniyor -> IlerlemeDugmesi(
            "Özet doğrulanıyor · ${DenemeRaporu.gb(i.okunan)} / ${DenemeRaporu.gb(i.toplam)}",
            if (i.toplam > 0) i.okunan.toFloat() / i.toplam else null,
            { m.iptal() },
        )
        is Is.Yukleniyor -> IlerlemeDugmesi(
            when {
                i.baglam > 0 -> "Yükleniyor · bağlam ${i.baglam} · ${i.isParcacigi} iş parçacığı"
                m.anlamIsi -> "Anlam modeli açılıyor ve deneniyor…"
                else -> "Bellek planlanıyor…"
            },
            null,
            null,
        )
        is Is.Uretiyor -> IlerlemeDugmesi("Kısa test cevabı üretiliyor…", null, { m.iptal() })
        is Is.Siliniyor -> IlerlemeDugmesi("Siliniyor · ${i.ad}", null, null)
        is Is.Kaydediliyor -> IlerlemeDugmesi("Kaydediliyor…", null, null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelSatiri(k: ModelKaydi.Kayitli, yuva: String, etkin: Boolean, acik: Boolean, cihaz: CihazOlcumu?, isVar: Boolean, onAc: () -> Unit) {
    val context = LocalContext.current
    val m = ModelMerkezi
    val mf = k.manifest
    var silinsinMi by remember { mutableStateOf(false) }
    val kucuk = MaterialTheme.typography.bodySmall
    val soluk = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        ModelBasligi(
            ad = mf.name,
            bilgi = listOfNotNull(DenemeRaporu.gb(mf.toplamBayt), mf.quantization, if (mf.engine == "litert-lm") "LiteRT-LM · GPU" else "GGUF").joinToString(" · "),
            etkin = etkin,
            acik = acik,
            isVar = isVar,
            onAc = onAc,
            islemler = listOfNotNull(
                if (!etkin) "Etkinleştir" to { m.etkinlestir(context, mf.modelId, yuva) } else null,
                // 1.24.1: Mana modelini dosyayı silmeden devre dışı bırakma (Mana yine Mim'in dil modeline döner).
                if (m.yuvaDurumu(ModelKaydi.YUVA_TERCUME).etkin != mf.modelId) "Mana için kullan" to { m.etkinlestir(context, mf.modelId, ModelKaydi.YUVA_TERCUME) }
                else "Mana: devre dışı bırak (varsayılana dön)" to { m.manaModeliniKaldir(context) },
                "Test et" to { m.test(context, mf.modelId, yuva) },
                "Özeti doğrula" to { m.dogrula(context, mf.modelId) },
                (if (acik) "Ayrıntıyı gizle" else "Ayrıntı") to onAc,
                "Sil" to { silinsinMi = true },
            ),
        )
        if (!acik) return@Column
        Column(Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.S.dp)) {
            Text(
                "Mimari: ${mf.architecture ?: "bilinmiyor"} · Niceleme: ${mf.quantization ?: "bilinmiyor"}\n" +
                    "Bağlam kapasitesi: ${mf.contextCapacity?.toString() ?: "bilinmiyor"} belirteç\n" +
                    "Lisans: ${mf.license ?: "bilinmiyor"}\n" +
                    "Dosya: ${mf.anaDosya.path}\n" +
                    "Eklendi: ${mf.importedAt?.take(10) ?: "?"} · motor " + (if (mf.engine == "litert-lm") "LiteRT-LM ${mf.engineVersion} (önce GPU, olmazsa CPU)" else "llama.cpp ${mf.engineVersion.take(7)}"),
                style = kucuk,
                color = soluk,
            )
            Text(
                "SHA-256: ${mf.anaDosya.sha256.take(16)}… (dokun: kopyala)",
                style = kucuk,
                color = soluk,
                modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Özeti kopyala") {
                    panoyaKopyala(context, "SHA-256", mf.anaDosya.sha256)
                    Toast.makeText(context, "Özet kopyalandı.", Toast.LENGTH_SHORT).show()
                },
            )
            // Canlı bellek planı: şu an yüklense hangi profil seçilirdi.
            val plan = cihaz?.let { m.plan(mf.modelId, it, yuva) }
            Text(
                when (plan) {
                    null -> if (cihaz == null) "Bellek planı: ölçülüyor…" else "Bellek planı: model başlığı okunamadı."
                    is Plan.Sigar -> "Şu an yüklense: bağlam ${plan.baglam} · ${plan.isParcacigi} iş parçacığı\n" +
                        "Gereken ~${DenemeRaporu.gb(plan.hesap.toplam)} (model ${DenemeRaporu.gb(plan.hesap.agirlik)} + çalışma belleği ${DenemeRaporu.gb(plan.hesap.kalici)})" +
                        (plan.butce?.let { " · modele ayrılabilir ${DenemeRaporu.gb(it)}" } ?: "") +
                        " · şu an güvenli boş ${DenemeRaporu.gb(plan.guvenliBos.coerceAtLeast(0))}" + (plan.not?.let { "\n$it" } ?: "") +
                        if (plan.hesap.kvKaba) "\n(Model yapısı eksik; bellek kaba tahminle hesaplandı.)" else ""
                    is Plan.Sigmaz -> "Şu an yüklenemez: " + m.sigmazMetni(plan)
                },
                style = kucuk,
                color = if (plan is Plan.Sigmaz) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = MehazTokens.Space.XS.dp),
            )
            m.kapanmalar[mf.modelId]?.let { b ->
                TextButton(onClick = { m.kapanmayiUnut(context, mf.modelId) }, enabled = !isVar) {
                    Text("Kapanma kaydını sil (bağlam $b) · yeniden büyük bağlamla dene")
                }
            }
            m.testler[mf.modelId]?.let { t ->
                val u = t.olcum
                Text(
                    "Son test: yükleme ${"%.1f".format(t.yuklemeMs / 1000.0)} sn · bağlam ${t.baglam} · ${t.isParcacigi} iş parçacığı\n" +
                        "ilk belirteç ${u.ilkBelirtecMs?.let { "%.2f sn".format(it / 1000.0) } ?: "?"} · " +
                        "${u.belirtecSaniye?.let { "%.1f".format(it) } ?: "?"} belirteç/sn · uygulama belleği ${DenemeRaporu.gb(t.rss)}" +
                        (t.not?.let { "\n$it" } ?: ""),
                    style = kucuk,
                    modifier = Modifier.padding(top = MehazTokens.Space.XS.dp),
                )
                Text("Test cevabı · Kütüphane kaynağı değil:", style = MaterialTheme.typography.labelSmall, color = soluk)
                Text(u.metin.trim().ifBlank { "(boş)" }, style = kucuk.copy(textDirection = TextDirection.Content), maxLines = 4)
            }
        }
    }
    if (silinsinMi) {
        AlertDialog(
            onDismissRequest = { silinsinMi = false },
            title = { Text("Model silinsin mi?") },
            text = {
                Text(
                    "${mf.name} (${DenemeRaporu.gb(mf.toplamBayt)}) uygulamadan silinir; bellekteyse önce çıkarılır. " +
                        (if (etkin) "Bu etkin model: varsa önceki model etkin olur, yoksa Mim ve Vird dil modelsiz kalır. " else "") +
                        "Model dosyası ortaktır; silinince her yerden gider. " +
                        "Bu modelden türetilmiş dizin yok. Telefondaki asıl dosyana dokunulmaz.",
                )
            },
            confirmButton = { TextButton(onClick = { silinsinMi = false; m.sil(context, mf.modelId) }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { silinsinMi = false }) { Text("Vazgeç") } },
        )
    }
}

/**
 * Kurulum › Dizinler (1.23.0, K64): kelime dizini (Lafız) ve anlam dizini (anlamca arama), her biri düz çubukla.
 * Kitap ya da model eklenince iş kendiliğinden başlamaz: "Başlat"a basılınca kelime dizini ve anlam dizini
 * hazırlanır (arka planda, bildirimle; uygulama kapalıyken de sürer). Durdur/Sürdür yalnız anlam dizini içindir
 * (kelime dizini birkaç dakikada biter).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.DizinlerBolumu() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { tr.mehaz.app.dizin.Dizinler.baslat(context) }
    val arama = tr.mehaz.app.kutuphane.AramaDizinleyici.durum
    val anlam = tr.mehaz.app.anlam.AnlamDizinleyici.durum
    var yenile by remember { mutableStateOf(0) }
    val durduruldu = remember(yenile, anlam) { tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(context) } &&
        anlam is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor
    val aramaBekliyor = arama is tr.mehaz.app.kutuphane.DizinDurumu.BaslatBekliyor
    val anlamBekliyor = anlam is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor && anlam.sebep == tr.mehaz.app.anlam.AnlamDizinleyici.BASLAT_BEKLIYOR
    val anlamSuruyor = anlam is tr.mehaz.app.anlam.AnlamDurumu.Hazirlaniyor ||
        (anlam is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor && !anlam.kalici)
    val bitmedi = anlam is tr.mehaz.app.anlam.AnlamDurumu.Hazirlaniyor || anlam is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor ||
        arama is tr.mehaz.app.kutuphane.DizinDurumu.Hazirlaniyor || aramaBekliyor
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    val bildirimIzni = remember(yenile) {
        android.os.Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val pilSerbest = remember(yenile, anlam) {
        context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }
    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        yenile++
        // İki retten sonra Android pencere açmaz: düğme sessiz kalmasın, bildirim ayarı açılsın.
        val etkinlik = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>().firstOrNull()
        if (!verildi && etkinlik?.shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS) != true) {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
            }
        }
    }
    var oncelikAcik by remember { mutableStateOf(false) }
    val oncelikSayisi = remember(oncelikAcik) { tr.mehaz.app.dizin.Dizinler.oncelik(context).size }

    CardColumn {
        DizinSatiri("Kelime dizini", "Bul › Lafız", aramaDurumu(arama))
        DizinSatiri("Anlam dizini", "Bul › Hibrit ve Sor", anlamDizinDurumu(anlam))
        Column(bosluk) {
            if (aramaBekliyor || anlamBekliyor) {
                Button(onClick = { tr.mehaz.app.dizin.Dizinler.kullaniciBaslatti(context); yenile++ }, modifier = Modifier.fillMaxWidth()) {
                    Text("Başlat")
                }
            } else if (durduruldu) {
                Button(onClick = { tr.mehaz.app.dizin.Dizinler.anlamiSurdur(context); yenile++ }, modifier = Modifier.fillMaxWidth()) {
                    Text("Sürdür")
                }
            }
            // Anlam işi sürerken Durdur her zaman görünür (kapı bu arada kapansa da; denetim 1.23.0).
            if (anlamSuruyor) {
                OutlinedButton(onClick = { tr.mehaz.app.dizin.Dizinler.anlamiDurdur(context); yenile++ }, modifier = Modifier.fillMaxWidth()) {
                    Text("Durdur")
                }
            }
            if (bitmedi) {
                TextButton(onClick = { oncelikAcik = true }) {
                    Text(if (oncelikSayisi == 0) "Önce dizinlenecek kitaplar" else "Önce dizinlenecek kitaplar ($oncelikSayisi)")
                }
            }
            if (aramaBekliyor || anlamBekliyor) {
                Not("Kitap ya da model ekleyince dizin kendiliğinden başlamaz; hazır olunca Başlat'a basın.", Modifier)
            }
        }
        if (bitmedi && (!bildirimIzni || !pilSerbest)) {
            Not(
                "Uygulama kapalıyken de sürmesi için" + (if (!bildirimIzni) " bildirim izni" else "") +
                    (if (!bildirimIzni && !pilSerbest) " ve" else "") + (if (!pilSerbest) " pil ayarında \"Kısıtlama yok\"" else "") + " gerekir.",
                bosluk,
            )
            FlowRow(Modifier.padding(horizontal = MehazTokens.Space.S.dp)) {
                if (!bildirimIzni) {
                    TextButton(onClick = { izinIste.launch(android.Manifest.permission.POST_NOTIFICATIONS) }) { Text("Bildirim izni ver") }
                }
                if (!pilSerbest) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                    .setData(android.net.Uri.fromParts("package", context.packageName, null)),
                            )
                        }
                    }) { Text("Pil ayarını aç") }
                }
            }
        }
    }
    if (oncelikAcik) OncelikPenceresi(onKapat = { oncelikAcik = false })
}

/** Bir dizinin ekrandaki hali: yazı, oran (null: akan çubuk), çubuk görünsün mü. */
private class DizinGorunumu(val yazi: String, val oran: Float?, val cubuk: Boolean, val hata: Boolean = false)

@Composable
private fun DizinSatiri(ad: String, ne: String, g: DizinGorunumu) {
    Column(Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ad, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Not(ne, Modifier)
        }
        Text(
            g.yazi,
            style = MaterialTheme.typography.bodySmall,
            color = if (g.hata) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = MehazTokens.Space.XS.dp),
        )
        if (g.cubuk) DuzCubuk(g.oran)
    }
}

private fun oranHesap(hazir: Int, toplam: Int): Float = if (toplam > 0) hazir.toFloat() / toplam else 0f

private fun aramaDurumu(d: tr.mehaz.app.kutuphane.DizinDurumu): DizinGorunumu {
    val nf = tr.mehaz.app.dizin.Dizinler::sayi
    return when (d) {
        tr.mehaz.app.kutuphane.DizinDurumu.Bilinmiyor -> DizinGorunumu("Denetleniyor…", null, false)
        is tr.mehaz.app.kutuphane.DizinDurumu.Hazir ->
            if (d.toplamSayfa == 0) DizinGorunumu("Kitap yok", null, false) else DizinGorunumu("Hazır · ${nf(d.toplamSayfa)} sayfa", 1f, true)
        is tr.mehaz.app.kutuphane.DizinDurumu.Hazirlaniyor ->
            DizinGorunumu("Hazırlanıyor · ${nf(d.hazirSayfa)} / ${nf(d.toplamSayfa)} sayfa", oranHesap(d.hazirSayfa, d.toplamSayfa), true)
        is tr.mehaz.app.kutuphane.DizinDurumu.BaslatBekliyor ->
            DizinGorunumu("Başlat bekliyor · ${nf(d.hazirSayfa)} / ${nf(d.toplamSayfa)} sayfa", oranHesap(d.hazirSayfa, d.toplamSayfa), true)
        is tr.mehaz.app.kutuphane.DizinDurumu.YerYok ->
            DizinGorunumu("Durdu: telefonda yer az (en az 300 MB gerekir)", oranHesap(d.hazirSayfa, d.toplamSayfa), true, hata = true)
        is tr.mehaz.app.kutuphane.DizinDurumu.Hata -> DizinGorunumu(d.mesaj, null, false, hata = true)
    }
}

private fun anlamDizinDurumu(d: tr.mehaz.app.anlam.AnlamDurumu): DizinGorunumu {
    val nf = tr.mehaz.app.dizin.Dizinler::sayi
    return when (d) {
        tr.mehaz.app.anlam.AnlamDurumu.ModelYok -> DizinGorunumu("Anlam modeli gerekli (yukarıda Model ekle)", null, false)
        tr.mehaz.app.anlam.AnlamDurumu.Bilinmiyor -> DizinGorunumu("Denetleniyor…", null, false)
        is tr.mehaz.app.anlam.AnlamDurumu.Hazir ->
            if (d.toplamSayfa == 0) DizinGorunumu("Kitap yok", null, false) else DizinGorunumu("Hazır · ${nf(d.toplamSayfa)} sayfa", 1f, true)
        is tr.mehaz.app.anlam.AnlamDurumu.Hazirlaniyor -> DizinGorunumu(
            "Hazırlanıyor · ${nf(d.hazirSayfa)} / ${nf(d.toplamSayfa)} sayfa" +
                (d.sayfaIci?.let { " · $it" } ?: "") + (d.hizMetni()?.let { "\n$it" } ?: ""),
            oranHesap(d.hazirSayfa, d.toplamSayfa),
            true,
        )
        is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor ->
            DizinGorunumu("${nf(d.hazirSayfa)} / ${nf(d.toplamSayfa)} sayfa · ${d.sebep}", oranHesap(d.hazirSayfa, d.toplamSayfa), true)
        is tr.mehaz.app.anlam.AnlamDurumu.Hata -> DizinGorunumu(d.mesaj, null, false, hata = true)
    }
}

/** Önce dizinlenecek kitapları seçme penceresi; seçim sırası korunur. */
@Composable
private fun OncelikPenceresi(onKapat: () -> Unit) {
    val context = LocalContext.current
    val kitaplar = (tr.mehaz.app.kutuphane.Kitaplar.liste as? tr.mehaz.app.kutuphane.KitapListesi.Hazir)?.kitaplar.orEmpty()
    var secili by remember { mutableStateOf(tr.mehaz.app.dizin.Dizinler.oncelik(context)) }
    var suzgec by remember { mutableStateOf("") }
    val gorunen = remember(suzgec, kitaplar) {
        val n = tr.mehaz.app.core.database.arama.AramaNormu.normallestir(suzgec)
        if (n.isBlank()) kitaplar
        else kitaplar.filter { k ->
            tr.mehaz.app.core.database.arama.AramaNormu.normallestir(k.baslik + " " + (k.muellif ?: "")).contains(n)
        }
    }
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("Önce dizinlenecek kitaplar") },
        text = {
            Column {
                Text(
                    "Seçtiğin kitaplar anlam dizininde önce işlenir; diğerleri sonra. Seçim sırası korunur.",
                    style = MaterialTheme.typography.bodySmall,
                )
                androidx.compose.material3.OutlinedTextField(
                    value = suzgec,
                    onValueChange = { suzgec = it },
                    singleLine = true,
                    label = { Text("Kitap ara") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = MehazTokens.Space.S.dp),
                )
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(gorunen.size) { i ->
                        val k = gorunen[i]
                        val sec = k.id in secili
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Checkbox) { secili = if (sec) secili - k.id else secili + k.id }
                                .padding(vertical = MehazTokens.Space.XS.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.Checkbox(checked = sec, onCheckedChange = null)
                            Column(Modifier.padding(start = MehazTokens.Space.S.dp)) {
                                Text(k.baslik, style = MaterialTheme.typography.bodyMedium)
                                k.muellif?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                tr.mehaz.app.dizin.Dizinler.oncelikKaydet(context, secili)
                onKapat()
            }) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (secili.isNotEmpty()) TextButton(onClick = { secili = emptyList() }) { Text("Temizle") }
                TextButton(onClick = onKapat) { Text("Vazgeç") }
            }
        },
    )
}

/** Anlam dizininin durumu, ekranda tek satır. */
fun anlamDurumMetni(d: tr.mehaz.app.anlam.AnlamDurumu): String {
    val nf = java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("tr"))
    return when (d) {
        tr.mehaz.app.anlam.AnlamDurumu.ModelYok -> "Anlam araması için model gerekli (Ayarlar › Kurulum › Modeller)."
        tr.mehaz.app.anlam.AnlamDurumu.Bilinmiyor -> "Anlam dizini denetleniyor…"
        is tr.mehaz.app.anlam.AnlamDurumu.Hazirlaniyor -> "Anlam dizini hazırlanıyor: ${nf.format(d.hazirSayfa)} / ${nf.format(d.toplamSayfa)} sayfa" +
            (d.sayfaIci?.let { " · $it" } ?: "") +
            (d.hizMetni()?.let { " · $it." } ?: ".") + (d.ayrinti?.let { "\nÖlçüm: $it." } ?: "")
        is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor -> "Anlam dizini ${nf.format(d.hazirSayfa)} / ${nf.format(d.toplamSayfa)} sayfa · ${d.sebep}."
        is tr.mehaz.app.anlam.AnlamDurumu.Hazir -> "Anlam dizini hazır: ${nf.format(d.toplamSayfa)} sayfa."
        is tr.mehaz.app.anlam.AnlamDurumu.Hata -> d.mesaj
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnlamModelSatiri(k: ModelKaydi.Kayitli, etkin: Boolean, acik: Boolean, isVar: Boolean, onAc: () -> Unit) {
    val context = LocalContext.current
    val m = ModelMerkezi
    val mf = k.manifest
    var silinsinMi by remember { mutableStateOf(false) }
    val kucuk = MaterialTheme.typography.bodySmall
    val soluk = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        val hiz = remember(mf.modelId, m.anlamTestleri) { tr.mehaz.app.anlam.AnlamMotoru.hiz(context, mf.anaDosya.sha256) }
        ModelBasligi(
            ad = mf.name,
            bilgi = listOfNotNull(
                if (mf.engine == tr.mehaz.app.model.merkez.AnlamDosyalari.MOTOR_LLAMA) "GGUF" else "ONNX",
                DenemeRaporu.gb(mf.toplamBayt), mf.quantization,
                hiz?.let { "${"%.1f".format(it)} parça/sn" },
            ).joinToString(" · "),
            etkin = etkin,
            acik = acik,
            isVar = isVar,
            onAc = onAc,
            islemler = listOfNotNull(
                if (!etkin) "Etkinleştir" to { m.anlamTest(context, mf.modelId, etkinlestir = true) } else null,
                "Test et" to { m.anlamTest(context, mf.modelId, etkinlestir = false) },
                "Özeti doğrula" to { m.dogrula(context, mf.modelId) },
                (if (acik) "Ayrıntıyı gizle" else "Ayrıntı") to onAc,
                "Sil" to { silinsinMi = true },
            ),
        )
        if (!acik) return@Column
        Column(Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.S.dp)) {
            Text(
                (if (mf.engine == tr.mehaz.app.model.merkez.AnlamDosyalari.MOTOR_LLAMA) "Motor: llama.cpp ${mf.engineVersion.take(7)}" else "Motor: ONNX Runtime ${mf.engineVersion}") + " · Niceleme: ${mf.quantization ?: "bilinmiyor"}\n" +
                    "Vektör boyutu: ${mf.embeddingDimension ?: "?"}\n" +
                    "Lisans: ${mf.license ?: "bilinmiyor"}\n" +
                    "Dosyalar: ${mf.files.joinToString { it.path }}\n" +
                    "Eklendi: ${mf.importedAt?.take(10) ?: "?"}",
                style = kucuk,
                color = soluk,
            )
            Text(
                "SHA-256: ${mf.anaDosya.sha256.take(16)}… (dokun: kopyala)",
                style = kucuk,
                color = soluk,
                modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Özeti kopyala") {
                    panoyaKopyala(context, "SHA-256", mf.anaDosya.sha256)
                    Toast.makeText(context, "Özet kopyalandı.", Toast.LENGTH_SHORT).show()
                },
            )
            m.anlamTestleri[mf.modelId]?.let { t ->
                Text(
                    "Son test: yükleme ${"%.1f".format(t.yuklemeMs / 1000.0)} sn · 3 cümle ${t.gommeMs} ms\n" +
                        "benzerlik: yakın cümle ${"%.2f".format(t.yakin)} · uzak cümle ${"%.2f".format(t.uzak)} → " +
                        (if (t.gecti) "geçti" else "geçmedi") +
                        (if (t.hizlar.isEmpty()) "" else "\nhız: " + t.hizlar.entries.joinToString(" · ") { (c, h) -> "$c çekirdek ${"%.1f".format(h)} parça/sn" } +
                            (t.secilen?.let { " → dizinlemede $it" } ?: "")) +
                        (t.motorBilgisi?.let { "\nİşlemci: " + it.trim().take(400) } ?: ""),
                    style = kucuk,
                    color = if (t.gecti) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = MehazTokens.Space.XS.dp),
                )
            }
        }
    }
    if (silinsinMi) {
        AlertDialog(
            onDismissRequest = { silinsinMi = false },
            title = { Text("Anlam modeli silinsin mi?") },
            text = {
                Text(
                    "${mf.name} (${DenemeRaporu.gb(mf.toplamBayt)}) uygulamadan silinir. Bu modelle kurulan anlam dizini de silinir " +
                        "(kitaplara ve Defterim'e dokunulmaz). " +
                        (if (etkin) "Bu etkin model: varsa önceki model etkin olur, yoksa Hibrit arama kapanır, Lafız çalışır. " else "") +
                        "Telefondaki asıl dosyalarına dokunulmaz.",
                )
            },
            confirmButton = { TextButton(onClick = { silinsinMi = false; m.sil(context, mf.modelId) }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { silinsinMi = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun DenemeSatiri(f: File, etkin: Boolean) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.bodyMedium)
            Text(DenemeRaporu.gb(f.length()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { ModelMerkezi.denemedenTasi(context, f) }, enabled = etkin) { Text("Modellere taşı") }
    }
}

@Composable
private fun BozukSatiri(f: File, etkin: Boolean) {
    val context = LocalContext.current
    var sor by remember { mutableStateOf(false) }
    val boyut = remember(f) { f.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.XS.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.bodySmall)
            Text(DenemeRaporu.gb(boyut), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = { sor = true }, enabled = etkin) { Text("Sil") }
    }
    if (sor) {
        AlertDialog(
            onDismissRequest = { sor = false },
            title = { Text("Okunamayan kayıt silinsin mi?") },
            text = { Text("${f.name} (${DenemeRaporu.gb(boyut)}) uygulamadan silinir. Telefondaki asıl dosyana dokunulmaz.") },
            confirmButton = { TextButton(onClick = { sor = false; ModelMerkezi.bozukSil(context, f) }) { Text("Sil") } },
            dismissButton = { TextButton(onClick = { sor = false }) { Text("Vazgeç") } },
        )
    }
}
