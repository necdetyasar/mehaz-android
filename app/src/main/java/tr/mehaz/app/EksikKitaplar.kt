package tr.mehaz.app

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import tr.mehaz.app.core.database.kitap.BekleyenKitaplar
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazPencere
import tr.mehaz.app.kutuphane.IceAktarma
import tr.mehaz.app.kutuphane.KitapDeposu
import tr.mehaz.app.kutuphane.KutuphaneDeposu

/** Yedekteki listede olup telefonda bulunmayan kitaplar; bekletir, ana iş parçacığında çağrılmaz. */
internal fun eksikleriOku(app: Context): List<BekleyenKitaplar.Kitap> = try {
    KutuphaneDeposu.yazici.submit<List<BekleyenKitaplar.Kitap>> { BekleyenKitaplar(KutuphaneDeposu.okuma(app)).liste() }.get()
} catch (e: Exception) {
    Log.w("EksikKitaplar", "Eksik kitaplar okunamadı", e)
    emptyList()
}

/**
 * Kütüphane › Eksik kitaplar (4.3.0, K106): yedekten dönen kütüphanenin dosyası olmayan kitapları. Kaynağı belli olan iner; PDF gibi
 * elle eklenmiş olanın dosyası seçilir ve kitap bilgisiyle, kaldığı yerle geri gelir.
 */
@Composable
internal fun EksikSayfasi(padding: PaddingValues, kitaplar: List<BekleyenKitaplar.Kitap>, ekleme: KitapEkleme, onAyrinti: () -> Unit, onDepoBagla: () -> Unit, onDegisti: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val depoVar = remember(KitapDeposu.surum) { KitapDeposu.bagli(app) }
    var temizle by remember { mutableStateOf(false) }
    val siradakiler = IceAktarma.siradakiler()
    val suren = IceAktarma.surenKaynak
    fun hal(k: BekleyenKitaplar.Kitap): IndirmeHali = (k.depoYolu ?: k.samile).let { if (it == null) IndirmeHali.YOK else if (it == suren) IndirmeHali.SURUYOR else if (it in siradakiler) IndirmeHali.SIRADA else IndirmeHali.YOK }
    // Kendi deposundan gelen kitap depo bağlanmadan inmez.
    fun iner(k: BekleyenKitaplar.Kitap) = if (k.depoYolu != null) depoVar else k.samile != null
    ScreenList(padding, ust = { SubpageHeader("Eksik kitaplar", onBack) }) {
        item("ekleme") { EklemeSatiri(ekleme, onAyrinti) }
        if (!depoVar && kitaplar.any { it.depoYolu != null }) item("bagla") { AyarGrubu({ AyarSatiri(MehazIcons.indir, MenuSayfa.HUGGING_FACE.title, deger = "Bağlı değil", onClick = onDepoBagla, ileri = true) }) }
        item("sayi") {
            val inecek = kitaplar.filter { iner(it) && hal(it) == IndirmeHali.YOK }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${sayiYaz(kitaplar.size)} kitap", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (inecek.size > 1) TextButton(onClick = { IceAktarma.eksikEkle(context, inecek) }) { Text("Hepsini indir") }
            }
        }
        ayarGrubu(kitaplar, { it.id }) { k ->
            AyarSatiri(
                null, k.baslik, alt = listOfNotNull(k.muellif, k.cilt, if (k.inebilir) null else "dosyası gerekli").joinToString(" · "),
                sag = {
                    if (!k.inebilir) MehazIconButton(MehazIcons.dosya, "Dosya seç", onClick = ekleme.dosya)
                    else if (iner(k)) IndirmeDugmesi(hal(k), { IceAktarma.eksikEkle(context, listOf(k)) }) { IceAktarma.kuyruk.firstOrNull { it.kaynak == (k.depoYolu ?: k.samile) }?.let { IceAktarma.kuyruktanCikar(it.no) } }
                },
            )
        }
        if (kitaplar.isNotEmpty()) item("temizle") { TextButton(onClick = { temizle = true }) { Text("Listeyi temizle") } }
    }
    if (temizle) MehazPencere(
        onKapat = { temizle = false },
        baslik = "Liste temizlensin mi?",
        icerik = { Text("Bu kitapların adı, dalı ve kaldığın yeri unutulur. Notların ve vurguların kalır.") },
        onay = {
            TextButton(onClick = {
                temizle = false
                val idler = kitaplar.map { it.id }
                KutuphaneDeposu.yazici.execute {
                    runCatching { BekleyenKitaplar(KutuphaneDeposu.okuma(app)).let { b -> idler.forEach(b::birak) } }.onFailure { Log.e("EksikKitaplar", "Liste temizlenemedi", it) }
                    context.mainExecutor.execute(onDegisti)
                }
            }) { Text("Temizle", color = MaterialTheme.colorScheme.error) }
        },
        vazgec = { TextButton(onClick = { temizle = false }) { Text("Vazgeç") } },
    )
}
