package tr.mehaz.app.model.merkez

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    var mesaj: Mesaj? by mutableStateOf(null)
        private set
    var modeller: List<ModelKaydi.Kayitli> by mutableStateOf(emptyList())
        private set
    var bozuk: List<File> by mutableStateOf(emptyList())
        private set
    var rol: ModelKaydi.RolDurumu by mutableStateOf(ModelKaydi.RolDurumu(null, null))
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
    var profil: Profil by mutableStateOf(Profil.OTOMATIK)
        private set
    /** modelId → uygulamanın kapandığı bağlam (bu ve üstü denenmez). */
    var kapanmalar: Map<String, Int> by mutableStateOf(emptyMap())
        private set
    @Volatile private var kapanmaDenetlendi = false

    val mesgul: Boolean get() = calisan != null

    private val isci = Executors.newSingleThreadExecutor()
    @Volatile private var iptalIstendi = false
    @Volatile private var profilOkundu = false

    private fun kayit(context: Context) = ModelKaydi(File(context.filesDir, "modeller"))

    fun profiliOku(context: Context) {
        if (profilOkundu) return
        profil = Profil.adla(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PROFIL, null))
        profilOkundu = true
    }

    fun profilSec(context: Context, p: Profil) {
        profil = p
        profilOkundu = true
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PROFIL, p.name).apply()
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
        if (!kapanmaDenetlendi) {
            kapanmaDenetlendi = true
            runCatching { k.oncekiKapanmayiIsle() }.getOrNull()?.let { (id, b) ->
                val ad = k.bul(id)?.manifest?.name ?: id
                mesaj = Mesaj("Önceki sefer $ad bağlam $b ile yüklüyken uygulama kapandı (büyük ihtimalle bellek). Bundan sonra daha küçük bağlamla denenir.", true)
            }
        }
        if (calisan == null) runCatching { k.artiklariTemizle() }
        val l = k.listele()
        val y = yapilar.filterKeys { id -> l.modeller.any { it.manifest.modelId == id } }.toMutableMap()
        for (m in l.modeller) {
            if (m.manifest.modelId in y) continue
            runCatching { GgufOkuyucu.oku(m.dosya) }
                .onSuccess { y[m.manifest.modelId] = BellekPlanlayici.Yapi.gguf(it, m.manifest.anaDosya.bytes) }
                .onFailure { Log.w(ETIKET, "başlık okunamadı: ${m.manifest.modelId}") }
        }
        yapilar = y
        kapanmalar = l.modeller.mapNotNull { m -> k.kapandiBaglam(m.manifest.modelId)?.let { m.manifest.modelId to it } }.toMap()
        modeller = l.modeller
        bozuk = l.bozuk
        rol = k.rol(ROL)
        denemeDosyalari = File(k.kok, ModelKaydi.DENEME).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".gguf", ignoreCase = true) }?.sortedBy { it.name }.orEmpty()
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

    fun plan(modelId: String, o: CihazOlcumu): Plan? =
        yapilar[modelId]?.let { BellekPlanlayici.planla(it, planCihazi(o), profil, kapanmalar[modelId]) }

    private fun basla(is_: Is): Boolean {
        if (calisan != null || ModelDenemesi.mesgul) {
            mesaj = Mesaj(if (ModelDenemesi.mesgul) "Model denemesi sürüyor; bitince yeniden dene." else "Başka bir model işi sürüyor.", true)
            return false
        }
        iptalIstendi = false
        mesaj = null
        calisan = is_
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

    fun iceAktar(context: Context, uri: Uri) {
        val app = context.applicationContext
        val (asilAd, boyut) = adVeBoyut(app, uri)
        val ad = IceAktarmaDenetimi.guvenliAd(asilAd)
        if (!basla(Is.Kopyalaniyor(ad, 0, boyut))) return
        guvenli(app) {
            val k = kayit(app)
            var gecici: File? = null
            val sonuc = try {
                // Önce yalnız başlık: desteklenmeyen model 5 GB kopyalanmadan reddedilir.
                val onBilgi = (app.contentResolver.openInputStream(uri) ?: throw IOException("açılamadı")).use { GgufOkuyucu.oku(it) }
                IceAktarmaDenetimi.redSebebi(onBilgi)?.let { throw ModelHatasi(it) }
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
        val bilgi = GgufOkuyucu.oku(dosya)
        IceAktarmaDenetimi.redSebebi(bilgi)?.let { throw ModelHatasi(it) }
        calisan = Is.Dogrulaniyor(dosya.name, 0, bayt)
        val yeniden = ModelKaydi.ozet(dosya, { calisan = Is.Dogrulaniyor(dosya.name, it, bayt) }, { !iptalIstendi })
        if (yeniden != sha) throw ModelHatasi("Kopya doğrulanamadı (yazılan dosya okunanla aynı değil). Kayıt yapılmadı; yeniden dene.")
        k.ayniOzet(sha)?.let { throw ModelHatasi("Bu model zaten ekli: ${it.manifest.name}") }
        val m = IceAktarmaDenetimi.manifest(dosya.name, bayt, sha, bilgi)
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
        val m = modeller.firstOrNull { it.manifest.modelId == modelId } ?: return
        if (!basla(Is.Dogrulaniyor(m.manifest.name, 0, m.manifest.anaDosya.bytes))) return
        guvenli(app) {
            val sonuc = try {
                val f = m.dosya
                val beklenen = m.manifest.anaDosya
                if (f.length() != beklenen.bytes) {
                    Mesaj("Dosya bozulmuş: boyutu manifestle aynı değil. Modeli silip yeniden ekle.", true)
                } else {
                    val sha = ModelKaydi.ozet(f, { calisan = Is.Dogrulaniyor(m.manifest.name, it, beklenen.bytes) }, { !iptalIstendi })
                    if (sha == beklenen.sha256) Mesaj("Özet doğru: dosya eklendiği gibi.", false)
                    else Mesaj("Dosya bozulmuş: özet manifestle aynı değil. Modeli silip yeniden ekle.", true)
                }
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
    fun test(context: Context, modelId: String) = testliIs(context, modelId, etkinlestir = false)

    /**
     * Etkinleştir: önce aynı test yapılır. Geçerse model rolün etkin modeli olur, eski etkin "önceki" diye saklanır.
     * Geçmezse hiçbir şey değişmez; önceki model etkin kalır (otomatik geri dönüş).
     */
    fun etkinlestir(context: Context, modelId: String) = testliIs(context, modelId, etkinlestir = true)

    private fun testliIs(context: Context, modelId: String, etkinlestir: Boolean) {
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
                val t = calistirTest(app, m, yapi)
                testler = testler + (modelId to t)
                if (etkinlestir) {
                    kayit(app).etkinlestir(ROL, modelId)
                    Mesaj("${m.manifest.name} artık Mim ve Vird'in dil modeli. Test geçti.", false)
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

    private fun calistirTest(app: Context, m: ModelKaydi.Kayitli, yapi: BellekPlanlayici.Yapi): TestSonucu {
        val dosya = m.dosya
        if (!dosya.isFile || dosya.length() != m.manifest.anaDosya.bytes) {
            throw ModelHatasi("Model dosyası değişmiş ya da eksik. Özeti doğrula ya da modeli yeniden ekle.")
        }
        DilModeli.baslat(app)
        // Ağır kaynak tek: önce bellekteki model boşaltılır, sonra boş bellek taze ölçülür (iyimser plan olmasın).
        DilModeli.bosalt()
        ModelDenemesi.disaridanDegisti()
        val plan = BellekPlanlayici.planla(yapi, planCihazi(CihazOlcumu.olc(app)).copy(serbestKalacak = 0), profil, kapanmalar[m.manifest.modelId])
        if (plan is Plan.Sigmaz) throw Sigmadi(plan)
        plan as Plan.Sigar
        var baglam = plan.baglam
        val esb = plan.isParcacigi
        var not = plan.not
        val k = kayit(app)
        try {
            k.yuklemeIsaretiYaz(m.manifest.modelId, baglam)
            calisan = Is.Yukleniyor(m.manifest.name, baglam, esb)
            val yuklemeMs = try {
                DilModeli.yukle(dosya, baglam, esb).second
            } catch (e: ModelHatasi) {
                // Bellek hatasında kaynakları bırak, bir kez daha düşük profille dene; sonsuz deneme yok.
                val alt = plan.dusukBaglam
                if (!e.bellekHatasi || alt == null) throw e
                runCatching { DilModeli.bosalt() }
                baglam = alt
                not = listOfNotNull(not, "İlk deneme belleğe sığmadı; bağlam $alt ile yüklendi").joinToString(" · ")
                k.yuklemeIsaretiYaz(m.manifest.modelId, baglam)
                calisan = Is.Yukleniyor(m.manifest.name, baglam, esb)
                DilModeli.yukle(dosya, baglam, esb).second
            }
            if (DilModeli.yukluModel?.sablonVar == false) throw ModelHatasi("Modelin sohbet şablonu okunamadı.")
            calisan = Is.Uretiyor(m.manifest.name)
            DilModeli.iptaliSifirla()
            if (iptalIstendi) DilModeli.iptal()
            val u = DilModeli.cevapla(TEST_SISTEM, TEST_SORU, TEST_EN_COK)
            if (u.iptal) throw ModelHatasi("Test durduruldu.")
            if (u.uretilenBelirtec == 0) throw ModelHatasi("Model cevap üretmedi.")
            val sonra = CihazOlcumu.olc(app)
            return TestSonucu(baglam, esb, yuklemeMs, u, sonra.rss, not)
        } finally {
            runCatching { DilModeli.bosalt() }
            runCatching { k.yuklemeIsaretiniSil() }
        }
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
    fun geriDon(context: Context) {
        val app = context.applicationContext
        if (!basla(Is.Kaydediliyor("Önceki model"))) return
        guvenli(app) {
            val k = kayit(app)
            val sonuc = if (k.geriDon(ROL)) {
                Mesaj("Önceki modele dönüldü: ${k.bul(k.rol(ROL).etkin)?.manifest?.name ?: ""}", false)
            } else {
                Mesaj("Dönülecek önceki model yok.", true)
            }
            bitir(app, sonuc)
        }
    }

    /**
     * Sil: önce kullanım durdurulur (bellekteyse boşaltılır), sonra kayıt silinir. Etkin model silinirse önceki model
     * etkin olur. Bu modelden türetilmiş dizin yoktur (dil modeli dizin üretmez). Telefondaki asıl dosyaya dokunulmaz.
     */
    fun sil(context: Context, modelId: String) {
        val app = context.applicationContext
        val m = modeller.firstOrNull { it.manifest.modelId == modelId }
        if (!basla(Is.Siliniyor(m?.manifest?.name ?: modelId))) return
        guvenli(app) {
            val sonuc = try {
                val k = kayit(app)
                val klasor = File(k.kok, modelId)
                if (DilModeli.yukluDosya?.parentFile == klasor) DilModeli.bosalt()
                k.sil(modelId)
                testler = testler - modelId
                Mesaj("Silindi: ${m?.manifest?.name ?: modelId}", false)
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
                k.sil(klasor.name)
                Mesaj("Okunamayan kayıt silindi.", false)
            }.getOrElse { Mesaj("Silinemedi: ${it.javaClass.simpleName}", true) }
            bitir(app, sonuc)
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
