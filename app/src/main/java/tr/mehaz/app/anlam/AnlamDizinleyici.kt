package tr.mehaz.app.anlam

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.llm.DilModeli
import tr.mehaz.app.model.ModelDenemesi
import tr.mehaz.app.model.merkez.ModelMerkezi
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Anlam dizininin ekrandaki durumu ("hazır" yalnız gerçekten hazırken; ARAMA.md 3). */
sealed interface AnlamDurumu {
    /** Etkin anlam modeli yok: Lafız çalışır, Hibrit seçilemez. */
    data object ModelYok : AnlamDurumu
    data object Bilinmiyor : AnlamDurumu
    /** [dakikada]: son ölçümde dakikada dizinlenen sayfa (yeterli süre geçmeden null). */
    /** [ayrinti]: süre dağılımı (tanı, yalnız Model Merkezi'nde): "sayfa başına 2,4 parça · model %70 · bölme %20". */
    /** [sayfaIci]: uzun sayfada o an gömülen sayfanın ilerlemesi ("14/40 parça"); sayfa bitince düşer. */
    data class Hazirlaniyor(
        val hazirSayfa: Int,
        val toplamSayfa: Int,
        val dakikada: Double? = null,
        val ayrinti: String? = null,
        val sayfaIci: String? = null,
    ) : AnlamDurumu {
        /** "dakikada 35 sayfa · ~4 sa 10 dk kaldı" */
        fun hizMetni(): String? {
            val h = dakikada?.takeIf { it > 0.01 } ?: return null
            val kalanDk = ((toplamSayfa - hazirSayfa).coerceAtLeast(0) / h).toLong()
            val kalan = when {
                kalanDk < 1 -> "1 dk'dan az kaldı"
                kalanDk < 60 -> "~$kalanDk dk kaldı"
                else -> "~${kalanDk / 60} sa ${kalanDk % 60} dk kaldı"
            }
            return "dakikada ${"%.0f".format(h)} sayfa · $kalan"
        }
    }
    /**
     * Durdu: [sebep] kullanıcıya yazılır. [kalici] değilse (ısı, pil, dil modeli) kendiliğinden sürer; kalıcıysa
     * (kullanıcı durdurdu, yer yok) kullanıcı bir şey yapana kadar bekler.
     */
    data class Bekliyor(val sebep: String, val hazirSayfa: Int, val toplamSayfa: Int, val kalici: Boolean = false) : AnlamDurumu
    data class Hazir(val toplamSayfa: Int) : AnlamDurumu
    data class Hata(val mesaj: String) : AnlamDurumu
}

/**
 * Anlam dizinini arka planda kurar (Görev 6.3b). Uygulama öne geldiğinde, kitap eklenince ve anlam modeli
 * etkinleşince başlar; kaldığı yerden sürer (ilerleme veritabanında). Dil modeli yüklüyken, başka bir model işi
 * sürerken, telefon ısınmışken (ciddi ve üstü) ya da pil tasarrufu açıkken bekler ve bir dakika sonra yeniden dener.
 * Kitap metnine dokunmaz; dizin türetilmiş veridir.
 */
object AnlamDizinleyici {
    private const val ETIKET = "MehazAnlamDizini"
    private const val YENIDEN_DENE = 60_000L
    private const val EN_AZ_BOS_YER = 300L * 1024 * 1024
    private const val EN_AZ_PIL = 20
    /** Hız bu kadar süre ölçüldükten sonra gösterilir. */
    private const val HIZ_SURESI = 60_000L
    /** Sebepsiz yarım kalan turdan sonra kısa ara (sıcak döngü olmasın). */
    private const val BOS_TUR_ARASI = 5_000L

    var durum: AnlamDurumu by mutableStateOf(AnlamDurumu.Bilinmiyor)
        private set

