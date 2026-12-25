package tr.mehaz.app.okuyucu

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.File
import tr.mehaz.app.core.database.kitap.Kitaplik
import tr.mehaz.app.core.designsystem.MehazTheme
import tr.mehaz.app.core.designsystem.ResolvedTheme
import tr.mehaz.app.MainActivity
import tr.mehaz.app.arac.AnaEkranAraci
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.ses.KitapMetni
import tr.mehaz.app.ses.Seslendirici
import tr.mehaz.app.mim.ManaServisi
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Okuyucu kendi ekranında (Activity) çalışır. Görev 2.3'ten beri kitaplar `library.db`'den gelir:
 * açılışta yalnız açılan kitabın bilgisi (içindekiler, sayfa numaraları) okunur, sayfalar tek tek istenir;
 * son okunan sayfa veritabanına yazılır.
 *
 * Okuyucu kendi ekranında çalışır: WebView basit bir kabın (FrameLayout) içindedir, Compose içine gömülmez.
 * Böylece dokunma ve kaydırma doğrudan WebView'e gider (Görev 2.1 telefon denemesi: Compose içinde
 * dikey kaydırma ve aA çalışmadı). Ekran dönünce yeniden yüklenmez (manifest configChanges).
 *
 * Android geri tuşu okuyucuya iletilir; ne yapılacağına okuyucu karar verir (K28, ANDROID_UYARLAMA
 * madde 4): açık panel kapanır, önceki sayfaya veya kitap kapağına gidilir, kapakta 2 saniye içinde
 * ikinci basış çıkarır. Okuyucu cevap vermezse (yüklenmedi, takıldı) üçüncü basışta yine çıkılır.
 */
class OkuyucuActivity : ComponentActivity() {
    private lateinit var webView: OkuyucuWebView
    private lateinit var kitaplik: Kitaplik
    private lateinit var depo: OkuyucuDurumDeposu
    private lateinit var kitapId: String
    /** Defterim'den açılınca gidilecek sayfa; yoksa son okunan sayfa. */
    private var acilacakSayfa: Int? = null

    /** Araştır sonucundan açılınca boyanacak normalize arama terimleri (Görev 3.2); yoksa null. */
    private var aramaTerimleri: List<String>? = null

    /** Defterim'den açıldı (Görev 4.1): geri o sayfada Defterim'e döner; [vurguId] varsa vurguya kaydırılır. */
    private var defterden = false
    private var vurguId: String? = null

    /** Okuyucuya giden kitap bilgisi (içindekiler, sayfa numaraları); açılışta bir kez okunur. */
    @Volatile private var metaJson: String? = null
    @Volatile private var sonKonum: Int? = null
    @Volatile private var kapakRengi: Long? = null
    @Volatile private var cilt: String? = null
    @Volatile private var yazilanKonum: Int? = null
    /** Kitabın özgün PDF'i cihazda var (Paket B, K75): okuyucu "Özgün sayfa" düğmesini gösterir. */
    @Volatile private var ozgunSayfa = false
    @Volatile private var ozgunYok = false

