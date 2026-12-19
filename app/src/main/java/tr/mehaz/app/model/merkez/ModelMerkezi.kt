package tr.mehaz.app.model.merkez

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.anlam.AnlamDizinleyici
import tr.mehaz.app.anlam.AnlamModeliHatasi
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.anlam.LlamaGomucu
import tr.mehaz.app.anlam.OnnxGomucu
import tr.mehaz.app.anlam.YerelGomucu
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.BelirtecleyiciHatasi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.llm.DilModeli
import tr.mehaz.app.llm.ModelHatasi
import tr.mehaz.app.llm.UretimOlcumu
import tr.mehaz.app.model.CihazOlcumu
import tr.mehaz.app.model.DenemeRaporu
import tr.mehaz.app.model.ModelDenemesi
import tr.mehaz.app.model.merkez.BellekPlanlayici.Plan
import tr.mehaz.app.model.merkez.BellekPlanlayici.Profil
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Mim › Modeller: Model Merkezi (Görev 6.2). Dil modelini (rol "llm") içe aktarır, özetini doğrular, manifestle kaydeder;
 * yüklemeden önce canlı belleğe göre profil seçer; rol başına etkin modeli tutar; test eder, geri döner, siler.
 * Bütün dosya ve model işleri tek arka plan iş parçacığında sırayla yürür. Model metni kaynak değildir.
 * Model yokken arama, okuyucu ve Defterim tam çalışır; bu sınıf onlara dokunmaz.
 */
object ModelMerkezi {
    private const val ETIKET = "MehazModelMerkezi"
    private const val PREFS = "mehaz_model"
    private const val PROFIL = "profil"
    private const val YER_PAYI = 512L * 1024 * 1024
    const val ROL = "llm"

    /** Test et: kısa bir üretim (cevap kaynak değildir; yalnız modelin çalıştığını ve hızını gösterir). */
    const val TEST_SISTEM = "Kısa ve düzgün Türkçe cevap ver."
    const val TEST_SORU = "Bir cümleyle kendini tanıt."
    const val TEST_EN_COK = 48

    sealed interface Is {
        val ad: String

        data class Kopyalaniyor(override val ad: String, val okunan: Long, val toplam: Long?) : Is
        data class Dogrulaniyor(override val ad: String, val okunan: Long, val toplam: Long) : Is
        data class Yukleniyor(override val ad: String, val baglam: Int, val isParcacigi: Int) : Is
        data class Uretiyor(override val ad: String) : Is
        data class Siliniyor(override val ad: String) : Is
        data class Kaydediliyor(override val ad: String) : Is
    }

    data class Mesaj(val metin: String, val hata: Boolean)

    data class TestSonucu(
        val baglam: Int,
        val isParcacigi: Int,
        val yuklemeMs: Long,
        val olcum: UretimOlcumu,
        /** Model yüklüyken, test cevabından hemen sonra uygulamanın bellek kullanımı (VmRSS). */
        val rss: Long?,
        val not: String?,
    )

    var calisan: Is? by mutableStateOf(null)
        private set
    /** Süren iş anlam modeline mi ait (ilerleme o bölümde gösterilir). */
    var anlamIsi: Boolean by mutableStateOf(false)
        private set
    var mesaj: Mesaj? by mutableStateOf(null)
        private set
    var modeller: List<ModelKaydi.Kayitli> by mutableStateOf(emptyList())
        private set
    var bozuk: List<File> by mutableStateOf(emptyList())
        private set
    var rol: ModelKaydi.RolDurumu by mutableStateOf(ModelKaydi.RolDurumu(null, null))
        private set
    /** Tercüme modeli yuvası (6.7a; eski Ayn yuvasının yerine): aynı yüklü modellerden Mim ve Vird'den bağımsız seçim. */
    var tercumeRol: ModelKaydi.RolDurumu by mutableStateOf(ModelKaydi.RolDurumu(null, null))
        private set

    /** Yuvanın etkin/önceki durumu ([ROL] = Mim ve Vird, [ModelKaydi.YUVA_TERCUME] = Tercüme). */
    fun yuvaDurumu(yuva: String): ModelKaydi.RolDurumu = if (yuva == ModelKaydi.YUVA_TERCUME) tercumeRol else rol
    /** Anlam modelleri (rol "embedding", Görev 6.3) ve etkin olanı. */
    var anlamModelleri: List<ModelKaydi.Kayitli> by mutableStateOf(emptyList())
        private set
    var anlamRol: ModelKaydi.RolDurumu by mutableStateOf(ModelKaydi.RolDurumu(null, null))
        private set
    /** modelId → son anlam testi (yalnız bu oturumda). */
    var anlamTestleri: Map<String, AnlamTesti> by mutableStateOf(emptyMap())
        private set
    /** Model denemesinin (6.1) klasöründeki dosyalar: Merkez'e taşınabilir. */
    var denemeDosyalari: List<File> by mutableStateOf(emptyList())
        private set
    /** modelId → GGUF başlığından bellek yapısı (bir kez okunur). */
    var yapilar: Map<String, BellekPlanlayici.Yapi> by mutableStateOf(emptyMap())
        private set
    /** modelId → son test (yalnız bu oturumda). */
    var testler: Map<String, TestSonucu> by mutableStateOf(emptyMap())
        private set
    /**
     * Performans profili, model yuvası başına (1.15.1, kullanıcı: Mim ve Vird bir, Ayn ayrı ayarlanır).
     * Eski tek "profil" anahtarı Mim ve Vird yuvasınındır.
     */
    var profiller: Map<String, Profil> by mutableStateOf(emptyMap())
        private set
    fun profil(yuva: String = ROL): Profil = profiller[yuva] ?: Profil.OTOMATIK
    /** Bellekteki dil modeli hangi profille yüklendi: profil değişince sohbet modeli yeniden yüklenir. */
    @Volatile private var yukluProfil: Profil? = null
    /** modelId → uygulamanın kapandığı bağlam (bu ve üstü denenmez). */
    var kapanmalar: Map<String, Int> by mutableStateOf(emptyMap())
        private set
    @Volatile private var kapanmaDenetlendi = false

    val mesgul: Boolean get() = calisan != null

    private val isci = Executors.newSingleThreadExecutor()
    @Volatile private var iptalIstendi = false
    @Volatile private var profilOkundu = false

    private fun kayit(context: Context) = ModelKaydi(File(context.filesDir, "modeller"))

    private fun profilAnahtari(yuva: String) = if (yuva == ROL) PROFIL else "$PROFIL.$yuva"

    fun profiliOku(context: Context) {
        if (profilOkundu) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        profiller = listOf(ROL, ModelKaydi.YUVA_TERCUME).associateWith { Profil.adla(p.getString(profilAnahtari(it), null)) }
        profilOkundu = true
    }

    fun profilSec(context: Context, yuva: String, p: Profil) {
        profiliOku(context)
        profiller = profiller + (yuva to p)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(profilAnahtari(yuva), p.name).apply()
    }

    fun mesajiKapat() {
        mesaj = null
    }

    fun iptal() {
        iptalIstendi = true
        DilModeli.iptal()
    }

    /** Listeyi diskten yeniler; iş yoksa yarım kalmış içe aktarma ve silme artıklarını temizler. */
    fun yenile(context: Context) {
        val app = context.applicationContext
        profiliOku(app)
        isci.execute { runCatching { yenileIcinden(app) } }
    }

