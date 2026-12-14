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
import androidx.compose.material3.AlertDialog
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

/** Müzakere › Ayarlar'daki model sayfaları (1.15.0, K54): her biri yalnız kendi bölümünü gösterir. */
enum class ModelBolumu { MIM_VIRD, TERCUME, ANLAM }

/**
 * Müzakere › Ayarlar › model sayfaları: Model Merkezi (Görev 6.2). Çalışan özelliktir, önizleme değildir.
 * Telefonun canlı belleği, pili ve ısısı birkaç saniyede bir yenilenir; her modelin o anki bellek planı gösterilir.
 * Dil modeli dosyaları ortaktır; Mim ve Vird ile Tercüme'nin etkin modeli ayrı yuvadadır (biri ötekini değiştirmez).
 */
@Composable
fun ColumnScope.ModelMerkeziBolumu(bolum: ModelBolumu = ModelBolumu.MIM_VIRD) {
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
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) m.iceAktar(context, uri)
    }
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)

    m.mesaj?.let { SonucSatiri(it.metin, basarili = !it.hata, modifier = Modifier.clickable { m.mesajiKapat() }) }

    // ── Telefon ──
    SectionTitle("Telefon")
    CardColumn {
        val c = cihaz
        Text(
            if (c == null) {
                "Ölçülüyor…"
            } else {
                buildString {
                    append("Boş bellek ${DenemeRaporu.gb(c.bosBellek)} / ${DenemeRaporu.gb(c.toplamBellek)}")
                    if (c.dusukBellek) append(" · bellek sıkışık")
                    append("\nPil ")
                    append(c.pilYuzdesi?.let { "%$it" } ?: "?")
                    c.pilSicakligi?.let { append(" · ${"%.1f".format(it)} °C") }
                    append(" · ısı: ${isilAdi(c.isilDurum)}")
                    if (bolum != ModelBolumu.ANLAM) {
                        val ayn = bolum == ModelBolumu.TERCUME
                        append("\nPerformans profili: ${m.profil(if (ayn) ModelKaydi.YUVA_TERCUME else ModelMerkezi.ROL).ad} (${if (ayn) "tercüme modelinin ayrı profil ayarı yok" else "Mim ayarlarından değişir"})")
                    }
                }
            },
            style = MaterialTheme.typography.bodySmall,
            modifier = bosluk,
        )
    }

    if (bolum == ModelBolumu.ANLAM) {
        AnlamModeliBolumu(acik = acik, onAc = { id -> acik = if (acik == id) null else id })
        return
    }
    val yuva = if (bolum == ModelBolumu.TERCUME) ModelKaydi.YUVA_TERCUME else ModelMerkezi.ROL
    val yuvaDurumu = m.yuvaDurumu(yuva)
    // ── Dil modeli ──
    SectionTitle(if (bolum == ModelBolumu.TERCUME) "Tercüme modeli · Arapça → Türkçe" else "Dil modeli · Mim ve Vird")
    if (bolum == ModelBolumu.TERCUME) {
        Text(
            "Model dosyaları ortaktır: eklediğin her dil modeli burada ve Dil modeli sayfasında görünür. Tercüme için " +
                "etkinleştirdiğin model Mim'i değiştirmez. Önerilen: TranslateGemma 4B (.gguf; dosyadan eklenir, indirme yok). " +
                "Tercüme modeli yoksa düz tercüme de dil modeliyle yapılır. Bir modeli silmek onu her yerden siler.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = MehazTokens.Space.S.dp),
        )
    }
    CardColumn {
        val calisan = m.calisan
        if (m.modeller.isEmpty()) {
            Text(
                "Henüz dil modeli yok. .gguf dosyasını ekle: uygulamaya kopyalanır ve özeti doğrulanır; telefondaki asıl dosyana dokunulmaz.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = bosluk,
            )
        }
        m.modeller.forEach { k ->
            val id = k.manifest.modelId
            ModelSatiri(
                k = k,
                yuva = yuva,
                etkin = yuvaDurumu.etkin == id,
                acik = acik == id,
                cihaz = cihaz,
                isVar = calisan != null,
                onAc = { acik = if (acik == id) null else id },
            )
        }
        val onceki = m.modeller.firstOrNull { it.manifest.modelId == yuvaDurumu.onceki }
        if (onceki != null) {
            TextButton(onClick = { m.geriDon(context, yuva) }, enabled = calisan == null, modifier = Modifier.padding(start = MehazTokens.Space.S.dp)) {
                Text("Önceki modele dön · ${onceki.manifest.name}")
            }
        }
        Column(bosluk) {
            if (calisan != null) {
                if (!m.anlamIsi) IsGostergesi(calisan)
            } else {
                OutlinedButton(onClick = { secici.launch(arrayOf("application/octet-stream", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Dosyadan ekle (.gguf)")
                }
            }
        }
    }

    // ── Model denemesinden taşıma (yalnız Mim ve Vird sayfasında) ──
    if (bolum == ModelBolumu.MIM_VIRD && m.denemeDosyalari.isNotEmpty()) {
        SectionTitle("Model denemesindeki dosyalar")
        CardColumn {
            Text(
                "Model denemesine kopyaladığın dosyayı yeniden kopyalamadan buraya taşıyabilirsin; denemeden çıkar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = bosluk,
            )
            m.denemeDosyalari.forEach { f -> DenemeSatiri(f, m.calisan == null) }
        }
    }

    // ── Okunamayan kayıtlar ──
    if (bolum == ModelBolumu.MIM_VIRD && m.bozuk.isNotEmpty()) {
        SectionTitle("Okunamayan kayıtlar")
        CardColumn {
            m.bozuk.forEach { f -> BozukSatiri(f, m.calisan == null) }
        }
    }
}

private fun isilAdi(d: Int?): String = when (d) {
    null -> "?"
    0 -> "yok"
    1 -> "hafif"
    2 -> "orta"
    3 -> "ağır"
    else -> "kritik"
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                .clickable(role = Role.Button, onClickLabel = if (acik) "Ayrıntıyı gizle" else "Ayrıntıyı göster", onClick = onAc)
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(mf.name, style = MaterialTheme.typography.bodyLarge, fontWeight = if (etkin) FontWeight.SemiBold else FontWeight.Normal)
                Text(
                    listOfNotNull(DenemeRaporu.gb(mf.toplamBayt), mf.quantization, mf.architecture).joinToString(" · ") +
                        if (etkin) " · etkin" else "",
                    style = kucuk,
                    color = if (etkin) MaterialTheme.colorScheme.primary else soluk,
                )
                // Öbür yuvada etkinse bilgi olarak (1.15.0): silmenin iki tarafı da etkilediği görünsün.
                val obur = if (yuva == ModelKaydi.YUVA_TERCUME) m.rol else m.tercumeRol
                if (obur.etkin == mf.modelId) {
                    Text(if (yuva == ModelKaydi.YUVA_TERCUME) "Mim ve Vird'in modeli" else "Tercüme modeli olarak etkin", style = kucuk, color = soluk)
                }
            }
            Text(if (acik) " ▴" else " ▾", color = soluk)
        }
        if (!acik) return@Column
        Column(Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.L.dp, bottom = MehazTokens.Space.S.dp)) {
            Text(
                "Mimari: ${mf.architecture ?: "bilinmiyor"} · Niceleme: ${mf.quantization ?: "bilinmiyor"}\n" +
                    "Bağlam kapasitesi: ${mf.contextCapacity?.toString() ?: "bilinmiyor"} belirteç\n" +
                    "Lisans: ${mf.license ?: "bilinmiyor"}\n" +
                    "Dosya: ${mf.anaDosya.path}\n" +
                    "Eklendi: ${mf.importedAt?.take(10) ?: "?"} · motor llama.cpp ${mf.engineVersion.take(7)}",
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
            FlowRow {
                if (!etkin) TextButton(onClick = { m.etkinlestir(context, mf.modelId, yuva) }, enabled = !isVar) { Text("Etkinleştir") }
                TextButton(onClick = { m.test(context, mf.modelId, yuva) }, enabled = !isVar) { Text("Test et") }
                TextButton(onClick = { m.dogrula(context, mf.modelId) }, enabled = !isVar) { Text("Özeti doğrula") }
                TextButton(onClick = { silinsinMi = true }, enabled = !isVar) { Text("Sil") }
            }
        }
    }
    if (silinsinMi) {
        val oburEtkin = m.yuvaDurumu(if (yuva == ModelKaydi.YUVA_TERCUME) ModelMerkezi.ROL else ModelKaydi.YUVA_TERCUME).etkin == mf.modelId
        AlertDialog(
            onDismissRequest = { silinsinMi = false },
            title = { Text("Model silinsin mi?") },
            text = {
                Text(
                    "${mf.name} (${DenemeRaporu.gb(mf.toplamBayt)}) uygulamadan silinir; bellekteyse önce çıkarılır. " +
                        (if (etkin) "Bu etkin model: varsa önceki model etkin olur, yoksa ${if (yuva == ModelKaydi.YUVA_TERCUME) "tercümeyi Mim'in dil modeli yapar" else "Mim ve Vird dil modelsiz kalır"}. " else "") +
                        // Öbür yuvada da etkinse onu da söyle (denetim 1.15.0).
                        (if (oburEtkin) "Bu model ${if (yuva == ModelKaydi.YUVA_TERCUME) "Mim ve Vird" else "tercüme"} için de etkin; orada da önceki modele dönülür ya da model kalmaz. " else "") +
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
 * Anlam modeli bölümü (Görev 6.3): EmbeddingGemma ONNX + tokenizer.model eklenir, test edilir, etkinleştirilir.
 * Etkin model anlam dizinini arka planda kurar; Araştır'da Hibrit seçilebilir.
 */
@Composable
private fun ColumnScope.AnlamModeliBolumu(acik: String?, onAc: (String) -> Unit) {
    val context = LocalContext.current
    val m = ModelMerkezi
    val bosluk = Modifier.padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp)
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uriler ->
        if (uriler.isNotEmpty()) m.anlamIceAktar(context, uriler)
    }
    SectionTitle("Anlam modeli · Hibrit arama")
    CardColumn {
        val calisan = m.calisan
        if (m.anlamModelleri.isEmpty()) {
            Text(
                "Henüz anlam modeli yok. İki yol var: EmbeddingGemma GGUF dosyası (.gguf, tek dosya; llama.cpp ile çalışır) ya da " +
                    "EmbeddingGemma'nın ONNX dosyası (.onnx; .onnx dosyası küçükse ağırlığı aynı adlı .onnx_data dosyasındadır, onu da) ile aynı klasördeki tokenizer.model birlikte. " +
                    "Dosyalar uygulamaya kopyalanır ve özetleri doğrulanır.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = bosluk,
            )
        }
        m.anlamModelleri.forEach { k ->
            AnlamModelSatiri(k, etkin = m.anlamRol.etkin == k.manifest.modelId, acik = acik == k.manifest.modelId, isVar = calisan != null, onAc = { onAc(k.manifest.modelId) })
        }
        val onceki = m.anlamModelleri.firstOrNull { it.manifest.modelId == m.anlamRol.onceki }
        if (onceki != null) {
            TextButton(onClick = { m.anlamGeriDon(context) }, enabled = calisan == null, modifier = Modifier.padding(start = MehazTokens.Space.S.dp)) {
                Text("Önceki anlam modeline dön · ${onceki.manifest.name}")
            }
        }
        if (m.anlamRol.etkin != null) {
            Text(
                anlamDurumMetni(tr.mehaz.app.anlam.AnlamDizinleyici.durum),
                style = MaterialTheme.typography.bodySmall,
                modifier = bosluk,
            )
            AnlamDizinAraclari()
        }
        Column(bosluk) {
            if (calisan != null) {
                if (m.anlamIsi) IsGostergesi(calisan)
            } else {
                OutlinedButton(onClick = { secici.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Dosyalardan ekle (.gguf ya da .onnx + tokenizer.model)")
                }
            }
        }
    }
}

/**
 * Anlam dizini araçları (Görev 6.3 düzeltmesi): durdur/sürdür, önce dizinlenecek kitaplar, arka planda sürmesi için
 * bildirim izni ve pil kısıtlaması. Dizinleme bildirimle arka planda sürer (uygulama kapalı, ekran kilitli).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnlamDizinAraclari() {
    val context = LocalContext.current
    val d = tr.mehaz.app.anlam.AnlamDizinleyici.durum
    val durduruldu = tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(context) &&
        d is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor
    val bitmedi = d is tr.mehaz.app.anlam.AnlamDurumu.Hazirlaniyor || d is tr.mehaz.app.anlam.AnlamDurumu.Bekliyor
    var yenile by remember { mutableStateOf(0) }
    val bildirimIzni = remember(yenile) {
        android.os.Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }
    val pilSerbest = remember(yenile, d) {
        context.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }
    val izinIste = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        yenile++
        // İki retten sonra Android pencere açmaz (gerekçe de istenmez): düğme sessiz kalmasın, bildirim ayarı açılsın.
        // İlk retten sonra gerekçe istenir; o zaman ayar açılmaz, düğme yeniden sorar.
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
    FlowRow(Modifier.padding(horizontal = MehazTokens.Space.S.dp)) {
        if (durduruldu) {
            TextButton(onClick = { tr.mehaz.app.dizin.Dizinler.anlamiSurdur(context); yenile++ }) { Text("Dizinlemeyi sürdür") }
        } else if (bitmedi) {
            TextButton(onClick = { tr.mehaz.app.dizin.Dizinler.anlamiDurdur(context); yenile++ }) { Text("Dizinlemeyi durdur") }
        }
        if (bitmedi) {
            TextButton(onClick = { oncelikAcik = true }) {
                Text(if (oncelikSayisi == 0) "Önce dizinlenecek kitaplar" else "Önce dizinlenecek kitaplar ($oncelikSayisi)")
            }
        }
    }
    if (bitmedi && (!bildirimIzni || !pilSerbest)) {
        Text(
            "Dizinleme uygulama kapalıyken ve ekran kilitliyken de sürer; ilerleme bildirimde görünür." +
                (if (!pilSerbest) " Telefonun pil yönetimi durdurmasın diye Me'haz'ın pil ayarını \"Kısıtlama yok\" yap (Xiaomi: Pil tasarrufu › Kısıtlama yok)." else ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = MehazTokens.Space.L.dp),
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
    if (oncelikAcik) OncelikPenceresi(onKapat = { oncelikAcik = false })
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
        tr.mehaz.app.anlam.AnlamDurumu.ModelYok -> "Anlam araması için model gerekli (Ayarlar › Mim › Anlam modeli)."
        tr.mehaz.app.anlam.AnlamDurumu.Bilinmiyor -> "Anlam dizini denetleniyor…"
        is tr.mehaz.app.anlam.AnlamDurumu.Hazirlaniyor -> "Anlam dizini hazırlanıyor: ${nf.format(d.hazirSayfa)} / ${nf.format(d.toplamSayfa)} sayfa" +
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MehazTokens.Layout.TOUCH_MIN.dp)
                .clickable(role = Role.Button, onClickLabel = if (acik) "Ayrıntıyı gizle" else "Ayrıntıyı göster", onClick = onAc)
                .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(mf.name, style = MaterialTheme.typography.bodyLarge, fontWeight = if (etkin) FontWeight.SemiBold else FontWeight.Normal)
                val hiz = remember(mf.modelId, m.anlamTestleri) { tr.mehaz.app.anlam.AnlamMotoru.hiz(context, mf.anaDosya.sha256) }
                Text(
                    listOfNotNull(
                        if (mf.engine == tr.mehaz.app.model.merkez.AnlamDosyalari.MOTOR_LLAMA) "GGUF · llama.cpp" else "ONNX",
                        DenemeRaporu.gb(mf.toplamBayt), mf.quantization, mf.embeddingDimension?.let { "$it boyut" },
                        hiz?.let { "hız ${"%.1f".format(it)} parça/sn" } ?: "hız ölçülmedi (▾ › Test et)",
                    ).joinToString(" · ") +
                        if (etkin) " · etkin" else "",
                    style = kucuk,
                    color = if (etkin) MaterialTheme.colorScheme.primary else soluk,
                )
            }
            Text(if (acik) " ▴" else " ▾", color = soluk)
        }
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
            FlowRow {
                if (!etkin) TextButton(onClick = { m.anlamTest(context, mf.modelId, etkinlestir = true) }, enabled = !isVar) { Text("Etkinleştir") }
                TextButton(onClick = { m.anlamTest(context, mf.modelId, etkinlestir = false) }, enabled = !isVar) { Text("Test et") }
                TextButton(onClick = { m.dogrula(context, mf.modelId) }, enabled = !isVar) { Text("Özeti doğrula") }
                TextButton(onClick = { silinsinMi = true }, enabled = !isVar) { Text("Sil") }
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
