package tr.mehaz.app.okuyucu

import androidx.compose.material3.TextButton
import tr.mehaz.app.core.designsystem.MehazPencere
import android.content.Context
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import tr.mehaz.app.KitapKapagi
import tr.mehaz.app.KutuphaneListesi
import tr.mehaz.app.MehazIconButton
import tr.mehaz.app.MehazSearchField
import tr.mehaz.app.core.database.kitap.BaslikEsleme
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.core.database.kitap.KullaniciBasliklari
import tr.mehaz.app.core.designsystem.MehazIcons
import tr.mehaz.app.core.designsystem.MehazTokens
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import java.util.concurrent.Executors

/** Altta açılacak kitapların sırası: son birlikte okunan, metin/şerh bağı olan, aynı eserin öbür ciltleri, kalanlar ada göre. */
internal fun ikinciAdaylari(acik: KitapKaydi, hepsi: List<KitapKaydi>, sonIkinci: String?): List<KitapKaydi> {
    val kok = acik.serhEttigi ?: acik.id
    fun derece(k: KitapKaydi) = when {
        k.id == sonIkinci -> 0
        k.id == kok || k.serhEttigi == kok || k.serhEttigi == acik.id -> 1
        k.baslik == acik.baslik -> 2
        else -> 3
    }
    // Aynı derecede eklenme sırası korunur; ciltler böylece sırasıyla durur.
    return hepsi.filter { it.id != acik.id }.sortedWith(compareBy({ derece(it) }, { if (derece(it) == 3) it.baslik else "" }))
}

/**
 * İki kitap birlikte (3.8.0, K95): okuyucunun altında ikinci kitap. Aynı okuyucu sayfasını kullanır; ayar, yer imi, vurgu
 * ve not yalnız üstteki okuyucudan yazılır (iki okuyucu birbirinin kaydını ezmesin), alttaki yalnız kendi son sayfasını yazar.
 */
