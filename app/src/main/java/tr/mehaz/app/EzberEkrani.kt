package tr.mehaz.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.EzberNotu
import tr.mehaz.app.core.database.ezber.EzberTuru
import tr.mehaz.app.core.database.ezber.Sureler
import tr.mehaz.app.core.designsystem.LocalMehazColors
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.ezber.EzberDefteri
import tr.mehaz.app.ezber.EzberMetni
import tr.mehaz.app.ezber.Mushaf
import tr.mehaz.app.hatirlatma.BildirimIzni
import tr.mehaz.app.hatirlatma.BildirimSesi
import tr.mehaz.app.hatirlatma.Hatirlatma
import tr.mehaz.app.hatirlatma.HatirlatmaAyari
import tr.mehaz.app.hatirlatma.HatirlatmaPlani
import tr.mehaz.app.mim.KonusKurallari

/** Defterim › Ezber defteri'nin sayfaları (3.3.2, K87; çizimi kullanıcı onayladı). */
sealed interface EzberSayfasi {
    data object Bugun : EzberSayfasi
    data object Ezberim : EzberSayfasi
    data object Duzenim : EzberSayfasi
    /** Tekrar ettin, nasıl geçti? */
    data class Degerlendir(val id: String, val takildigi: String? = null) : EzberSayfasi
    /** Ezberden okur, uygulama dinler (3.5.0, K92). */
    data class Dinle(val id: String) : EzberSayfasi
    /** Bölümün mushaftaki benzerleri, yan yana (3.8.0, K95). */
    data class Benzer(val id: String) : EzberSayfasi
    /** [id]: düzeltilen bölüm; null: yeni. [ezberde]: "Ezberimde var" işareti açık başlar. */
    data class Form(val id: String?, val ezberde: Boolean) : EzberSayfasi
}

@Stable
class EzberState {
    private val yigin = mutableStateListOf<EzberSayfasi>()
    val sayfa: EzberSayfasi? get() = yigin.lastOrNull()
    fun ac() { yigin.clear(); yigin.add(EzberSayfasi.Bugun) }
    fun git(s: EzberSayfasi) { yigin.add(s) }
    fun geri() { if (yigin.isNotEmpty()) yigin.removeAt(yigin.lastIndex) }
}

/** Defterim'in üstündeki giriş. */
@Composable
internal fun EzberGirisi(onAc: () -> Unit) {
    val d = EzberDefteri.durum
    AyarGrubu({
        AyarSatiri(
            MehazIcons.check, "Ezber defteri",
            alt = d?.takeIf { it.hepsi.isNotEmpty() }?.let { listOfNotNull(EzberMetni.baslik(it.gun), it.gun.biten.size.takeIf { n -> n > 0 && it.gun.kalan.isNotEmpty() }?.let { n -> "$n bitti" }).joinToString(" · ") },
            onClick = onAc, ileri = true,
        )
    })
}