    private fun yenileIcinden(app: Context) {
        val k = kayit(app)
        kapanmayiDenetle(k)
        if (calisan == null) runCatching { k.artiklariTemizle() }
        val hepsi = k.listele()
        val l = hepsi.copy(modeller = hepsi.modeller.filter { it.manifest.role == ROL })
        anlamModelleri = hepsi.modeller.filter { it.manifest.role == AnlamDosyalari.ROL }
        anlamRol = k.rol(AnlamDosyalari.ROL)
        val y = yapilar.filterKeys { id -> l.modeller.any { it.manifest.modelId == id } }.toMutableMap()
        for (m in l.modeller) {
            if (m.manifest.modelId in y) continue
            runCatching { yapiOku(m) }
                .onSuccess { y[m.manifest.modelId] = it }
                .onFailure { Log.w(ETIKET, "başlık okunamadı: ${m.manifest.modelId}") }
        }
        yapilar = y
        kapanmalar = l.modeller.mapNotNull { m -> k.kapandiBaglam(m.manifest.modelId)?.let { m.manifest.modelId to it } }.toMap()
        modeller = l.modeller
        bozuk = l.bozuk
        rol = k.rol(ROL)
        tercumeRol = k.rol(ModelKaydi.YUVA_TERCUME)
        denemeDosyalari = File(k.kok, ModelKaydi.DENEME).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) }?.sortedBy { it.name }.orEmpty()
    }

    /**
     * Uygulama açılışından sonra bir kez: önceki oturumda model yüklüyken uygulama kapandıysa modele "kapandı" kaydı
     * düşer (sonra daha küçük bağlam denenir). Modeller sayfası ve Mim sohbeti, işareti yazmadan önce çağırır.
     */
    @Synchronized
    private fun kapanmayiDenetle(k: ModelKaydi) {
        if (kapanmaDenetlendi) return
        kapanmaDenetlendi = true
        runCatching { k.oncekiKapanmayiIsle() }.getOrNull()?.let { (id, b) ->
            val ad = k.bul(id)?.manifest?.name ?: id
            mesaj = Mesaj("Önceki sefer $ad bağlam $b ile yüklüyken uygulama kapandı (büyük ihtimalle bellek). Bundan sonra daha küçük bağlamla denenir.", true)
        }
    }

    /**
     * Bellek planı için model yapısı: GGUF başlığından; .litertlm'de başlık okunmaz, kaba hesap ve en çok
     * [IceAktarmaDenetimi.LITERT_BAGLAM] bağlam (1.22.0).
     */
    private fun yapiOku(m: ModelKaydi.Kayitli): BellekPlanlayici.Yapi =
        if (m.manifest.engine == IceAktarmaDenetimi.LITERT_MOTOR) {
            BellekPlanlayici.Yapi(
                m.manifest.anaDosya.bytes, null, null, null, null, null, null, null, null, null, null, null,
                IceAktarmaDenetimi.LITERT_BAGLAM,
            )
        } else {
            BellekPlanlayici.Yapi.gguf(GgufOkuyucu.oku(m.dosya), m.manifest.anaDosya.bytes)
        }

    /** O anki cihaz durumundan planlayıcı girdisi. Bellekteki model yeniden yüklenirken önce boşaltılacağı için payı geri sayılır. */
    fun planCihazi(o: CihazOlcumu): BellekPlanlayici.Cihaz = BellekPlanlayici.Cihaz(
        bosBellek = o.bosBellek,
        esik = o.esik,
        dusukBellek = o.dusukBellek,
        cekirdek = Runtime.getRuntime().availableProcessors(),
        isilDurum = o.isilDurum,
        serbestKalacak = DilModeli.yukluDosya?.length() ?: 0L,
        toplamBellek = o.toplamBellek,
    )

    fun plan(modelId: String, o: CihazOlcumu, yuva: String = ROL): Plan? =
        yapilar[modelId]?.let { BellekPlanlayici.planla(it, planCihazi(o), profil(yuva), kapanmalar[modelId]) }

    private fun basla(is_: Is, anlam: Boolean = false): Boolean {
        if (calisan != null || ModelDenemesi.mesgul || tr.mehaz.app.mim.MimSohbet.motorMesgul) {
            mesaj = Mesaj(
                when {
                    ModelDenemesi.mesgul -> "Model denemesi sürüyor; bitince yeniden dene."
                    tr.mehaz.app.mim.MimSohbet.motorMesgul -> "Mim şu an çalışıyor (cevap ya da Arapça kart aracı); bitince (ya da Durdur'a basınca) yeniden dene."
                    else -> "Başka bir model işi sürüyor."
                },
                true,
            )
            return false
        }
        tr.mehaz.app.mim.MimSohbet.bostaBirakmayiIptal()
        iptalIstendi = false
        mesaj = null
        calisan = is_
        anlamIsi = anlam
        return true
    }

    /**
     * Arka plan işi: beklenmeyen bir hata (bellek hatası dahil) olsa da iş biter, "meşgul" kilidi kalmaz.
     */
    private fun guvenli(app: Context, blok: () -> Unit) {
        isci.execute {
            try {
                blok()
            } catch (t: Throwable) {
                Log.e(ETIKET, "beklenmeyen hata", t)
                runCatching { DilModeli.bosalt() }
                bitir(app, Mesaj("İşlem yarıda kaldı: ${t.javaClass.simpleName}", true))
            }
        }
    }

    private fun bitir(app: Context, m: Mesaj?) {
        calisan = null
        iptalIstendi = false
        if (m != null) mesaj = m
        runCatching { yenileIcinden(app) }
    }

    // ───────────── a) İçe aktarma, özet doğrulama, manifest ─────────────

    /**
     * Kurulum › Modeller › "Model ekle" (1.23.0, K64): tek düğme; türü dosyadan anlaşılır. .onnx / tokenizer.model ya
     * da birden çok dosya → anlam modeli; .gguf başlığında mimari "gemma-embedding" ya da Qwen3-Embedding (1.25.0) → anlam
     * modeli; .litertlm ve diğer
     * .gguf → dil modeli. Başlık okunamazsa dil modeli yolu kendi açık hatasını verir.
     */
    fun modelEkle(context: Context, uriler: List<Uri>) {
        if (uriler.isEmpty()) return
        val app = context.applicationContext
        val adlar = uriler.map { adVeBoyut(app, it).first.lowercase() }
        val anlamDosyasi = adlar.any { it.endsWith(".onnx") || it.endsWith(".onnx_data") || it.endsWith(".model") }
        if (uriler.size > 1 || anlamDosyasi) return anlamIceAktar(app, uriler)
        val uri = uriler.single()
        if (!adlar.single().endsWith(".gguf")) return iceAktar(app, uri)
        val ana = android.os.Handler(android.os.Looper.getMainLooper())
        Thread({
            val bilgi = runCatching {
                (app.contentResolver.openInputStream(uri) ?: throw IOException("açılamadı")).use { GgufOkuyucu.oku(it) }
            }.getOrNull()
            val anlam = bilgi != null && AnlamDosyalari.ggufAnlamMi(bilgi.mimari, bilgi.ad, adlar.single())
            ana.post { if (anlam) anlamIceAktar(app, uriler) else iceAktar(app, uri) }
        }, "model-turu").start()
    }

    fun iceAktar(context: Context, uri: Uri) {
        val app = context.applicationContext
        val (asilAd, boyut) = adVeBoyut(app, uri)
        // 1.22.0 (K63): .litertlm (LiteRT-LM, GPU) dosyası da dil modeli olarak eklenir; baş imzasıyla tanınır.
        val liteRt = runCatching {
            (app.contentResolver.openInputStream(uri) ?: throw IOException("açılamadı")).use { IceAktarmaDenetimi.liteRtImzasi(it) }
        }.getOrDefault(false)
        val ad = if (liteRt) IceAktarmaDenetimi.guvenliAd(asilAd, IceAktarmaDenetimi.LITERT_UZANTI) else IceAktarmaDenetimi.guvenliAd(asilAd)
        if (!basla(Is.Kopyalaniyor(ad, 0, boyut))) return
        guvenli(app) {
            val k = kayit(app)
            var gecici: File? = null
            val sonuc = try {
                // Önce yalnız başlık: desteklenmeyen model 5 GB kopyalanmadan reddedilir.
                if (!liteRt) {
                    val onBilgi = (app.contentResolver.openInputStream(uri) ?: throw IOException("açılamadı")).use { GgufOkuyucu.oku(it) }
                    IceAktarmaDenetimi.redSebebi(onBilgi)?.let { throw ModelHatasi(it) }
                }
                k.kok.mkdirs()
                val bos = StatFs(k.kok.path).availableBytes
                if (boyut != null && boyut + YER_PAYI > bos) {
                    throw ModelHatasi("Yer yetmiyor: ${DenemeRaporu.gb(boyut)} gerekli, ${DenemeRaporu.gb(bos)} boş.")
                }
                val g = k.geciciKlasor().also { gecici = it }
                val hedef = File(g, ad)
                val (n, sha) = (app.contentResolver.openInputStream(uri) ?: throw IOException("açılamadı")).use { girdi ->
                    ModelKaydi.kopyala(girdi, hedef, { okunan ->
                        calisan = Is.Kopyalaniyor(ad, okunan, boyut)
                        // Boyutu bilinmeyen dosya diski doldurmasın (kitaplar ve Defterim yazılabilsin).
                        if (StatFs(k.kok.path).availableBytes < YER_PAYI) throw ModelHatasi("Telefonda yer kalmadı; kopya durduruldu.")
                    }, { !iptalIstendi })
                }
                if (boyut != null && n != boyut) throw ModelHatasi("Dosya eksik kopyalandı.")
                kaydetDogrulayarak(k, g, hedef, n, sha)
            } catch (e: IptalHatasi) {
                Mesaj("İçe aktarma durduruldu.", false)
            } catch (e: ModelHatasi) {
                Mesaj(e.message ?: "Eklenemedi.", true)
            } catch (e: GgufHatasi) {
                Mesaj(e.message ?: "Model dosyası okunamadı.", true)
            } catch (e: Exception) {
                Log.e(ETIKET, "içe aktarma", e)
                Mesaj("Eklenemedi: ${e.javaClass.simpleName}", true)
            } finally {
                // Kayıt başarılıysa klasör yeniden adlandırıldı; kalan geçici klasör yarım kopyadır.
                gecici?.takeIf { it.exists() }?.deleteRecursively()
            }
            bitir(app, sonuc)
        }
    }

    /**
     * Kopyalanan dosyanın başlığını yeniden okur, diskten okuyarak özeti doğrular (yazılan = okunan), aynısı kayıtlı mı
     * bakar ve manifestle atomik olarak kaydeder.
     */
    private fun kaydetDogrulayarak(k: ModelKaydi, g: File, dosya: File, bayt: Long, sha: String): Mesaj {
        val liteRt = dosya.inputStream().use { IceAktarmaDenetimi.liteRtImzasi(it) }
        val bilgi = if (liteRt) null else GgufOkuyucu.oku(dosya)
        bilgi?.let { b -> IceAktarmaDenetimi.redSebebi(b)?.let { throw ModelHatasi(it) } }
        calisan = Is.Dogrulaniyor(dosya.name, 0, bayt)
        val yeniden = ModelKaydi.ozet(dosya, { calisan = Is.Dogrulaniyor(dosya.name, it, bayt) }, { !iptalIstendi })
        if (yeniden != sha) throw ModelHatasi("Kopya doğrulanamadı (yazılan dosya okunanla aynı değil). Kayıt yapılmadı; yeniden dene.")
        k.ayniOzet(sha)?.let { throw ModelHatasi("Bu model zaten ekli: ${it.manifest.name}") }
        val m = if (bilgi == null) IceAktarmaDenetimi.liteRtManifest(dosya.name, bayt, sha) else IceAktarmaDenetimi.manifest(dosya.name, bayt, sha, bilgi)
        k.kaydet(g, m)
        return Mesaj("Eklendi: ${m.name} · özet doğrulandı. Kullanmak için Etkinleştir'e bas.", false)
    }

    /** Model denemesindeki (6.1) dosyayı yeniden kopyalamadan Merkez'e taşır (aynı disk; yalnız yeniden adlandırma). */
    fun denemedenTasi(context: Context, dosya: File) {
        val app = context.applicationContext
        if (!basla(Is.Dogrulaniyor(dosya.name, 0, dosya.length()))) return
        guvenli(app) {
            val k = kayit(app)
            var gecici: File? = null
            var tasinan: File? = null
            val sonuc = try {
                val bilgi = GgufOkuyucu.oku(dosya)
                IceAktarmaDenetimi.redSebebi(bilgi)?.let { throw ModelHatasi(it) }
                if (DilModeli.yukluDosya == dosya) {
                    DilModeli.bosalt()
                    ModelDenemesi.disaridanDegisti()
                }
                // Özet dosya denemede dururken hesaplanır: uygulama bu sırada kapanırsa dosya yerinde kalır.
                val n = dosya.length()
                val sha = ModelKaydi.ozet(dosya, { calisan = Is.Dogrulaniyor(dosya.name, it, n) }, { !iptalIstendi })
                k.ayniOzet(sha)?.let { throw ModelHatasi("Bu model zaten Modeller'de: ${it.manifest.name}. Denemedeki kopya yerinde bırakıldı.") }
                val g = k.geciciKlasor().also { gecici = it }
                // İşaret: yarıda kalırsa artık temizliği dosyayı silmez, denemeye geri koyar.
                ModelKaydi.atomikYaz(File(g, ModelKaydi.TASINAN), dosya.name)
                val hedef = File(g, IceAktarmaDenetimi.guvenliAd(dosya.name))
                if (!dosya.renameTo(hedef)) throw IOException("taşınamadı")
                tasinan = hedef
                if (hedef.length() != n) throw IOException("taşınan dosyanın boyutu değişti")
                val m = IceAktarmaDenetimi.manifest(hedef.name, n, sha, bilgi)
                k.kaydet(g, m)
                tasinan = null
                Mesaj("Taşındı: ${m.name} · özet hesaplandı. Kullanmak için Etkinleştir'e bas.", false)
            } catch (e: IptalHatasi) {
                Mesaj("Taşıma durduruldu; dosya denemede kaldı.", false)
            } catch (e: ModelHatasi) {
                Mesaj(e.message ?: "Taşınamadı.", true)
            } catch (e: GgufHatasi) {
                Mesaj(e.message ?: "Model dosyası okunamadı.", true)
            } catch (e: Exception) {
                Log.e(ETIKET, "taşıma", e)
                Mesaj("Taşınamadı: ${e.javaClass.simpleName}", true)
            } finally {
                // Kayıt olmadıysa dosya denemeye geri döner; kullanıcının 5 GB'lık kopyası kaybolmaz.
                // Geri taşınamadıysa geçici klasör (işaretiyle) kalır; artık temizliği yeniden dener.
                val geriKondu = tasinan?.let { !it.exists() || dosya.exists() || it.renameTo(dosya) } ?: true
                if (geriKondu) gecici?.takeIf { it.exists() }?.deleteRecursively()
                ModelDenemesi.yenile(app)
            }
            bitir(app, sonuc)
        }
    }

    /** Kayıtlı dosyanın özetini yeniden hesaplar ve manifestle karşılaştırır (bozulma denetimi). */
    fun dogrula(context: Context, modelId: String) {
        val app = context.applicationContext
        val m = (modeller + anlamModelleri).firstOrNull { it.manifest.modelId == modelId } ?: return
        if (!basla(Is.Dogrulaniyor(m.manifest.name, 0, m.manifest.anaDosya.bytes), anlam = m.manifest.role == AnlamDosyalari.ROL)) return
        guvenli(app) {
            val sonuc = try {
                // Bütün dosyalar (anlam modelinde model + belirteçleyici + varsa veri) denetlenir.
                var bozuk: String? = null
                for (beklenen in m.manifest.files) {
                    val f = File(m.klasor, beklenen.path)
                    if (f.length() != beklenen.bytes) { bozuk = "boyutu"; break }
                    val sha = ModelKaydi.ozet(f, { calisan = Is.Dogrulaniyor(beklenen.path, it, beklenen.bytes) }, { !iptalIstendi })
                    if (sha != beklenen.sha256) { bozuk = "özeti"; break }
                }
                if (bozuk == null) Mesaj("Özet doğru: dosya eklendiği gibi.", false)
                else Mesaj("Dosya bozulmuş: $bozuk manifestle aynı değil. Modeli silip yeniden ekle.", true)
            } catch (e: IptalHatasi) {
                Mesaj("Doğrulama durduruldu.", false)
            } catch (e: Exception) {
                Log.e(ETIKET, "doğrulama", e)
                Mesaj("Doğrulanamadı: ${e.javaClass.simpleName}", true)
            }
            bitir(app, sonuc)
        }
    }

    // ───────────── b) Canlı bellek planı, rol başına etkin model ─────────────
    // ───────────── c) Test, geri dönüş, silme ─────────────

    /** Test et: canlı belleğe göre planla, yükle, kısa üret, ölç, bellekten çıkar. */
    fun test(context: Context, modelId: String, yuva: String = ROL) = testliIs(context, modelId, etkinlestir = false, yuva = yuva)

    /**
     * Etkinleştir: önce aynı test yapılır. Geçerse model rolün etkin modeli olur, eski etkin "önceki" diye saklanır.
     * Geçmezse hiçbir şey değişmez; önceki model etkin kalır (otomatik geri dönüş).
     */
    fun etkinlestir(context: Context, modelId: String, yuva: String = ROL) = testliIs(context, modelId, etkinlestir = true, yuva = yuva)

    private fun testliIs(context: Context, modelId: String, etkinlestir: Boolean, yuva: String) {
        val app = context.applicationContext
        val m = modeller.firstOrNull { it.manifest.modelId == modelId } ?: return
        val yapi = yapilar[modelId]
        if (yapi == null) {
            mesaj = Mesaj("Model dosyasının başlığı okunamadı; Özeti doğrula ile dosyayı denetle.", true)
            return
        }
        if (!basla(Is.Yukleniyor(m.manifest.name, 0, 0))) return
        guvenli(app) {
            val sonuc = try {
                val t = calistirTest(app, m, yapi, yuva)
                testler = testler + (modelId to t)
                if (etkinlestir) {
                    kayit(app).etkinlestir(yuva, modelId)
                    Mesaj(if (yuva == ModelKaydi.YUVA_TERCUME) "${m.manifest.name} artık Mana modeli. Test geçti." else "${m.manifest.name} artık Mim ve Vird'in dil modeli. Test geçti.", false)
                } else {
                    Mesaj("Test geçti.", false)
                }
            } catch (e: Sigmadi) {
                Mesaj(sigmazMetni(e.plan) + if (etkinlestir) " Etkin model değişmedi." else "", true)
            } catch (e: ModelHatasi) {
                Mesaj((e.message ?: "Model çalışmadı.") + if (etkinlestir) " Etkin model değişmedi." else "", true)
            } catch (e: OutOfMemoryError) {
                runCatching { DilModeli.bosalt() }
                Mesaj("Bellek yetmedi." + if (etkinlestir) " Etkin model değişmedi." else "", true)
            } catch (e: Exception) {
                Log.e(ETIKET, "test", e)
                Mesaj("Test yapılamadı: ${e.javaClass.simpleName}" + if (etkinlestir) " Etkin model değişmedi." else "", true)
            }
            bitir(app, sonuc)
        }
    }

    private class Sigmadi(val plan: Plan.Sigmaz) : Exception()

    fun sigmazMetni(p: Plan.Sigmaz): String =
        "${p.sebep} Gereken ${DenemeRaporu.gb(p.enAzGereken)}, kullanılabilir ${DenemeRaporu.gb(p.guvenliBos.coerceAtLeast(0))}. ${p.oneri}"

    /** Yüklenen modelin bağlamı, iş parçacığı, yükleme süresi ve planlayıcı notu. */
    private data class Yuklendi(val baglam: Int, val isParcacigi: Int, val yuklemeMs: Long, val not: String?)

    /**
     * Canlı belleğe göre planla ve yükle (test ve Mim sohbeti ortak). Önce anlam modeli ve bellekteki dil modeli
     * boşaltılır (aynı anda tek ağır model). Bellek hatasında bir kez daha düşük bağlamla denenir; sonsuz deneme yok.
     * Yükleme sürerken kapanma işareti yazılır (uygulama kapanırsa sonraki sefer daha küçük bağlam denenir); işareti
     * silmek çağırana kalır.
     */
    private fun planlaVeYukle(app: Context, m: ModelKaydi.Kayitli, yapi: BellekPlanlayici.Yapi, k: ModelKaydi, profil: Profil, durum: (Int, Int) -> Unit): Yuklendi {
        val dosya = m.dosya
        if (!dosya.isFile || dosya.length() != m.manifest.anaDosya.bytes) {
            throw ModelHatasi("Model dosyası değişmiş ya da eksik. Özeti doğrula ya da modeli yeniden ekle.")
        }
        DilModeli.baslat(app)
        // Anlam modeli de bellekten çıkar; dizinleme dil modeli yüklüyken bekler (aynı anda tek ağır iş).
        AnlamMotoru.bosalt()
        // Ağır kaynak tek: önce bellekteki model boşaltılır, sonra boş bellek taze ölçülür (iyimser plan olmasın).
        DilModeli.bosalt()
        yukluProfil = profil
        ModelDenemesi.disaridanDegisti()
        // Kapanma kaydı diskten okunur (Modeller sayfası hiç açılmadan Mim'den yüklenebilir).
        kapanmayiDenetle(k)
        val kapandi = listOfNotNull(kapanmalar[m.manifest.modelId], runCatching { k.kapandiBaglam(m.manifest.modelId) }.getOrNull()).minOrNull()
        val plan = BellekPlanlayici.planla(yapi, planCihazi(CihazOlcumu.olc(app)).copy(serbestKalacak = 0), profil, kapandi)
        if (plan is Plan.Sigmaz) throw Sigmadi(plan)
        plan as Plan.Sigar
        var baglam = plan.baglam
        val esb = plan.isParcacigi
        var not = plan.not
        k.yuklemeIsaretiYaz(m.manifest.modelId, baglam)
        durum(baglam, esb)
        val yuklemeMs = try {
            DilModeli.yukle(dosya, baglam, esb).second
        } catch (e: ModelHatasi) {
            val alt = plan.dusukBaglam
            if (!e.bellekHatasi || alt == null) throw e
            runCatching { DilModeli.bosalt() }
            baglam = alt
            not = listOfNotNull(not, "İlk deneme belleğe sığmadı; bağlam $alt ile yüklendi").joinToString(" · ")
            k.yuklemeIsaretiYaz(m.manifest.modelId, baglam)
            durum(baglam, esb)
            DilModeli.yukle(dosya, baglam, esb).second
        }
        if (DilModeli.yukluModel?.sablonVar == false) {
            runCatching { DilModeli.bosalt() }
            throw ModelHatasi("Modelin sohbet şablonu okunamadı.")
        }
        return Yuklendi(baglam, esb, yuklemeMs, not)
    }

    private fun calistirTest(app: Context, m: ModelKaydi.Kayitli, yapi: BellekPlanlayici.Yapi, yuva: String): TestSonucu {
        val k = kayit(app)
        try {
            val y = planlaVeYukle(app, m, yapi, k, profil(yuva)) { b, e -> calisan = Is.Yukleniyor(m.manifest.name, b, e) }
            calisan = Is.Uretiyor(m.manifest.name)
            DilModeli.iptaliSifirla()
            if (iptalIstendi) DilModeli.iptal()
            val u = DilModeli.cevapla(TEST_SISTEM, TEST_SORU, TEST_EN_COK)
            if (u.iptal) throw ModelHatasi("Test durduruldu.")
            if (u.uretilenBelirtec == 0) throw ModelHatasi("Model cevap üretmedi.")
            val sonra = CihazOlcumu.olc(app)
            return TestSonucu(y.baglam, y.isParcacigi, y.yuklemeMs, u, sonra.rss, y.not)
        } finally {
            runCatching { DilModeli.bosalt() }
            runCatching { k.yuklemeIsaretiniSil() }
        }
    }

    // ───────────── Mim sohbeti için (Görev 6.5) ─────────────

    /** Mim'in dil modeli: etkin model ve bellekte olup olmadığı. */
    data class SohbetModeli(val ad: String, val modelId: String, val dosya: File, val baglam: Int?)

    /** Yuvanın etkin dil modeli (varsayılan Mim ve Vird; tercüme için [ModelKaydi.YUVA_TERCUME]); yoksa null. Yüklemez. */
    fun etkinDilModeli(context: Context, yuva: String = ROL): SohbetModeli? {
        val k = kayit(context.applicationContext)
        val m = runCatching { k.bul(k.rol(yuva).etkin) }.getOrNull() ?: return null
        return SohbetModeli(m.manifest.name, m.manifest.modelId, m.dosya, null)
    }

    /**
     * Mim sohbeti için etkin dil modelini belleğe alır (zaten yüklüyse dokunmaz). Engelleyicidir; çağıranın arka plan
     * iş parçacığında yürür. Model yoksa null; sığmazsa ya da açılmazsa [ModelHatasi] (sade Türkçe metinle).
     * [durum] yükleme başlarken (bağlam, iş parçacığı) ile çağrılır.
     */
    fun sohbetIcinYukle(context: Context, yuva: String = ROL, durum: (ad: String, baglam: Int) -> Unit = { _, _ -> }): SohbetModeli? {
        val app = context.applicationContext
        profiliOku(app)
        if (calisan != null || ModelDenemesi.mesgul) throw ModelHatasi("Modeller sayfasında bir iş sürüyor; bitince yeniden dene.")
        val k = kayit(app)
        val m = runCatching { k.bul(k.rol(yuva).etkin) }.getOrNull() ?: return null
        val ozet = DilModeli.yukluModel
        val profil = profil(yuva)
        if (ozet != null && DilModeli.yukluDosya?.absolutePath == m.dosya.absolutePath && yukluProfil == profil) {
            return SohbetModeli(m.manifest.name, m.manifest.modelId, m.dosya, ozet.baglam)
        }
        val yapi = yapilar[m.manifest.modelId] ?: runCatching { yapiOku(m) }
            .getOrElse { throw ModelHatasi("Model dosyasının başlığı okunamadı; Ayarlar › Kurulum › Modeller'de Özeti doğrula ile denetle.") }
        try {
            val y = planlaVeYukle(app, m, yapi, k, profil) { b, _ -> durum(m.manifest.name, b) }
            return SohbetModeli(m.manifest.name, m.manifest.modelId, m.dosya, y.baglam)
        } catch (e: Sigmadi) {
            runCatching { DilModeli.bosalt() }
            throw ModelHatasi(sigmazMetni(e.plan))
        } catch (t: Throwable) {
            runCatching { DilModeli.bosalt() }
            throw t
        } finally {
            runCatching { k.yuklemeIsaretiniSil() }
        }
    }

    /** Cevap üretilirken kapanma işareti (uygulama bellekten kapanırsa sonraki sefer daha küçük bağlam denenir). */
    fun sohbetIsareti(context: Context, modelId: String, baglam: Int?, acik: Boolean) {
        val k = kayit(context.applicationContext)
        runCatching { if (acik && baglam != null) k.yuklemeIsaretiYaz(modelId, baglam) else k.yuklemeIsaretiniSil() }
    }

    /** Kapanma kaydını sil: model yeniden en büyük uygun bağlamla denenir. */
    fun kapanmayiUnut(context: Context, modelId: String) {
        val app = context.applicationContext
        if (!basla(Is.Kaydediliyor(modelId))) return
        guvenli(app) {
            runCatching { kayit(app).kapanmaKaydiniSil(modelId) }
            bitir(app, Mesaj("Kapanma kaydı silindi; model yeniden büyük bağlamla denenecek.", false))
        }
    }

    /** Önceki modele dön (etkin ile önceki yer değiştirir). Önceki model daha önce test edilip etkinleştirilmişti. */
    fun geriDon(context: Context, yuva: String = ROL) {
        val app = context.applicationContext
        if (!basla(Is.Kaydediliyor("Önceki model"))) return
        guvenli(app) {
            val k = kayit(app)
            val sonuc = if (k.geriDon(yuva)) {
                Mesaj("Önceki modele dönüldü: ${k.bul(k.rol(yuva).etkin)?.manifest?.name ?: ""}", false)
            } else {
                Mesaj("Dönülecek önceki model yok.", true)
            }
            bitir(app, sonuc)
        }
    }

    /** Mana modelini devre dışı bırak (1.24.0; 1.24.1 adı): Mana yeniden Mim'in dil modelini kullanır. Model dosyası silinmez. */
    fun manaModeliniKaldir(context: Context) {
        val app = context.applicationContext
        if (!basla(Is.Kaydediliyor("Mana modeli"))) return
        guvenli(app) {
            runCatching { kayit(app).yuvayiBosalt(ModelKaydi.YUVA_TERCUME) }
            bitir(app, Mesaj("Mana modeli devre dışı; Mana, Mim'in dil modelini kullanır. Dosya silinmedi.", false))
        }
    }

    /**
     * Sil: önce kullanım durdurulur (bellekteyse boşaltılır), sonra kayıt silinir. Etkin model silinirse önceki model
     * etkin olur. Bu modelden türetilmiş dizin yoktur (dil modeli dizin üretmez). Telefondaki asıl dosyaya dokunulmaz.
     */
    fun sil(context: Context, modelId: String) {
        val app = context.applicationContext
        val m = (modeller + anlamModelleri).firstOrNull { it.manifest.modelId == modelId }
        if (!basla(Is.Siliniyor(m?.manifest?.name ?: modelId), anlam = m?.manifest?.role == AnlamDosyalari.ROL)) return
        guvenli(app) {
            val sonuc = try {
                val k = kayit(app)
                val klasor = File(k.kok, modelId)
                if (DilModeli.yukluDosya?.parentFile == klasor) DilModeli.bosalt()
                val anlam = k.bul(modelId)?.manifest?.takeIf { it.role == AnlamDosyalari.ROL }
                if (anlam != null) {
                    // Önce kullanım durur, sonra bu modelden türetilen anlam dizini silinir (kitaplara dokunulmaz).
                    AnlamDizinleyici.durdur()
                    AnlamMotoru.bosaltEger(klasor)
                    AnlamDizini(KutuphaneDeposu.vt(app)).modelinKusaklariniSil(anlam.anaDosya.sha256)
                }
                k.sil(modelId)
                testler = testler - modelId
                anlamTestleri = anlamTestleri - modelId
                if (anlam != null) tr.mehaz.app.dizin.Dizinler.baslat(app)
                Mesaj("Silindi: ${m?.manifest?.name ?: modelId}" + if (anlam != null) " · anlam dizini de silindi" else "", false)
            } catch (e: Exception) {
                Log.e(ETIKET, "silme", e)
                Mesaj("Silinemedi: ${e.javaClass.simpleName}", true)
            }
            bitir(app, sonuc)
        }
    }

    /** Manifesti okunamayan klasörü siler (yalnız `files/modeller` içinde). */
    fun bozukSil(context: Context, klasor: File) {
        val app = context.applicationContext
        if (!basla(Is.Siliniyor(klasor.name))) return
        guvenli(app) {
            val sonuc = runCatching {
                val k = kayit(app)
                if (DilModeli.yukluDosya?.parentFile == File(k.kok, klasor.name)) DilModeli.bosalt()
                AnlamMotoru.bosaltEger(File(k.kok, klasor.name))
                k.sil(klasor.name)
                Mesaj("Okunamayan kayıt silindi.", false)
            }.getOrElse { Mesaj("Silinemedi: ${it.javaClass.simpleName}", true) }
            bitir(app, sonuc)
        }
    }

    // ───────────── Anlam modeli (rol "embedding", Görev 6.3a) ─────────────

    /**
     * Anlam testi: model açılır, iki yakın ve bir uzak cümle vektöre çevrilir. [yakin] > [uzak] olmalı (anlam modeli
     * çalışıyor demektir); sonuç kaynak değildir, yalnız modelin doğru dosyalarla çalıştığını gösterir.
     */
    /** [hizlar]: çekirdek sayısı → saniyede gömülen örnek parça; [secilen]: dizinlemede kullanılacak çekirdek. */
    data class AnlamTesti(
        val boyut: Int,
        val yuklemeMs: Long,
        val gommeMs: Long,
        val yakin: Double,
        val uzak: Double,
        val hizlar: Map<Int, Double> = emptyMap(),
        val secilen: Int? = null,
        /** llama.cpp'nin kullandığı işlemci özellikleri (tanı; yalnız GGUF modelde). */
        val motorBilgisi: String? = null,
    ) {
        val gecti: Boolean get() = yakin > uzak
    }

    /** Hız ölçümünün örnek parçaları: dizindeki tipik uzunluk (~150–350 belirteç), uydurma metin. */
    private val HIZ_ORNEKLERI: List<String> = (1..8).map { i ->
        val cumle = "Bu, hız ölçümü için yazılmış uydurma bir cümledir ve hiçbir kitaptan alınmamıştır $i. "
        cumle.repeat(if (i % 2 == 0) 6 else 14)
    }

    const val ANLAM_SORU = "Namaz nasıl kılınır?"
    const val ANLAM_YAKIN = "Namazın kılınışı: tekbir, kıyam, kıraat, rükû ve secde."
    const val ANLAM_UZAK = "Alışverişte satıcı ile alıcının karşılıklı rızası şarttır."

    private fun anlamTestiYap(app: Context, m: ModelKaydi.Kayitli): AnlamTesti {
        if (m.manifest.engine == AnlamDosyalari.MOTOR_LLAMA) {
            return anlamTestiYap(app, m.manifest.anaDosya.sha256) { c -> LlamaGomucu.ac(app, m.dosya, m.manifest.anaDosya.sha256, c) }
                .copy(motorBilgisi = runCatching { DilModeli.sistemBilgisi() }.getOrNull())
        }
        val tok = m.manifest.files.firstOrNull { it.purpose == AnlamDosyalari.AMAC_BELIRTECLEYICI }
            ?: throw AnlamModeliHatasi("Belirteçleyici kayıtta yok.")
        return anlamTestiYap(app, m.manifest.anaDosya.sha256) { c -> OnnxGomucu.ac(m.dosya, File(m.klasor, tok.path), m.manifest.anaDosya.sha256, c) }
    }

    /**
     * Doğruluk (yakın cümle uzaktan benzer mi) ve hız: örnek parçalar 4 ve (telefonda varsa) 6 çekirdekle gömülür;
     * hızlı olan dizinleme için kaydedilir ([AnlamMotoru.cekirdek]). Telefonun büyük/küçük çekirdek düzeninde hangisinin
     * hızlı olduğu ölçmeden bilinemez.
     */
    private fun anlamTestiYap(app: Context, ozet: String, ac: (Int) -> YerelGomucu): AnlamTesti {
        AnlamMotoru.bosalt()
        val adaylar = listOf(4, 6).filter { it <= Runtime.getRuntime().availableProcessors() }.ifEmpty { listOf(Runtime.getRuntime().availableProcessors().coerceAtLeast(1)) }
        val hizlar = LinkedHashMap<Int, Double>()
        var temel: AnlamTesti? = null
        for (c in adaylar) {
            if (iptalIstendi) break
            val t0 = System.nanoTime()
            ac(c).use { g ->
                val t1 = System.nanoTime()
                if (temel == null) {
                    val q = g.sorgu(ANLAM_SORU)
                    val v = g.belgeler(listOf(null to ANLAM_YAKIN, null to ANLAM_UZAK))
                    val t2 = System.nanoTime()
                    fun kos(a: FloatArray, b: FloatArray) = a.indices.sumOf { a[it].toDouble() * b[it] }
                    temel = AnlamTesti(g.boyut, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000, kos(q, v[0]), kos(q, v[1]))
                    if (!temel!!.gecti) return temel!!
                }
                g.belgeler(listOf(null to HIZ_ORNEKLERI.first())) // ısınma
                val h0 = System.nanoTime()
                g.belgeler(HIZ_ORNEKLERI.map { null to it })
                hizlar[c] = HIZ_ORNEKLERI.size / ((System.nanoTime() - h0) / 1e9)
            }
        }
        val secilen = hizlar.maxByOrNull { it.value }?.key
        if (secilen != null) AnlamMotoru.cekirdekKaydet(app, ozet, secilen, hizlar.getValue(secilen))
        val t = temel ?: throw ModelHatasi("Test durduruldu.")
        return t.copy(hizlar = hizlar, secilen = secilen)
    }

    /** Anlam modeli ekle: .onnx (+ varsa .onnx_data) ve tokenizer.model birlikte seçilir; hepsi kopyalanıp doğrulanır. */
    fun anlamIceAktar(context: Context, uriler: List<Uri>) {
        val app = context.applicationContext
        val secilen = uriler.map { u -> adVeBoyut(app, u).let { (ad, b) -> AnlamDosyalari.Secilen(ad, b) } to u }
        val gguf = AnlamDosyalari.ggufSecimi(secilen.map { it.first }).getOrElse {
            mesaj = Mesaj(it.message ?: "Dosyalar uygun değil.", true)
            return
        }
        if (gguf != null) return anlamGgufIceAktar(app, gguf, secilen.single().second)
        val plan = AnlamDosyalari.planla(secilen.map { it.first }).getOrElse {
            mesaj = Mesaj(it.message ?: "Dosyalar uygun değil.", true)
            return
        }
        val uri = secilen.associate { it.first to it.second }
        val modelAdi = plan.model.second
        if (!basla(Is.Kopyalaniyor(modelAdi, 0, plan.toplam), anlam = true)) return
        guvenli(app) {
            val k = kayit(app)
            var gecici: File? = null
            val sonuc = try {
                k.kok.mkdirs()
                val bos = StatFs(k.kok.path).availableBytes
                plan.toplam?.let { t -> if (t + YER_PAYI > bos) throw ModelHatasi("Yer yetmiyor: ${DenemeRaporu.gb(t)} gerekli, ${DenemeRaporu.gb(bos)} boş.") }
                val g = k.geciciKlasor().also { gecici = it }
                val kopyalar = ArrayList<ModelManifesti.Dosya>()
                var toplamOkunan = 0L
                for ((s, ad) in plan.hepsi) {
                    val hedef = File(g, ad)
                    val (n, sha) = (app.contentResolver.openInputStream(uri.getValue(s)) ?: throw IOException("açılamadı")).use { girdi ->
                        ModelKaydi.kopyala(girdi, hedef, { okunan ->
                            calisan = Is.Kopyalaniyor(ad, toplamOkunan + okunan, plan.toplam)
                            if (StatFs(k.kok.path).availableBytes < YER_PAYI) throw ModelHatasi("Telefonda yer kalmadı; kopya durduruldu.")
                        }, { !iptalIstendi })
                    }
                    if (s.boyut != null && n != s.boyut) throw ModelHatasi("Dosya eksik kopyalandı: $ad")
                    if (s == plan.model.first) {
                        // Ağırlıkları ayrı dosyada olan ONNX: o dosya seçilmediyse büyük kopyaya girmeden söyle.
                        val gerekli = try {
                            AnlamDosyalari.disVeriAdlari(hedef)
                        } catch (e: IllegalArgumentException) {
                            throw ModelHatasi(e.message ?: "ONNX dosyası okunamadı.")
                        }
                        val eksik = try {
                            AnlamDosyalari.eksikVeriler(gerekli, plan.veri.map { it.second })
                        } catch (e: IllegalArgumentException) {
                            throw ModelHatasi(e.message ?: "ONNX dosyası uygun değil.")
                        }
                        if (eksik.isNotEmpty()) {
                            throw ModelHatasi("Bu modelin ağırlıkları ayrı dosyada: ${eksik.joinToString()}. O dosyayı da indir (adını değiştirme) ve .onnx ile tokenizer.model'le birlikte seç.")
                        }
                    }
                    toplamOkunan += n
                    calisan = Is.Dogrulaniyor(ad, 0, n)
                    val yeniden = ModelKaydi.ozet(hedef, { calisan = Is.Dogrulaniyor(ad, it, n) }, { !iptalIstendi })
                    if (yeniden != sha) throw ModelHatasi("Kopya doğrulanamadı ($ad). Kayıt yapılmadı; yeniden dene.")
                    val amac = when {
                        s == plan.model.first -> AnlamDosyalari.AMAC_MODEL
                        s == plan.belirtecleyici.first -> AnlamDosyalari.AMAC_BELIRTECLEYICI
                        else -> AnlamDosyalari.AMAC_VERI
                    }
                    kopyalar += ModelManifesti.Dosya(ad, sha, n, amac)
                }
                val modelDosyasi = kopyalar.first()
                k.ayniOzet(modelDosyasi.sha256)?.let { throw ModelHatasi("Bu model zaten ekli: ${it.manifest.name}") }
                calisan = Is.Yukleniyor(modelAdi, 0, 0)
                val t = anlamTestiYap(app, modelDosyasi.sha256) { c -> OnnxGomucu.ac(File(g, modelDosyasi.path), File(g, plan.belirtecleyici.second), modelDosyasi.sha256, c) }
                val man = AnlamDosyalari.manifest(kopyalar, t.boyut)
                k.kaydet(g, man)
                anlamTestleri = anlamTestleri + (man.modelId to t)
                Mesaj("Eklendi: ${man.name} · özet doğrulandı · ${t.boyut} boyut. Kullanmak için Etkinleştir'e bas.", false)
            } catch (e: IptalHatasi) {
                Mesaj("İçe aktarma durduruldu.", false)
            } catch (e: ModelHatasi) {
                Mesaj(e.message ?: "Eklenemedi.", true)
            } catch (e: AnlamModeliHatasi) {
                Mesaj(e.message ?: "Anlam modeli çalışmadı.", true)
            } catch (e: BelirtecleyiciHatasi) {
                Mesaj(e.message ?: "Belirteçleyici okunamadı.", true)
            } catch (e: OutOfMemoryError) {
                Mesaj("Bellek yetmedi; diğer uygulamaları kapatıp yeniden dene.", true)
            } catch (e: Exception) {
                Log.e(ETIKET, "anlam içe aktarma", e)
                Mesaj("Eklenemedi: ${e.javaClass.simpleName}", true)
            } finally {
                gecici?.takeIf { it.exists() }?.deleteRecursively()
            }
            bitir(app, sonuc)
        }
    }

    /**
     * GGUF anlam modeli ekle (1.13.0, K52): tek .gguf dosyası. Önce yalnız başlık okunur (EmbeddingGemma değilse
     * kopyalanmadan reddedilir); sonra kopyalanır, özet doğrulanır, llama.cpp ile açılıp test edilir.
     */
    private fun anlamGgufIceAktar(app: Context, s: AnlamDosyalari.Secilen, uri: Uri) {
        val ad = IceAktarmaDenetimi.guvenliAd(s.ad)
        if (!basla(Is.Kopyalaniyor(ad, 0, s.boyut), anlam = true)) return
        guvenli(app) {
            val k = kayit(app)
            var gecici: File? = null
            val sonuc = try {
                val onBilgi = (app.contentResolver.openInputStream(uri) ?: throw IOException("açılamadı")).use { GgufOkuyucu.oku(it) }
                AnlamDosyalari.ggufRedSebebi(onBilgi, s.ad)?.let { throw ModelHatasi(it) }
                k.kok.mkdirs()
                val bos = StatFs(k.kok.path).availableBytes
                s.boyut?.let { t -> if (t + YER_PAYI > bos) throw ModelHatasi("Yer yetmiyor: ${DenemeRaporu.gb(t)} gerekli, ${DenemeRaporu.gb(bos)} boş.") }
                val g = k.geciciKlasor().also { gecici = it }
                val hedef = File(g, ad)
                val (n, sha) = (app.contentResolver.openInputStream(uri) ?: throw IOException("açılamadı")).use { girdi ->
                    ModelKaydi.kopyala(girdi, hedef, { okunan ->
                        calisan = Is.Kopyalaniyor(ad, okunan, s.boyut)
                        if (StatFs(k.kok.path).availableBytes < YER_PAYI) throw ModelHatasi("Telefonda yer kalmadı; kopya durduruldu.")
                    }, { !iptalIstendi })
                }
                if (s.boyut != null && n != s.boyut) throw ModelHatasi("Dosya eksik kopyalandı.")
                val bilgi = GgufOkuyucu.oku(hedef)
                AnlamDosyalari.ggufRedSebebi(bilgi, s.ad)?.let { throw ModelHatasi(it) }
                calisan = Is.Dogrulaniyor(ad, 0, n)
                val yeniden = ModelKaydi.ozet(hedef, { calisan = Is.Dogrulaniyor(ad, it, n) }, { !iptalIstendi })
                if (yeniden != sha) throw ModelHatasi("Kopya doğrulanamadı ($ad). Kayıt yapılmadı; yeniden dene.")
                k.ayniOzet(sha)?.let { throw ModelHatasi("Bu model zaten ekli: ${it.manifest.name}") }
                calisan = Is.Yukleniyor(ad, 0, 0)
                val t = anlamTestiYap(app, sha) { c -> LlamaGomucu.ac(app, hedef, sha, c) }
                    .copy(motorBilgisi = runCatching { DilModeli.sistemBilgisi() }.getOrNull())
                val man = AnlamDosyalari.ggufManifest(ad, sha, n, bilgi, t.boyut)
                k.kaydet(g, man)
                anlamTestleri = anlamTestleri + (man.modelId to t)
                val onnxVar = anlamModelleri.any { it.manifest.engine != AnlamDosyalari.MOTOR_LLAMA }
                Mesaj("Eklendi: ${man.name} · özet doğrulandı · ${t.boyut} boyut. " +
                    if (onnxVar) "Satırdaki hızı ONNX modelininkiyle karşılaştır, hızlı olanı etkinleştir." else "Kullanmak için Etkinleştir'e bas.", false)
            } catch (e: IptalHatasi) {
                Mesaj("İçe aktarma durduruldu.", false)
            } catch (e: ModelHatasi) {
                Mesaj(e.message ?: "Eklenemedi.", true)
            } catch (e: GgufHatasi) {
                Mesaj(e.message ?: "Model dosyası okunamadı.", true)
            } catch (e: AnlamModeliHatasi) {
                Mesaj(e.message ?: "Anlam modeli çalışmadı.", true)
            } catch (e: OutOfMemoryError) {
                Mesaj("Bellek yetmedi; diğer uygulamaları kapatıp yeniden dene.", true)
            } catch (e: Exception) {
                Log.e(ETIKET, "anlam GGUF içe aktarma", e)
                Mesaj("Eklenemedi: ${e.javaClass.simpleName}", true)
            } finally {
                gecici?.takeIf { it.exists() }?.deleteRecursively()
            }
            bitir(app, sonuc)
        }
    }

    /** Anlam modelini test et ya da (test geçerse) etkinleştir. Etkinleşince anlam dizini arka planda kurulur. */
    fun anlamTest(context: Context, modelId: String, etkinlestir: Boolean) {
        val app = context.applicationContext
        val m = anlamModelleri.firstOrNull { it.manifest.modelId == modelId } ?: return
        if (!basla(Is.Yukleniyor(m.manifest.name, 0, 0), anlam = true)) return
        guvenli(app) {
            var yeniEtkin = false
            val sonuc = try {
                AnlamDizinleyici.durdur()
                val t = anlamTestiYap(app, m)
                anlamTestleri = anlamTestleri + (modelId to t)
                if (!t.gecti) {
                    Mesaj("Anlam testi geçmedi: yakın cümle uzak cümleden daha benzer çıkmadı. " +
                        (if (m.manifest.engine == AnlamDosyalari.MOTOR_LLAMA) "Dosya EmbeddingGemma GGUF mu?" else "Doğru tokenizer.model seçildi mi?") + if (etkinlestir) " Etkin model değişmedi." else "", true)
                } else if (etkinlestir) {
                    kayit(app).etkinlestir(AnlamDosyalari.ROL, modelId)
                    yeniEtkin = true
                    Mesaj("${m.manifest.name} artık anlam modeli. Anlam dizini Kurulum › Dizinler › Başlat ile hazırlanır.", false)
                } else {
                    Mesaj("Anlam testi geçti.", false)
                }
            } catch (e: AnlamModeliHatasi) {
                Mesaj((e.message ?: "Anlam modeli çalışmadı.") + if (etkinlestir) " Etkin model değişmedi." else "", true)
            } catch (e: BelirtecleyiciHatasi) {
                Mesaj(e.message ?: "Belirteçleyici okunamadı.", true)
            } catch (e: OutOfMemoryError) {
                Mesaj("Bellek yetmedi.", true)
            } catch (e: Exception) {
                Log.e(ETIKET, "anlam testi", e)
                Mesaj("Test yapılamadı: ${e.javaClass.simpleName}", true)
            }
            bitir(app, sonuc)
            // Yeni anlam modeli: dizin kendiliğinden kurulmaz, "Başlat" beklenir (K64). Yalnız test: süren iş sürer.
            if (yeniEtkin) tr.mehaz.app.dizin.Dizinler.degisti(app) else tr.mehaz.app.dizin.Dizinler.baslat(app)
        }
    }

    /** Önceki anlam modeline dön; dizin o modelin kuşağıyla yeniden kurulur. */
    fun anlamGeriDon(context: Context) {
        val app = context.applicationContext
        if (!basla(Is.Kaydediliyor("Önceki anlam modeli"), anlam = true)) return
        guvenli(app) {
            val k = kayit(app)
            val sonuc = if (k.geriDon(AnlamDosyalari.ROL)) Mesaj("Önceki anlam modeline dönüldü; anlam dizini onunla kurulur.", false)
            else Mesaj("Dönülecek önceki anlam modeli yok.", true)
            AnlamMotoru.bosalt()
            bitir(app, sonuc)
            tr.mehaz.app.dizin.Dizinler.degisti(app)
        }
    }

    private fun adVeBoyut(context: Context, uri: Uri): Pair<String, Long?> {
        var ad = "model.gguf"
        var boyut: Long? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { ad = it }
                    if (!c.isNull(1)) boyut = c.getLong(1)
                }
            }
        }
        return ad to boyut?.takeIf { it > 0 }
    }
}