internal class IkinciKitap(
    private val ekran: OkuyucuActivity,
    /** Dikey yerleşim: üstte birinci okuyucu, altta bu. */
    private val dikey: LinearLayout,
    val kitapId: String,
    private val ustKitap: String,
    private val ustSayfa: () -> Int?,
    private val altBosluk: () -> Int,
    private val ortak: (KopruIstegi) -> Unit,
    private val kapat: () -> Unit,
) {
    private val isci = Executors.newSingleThreadExecutor()
    private val app: Context = ekran.applicationContext
    private val webView = OkuyucuWebView(ekran)
    private val kap = FrameLayout(ekran)
    private val tutamac = Tutamac(ekran, dikey)
    private var yanitci: JavaScriptReplyProxy? = null
    private var panelAcik = false
    private var bitti = false
    private var yazilan: Int? = null

    init {
        webView.guvenliKur(onCokme = kapat)
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        WebViewCompat.addWebMessageListener(webView, Kopru.NESNE_ADI, setOf(Kopru.KOKEN)) { _, mesaj, kaynak, anaCerceve, yanit ->
            if (!kokenUygun(kaynak, anaCerceve)) return@addWebMessageListener
            yanitci = yanit
            Kopru.cozumle(mesaj.data)?.let { isle(it, yanit) }
        }
        val yogunluk = ekran.resources.displayMetrics.density
        dikey.addView(tutamac, LinearLayout.LayoutParams(-1, (22 * yogunluk).toInt()))
        kap.addView(webView, FrameLayout.LayoutParams(-1, -1))
        dikey.addView(kap, LinearLayout.LayoutParams(-1, 0, 1f))
        webView.loadUrl(Kopru.GIRIS_ADRESI)
    }

    fun gonder(m: String) { yanitci?.postMessage(m) }
    fun bosluk(alt: Int) = gonder(Kopru.bosluklar(0, alt))
    fun duraklat() = webView.onPause()
    fun surdur() = webView.onResume()

    /** Geri tuşu: önce alttaki açık panel kapanır. false: kapanacak panel yok. */
    fun panelKapat(): Boolean = panelAcik.also { if (it) gonder(Kopru.PANELI_KAPAT) }

    fun birak() {
        bitti = true
        isci.shutdown()
        dikey.removeView(tutamac)
        dikey.removeView(kap)
        (dikey.getChildAt(0).layoutParams as LinearLayout.LayoutParams).weight = 1f
        dikey.requestLayout()
        webView.destroy()
    }

    private fun arka(is_: () -> Unit) { runCatching { isci.execute(is_) } }
    private fun ana(is_: () -> Unit) = ekran.runOnUiThread { if (!bitti && !ekran.isDestroyed) is_() }

    private fun isle(istek: KopruIstegi, yanit: JavaScriptReplyProxy) {
        when (istek) {
            is KopruIstegi.Baslat -> arka {
                val cevap = runCatching {
                    val k = KutuphaneDeposu.kitaplik(app)
                    val konum = KutuphaneDeposu.bekleyenKonum(kitapId) ?: KutuphaneDeposu.yazici.submit<Int?> { KutuphaneDeposu.bekleyenKonum(kitapId) ?: k.konum(kitapId) }.get()
                    yazilan = konum
                    val durum = KutuphaneDeposu.yazici.submit<String> { KutuphaneDeposu.okuyucuDurumuOku(app, kitapId) }.get()
                    val kayit = k.kitap(kitapId)
                    // İlk açılışta üstteki bahsin yeri aranır; daha önce okunduysa kaldığı yerden açılır.
                    val sayfa = konum ?: ayniBahis() ?: kayit?.ilkSayfa
                    Kopru.baslatYaniti(
                        id = istek.id, metaJson = k.okuyucuMeta(kitapId, KutuphaneListesi.okuyucuTonu(kayit?.dal))!!, durumJson = Kopru.okuyucuDurumu(durum, kitapId, konum),
                        kitap = kitapId, sayfaNo = sayfa, ustBosluk = 0, altBosluk = altBosluk(), kitaptaAra = true, kapakRengi = kayit?.let { KutuphaneListesi.kapakRengi(it) }, cilt = kayit?.cilt, ikinci = true,
                    )
                }.onFailure { Log.e(ETIKET, "İkinci kitap açılamadı", it) }.getOrNull()
                ana {
                    if (cevap != null) yanit.postMessage(cevap) else {
                        Toast.makeText(ekran, "Kitap açılamadı", Toast.LENGTH_LONG).show()
                        kapat()
                    }
                }
            }
            is KopruIstegi.Sayfa -> arka {
                val s = if (istek.kitap != kitapId) null else runCatching { KutuphaneDeposu.kitaplik(app).sayfa(kitapId, istek.pi) }.onFailure { Log.e(ETIKET, "Sayfa okunamadı", it) }.getOrNull()
                ana { yanit.postMessage(if (s != null) Kopru.sayfaYaniti(istek.id, s) else Kopru.hataYaniti(istek.id)) }
            }
            is KopruIstegi.Kaydet -> Kopru.kaydiAyir(istek.durumJson, kitapId).konum?.let {
                if (it != yazilan) {
                    yazilan = it
                    KutuphaneDeposu.konumYaz(app, kitapId, it)
                }
            }
            is KopruIstegi.Tercume -> if (istek.istek.kitap == kitapId) ekran.tercume(istek, yanit)
            is KopruIstegi.KitaptaBul -> if (istek.kitap == kitapId) ekran.kitaptaBul(istek, yanit)
            KopruIstegi.Geri -> kapat()
            is KopruIstegi.Panel -> panelAcik = istek.acik
            KopruIstegi.AyniBahis -> arka {
                val n = runCatching { ayniBahis() }.onFailure { Log.e(ETIKET, "Bahis aranamadı", it) }.getOrNull()
                ana { if (n != null) gonder(Kopru.sayfayaGit(n)) else Toast.makeText(ekran, "Bu bahis bulunamadı", Toast.LENGTH_SHORT).show() }
            }
            KopruIstegi.TercumeAyari, is KopruIstegi.Kopyala, is KopruIstegi.Paylas -> ortak(istek)
            is KopruIstegi.Hata -> Log.e(ETIKET, "Alt okuyucu hatası: ${istek.mesaj}")
            // Ayar, vurgu ve başlık üstteki okuyucunundur.
            else -> Unit
        }
    }

    /** Üstteki kitapta bulunulan bahsin bu kitaptaki sayfası. */
    private fun ayniBahis(): Int? {
        val n = ustSayfa() ?: return null
        return KutuphaneDeposu.yazici.submit<Int?> {
            val b = KullaniciBasliklari(KutuphaneDeposu.vt(app))
            BaslikEsleme.esle(b.birlesik(ustKitap), n, b.birlesik(kitapId))
        }.get()
    }

    private companion object { const val ETIKET = "IkinciKitap" }
}