    /** Özgün sayfa / OCR düzeltme ekranı; metin kaydedildiyse okuyucu açık sayfayı yeniden çizer. */
    private val ozgunSayfaEkrani = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) yanitci?.postMessage(Kopru.YENILE)
    }

    /** Veritabanındaki ayar ve işaretler (Görev 2.4); okunamadıysa null. */
    @Volatile private var kayitliDurum: String? = null

    /**
     * Kayıtlı durum okunabildi mi? Okunamadıysa okuyucu varsayılanlarla açılır ve onun gönderdiği (boş)
     * durum veritabanına YAZILMAZ; yoksa var olan yer imi ve notlar silinirdi.
     */
    @Volatile private var durumYuklendi = false
    @Volatile private var yazilanDurum: String? = null

    private val ana = Handler(Looper.getMainLooper())
    private val arkaPlan = Executors.newSingleThreadExecutor()

    private var hazirlik: java.util.concurrent.Future<Unit>? = null
    private var yanitci: JavaScriptReplyProxy? = null
    private var yanitsizGeri = 0
    private var mana: ManaServisi.Durum? by androidx.compose.runtime.mutableStateOf(null)
    private var sonMana: KopruIstegi.Mana? = null
    private var manaTema by androidx.compose.runtime.mutableStateOf(ResolvedTheme.LIGHT)
    private var manaGorunumu: androidx.compose.ui.platform.ComposeView? = null
    private var dinleme: Seslendirici.Okuma? = null
    private var dinlemeOturumu = 0
    /** Ekran önde değilken gelen son konum ana ekran aracına da yansır. */
    private var onde = false
    /** Altta açık ikinci kitap (3.8.0, K95). */
    private var ikinci: IkinciKitap? = null
    private var ikinciGorunumu: androidx.compose.ui.platform.ComposeView? = null
    private var ikinciAdaylar: List<tr.mehaz.app.core.database.kitap.KitapKaydi>? by androidx.compose.runtime.mutableStateOf(null)
    private var dikey: android.widget.LinearLayout? = null
    private var ustBosluk = 0
    private var altBosluk = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Son uygulamalar ekranında içerik görünmez (1.14.2, gizlilik); ekran görüntüsü alınabilir.
        setRecentsScreenshotEnabled(false)

        val id = intent.getStringExtra(EK_KITAP)
        if (id == null || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            if (id != null) {
                android.widget.Toast.makeText(this, "Okuyucu açılamadı: Android System WebView çok eski.", android.widget.Toast.LENGTH_LONG).show()
            }
            finish()
            return
        }
        kitapId = id
        // Süreç kapanıp ekran yeniden kurulursa Defterim sayfası değil son okunan sayfa açılır.
        // Sayfa numarası 0 veya eksi olabilir (KITAP_BICIMI 1'den başlamayı şart koşmaz); varlığı ayrıca bakılır.
        acilacakSayfa = if (savedInstanceState == null && intent.hasExtra(EK_SAYFA)) intent.getIntExtra(EK_SAYFA, 0) else null
        aramaTerimleri = if (acilacakSayfa != null) Kopru.aramaTerimleri(intent.getStringArrayListExtra(EK_ARAMA)) else null
        defterden = acilacakSayfa != null && intent.getBooleanExtra(EK_DEFTER, false)
        vurguId = if (defterden) intent.getStringExtra(EK_VURGU) else null
        depo = OkuyucuDurumDeposu(File(filesDir, "okuyucu"))
        // Kitap bilgisi ve son konum, WebView yüklenirken arka planda okunur (Görev 2.3).
        hazirlik = arkaPlan.submit<Unit> {
            val k = KutuphaneDeposu.kitaplik(applicationContext)
            kitaplik = k
            // Konum, bekleyen yazmalarla aynı sırada okunur (ör. ekran yeniden kurulunca son sayfa kaybolmasın).
            sonKonum = KutuphaneDeposu.bekleyenKonum(id)
                ?: KutuphaneDeposu.yazici.submit<Int?> { KutuphaneDeposu.bekleyenKonum(id) ?: k.konum(id) }.get()
            yazilanKonum = sonKonum
            // Ayar ve işaretler de bekleyen yazmalarla aynı sırada okunur; eski durum.json bir kez taşınır.
            val app = applicationContext
            kayitliDurum = runCatching {
                KutuphaneDeposu.yazici.submit<String> { KutuphaneDeposu.okuyucuDurumuOku(app, depo) }.get()
            }.onFailure { Log.e(ETIKET, "Okuyucu ayar ve işaretleri okunamadı", it) }.getOrNull()
            durumYuklendi = kayitliDurum != null
            yazilanDurum = kayitliDurum
            // Okuyucunun kitap kapağı da ilim dalının rengini taşır (TASARIM 7).
            val kayit = k.kitap(id)
            val dal = kayit?.dal
            metaJson = k.okuyucuMeta(id, tr.mehaz.app.KutuphaneListesi.okuyucuTonu(dal))
            kapakRengi = kayit?.let { tr.mehaz.app.KutuphaneListesi.kapakRengi(it) }
            cilt = kayit?.cilt
            // 3.0.3 (K80): PDF ve fotoğraf kitaplarının (ikisi de 'pdf' türüyle yazılır) saklanan orijinali.
            val pdfSha = runCatching {
                KutuphaneDeposu.yazici.submit<String?> {
                    KutuphaneDeposu.vt(app).tek(
                        "SELECT source_sha256 FROM book WHERE id=? AND source_kind='pdf'", id,
                    ) { it.metin(0) }
                }.get()
            }.getOrNull()
            ozgunSayfa = tr.mehaz.app.kutuphane.OzgunDosya.bul(app, pdfSha)?.sayfali == true
            ozgunYok = pdfSha != null && !ozgunSayfa
        }

        webView = OkuyucuWebView(this)
        webView.guvenliKur(onCokme = { finish() })
        webView.setBackgroundColor(Color.TRANSPARENT)
        // Kenardan kenara ekranda klavye sayfanın üstüne açılır ve paneldeki not alanı ile Kaydet/Sil
        // düğmelerini örter. Bu yüzden okuyucu bir kabın içindedir; klavye açıkken kabın altı klavye kadar
        // boşaltılır, okuyucu klavyenin üstünde kalır (tarayıcıdaki gibi).
        val kap = android.widget.FrameLayout(this)
        dikey = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(webView, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
            kap.addView(this, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
        setContentView(kap)

        // Üst/alt boşluk uygulamadan verilir (madde 10): sistem çubukları + çentik. CSS pikseli = dp.
        // Klavye açıkken alt boşluk 0'dır (gezinme çubuğu klavyenin altında kalır).
        ViewCompat.setOnApplyWindowInsetsListener(kap) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val klavye = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            v.setPadding(0, 0, 0, klavye)
            val d = v.resources.displayMetrics.density
            val ust = (b.top / d).roundToInt()
            val alt = if (klavye > 0) 0 else (b.bottom / d).roundToInt()
            if (ust != ustBosluk || alt != altBosluk) {
                ustBosluk = ust
                altBosluk = alt
                bosluklariYolla()
            }
            // Boşluklar burada verildi; okuyucu ayrıca kenar boşluğu uygulamasın.
            WindowInsetsCompat.CONSUMED
        }

        WebViewCompat.addWebMessageListener(webView, Kopru.NESNE_ADI, setOf(Kopru.KOKEN)) { _, mesaj, kaynak, anaCerceve, yanit ->
            if (!kokenUygun(kaynak, anaCerceve)) return@addWebMessageListener
            val istek = Kopru.cozumle(mesaj.data)
            if (istek == null) {
                Log.w(ETIKET, "Geçersiz köprü mesajı yok sayıldı (${mesaj.data?.length ?: 0} karakter)")
                return@addWebMessageListener
            }
            yanitci = yanit
            isle(istek, yanit)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = geri()
        })

        webView.loadUrl(Kopru.GIRIS_ADRESI)
    }

    private fun isle(istek: KopruIstegi, yanit: JavaScriptReplyProxy) {
        when (istek) {
            // Kitap bilgisi arka planda okunur; hazır olunca cevap verilir (sıra korunur: tek iş parçacığı).
            is KopruIstegi.Baslat -> arkaPlan.execute {
                val meta = runCatching { hazirlik?.get() }.fold({ metaJson }, { e ->
                    Log.e(ETIKET, "Kitap açılamadı", e)
                    null
                })
                val durum = Kopru.okuyucuDurumu(kayitliDurum, kitapId, sonKonum)
                if (!durumYuklendi) ana.post {
                    android.widget.Toast.makeText(this, "Notlar okunamadı; şimdiki değişiklikler kaydedilmez.", android.widget.Toast.LENGTH_LONG).show()
                }
                ana.post {
                    if (isDestroyed) return@post
                    if (meta == null) {
                        android.widget.Toast.makeText(this, "Kitap açılamadı.", android.widget.Toast.LENGTH_LONG).show()
                        finish()
                        return@post
                    }
                    yanit.postMessage(
                        Kopru.baslatYaniti(
                            id = istek.id,
                            metaJson = meta,
                            durumJson = durum,
                            kitap = kitapId,
                            sayfaNo = acilacakSayfa,
                            ustBosluk = ustBosluk,
                            altBosluk = if (ikinci == null) altBosluk else 0,
                            kitaptaAra = true,
                            ozgunSayfa = ozgunSayfa,
                            ozgunYok = ozgunYok,
                            aramaTerimleri = aramaTerimleri,
                            defterden = defterden,
                            vurguId = vurguId,
                            kapakRengi = kapakRengi,
                            cilt = cilt,
                        ),
                    )
                }
            }
            is KopruIstegi.Sayfa -> arkaPlan.execute {
                val sayfa = if (istek.kitap != kitapId || metaJson == null) {
                    null
                } else {
                    runCatching { kitaplik.sayfa(istek.kitap, istek.pi) }
                        .onFailure { Log.e(ETIKET, "Sayfa okunamadı", it) }
                        .getOrNull()
                }
                ana.post {
                    if (!isDestroyed) {
                        yanit.postMessage(if (sayfa != null) Kopru.sayfaYaniti(istek.id, sayfa) else Kopru.hataYaniti(istek.id))
                    }
                }
            }
            is KopruIstegi.Kaydet -> {
                kaydet(istek.durumJson)
                ikinci?.let { i -> Kopru.ayarlar(istek.durumJson)?.takeIf { it != sonAyar }?.let { sonAyar = it; i.gonder(it) } }
            }
            KopruIstegi.IkinciKitapSec -> ikinciSec()
            KopruIstegi.AyniBahis -> Unit
            KopruIstegi.Geri -> finish()
            KopruIstegi.GeriAlindi -> yanitsizGeri = 0
            // Okuyucu bekleyen kaydı önce gönderdi; Araştır bu kitapla açılır (Görev 3.2).
            is KopruIstegi.KitaptaAra -> if (istek.kitap == kitapId) {
                kitaptaAra = kitapId
                finish()
            }
            is KopruIstegi.KitaptaBul -> kitaptaBul(istek, yanit)
            is KopruIstegi.Kopyala -> tr.mehaz.app.panoyaKopyala(this, "Me'haz", istek.metin)
            is KopruIstegi.Paylas -> {
                val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, istek.metin)
                runCatching { startActivity(Intent.createChooser(i, "Alıntıyı paylaş")) }
                    .onFailure { Log.w(ETIKET, "Alıntı paylaşılamadı", it) }
            }
            is KopruIstegi.Mana -> if (istek.kitap == kitapId) manaAc(istek)
            is KopruIstegi.Dinle -> if (istek.kitap == kitapId) dinle(istek)
            KopruIstegi.Sus -> dinlemeyiBirak()
            KopruIstegi.SifirlamaOnayi -> sifirlamaSor()
            is KopruIstegi.EkranAcik -> if (istek.acik) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            is KopruIstegi.Tema -> {
                WindowCompat.getInsetsController(window, webView).apply {
                    isAppearanceLightStatusBars = !istek.koyu
                    isAppearanceLightNavigationBars = !istek.koyu
                }
                // Mana kartı okuyucunun rengindedir (3.2.1, K83).
                window.decorView.setBackgroundColor(if (istek.ad == "oled") Color.BLACK else if (istek.koyu) 0xFF121826.toInt() else if (istek.ad == "sepia") 0xFFEADDBF.toInt() else 0xFFF6F2E9.toInt())
                manaTema = if (istek.koyu) ResolvedTheme.DARK else if (istek.ad == "sepia") ResolvedTheme.SEPIA else ResolvedTheme.LIGHT
            }
            is KopruIstegi.Panel -> Unit // geri tuşu kararını okuyucu verir (K28)
            is KopruIstegi.OzgunSayfa -> if (istek.kitap == kitapId) {
                ozgunSayfaEkrani.launch(OzgunSayfaActivity.niyet(this, kitapId, istek.sayfaNo, istek.duzelt))
            }
            is KopruIstegi.Hata -> Log.e(ETIKET, "Okuyucu hatası: ${istek.mesaj}")
            is KopruIstegi.Baslik -> baslikIslemi(istek, yanit)
        }
    }

    /** İçindekiler'de kullanıcı başlığı (3.0.0, K76): yazıcı iş parçacığında yazılır, güncel liste okuyucuya döner. */
    private fun baslikIslemi(istek: KopruIstegi.Baslik, yanit: JavaScriptReplyProxy) {
        if (istek.kitap != kitapId) {
            yanit.postMessage(Kopru.hataYaniti(istek.id))
            return
        }
        val app = applicationContext
        KutuphaneDeposu.yazici.execute {
            val cevap = runCatching {
                val vt = KutuphaneDeposu.vt(app)
                val b = tr.mehaz.app.core.database.kitap.KullaniciBasliklari(vt)
                when (istek.islem) {
                    "add" -> b.ekle(kitapId, istek.sayfa!!, istek.baslik!!)
                    "ren" -> b.yenidenAdlandir(kitapId, istek.kimlik!!, istek.baslik!!)
                    "del" -> b.sil(kitapId, istek.kimlik!!)
                    "hide" -> b.gizle(kitapId, istek.sayfa!!, istek.baslik!!)
                    "unhide" -> b.gizlenenleriGeriGetir(kitapId)
                }
                val sb = StringBuilder("[")
                b.birlesik(kitapId).forEachIndexed { i, t ->
                    if (i > 0) sb.append(',')
                    sb.append('[').append(t.duzey).append(',').append(tr.mehaz.app.core.database.MiniJson.tirnakla(t.baslik)).append(',').append(t.sayfa)
                    t.kimlik?.let { sb.append(',').append(tr.mehaz.app.core.database.MiniJson.tirnakla(it)) }
                    sb.append(']')
                }
                Kopru.basliklarYaniti(istek.id, sb.append(']').toString())
            }.onFailure { Log.e(ETIKET, "İçindekiler başlığı yazılamadı", it) }
                .getOrElse { Kopru.hataYaniti(istek.id) }
            ana.post { if (!isDestroyed) yanit.postMessage(cevap) }
        }
    }

    /**
     * Ayar, yer imi, vurgu ve not (Görev 2.4) ile son konum veritabanına, uygulama ömürlü iş parçacığında
     * yazılır (okuyucu kapansa da yazılır; yazılamazsa yeniden denenir).
     */
    private fun kaydet(durumJson: String) {
        val ayrik = Kopru.kaydiAyir(durumJson, kitapId)
        if (durumYuklendi && ayrik.durumJson != yazilanDurum) {
            yazilanDurum = ayrik.durumJson
            KutuphaneDeposu.durumYaz(applicationContext, ayrik.durumJson)
        }
        val konum = ayrik.konum ?: return
        if (konum == yazilanKonum || metaJson == null) return
        yazilanKonum = konum
        KutuphaneDeposu.konumYaz(applicationContext, kitapId, konum)
        if (!onde) AnaEkranAraci.guncelle(applicationContext)
    }

    /** Okuyucunun içinde kitapta arama (1.7.0): uygulamanın arama dizininde, yalnız açık kitapta, 30'ar sonuç. */
    internal fun kitaptaBul(istek: KopruIstegi.KitaptaBul, yanit: JavaScriptReplyProxy) {
        val kitapId = istek.kitap
        if (kitapId != this.kitapId && kitapId != ikinci?.kitapId) {
            yanit.postMessage(Kopru.hataYaniti(istek.id))
            return
        }
        val app = applicationContext
        // Araştır'ın arama sırasında: sayfa yüklemeyi bekletmez, arama bağlantısı tek iş parçacığından kullanılır.
        tr.mehaz.app.kutuphane.AramaServisi.sirada {
            val kip = if (istek.tumKelimeler) tr.mehaz.app.core.database.arama.AramaNormu.Kip.TUM_KELIMELER else tr.mehaz.app.core.database.arama.AramaNormu.Kip.TAM_IFADE
            val s = tr.mehaz.app.core.database.arama.LafizSorgusu.olustur(istek.sorgu, kip)
            val cevap = if (s == null) {
                Kopru.bulYaniti(istek.id, uyari = "En az ${tr.mehaz.app.core.database.arama.LafizSorgusu.EN_AZ_HARF} harf yaz.")
            } else {
                runCatching {
                    val a = tr.mehaz.app.core.database.arama.LafizArama(KutuphaneDeposu.arama(app))
                    val ozet = a.ozet(s, listOf(kitapId))
                    val bulgular = a.bulgular(s, kitapId, istek.sonraki, BUL_ADET)
                    Kopru.bulYaniti(
                        istek.id,
                        toplam = ozet.kitaplar.firstOrNull { it.kitap == kitapId }?.sayfa ?: 0,
                        kismi = ozet.kismi,
                        terimler = s.terimler,
                        sonuclar = bulgular.map { b ->
                            Kopru.BulSonucu(b.sayfaNo, b.sira, if (b.ocr == 1) listOfNotNull("OCR – kontrol edilmedi", b.bolum).joinToString(" · ") else b.bolum, b.pasaj.metin, b.pasaj.vurgular, b.pasaj.basKesik, b.pasaj.sonKesik)
                        },
                        devami = bulgular.size == BUL_ADET,
                    )
                }.onFailure { Log.e(ETIKET, "Kitapta arama yapılamadı", it) }
                    .getOrElse { Kopru.hataYaniti(istek.id) }
            }
            ana.post { if (!isDestroyed) yanit.postMessage(cevap) }
        }
    }

    /** Sesli okuma (3.6.0, K93). Sayfaları okuyucu sırayla gönderir; ekrandan çıkınca susar. */
    private fun dinle(istek: KopruIstegi.Dinle) {
        fun yolla(m: String) { if (!isDestroyed) yanitci?.postMessage(m) }
        if (istek.ilk) {
            if (Modeller.liste != null && ModelRolu.SES !in Modeller.secili) {
                yolla(Kopru.okumaBitti(istek.oturum, false))
                AlertDialog.Builder(this).setTitle("Model gerekli").setMessage(ModelRolu.SES.ad)
                    .setPositiveButton("Modeller") { _, _ -> startActivity(MainActivity.modellerNiyeti(this)) }
                    .setNegativeButton("Vazgeç", null).show()
                return
            }
            dinleme = null
            dinleme = Seslendirici.basla(this, OKUMA) { tamam ->
                webView.keepScreenOn = false
                dinleme = null
                yolla(Kopru.okumaBitti(istek.oturum, tamam))
                if (!tamam) Seslendirici.hata?.let { android.widget.Toast.makeText(this, it, android.widget.Toast.LENGTH_SHORT).show() }
            }.also { o ->
                dinlemeOturumu = istek.oturum
                webView.keepScreenOn = true
                o.basladi = { y -> y as IntArray; yolla(Kopru.okunanYer(istek.oturum, y[0], y[1], y[2], y[3])) }
            }
        }
        val o = dinleme?.takeIf { dinlemeOturumu == istek.oturum } ?: return
        var var_ = false
        for (p in istek.parcalar) {
            val l = KitapMetni.cumleler(p.metin)
            for (i in p.atla until l.size) { o.ekle(l[i], intArrayOf(p.pi, p.b, i, l.size)); var_ = true }
        }
        if (istek.son) o.bitir() else if (!var_) yolla(Kopru.okunacakYok(istek.oturum))
    }

    private fun dinlemeyiBirak() {
        if (dinleme != null) Seslendirici.sus()
    }

    /** Mana kartı (3.2.0, K82): okuyucunun üstünde, alttan açılan Compose paneli. */
    private fun manaAc(istek: KopruIstegi.Mana, onceki: ManaServisi.Durum? = null) {
        sonMana = istek
        if (manaGorunumu == null) {
            manaGorunumu = androidx.compose.ui.platform.ComposeView(this).also { v ->
                v.setContent {
                    MehazTheme(manaTema) {
                        mana?.let { d -> ManaKarti(d, altBosluk, onYeniden = { sonMana?.let { manaAc(it, d) } }, onDurdur = ::manaDurdur, onKapat = ::manaKapat) }
                    }
                }
                val y = android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM)
                (dikey!!.parent as android.widget.FrameLayout).addView(v, y)
            }
        }
        ManaServisi.baslat(this, istek.kitap, istek.sayfaNo, istek.metin, onceki) { if (!isDestroyed) mana = it }
    }

    private var sonAyar: String? = null

    /** Ekranın alt boşluğu hangi okuyucu alttaysa ona verilir. */
    private fun bosluklariYolla() {
        yanitci?.postMessage(Kopru.bosluklar(ustBosluk, if (ikinci == null) altBosluk else 0))
        ikinci?.bosluk(altBosluk)
    }

    /** İki kitap birlikte (3.8.0, K95): altta açılacak kitabı seçtirir. */
    private fun ikinciSec() {
        val app = applicationContext
        arkaPlan.execute {
            val l = runCatching {
                val hepsi = KutuphaneDeposu.yazici.submit<List<tr.mehaz.app.core.database.kitap.KitapKaydi>> { KutuphaneDeposu.kitaplik(app).liste() }.get().filter { it.arsivlenme == null || it.id == kitapId }
                ikinciAdaylari(hepsi.first { it.id == kitapId }, hepsi, ikiliKayit().getString(kitapId, null))
            }.onFailure { Log.e(ETIKET, "Kitaplar okunamadı", it) }.getOrNull() ?: return@execute
            ana.post { if (!isDestroyed) ikinciListe(l) }
        }
    }

    private fun ikinciListe(l: List<tr.mehaz.app.core.database.kitap.KitapKaydi>) {
        dinlemeyiBirak()
        ikinciAdaylar = l
        if (ikinciGorunumu != null) return
        ikinciGorunumu = androidx.compose.ui.platform.ComposeView(this).also { v ->
            v.setContent {
                MehazTheme(manaTema) {
                    ikinciAdaylar?.let { a -> IkinciKitapSecimi(a, altBosluk, onSec = { ikinciAdaylar = null; ikinciAc(it) }, onKapat = { ikinciAdaylar = null }) }
                }
            }
            (dikey!!.parent as android.widget.FrameLayout).addView(v, android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM))
        }
    }

    private fun ikiliKayit() = getSharedPreferences("ikili", MODE_PRIVATE)

    private fun ikinciAc(id: String) {
        ikinci?.birak()
        ikiliKayit().edit().putString(kitapId, id).putString(id, kitapId).apply()
        sonAyar = null
        ikinci = IkinciKitap(
            this, dikey!!, id, durumJson = { yazilanDurum }, ustKitap = kitapId, ustSayfa = { yazilanKonum }, altBosluk = { altBosluk },
            ortak = { istek -> if (istek is KopruIstegi.Mana) manaAc(istek) else yanitci?.let { isle(istek, it) } }, kapat = ::ikinciKapat,
        )
        yanitci?.postMessage(Kopru.ikili(true))
        bosluklariYolla()
    }

    private fun ikinciKapat() {
        ikinci?.birak() ?: return
        ikinci = null
        yanitci?.postMessage(Kopru.ikili(false))
        bosluklariYolla()
    }

    private fun manaDurdur() {
        ManaServisi.birak()
        mana = mana?.copy(asama = null, not = "Durdu")
    }

    private fun manaKapat() {
        ManaServisi.birak()
        mana = null
    }

    private fun geri() {
        if (mana != null) {
            manaKapat()
            return
        }
        if (ikinciAdaylar != null) {
            ikinciAdaylar = null
            return
        }
        ikinci?.let {
            if (!it.panelKapat()) ikinciKapat()
            return
        }
        val y = yanitci
        if (y == null || yanitsizGeri >= 2) {
            finish()
            return
        }
        yanitsizGeri++
        y.postMessage(Kopru.GERI_TUSU)
    }

    // Sıfırlama onayı uygulama penceresiyle (madde 6).
    private fun sifirlamaSor() {
        if (!durumYuklendi) {
            AlertDialog.Builder(this)
                .setMessage("Kayıtlı yer imleri, notlar ve ayarlar okunamadığı için şimdi sıfırlanamaz. Okuyucuyu kapatıp yeniden açın.")
                .setPositiveButton("Tamam", null)
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setMessage("Yer imleri, vurgular, notlar, okuma ayarları ve son okunan sayfalar silinsin mi? Silmeden önce bir kopya alınır.")
            .setPositiveButton("Sil") { _, _ ->
                // Silmeden önce kopya alınır; alınamazsa silinmez.
                val app = applicationContext
                KutuphaneDeposu.yazici.execute {
                    val tamam = KutuphaneDeposu.sifirlamayaHazirla(app)
                    ana.post {
                        if (isDestroyed) return@post
                        if (tamam) {
                            yanitci?.postMessage(Kopru.SIFIRLA)
                        } else {
                            android.widget.Toast.makeText(this, "Önce kopya alınamadı; hiçbir şey silinmedi.", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    override fun onPause() {
        super.onPause()
        onde = false
        dinlemeyiBirak()
        // Sayfa gizlenir; okuyucu bekleyen kaydı gönderir (visibilitychange).
        if (::webView.isInitialized) webView.onPause()
        ikinci?.duraklat()
    }

    override fun onResume() {
        super.onResume()
        onde = true
        if (::webView.isInitialized) webView.onResume()
        ikinci?.surdur()
    }

    override fun onStop() {
        super.onStop()
        AnaEkranAraci.guncelle(applicationContext)
    }

    override fun onDestroy() {
        dinlemeyiBirak()
        if (mana != null) ManaServisi.birak()
        ana.removeCallbacksAndMessages(null)
        ikinci?.birak()
        ikinci = null
        arkaPlan.shutdown()
        if (::webView.isInitialized) {
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    companion object {
        private const val ETIKET = "Okuyucu"
        private const val BUL_ADET = 30
        private const val OKUMA = "kitap"
        private const val EK_KITAP = "kitap"
        private const val EK_SAYFA = "sayfa"
        private const val EK_ARAMA = "arama"
        private const val EK_DEFTER = "defter"
        private const val EK_VURGU = "vurgu"
        private var sonAcilis = -10_000L

        /** Okuyucudaki "Kitapta ara" isteği; ana ekran Araştır'ı bu kitapla açar ve sıfırlar. */
        var kitaptaAra: String? by androidx.compose.runtime.mutableStateOf(null)

        /**
         * [sayfaNo] verilirse kitap o sayfada açılır (Defterim, Araştır); verilmezse son okunan sayfada.
         * [aramaTerimleri] (normalize) verilirse eşleşmeler boyanır ve geri tuşu sonuçlara döner.
         * [defterden]: Defterim'den açıldı; geri o sayfada Defterim'e döner, [vurguId] varsa vurguya kaydırılır.
         */
        fun ac(
            context: Context,
            kitapId: String,
            sayfaNo: Int? = null,
            aramaTerimleri: List<String>? = null,
            defterden: Boolean = false,
            vurguId: String? = null,
        ) {
            // Hızlı çift dokunuşta iki okuyucu açılmasın (eski kopya sonra eski durumu yazıp silineni geri getirirdi).
            val simdi = android.os.SystemClock.elapsedRealtime()
            if (simdi - sonAcilis < 1000) return
            sonAcilis = simdi
            val i = Intent(context, OkuyucuActivity::class.java).putExtra(EK_KITAP, kitapId)
            if (sayfaNo != null) {
                i.putExtra(EK_SAYFA, sayfaNo)
                if (!aramaTerimleri.isNullOrEmpty()) i.putStringArrayListExtra(EK_ARAMA, ArrayList(aramaTerimleri))
                if (defterden) {
                    i.putExtra(EK_DEFTER, true)
                    if (vurguId != null) i.putExtra(EK_VURGU, vurguId)
                }
            }
            context.startActivity(i)
        }
    }
}