    private val isci = Executors.newSingleThreadExecutor { r ->
        // Arka plan önceliği (1.12.1'de geri alındı): 1.12.0'da normal öncelik denendi; dizin hızlanmadı (uygulama
        // açıkken de dakikada ~6 sayfa) ama model iş parçacıkları hızlı çekirdekleri doldurup aramaları 5–7 sn
        // bekletti. Yavaşlığın sebebi öncelik değil, gömme motorunun kendi hızı (bkz. STATUS 1.12.1).
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); r.run() }, "anlam-dizini")
    }
    private val ana = Handler(Looper.getMainLooper())
    private val calisiyor = AtomicBoolean(false)
    private val tekrar = AtomicBoolean(false)
    private val durumIstendi = AtomicBoolean(false)
    @Volatile private var durdur = false
    private var bekleyenVar = false

    fun baslat(context: Context) {
        val app = context.applicationContext
        if (tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(app)) {
            durdur = true
            // İşçi o anda bir sayfayı gömüyor olabilir: ekran onu beklemesin, durum hemen yazılır.
            val yaz: () -> Unit = {
                val d = durum
                if (d is AnlamDurumu.Hazirlaniyor) {
                    durum = AnlamDurumu.Bekliyor("durduruluyor…", d.hazirSayfa, d.toplamSayfa, kalici = true)
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) yaz() else ana.post(yaz)
            Thread({ durdurulduYayinla(app) }, "anlam-durdur").start()
            return
        }
        durdur = false
        tekrar.set(true)
        if (calisiyor.get()) {
            // Sürdür, işçi daha durmadan geldi: işçi aynı partiye devam eder. Ekrandaki kalıcı "durduruluyor…"
            // kalkar (yoksa dizin hizmeti işi bitti sanıp kapanır) ve hizmet açık tutulur.
            val duzelt: () -> Unit = {
                val d = durum
                if (d is AnlamDurumu.Bekliyor && d.kalici && d.sebep.startsWith("durdurul") && !tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(app)) {
                    durum = AnlamDurumu.Hazirlaniyor(d.hazirSayfa, d.toplamSayfa)
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) duzelt() else ana.post(duzelt)
            tr.mehaz.app.dizin.DizinHizmeti.baslat(app)
        }
        if (!calisiyor.compareAndSet(false, true)) return
        isci.execute {
            try {
                while (tekrar.getAndSet(false)) {
                    calistir(app)
                    // Öncelik değişikliği IPTAL dışında bir yoldan bittiyse bayraklar asılı kalmasın.
                    if (yeniden) {
                        yeniden = false
                        durdur = tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(app)
                    }
                }
            } finally {
                calisiyor.set(false)
                if (tekrar.get()) baslat(app)
                // İş sürerken durum istendiyse (kapı kapalı, test sonrası): şimdi hesaplansın (denetim 1.23.0).
                else if (durumIstendi.getAndSet(false)) durumYenile(app)
            }
        }
    }

    /** "Başlat"a basılmadan: iş yapmadan durumu hesaplar (1.23.0, K64). Çalışan iş varsa ona dokunmaz. */
    fun durumYenile(context: Context) {
        val app = context.applicationContext
        if (calisiyor.get()) {
            durumIstendi.set(true)
            return
        }
        Thread({
            val g = runCatching { AnlamMotoru.kimlik(app) }.getOrNull()
            val d = g?.let { runCatching { AnlamDizini(KutuphaneDeposu.vt(app)).durum(it.first, it.second) }.getOrNull() }
            ana.post {
                if (calisiyor.get()) return@post
                durum = when {
                    g == null -> AnlamDurumu.ModelYok
                    d == null -> return@post
                    d.hazir -> AnlamDurumu.Hazir(d.toplamSayfa)
                    else -> AnlamDurumu.Bekliyor(BASLAT_BEKLIYOR, d.hazirSayfa, d.toplamSayfa, kalici = true)
                }
            }
        }, "anlam-durum").start()
    }

    const val BASLAT_BEKLIYOR = "Başlat'a basınca hazırlanır"

    /** Sürmekte olan partiden sonra durur (ör. anlam modeli siliniyor). Sonraki [baslat] sürdürür. */
    fun durdur() {
        durdur = true
    }

    /** Öncelik değişti: sürmekte olan parti bitince yeni sırayla devam. */
    fun yenidenBaslat(context: Context) {
        val app = context.applicationContext
        if (calisiyor.get()) {
            durdur = true
            yeniden = true
        } else {
            baslat(app)
        }
    }

    @Volatile private var yeniden = false

    private fun durdurulduYayinla(app: Context) {
        val g = runCatching { AnlamMotoru.kimlik(app) }.getOrNull()
        if (g == null) {
            ana.post { durum = AnlamDurumu.ModelYok }
            return
        }
        val d = runCatching { AnlamDizini(KutuphaneDeposu.vt(app)).durum(g.first, g.second) }.getOrNull() ?: return
        ana.post {
            // Bu arada "Sürdür"e basıldıysa eski "durduruldu" çalışan işin üstüne yazılmasın (1.22.1 hatası: ekran
            // "durduruldu" der, dizin hizmeti işi bitmiş sanıp kapanır, ekran kilitlenince iş de durur).
            if (!d.hazir && !tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(app)) return@post
            durum = if (d.hazir) AnlamDurumu.Hazir(d.toplamSayfa)
            else AnlamDurumu.Bekliyor("durduruldu; Ayarlar › Kurulum › Dizinler'den sürdürülür", d.hazirSayfa, d.toplamSayfa, kalici = true)
        }
    }

    /** Neden beklenmeli? null: çalışılabilir. */
    private fun beklemeSebebi(app: Context): String? {
        if (DilModeli.yukluDosya != null || ModelMerkezi.mesgul || ModelDenemesi.mesgul || tr.mehaz.app.mim.MimSohbet.motorMesgul) return "dil modeli çalışırken bekler"
        val pm = app.getSystemService(PowerManager::class.java)
        if (pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) return "telefon ısındı, soğuyunca sürer"
        val pil = app.getSystemService(android.os.BatteryManager::class.java)
        val sarjda = pil?.isCharging == true
        if (pm.isPowerSaveMode && !sarjda) return "pil tasarrufu açık; şarja takınca sürer"
        val yuzde = pil?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
        if (!sarjda && yuzde in 0 until EN_AZ_PIL) return "pil %$EN_AZ_PIL'nin altında; şarja takınca sürer"
        return null
    }

    private fun calistir(app: Context) {
        val g = try {
            AnlamMotoru.gomucu(app)
        } catch (t: Throwable) {
            null
        }
        if (g == null) {
            ana.post { durum = AnlamDurumu.ModelYok }
            return
        }
        try {
            val vt = KutuphaneDeposu.vt(app)
            val dizin = AnlamDizini(vt)
            val ilk = dizin.durum(g.modelOzeti, g.boyut)
            yayinla(ilk)
            if (ilk.hazir && dizin.kusak(g.modelOzeti, g.boyut)?.etkin == true) return
            tr.mehaz.app.dizin.DizinHizmeti.baslat(app)
            var sebep: String? = beklemeSebebi(app)
            if (sebep != null) {
                bekle(app, sebep, ilk)
                return
            }
            val klasor = vt.dosya?.parentFile ?: app.filesDir
            hizBas = android.os.SystemClock.elapsedRealtime() to ilk.hazirSayfa
            AnlamMotoru.Olcum.sifirla()
            val sonuc = dizin.calis(
                g,
                iptalMi = {
                    sebep = if (durdur) "durduruldu" else beklemeSebebi(app)
                    sebep != null
                },
                yerVar = { klasor.usableSpace >= EN_AZ_BOS_YER },
                ilerleme = ::yayinla,
                oncelik = tr.mehaz.app.dizin.Dizinler.oncelik(app),
                parcaIlerleme = { biten, toplam ->
                    // Yalnız uzun sayfada; sayfa bitince satır kalkar (denetim 1.23.0).
                    if (!durdur && toplam > AnlamDizini.GOMME_GRUBU) {
                        ana.post {
                            val s = durum
                            if (s is AnlamDurumu.Hazirlaniyor) durum = s.copy(sayfaIci = if (biten < toplam) "bu sayfa $biten/$toplam parça" else null)
                        }
                    }
                },
            )
            val d = dizin.durum(g.modelOzeti, g.boyut)
            when (sonuc) {
                AnlamDizini.Sonuc.HAZIR -> yayinla(d)
                AnlamDizini.Sonuc.YER_YOK -> ana.post { durum = AnlamDurumu.Bekliyor("telefonda yer az (en az 300 MB gerekir)", d.hazirSayfa, d.toplamSayfa, kalici = true) }
                AnlamDizini.Sonuc.IPTAL -> when {
                    // Kullanıcının durdurması öncelik değişikliğinden önce gelir.
                    tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(app) -> {
                        yeniden = false
                        durdurulduYayinla(app)
                        // Bu arada Sürdür'e basıldıysa bayrak yeniden okunur; yoksa sonraki tur hemen iptal olurdu.
                        durdur = tr.mehaz.app.dizin.Dizinler.anlamDurduruldu(app)
                        if (!durdur) tekrar.set(true)
                    }
                    yeniden -> {
                        yeniden = false
                        durdur = false
                        tekrar.set(true)
                    }
                    // Durdur'a basılıp hemen Sürdür'e basıldı: beklemeden yeni tur.
                    !durdur && sebep == "durduruldu" -> tekrar.set(true)
                    // Bekleme sebebi yokken bitmedi: bu arada kitap eklendi; kısa aradan sonra yeni tur.
                    !durdur && sebep == null -> {
                        Thread.sleep(BOS_TUR_ARASI)
                        tekrar.set(true)
                    }
                    !durdur -> bekle(app, sebep!!, d)
                    else -> yayinla(d)
                }
            }
            // Dizin bitince model bellekte boşuna durmasın.
            if (sonuc == AnlamDizini.Sonuc.HAZIR) AnlamMotoru.bosalt()
        } catch (t: Throwable) {
            Log.e(ETIKET, "anlam dizini", t)
            val mesaj = (t as? AnlamModeliHatasi)?.message
                ?: "Anlam dizini şimdi hazırlanamadı; uygulama yeniden açılınca kaldığı yerden sürer. Kitaplar etkilenmedi."
            ana.post { durum = AnlamDurumu.Hata(mesaj) }
            runCatching { AnlamMotoru.bosalt() }
        }
    }

    private fun bekle(app: Context, sebep: String, d: AnlamDizini.Durum) {
        ana.post {
            durum = AnlamDurumu.Bekliyor(sebep, d.hazirSayfa, d.toplamSayfa)
            if (!bekleyenVar) {
                bekleyenVar = true
                ana.postDelayed({
                    bekleyenVar = false
                    // Kapı kapalıysa (kitap/model sonra eklendi) iş kendiliğinden başlamaz; durum yazılır (K64).
                    if (!durdur) {
                        if (tr.mehaz.app.dizin.Dizinler.baslatildi(app)) baslat(app) else durumYenile(app)
                    }
                }, YENIDEN_DENE)
            }
        }
    }

    /** Bu çalışmanın başı (zaman, hazır sayfa): hız buna göre ölçülür. */
    @Volatile private var hizBas: Pair<Long, Int>? = null

    private fun yayinla(d: AnlamDizini.Durum) {
        val hiz = hizBas?.let { (t, n) ->
            val gecen = android.os.SystemClock.elapsedRealtime() - t
            if (gecen >= HIZ_SURESI && d.hazirSayfa > n) (d.hazirSayfa - n) / (gecen / 60_000.0) else null
        }
        val ayrinti = hizBas?.let { (t, n) ->
            val gecenNs = (android.os.SystemClock.elapsedRealtime() - t) * 1_000_000.0
            val sayfa = d.hazirSayfa - n
            val o = AnlamMotoru.Olcum
            if (hiz == null || sayfa <= 0 || gecenNs <= 0) null
            else "sayfa başına ${"%.1f".format(o.parca.get().toDouble() / sayfa)} parça · süre: model %${(100 * o.modelNs.get() / gecenNs).toInt()}" +
                " · bölme %${(100 * o.sayNs.get() / gecenNs).toInt()}" +
                (if (o.modelNs.get() > 0) " · model ${"%.1f".format(o.parca.get() / (o.modelNs.get() / 1e9))} parça/sn" else "")
        }
        if (durdur && !d.hazir) return // durdurulurken son parti ilerlemesi "durduruldu"nun üstüne yazılmasın
        val yeni = if (d.hazir) AnlamDurumu.Hazir(d.toplamSayfa) else AnlamDurumu.Hazirlaniyor(d.hazirSayfa, d.toplamSayfa, hiz, ayrinti)
        ana.post { durum = yeni }
    }
}