@Composable
internal fun EzberEkrani(padding: PaddingValues, state: EzberState, onBildirimler: () -> Unit, onModeller: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { EzberDefteri.yenile(context) }
    val s = state.sayfa ?: return
    key(s) {
        ScreenColumn(padding) {
            when (s) {
                EzberSayfasi.Bugun -> Bugun(state)
                EzberSayfasi.Ezberim -> Ezberim(state)
                EzberSayfasi.Duzenim -> Duzenim(state, onBildirimler)
                is EzberSayfasi.Degerlendir -> Degerlendir(state, s)
                is EzberSayfasi.Dinle -> EzberDefteri.durum?.hepsi?.firstOrNull { it.id == s.id }?.let { b ->
                    EzberDinlemeSayfasi(b, state::geri, onModeller) { yerler -> state.geri(); state.geri(); state.git(EzberSayfasi.Degerlendir(b.id, yerler)) }
                }
                is EzberSayfasi.Benzer -> EzberDefteri.durum?.hepsi?.firstOrNull { it.id == s.id }?.let { BenzerAyetSayfasi(it, state::geri) }
                is EzberSayfasi.Form -> Form(state, s)
            }
            EzberDefteri.hata?.let { Not(it, renk = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun Bugun(state: EzberState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { SubpageHeader("Ezber defteri", state::geri) }
        YuvarlakDugme(MehazIcons.notebook, "Ezberim") { state.git(EzberSayfasi.Ezberim) }
        YuvarlakDugme(MehazIcons.sliders, "Düzenim") { state.git(EzberSayfasi.Duzenim) }
    }
    val d = EzberDefteri.durum ?: return
    val g = d.gun
    if (d.hepsi.isEmpty()) {
        Not("Dersini ya da ezberindeki bir yeri ekle. Ezberi mushafından yaparsın, burada takip edersin.")
        AnaDugme("+ Yeni ders ekle") { state.git(EzberSayfasi.Form(null, ezberde = false)) }
        OutlinedButton(onClick = { state.git(EzberSayfasi.Form(null, ezberde = true)) }, modifier = Modifier.fillMaxWidth()) { Text("+ Ezberimdekini ekle") }
        return
    }
    AyarGrubu({
        Column(Modifier.padding(MehazTokens.Space.XL.dp), verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
            Text(EzberMetni.baslik(g), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            EzberMetni.alt(g, d.bugun)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (g.toplam > 0) DuzCubuk(g.biten.size.toFloat() / g.toplam)
            EzberMetni.hafta(d.calisilanGun, d.haftaSayfa)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    })
    // Bugün yapılan, yapıldığı bölümde ✓ ile kalır; dokununca düzeltilir.
    val satirlar = g.kalan.map { it to null } + g.biten.map { it.first to it.second }
    val turu = { b: Ezber.Bolum, not: EzberNotu? -> if (not != null && b.ezberGunu == d.bugun) EzberTuru.YENI else b.tur(d.bugun) }
    for (t in EzberTuru.entries) {
        val l = satirlar.filter { (b, n) -> turu(b, n) == t }
        if (l.isEmpty()) continue
        Bolum(EzberMetni.tur(t))
        AyarGrubuListe(l) { (b, not) ->
            val alt = when {
                not != null -> EzberMetni.not(not)
                t == EzberTuru.YENI -> EzberDefteri.hocaYazisi(d.bugun)
                b.sonGun == null -> EzberMetni.once(null, d.bugun)
                else -> "Son tekrar: " + EzberMetni.once(b.sonGun, d.bugun).lowercase(TR)
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .clickable(role = Role.Button, onClickLabel = "Nasıl geçti?") { state.git(EzberSayfasi.Degerlendir(b.id)) }
                    .padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.M.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.L.dp),
            ) {
                Daire(not != null)
                Column(Modifier.weight(1f)) {
                    Text(b.baslik, style = MaterialTheme.typography.bodyLarge)
                    alt?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (not == null && t != EzberTuru.YENI) EzberMetni.durum(b, d.bugun)?.let { DurumHapi(it) }
            }
        }
    }
    if (g.birikmis > 0) Not("${g.birikmis} eski tekrar sonraki günlere kaldı.")
    AnaDugme("+ Yeni ders ekle") { state.git(EzberSayfasi.Form(null, ezberde = false)) }
}

@Composable
private fun Degerlendir(state: EzberState, s: EzberSayfasi.Degerlendir) {
    val context = LocalContext.current
    val id = s.id
    val b = EzberDefteri.durum?.hepsi?.firstOrNull { it.id == id }
    SubpageHeader(b?.baslik ?: "", state::geri)
    if (b == null) return
    var secili by remember { mutableStateOf(EzberDefteri.durum?.gun?.biten?.firstOrNull { it.first.id == id }?.second) }
    var takildigi by remember { mutableStateOf(s.takildigi?.ifEmpty { null } ?: b.takildigi) }
    var ara by remember { mutableStateOf<Map<EzberNotu, Int>>(emptyMap()) }
    LaunchedEffect(id) { EzberDefteri.araliklar(context, id) { ara = it } }
    if (Mushaf.yer(b) != null) AyarGrubu(
        { AyarSatiri(MehazIcons.mic, "Ezberimi dinle", onClick = { state.git(EzberSayfasi.Dinle(id)) }, ileri = true) },
        { AyarSatiri(MehazIcons.notebook, "Benzeyen ayetler", onClick = { state.git(EzberSayfasi.Benzer(id)) }, ileri = true) },
    )
    Not("Mushafa bakmadan okuyunca nasıldı?")
    AyarGrubuListe(EzberNotu.entries) { n ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).selectable(selected = secili == n, role = Role.RadioButton) { secili = n }
                .padding(horizontal = MehazTokens.Space.XL.dp, vertical = MehazTokens.Space.M.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(EzberMetni.not(n), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(EzberMetni.hal(n), ara[n]?.let(EzberMetni::gelir)).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (secili == n) Icon(painterResource(MehazIcons.check), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
    }
    OutlinedTextField(
        takildigi, { takildigi = it.take(500) }, label = { Text("Takıldığım yer (istersen yaz)") },
        modifier = Modifier.fillMaxWidth(),
    )
    AnaDugme("Kaydet", acik = secili != null) {
        secili?.let { EzberDefteri.kaydet(context, id, it, takildigi) }
        state.geri()
    }
}

@Composable
private fun Ezberim(state: EzberState) {
    SubpageHeader("Ezberim", state::geri)
    val d = EzberDefteri.durum ?: return
    if (d.hepsi.isEmpty()) Not("Henüz bir şey yok.")
    for (t in EzberTuru.entries) {
        val l = d.hepsi.filter { it.tur(d.bugun) == t }.sortedWith(compareBy({ it.sure ?: 999 }, { it.ilk ?: 0 }))
        if (l.isEmpty()) continue
        Bolum(EzberMetni.tur(t))
        AyarGrubuListe(l) { b ->
            AyarSatiri(
                null, b.baslik,
                alt = listOfNotNull(
                    if (t == EzberTuru.YENI && b.sonGun == null) null else EzberMetni.once(b.sonGun, d.bugun),
                    b.takildigi.takeIf { it.isNotBlank() }?.let { "Takıldığım: $it" },
                ).joinToString(" · "),
                onClick = { state.git(EzberSayfasi.Form(b.id, ezberde = b.ezberGunu != null)) },
                sag = EzberMetni.durum(b, d.bugun)?.let { { DurumHapi(it) } },
            )
        }
    }
    AnaDugme("+ Ezber ekle") { state.git(EzberSayfasi.Form(null, ezberde = true)) }
}

private enum class Yer(val ad: String) { SURE("Sure"), CUZ("Cüz"), BASKA("Başka") }

@Composable
private fun Form(state: EzberState, s: EzberSayfasi.Form) {
    val context = LocalContext.current
    val b = s.id?.let { id -> EzberDefteri.durum?.hepsi?.firstOrNull { it.id == id } }
    val cuz = b?.baslik?.let { Regex("^(\\d+)\\. cüz$").find(it)?.groupValues?.get(1) }
    var yer by remember { mutableStateOf(if (b == null || b.sure != null) Yer.SURE else if (cuz != null) Yer.CUZ else Yer.BASKA) }
    var sure by remember { mutableStateOf(b?.sure?.let { Sureler.hepsi[it - 1] }) }
    var ilk by remember { mutableStateOf((b?.ilk ?: 1).toString()) }
    var son by remember { mutableStateOf(b?.son?.toString() ?: "") }
    var no by remember { mutableStateOf(cuz ?: "") }
    var ad by remember { mutableStateOf(b?.takeIf { it.sure == null && cuz == null }?.baslik ?: "") }
    var ezberde by remember { mutableStateOf(s.ezberde) }
    var sureSec by remember { mutableStateOf(false) }
    var sil by remember { mutableStateOf(false) }

    SubpageHeader(if (b != null) b.baslik else if (s.ezberde) "Ezber ekle" else "Yeni ders", state::geri)
    Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
        for (y in Yer.entries) SecimHapi(y.ad, yer == y, Modifier.weight(1f)) { yer = y }
    }
    val rakam: (String) -> String = { it.filter(Char::isDigit).take(3) }
    val baslik: String? = when (yer) {
        Yer.SURE -> {
            AyarGrubu({ AyarSatiri(null, "Sure", deger = sure?.ad ?: "Seç", onClick = { sureSec = true }, ileri = true) })
            sure?.let { x ->
                Row(horizontalArrangement = Arrangement.spacedBy(MehazTokens.Space.M.dp)) {
                    SayiKutusu("İlk ayet", ilk, Modifier.weight(1f)) { ilk = rakam(it) }
                    SayiKutusu("Son ayet", son, Modifier.weight(1f)) { son = rakam(it) }
                }
                Not("${x.ad} ${x.ayet} ayet.")
                Sureler.baslik(x.no, ilk.toIntOrNull() ?: 0, son.toIntOrNull() ?: 0)
            }
        }
        Yer.CUZ -> {
            SayiKutusu("Kaçıncı cüz? (1–30)", no, Modifier.fillMaxWidth()) { no = rakam(it) }
            no.toIntOrNull()?.takeIf { it in 1..30 }?.let { "$it. cüz" }
        }
        Yer.BASKA -> {
            OutlinedTextField(ad, { ad = it.take(120) }, label = { Text("Adı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            ad.trim().ifEmpty { null }
        }
    }
    if (b == null) AyarGrubu({
        AyarSatiri(null, "Ezberimde var", alt = if (ezberde) "Eski tekrara girer" else "Yeni ders olarak başlar", onClick = { ezberde = !ezberde }, sag = { Switch(checked = ezberde, onCheckedChange = null) })
    })
    val var_ = baslik != null && EzberDefteri.durum?.hepsi.orEmpty().any { it.baslik == baslik && it.id != b?.id }
    if (var_) Not("Bu zaten defterinde.")
    AnaDugme(if (b != null) "Kaydet" else "Ekle", acik = baslik != null && !var_) {
        val x = sure?.takeIf { yer == Yer.SURE }
        val i = if (x != null) ilk.toIntOrNull() else null
        val j = if (x != null) son.toIntOrNull() else null
        if (b != null) EzberDefteri.duzelt(context, b.id, baslik!!, x?.no, i, j) else EzberDefteri.ekle(context, baslik!!, x?.no, i, j, ezberde)
        state.geri()
    }
    if (b != null) {
        OutlinedButton(onClick = { state.geri(); state.git(EzberSayfasi.Degerlendir(b.id)) }, modifier = Modifier.fillMaxWidth()) { Text("Tekrar ettim") }
        TextButton(onClick = { sil = true }, modifier = Modifier.fillMaxWidth()) { Text("Sil", color = MaterialTheme.colorScheme.error) }
    }
    if (sureSec) SureSecimi({ sureSec = false }) { x -> sure = x; ilk = "1"; son = x.ayet.toString(); sureSec = false }
    if (sil && b != null) AlertDialog(
        onDismissRequest = { sil = false }, title = { Text("Ezber defterinden silinsin mi?") }, text = { Text("“${b.baslik}” ve tekrar geçmişi silinir, geri getirilemez.") },
        confirmButton = { TextButton(onClick = { sil = false; EzberDefteri.sil(context, b.id); state.geri() }) { Text("Sil", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { sil = false }) { Text("Vazgeç") } },
    )
}

@Composable
private fun SureSecimi(onKapat: () -> Unit, onSec: (Sureler.Sure) -> Unit) {
    var ara by remember { mutableStateOf("") }
    val l = remember(ara) { KonusKurallari.sade(ara).let { q -> Sureler.hepsi.filter { q.isEmpty() || q in KonusKurallari.sade(it.ad) || it.no.toString() == q } } }
    AlertDialog(
        onDismissRequest = onKapat, title = { Text("Sure") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MehazTokens.Space.S.dp)) {
                OutlinedTextField(ara, { ara = it }, placeholder = { Text("Sure ara…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(l, key = { it.no }) { x ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { onSec(x) }.padding(horizontal = MehazTokens.Space.S.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${x.no}. ${x.ad}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text("${x.ayet} ayet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}

/** Hangi saat değiştiriliyor. */
private sealed interface SaatIsi {
    data class Hatirlatma(val eski: Int?) : SaatIsi
    data object SessizBas : SaatIsi
    data object SessizSon : SaatIsi
}

@Composable
private fun Duzenim(state: EzberState, onBildirimler: () -> Unit) {
    val context = LocalContext.current
    val a = Hatirlatma.ayar
    var is_ by remember { mutableStateOf<SaatIsi?>(null) }
    val yaz: (HatirlatmaAyari) -> Unit = { Hatirlatma.degistir(context, it) }
    SubpageHeader("Düzenim", state::geri)
    Bolum("Hocaya ders verdiğim günler")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz").forEachIndexed { i, g ->
            SecimHapi(g, i + 1 in EzberDefteri.hocaGunleri, Modifier.weight(1f), cok = true) { EzberDefteri.hocaGunu(context, i + 1) }
        }
    }
    Bolum("Hatırlatma")
    val izinYok = !BildirimIzni.acik(context)
    val d = EzberDefteri.durum
    val siradaki by produceState("", a, d) { while (true) { value = Hatirlatma.siradaki(context, d?.hepsi?.size ?: 1, d?.gun?.kalan?.size ?: 1); delay(5_000) } }
    AyarGrubu({
        AyarSatiri(
            null, "Bildirim gönder", alt = if (!a.acik) null else if (izinYok) "İzin kapalı" else siradaki, altRenk = if (izinYok) MaterialTheme.colorScheme.error else null,
            onClick = {
                yaz(a.copy(acik = !a.acik))
                if (!a.acik && izinYok) onBildirimler()
            },
            sag = { Switch(checked = a.acik, onCheckedChange = null) },
        )
    })
    if (a.acik && (izinYok || !BildirimIzni.tamVakit(context))) AyarGrubu({ AyarSatiri(MehazIcons.info, if (izinYok) "Bildirim izni ver" else "Vaktinde gelsin", deger = "Kapalı", onClick = onBildirimler, ileri = true) })
    if (a.acik) {
        Bolum("Saatler")
        AyarGrubuListe(a.saatler) { dk ->
            AyarSatiri(null, HatirlatmaPlani.saat(dk), alt = if (HatirlatmaPlani.sessizMi(dk, a)) "Sessiz saatte, gelmez" else null, onClick = { is_ = SaatIsi.Hatirlatma(dk) }, sag = {
                if (a.saatler.size > 1) MehazIconButton(MehazIcons.trash, "${HatirlatmaPlani.saat(dk)} saatini sil") { yaz(a.copy(saatler = a.saatler - dk)) }
            })
        }
        if (a.saatler.size < HatirlatmaPlani.EN_COK) TextButton(onClick = { is_ = SaatIsi.Hatirlatma(null) }) { Text("+ Saat ekle") }
        var ses by remember { mutableStateOf(BildirimSesi.secili(context)) }
        DisposableEffect(Unit) { onDispose { BildirimSesi.sus() } }
        AyarGrubu({ AcilirSecim("Ses", ses, BildirimSesi.entries.map { Secenek(it, it.baslik) }, { ses = it; BildirimSesi.sec(context, it) }) })
        Bolum("Sessiz saat")
        AyarGrubu(
            { AyarSatiri(null, "Başlangıç", deger = HatirlatmaPlani.saat(a.sessizBas), onClick = { is_ = SaatIsi.SessizBas }) },
            { AyarSatiri(null, "Bitiş", deger = HatirlatmaPlani.saat(a.sessizSon), onClick = { is_ = SaatIsi.SessizSon }) },
        )
    }
    is_?.let { x ->
        SaatPenceresi(
            ilk = when (x) { is SaatIsi.Hatirlatma -> x.eski ?: (12 * 60); SaatIsi.SessizBas -> a.sessizBas; SaatIsi.SessizSon -> a.sessizSon },
            engel = { dk -> if (x is SaatIsi.Hatirlatma) HatirlatmaPlani.engel(a, dk, x.eski) else null },
            onKapat = { is_ = null },
        ) { dk ->
            yaz(
                when (x) {
                    is SaatIsi.Hatirlatma -> a.copy(saatler = a.saatler.filter { it != x.eski } + dk)
                    SaatIsi.SessizBas -> a.copy(sessizBas = dk)
                    SaatIsi.SessizSon -> a.copy(sessizSon = dk)
                },
            )
            is_ = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaatPenceresi(ilk: Int, engel: (Int) -> String?, onKapat: () -> Unit, onTamam: (Int) -> Unit) {
    val d = rememberTimePickerState(initialHour = ilk / 60, initialMinute = ilk % 60, is24Hour = true)
    val dk = d.hour * 60 + d.minute
    val sebep = engel(dk)
    AlertDialog(
        onDismissRequest = onKapat,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                TimePicker(d)
                sebep?.let { Not(it, renk = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = sebep == null, onClick = { onTamam(dk) }) { Text("Tamam") } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
    )
}

// ---- Küçük parçalar ----

private val TR = java.util.Locale.forLanguageTag("tr")

@Composable
private fun Bolum(metin: String) = Text(
    metin, style = MaterialTheme.typography.titleSmall, color = LocalMehazColors.current.accent,
    modifier = Modifier.padding(start = MehazTokens.Space.S.dp, top = MehazTokens.Space.S.dp),
)

@Composable
private fun AnaDugme(yazi: String, acik: Boolean = true, onClick: () -> Unit) =
    Button(onClick = onClick, enabled = acik, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(yazi) }

@Composable
private fun SayiKutusu(ad: String, deger: String, modifier: Modifier, onChange: (String) -> Unit) =
    OutlinedTextField(deger, onChange, label = { Text(ad) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier)

@Composable
private fun Daire(dolu: Boolean) {
    val r = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape, color = if (dolu) r.primary else r.surface, border = if (dolu) null else BorderStroke(2.dp, r.onSurfaceVariant.copy(alpha = 0.5f)),
        modifier = Modifier.size(28.dp).semantics { contentDescription = if (dolu) "Yapıldı" else "Yapılmadı" },
    ) {
        if (dolu) Box(contentAlignment = Alignment.Center) { Icon(painterResource(MehazIcons.check), contentDescription = null, tint = r.onPrimary, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun DurumHapi(yazi: String) {
    val renk = when (yazi) { "Zayıf" -> LocalMehazColors.current.warning; "Gecikti" -> MaterialTheme.colorScheme.error; else -> LocalMehazColors.current.success }
    Surface(shape = RoundedCornerShape(50), color = renk.copy(alpha = 0.16f)) {
        Text(yazi, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = renk, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
    }
}

/** Seçim hapı; [cok]: birden çok seçilebilir (günler). */
@Composable
private fun SecimHapi(ad: String, secili: Boolean, modifier: Modifier = Modifier, cok: Boolean = false, onClick: () -> Unit) {
    val r = MaterialTheme.colorScheme
    val sekil = RoundedCornerShape(14.dp)
    Surface(
        shape = sekil, color = if (secili) r.primary else r.surface, border = if (secili) null else BorderStroke(1.dp, LocalMehazColors.current.border),
        modifier = modifier.clip(sekil).then(
            if (cok) Modifier.toggleable(secili, role = Role.Checkbox) { onClick() } else Modifier.selectable(secili, role = Role.RadioButton, onClick = onClick),
        ),
    ) {
        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            Text(ad, style = MaterialTheme.typography.bodyMedium, color = if (secili) r.onPrimary else r.onSurface, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}
