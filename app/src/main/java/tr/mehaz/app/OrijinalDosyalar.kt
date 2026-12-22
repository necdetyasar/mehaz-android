package tr.mehaz.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.kutuphane.OzgunDosya
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.kutuphane.Sistem.mb

/** Listedeki bir orijinal: kitabı varsa adı ve dalı kitaptan, yoksa silinirken saklanan bilgiden. */
private class Orijinal(val sha: String, val baslik: String, val dal: String?, val kitapVar: Boolean, val tur: String, val boyut: Long, val kontrolsuz: Int)

private fun oku(app: android.content.Context): List<Orijinal> {
    class K(val baslik: String, val dal: String?, val kalan: Int)
    val kitaplar = HashMap<String, K>()
    KutuphaneDeposu.yazici.submit {
        KutuphaneDeposu.okuma(app).sorgu(
            "SELECT source_sha256, title, category, (SELECT count(*) FROM page p WHERE p.book_id=b.id AND p.ocr=1) FROM book b",
        ) { kitaplar[it.metin(0) ?: ""] = K(it.metin(1) ?: "", it.metin(2), it.int(3)) }
    }.get()
    return OzgunDosya.hepsi(app).map { o ->
        val k = kitaplar[o.sha]
        Orijinal(
            o.sha, k?.baslik ?: o.silinenBaslik ?: o.ad ?: "Adı bilinmiyor", if (k != null) k.dal else o.silinenDal, k != null,
            if (o.fotograf) "${sayiYaz(o.dosyalar.size)} fotoğraf" else o.uzanti.uppercase(java.util.Locale.ROOT), o.boyut, k?.kalan ?: 0,
        )
    }
}

/**
 * Ayarlar › Kütüphane › Orijinal dosyalar (3.0.3, K80): eklenen kitapların saklanan orijinalleri; ana dal, alt dal, eser
 * ve boyutla. Biri ya da birkaçı seçilip silinir: kitabın metni, notlar ve arama kalır, yalnız "Özgün sayfa" kalkar.
 */
@Composable
internal fun OrijinalDosyalarSayfasi() {
    val context = LocalContext.current
    val app = context.applicationContext
    val kapsam = rememberCoroutineScope()
    var surum by remember { mutableIntStateOf(0) }
    var liste by remember { mutableStateOf<List<Orijinal>?>(null) }
    var hata by remember { mutableStateOf(false) }
    var secili by remember { mutableStateOf(setOf<String>()) }
    var onay by remember { mutableStateOf(false) }
    LaunchedEffect(surum) {
        withContext(Dispatchers.IO) { runCatching { oku(app) } }.onSuccess { liste = it }.onFailure { hata = true }
    }
    val l = liste
    if (hata) { Not("Liste okunamadı."); return }
    if (l == null) { Not("Okunuyor…"); return }
    if (l.isEmpty()) {
        Not("Saklanan orijinal dosya yok. Bundan sonra eklediğin her kitabın dosyası burada durur. Daha önce eklenmiş kitap için aynı dosyayı yeniden seç: kitabın metni ve notların kalır, orijinali bağlanır.")
        return
    }
    AyarGrubu({ DegerSatiri("${sayiYaz(l.size)} dosya", mb(l.sumOf { it.boyut })) })
    Not("Bu dosyalar yalnız bu uygulamada durur; yedeğe girmez. Orijinali silince kitabın metni, notların ve arama kalır; yalnız \"Özgün sayfa\" açılmaz. Aynı dosyayı yeniden eklersen geri bağlanır.")

    val (duran, silinmis) = l.partition { it.kitapVar }
    val tr = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr"))
    val sec: (Orijinal) -> Unit = { o -> secili = if (o.sha in secili) secili - o.sha else secili + o.sha }
    // Ana dal sırası uygulamadaki gibi; dalı olmayanlar sonda.
    val anaSira = IlimDallari.all.map { it.id }
    duran.groupBy { it.dal?.take(6) }.toList().sortedBy { (d, _) -> anaSira.indexOf(d).let { if (it < 0) Int.MAX_VALUE else it } }.forEach { (ana, grup) ->
        AyarBasligi(ana?.let { dalAdi(it) } ?: "Dalı belirlenmemiş")
        grup.groupBy { it.dal?.takeIf { d -> d.length > 6 } }.toList().sortedBy { it.first ?: "" }.forEach { (alt, kitaplar) ->
            if (alt != null) Not(dalAdi(alt).substringAfter(" › "))
            AyarGrubuListe(kitaplar.sortedWith { a, b -> tr.compare(a.baslik, b.baslik) }) { o -> OrijinalSatiri(o, o.sha in secili) { sec(o) } }
        }
    }
    if (silinmis.isNotEmpty()) {
        AyarBasligi("Kitabı silinmiş")
        AyarGrubuListe(silinmis.sortedWith { a, b -> tr.compare(a.baslik, b.baslik) }) { o -> OrijinalSatiri(o, o.sha in secili) { sec(o) } }
    }

    val secilenler = l.filter { it.sha in secili }
    Button(
        onClick = { onay = true },
        enabled = secilenler.isNotEmpty() && !IceAktarma.mesgul,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { Text(if (secilenler.isEmpty()) "Silmek için seç" else "Seçilen ${sayiYaz(secilenler.size)} dosyayı sil · ${mb(secilenler.sumOf { it.boyut })}") }
    if (IceAktarma.mesgul) Not("Kitap ekleme sürüyor; bitince silebilirsin.")

    if (onay) {
        val kalan = secilenler.sumOf { it.kontrolsuz }
        AlertDialog(
            onDismissRequest = { onay = false },
            title = { Text(if (secilenler.size == 1) "Orijinal dosya silinsin mi?" else "${sayiYaz(secilenler.size)} orijinal dosya silinsin mi?") },
            text = {
                Text(
                    "Kitapların metni, notların ve arama kalır; yalnız \"Özgün sayfa\" açılmaz." +
                        if (kalan > 0) "\n\n${sayiYaz(kalan)} sayfa henüz kontrol edilmedi. Orijinali silersen bu sayfaları özgün sayfayla karşılaştıramazsın." else "",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onay = false
                    val shalar = secilenler.map { it.sha }
                    val kb = secilenler.sumOf { it.boyut } / 1024
                    kapsam.launch {
                        withContext(Dispatchers.IO) { shalar.forEach { OzgunDosya.sil(app, it) } }
                        Sistem.olay(app, "OZGUN_SILINDI", mapOf("dosya" to shalar.size.toLong(), "kb" to kb))
                        secili = emptySet()
                        surum++
                    }
                }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { onay = false }) { Text("Vazgeç") } },
        )
    }
}

@Composable
private fun OrijinalSatiri(o: Orijinal, secili: Boolean, onDegis: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .toggleable(value = secili, role = Role.Checkbox, onValueChange = { onDegis() })
            .padding(horizontal = MehazTokens.Space.L.dp, vertical = MehazTokens.Space.S.dp),
    ) {
        Checkbox(checked = secili, onCheckedChange = null)
        Spacer(Modifier.width(MehazTokens.Space.M.dp))
        Column(Modifier.weight(1f)) {
            Text(o.baslik, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(o.tur, o.kontrolsuz.takeIf { it > 0 }?.let { "${sayiYaz(it)} sayfa kontrol edilmedi" }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(MehazTokens.Space.S.dp))
        Text(mb(o.boyut), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