/** İki kitabın arasındaki tutamaç; sürüklenince pay değişir. */
private class Tutamac(context: Context, private val dikey: LinearLayout) : View(context) {
    private val boya = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    init { contentDescription = "İki kitabın arası" }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val y = resources.displayMetrics.density
        canvas.drawColor(0xFF8A8477.toInt() and 0x33FFFFFF)
        boya.color = 0xFF8A8477.toInt()
        canvas.drawRoundRect(width / 2f - 20 * y, height / 2f - 2 * y, width / 2f + 20 * y, height / 2f + 2 * y, 2 * y, 2 * y, boya)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val ust = dikey.getChildAt(0) ?: return false
        val alt = dikey.getChildAt(2) ?: return false
        val toplam = (ust.height + alt.height).toFloat()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> parent.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_MOVE -> if (toplam > 0) {
                val konum = IntArray(2).also(dikey::getLocationOnScreen)
                val pay = ((e.rawY - konum[1] - height / 2f) / toplam).coerceIn(0.25f, 0.75f)
                (ust.layoutParams as LinearLayout.LayoutParams).weight = pay
                (alt.layoutParams as LinearLayout.LayoutParams).weight = 1 - pay
                dikey.requestLayout()
            }
            MotionEvent.ACTION_UP -> performClick()
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}

/** [okundu] değilse kayıtlar okunamamıştır; sıfırlanamaz. */
@Composable
internal fun SifirlamaPenceresi(okundu: Boolean, onKapat: () -> Unit, onSil: () -> Unit) = if (!okundu) MehazPencere(
    onKapat, "Şimdi sıfırlanamaz", icerik = { Text("Kayıtlı yer imleri, notlar ve ayarlar okunamadı. Okuyucuyu kapatıp yeniden aç.") },
    onay = { TextButton(onClick = onKapat) { Text("Tamam") } },
) else MehazPencere(
    onKapat, "Her şey silinsin mi?",
    icerik = { Text("Yer imleri, vurgular, notlar, okuma ayarları ve son okunan sayfalar silinir. Önce bir kopya alınır.") },
    onay = { TextButton(onClick = onSil) { Text("Sil", color = MaterialTheme.colorScheme.error) } },
    vazgec = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
)

/** Altta açılacak kitabın seçimi. */
@Composable
internal fun IkinciKitapSecimi(adaylar: List<KitapKaydi>, altBosluk: Int, onSec: (String) -> Unit, onKapat: () -> Unit) {
    var sorgu by remember { mutableStateOf("") }
    val c = MaterialTheme.colorScheme
    val gorunen = remember(adaylar, sorgu) { KutuphaneListesi.ara(adaylar, sorgu) }
    Surface(
        Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.7f).dp),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = c.surface, contentColor = c.onSurface, shadowElevation = 12.dp,
    ) {
        Column(Modifier.padding(start = MehazTokens.Space.L.dp, end = MehazTokens.Space.L.dp, top = MehazTokens.Space.S.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("İkinci kitap", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                MehazIconButton(MehazIcons.close, "Kapat", onKapat)
            }
            MehazSearchField(sorgu, { sorgu = it }, "Eser veya müellif", onSearch = {}, onClear = { sorgu = "" })
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(top = MehazTokens.Space.S.dp, bottom = (altBosluk + MehazTokens.Space.L).dp)) {
                if (gorunen.isEmpty()) item { Text(if (adaylar.isEmpty()) "Başka kitap yok" else "Bulunamadı", Modifier.padding(vertical = MehazTokens.Space.L.dp), color = c.onSurfaceVariant) }
                items(gorunen, key = { it.id }) { k ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { onSec(k.id) }.padding(vertical = MehazTokens.Space.S.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KitapKapagi(k, Modifier.width(36.dp), showText = false)
                        Spacer(Modifier.width(MehazTokens.Space.M.dp))
                        Column(Modifier.weight(1f)) {
                            Text(k.baslik, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val alt = listOfNotNull(k.muellif, k.cilt).joinToString(" · ")
                            if (alt.isNotEmpty()) Text(alt, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
