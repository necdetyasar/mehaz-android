package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Durum
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.llm.DilModeli
import tr.mehaz.app.llm.ModelHatasi
import tr.mehaz.app.model.ModelDenemesi
import tr.mehaz.app.model.merkez.ModelMerkezi
import java.util.concurrent.Executors

/**
 * Mim sohbeti (Görev 6.5a): yerel dil modeliyle gerçek sohbet. Cevap parça parça yazılır, Durdur ile kesilir;
 * önceki turlar modele verilir (bağlama sığmayan en eski turlar atılır). Sohbetler `library.db`'de durur
 * ([SohbetGecmisi], şema v7), yedeğe girer. Bu parçada yalnız Sohbet kipi çalışır: cevap kütüphaneye dayanmaz,
 * "Kütüphane kaynağı değil" etiketini taşır. Modelin yazdığı metin kaynak sayılmaz.
 *
 * Bütün veritabanı ve model işleri tek arka plan iş parçacığında sırayla yürür; durum Compose'a buradan yayılır.
 */
object MimSohbet {
    private const val ETIKET = "MehazMim"
    const val KAYNAK_DEGIL = "Kütüphane kaynağı değil"
    /** Bir cevapta en çok belirteç (telefonda ~2 belirteç/sn: birkaç dakika). */
    const val EN_COK = 768
    /** Son cevaptan bu kadar sonra model bellekten çıkar (anlam dizinlemesi sürebilsin). */
    private const val BOSTA_BOSALT_MS = 3 * 60 * 1000L
    /** Modele gönderilen en çok geçmiş mesaj (uzun sohbette şablon işi büyümesin). */
    private const val EN_COK_TUR = 40

    /** Sohbet kipinin sistem metni. Model kütüphaneye bakmaz; kaynak uydurmaması istenir (yine de cevap kaynak sayılmaz). */
    const val SOHBET_SISTEMI =
        "Sen Me'haz uygulamasındaki Mim'sin. Kullanıcıyla Türkçe, kısa ve açık konuş. Bu Sohbet kipinde kütüphaneye " +
            "bakmıyorsun; yalnız genel bilginle konuşuyorsun. Ayet, hadis, kitap alıntısı, eser adı ya da sayfa numarası " +
            "uydurma; emin olmadığın yerde bunu açıkça söyle. Dinî bir hüküm sorulursa kaynaklı cevap için Tahkik kipini öner."

    sealed interface Is {
        /** Model belleğe alınıyor (ilk soruda ya da model değişince). */
        data class ModelHazirlaniyor(val ad: String, val baglam: Int?) : Is
        /** Soru ve önceki turlar modelde işleniyor (ilk kelime gelmeden önce). */
        data object Okuyor : Is
        data object Yaziyor : Is
    }

    /** Ekranda gösterilecek uyarı; [modelSayfasi] true ise "Modeller'e git" düğmesi çıkar. */
    data class Uyari(val metin: String, val modelSayfasi: Boolean = false)

    var acikSohbet: SohbetGecmisi.Sohbet? by mutableStateOf(null)
        private set
    var mesajlar: List<SohbetGecmisi.Mesaj> by mutableStateOf(emptyList())
        private set
    var gecmis: List<SohbetGecmisi.Sohbet> by mutableStateOf(emptyList())
        private set
    var arama: String by mutableStateOf("")
        private set
    var calisan: Is? by mutableStateOf(null)
        private set
    /** Yazılmakta olan cevap. */
    var canli: String by mutableStateOf("")
        private set
    var uyari: Uyari? by mutableStateOf(null)
        private set
    /** Bu sohbetteki son cevabın notu (ör. eski turlar bağlama sığmadı). */
    var not: String? by mutableStateOf(null)
        private set
    /** Etkin dil modelinin adı; null: model yok. İlk denetimden önce de null'dır ([modelDenetlendi]). */
    var modelAdi: String? by mutableStateOf(null)
        private set
    var modelDenetlendi: Boolean by mutableStateOf(false)
        private set

    val mesgul: Boolean get() = calisan != null

    /**
     * Ekrandaki sohbetin sayacı: "Yeni sohbet" ve başka sohbet açmak artırır. Arka plandaki cevap yalnız başladığı
     * oturum hâlâ ekrandaysa ekranı günceller (kayıt yine yapılır).
     */
    private var oturum by mutableStateOf(0)
    private var calisanOturum by mutableStateOf(-1)

    /** Geçmiş'ten sohbet açılınca artar: ekran o sohbeti sonundan gösterir. */
    var acilma by mutableStateOf(0)
        private set

    /** Cevabı yazılan sohbet (arka planda sürse de); ekrana yeniden bağlanmak ve silmeyi engellemek için. */
    var calisanSohbetId: String? by mutableStateOf(null)
        private set
    @Volatile private var calisanSohbet: SohbetGecmisi.Sohbet? = null
    @Volatile private var calisanMesajlari: List<SohbetGecmisi.Mesaj> = emptyList()

    /** Ekrandaki sohbet için cevap bekleniyor mu (bekleyen balon ve Durdur). */
    val bekleniyor: Boolean get() = calisan != null && calisanOturum == oturum

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = Handler(Looper.getMainLooper())
    @Volatile private var iptalIstendi = false
    private var bostaIsi: Runnable? = null

    private fun gecmisi(app: Context) = SohbetGecmisi(KutuphaneDeposu.vt(app))

    private fun is_(blok: () -> Unit) {
        isci.execute {
            try {
                blok()
            } catch (t: Throwable) {
                Log.e(ETIKET, "sohbet işi", t)
                uyari = Uyari("İşlem yapılamadı: ${t.javaClass.simpleName}")
            }
        }
    }

    /** Geçmiş listesini ve etkin modeli yeniler (ekran açılınca). */
    fun yenile(context: Context) {
        val app = context.applicationContext
        is_ {
            modelAdi = ModelMerkezi.etkinDilModeli(app)?.ad
            modelDenetlendi = true
            gecmis = gecmisi(app).liste(arama)
            // Açık sohbet başka yerden silindiyse (ör. geri yükleme) kapanır.
            acikSohbet?.let { a -> if (gecmisi(app).sohbet(a.id) == null && !mesgul) { acikSohbet = null; mesajlar = emptyList() } }
        }
    }

    fun ara(context: Context, metin: String) {
        arama = metin
        val app = context.applicationContext
        is_ { if (arama == metin) gecmis = gecmisi(app).liste(metin) }
    }

    fun ac(context: Context, id: String) {
        // Cevabı arka planda yazılan sohbete dönüş: bellekteki hâliyle hemen açılır, bekleyen cevap ve Durdur görünür.
        val cs = calisanSohbet
        if (mesgul && cs != null && cs.id == id) {
            uyari = null
            not = null
            oturum++
            acikSohbet = cs
            mesajlar = calisanMesajlari
            calisanOturum = oturum
            acilma++
            return
        }
        if (mesgul) return
        val app = context.applicationContext
        uyari = null
        not = null
        val o = ++oturum
        is_ {
            val g = gecmisi(app)
            val s = g.sohbet(id) ?: return@is_
            val m = g.mesajlar(id)
            if (oturum != o) return@is_
            acikSohbet = s
            mesajlar = m
            acilma++
        }
    }

    /** Boş sohbet (kayıt ilk soruyla açılır). */
    fun yeni() {
        // Yalnız ekrandaki cevap durur; sekmeden çıkınca arka planda süren cevap bitip kaydedilir (1.14.1).
        if (bekleniyor) durdur()
        oturum++
        acikSohbet = null
        mesajlar = emptyList()
        uyari = null
        not = null
    }

    /** Mim sekmesinden çıkıldı: ekrandaki sohbet kapanır (silinmez); yazılan cevap durmaz, bitince kaydedilir. */
    fun ekrandanCik() {
        oturum++
        acikSohbet = null
        mesajlar = emptyList()
        uyari = null
        not = null
    }

    fun uyariyiKapat() {
        uyari = null
    }

    fun yenidenAdlandir(context: Context, id: String, ad: String) {
        val app = context.applicationContext
        is_ {
            val g = gecmisi(app)
            if (!g.yenidenAdlandir(id, ad)) return@is_
            if (acikSohbet?.id == id) acikSohbet = g.sohbet(id)
            gecmis = g.liste(arama)
        }
    }

    fun sabitle(context: Context, id: String, sabit: Boolean) {
        val app = context.applicationContext
        is_ {
            val g = gecmisi(app)
            g.sabitle(id, sabit)
            if (acikSohbet?.id == id) acikSohbet = g.sohbet(id)
            gecmis = g.liste(arama)
        }
    }

    /** Cevabı yazılan sohbet silinmez (false); önce Durdur. */
    fun sil(context: Context, id: String): Boolean {
        if (mesgul && (acikSohbet?.id == id || calisanSohbetId == id)) return false
        val app = context.applicationContext
        is_ {
            val g = gecmisi(app)
            g.sil(id)
            if (acikSohbet?.id == id) {
                acikSohbet = null
                mesajlar = emptyList()
                not = null
            }
            gecmis = g.liste(arama)
        }
        return true
    }

    fun durdur() {
        if (!mesgul) return
        iptalIstendi = true
        DilModeli.iptal()
    }

    /**
     * Soruyu kaydeder ve cevabı yazdırır. Model yoksa soru kaydedilmez, uyarı çıkar. [kip] bu parçada yalnız "sohbet".
     * Soru kabul edilmezse false döner (yazma kutusu boşaltılmaz).
     */
    fun sor(context: Context, metin: String, kip: String = "sohbet"): Boolean {
        val soru = metin.trim()
        if (soru.isEmpty() || mesgul) return false
        if (ModelMerkezi.mesgul || ModelDenemesi.mesgul) {
            uyari = Uyari("Modeller sayfasında bir iş sürüyor; bitince yeniden sor.")
            return false
        }
        val app0 = context.applicationContext
        if (ModelMerkezi.etkinDilModeli(app0) == null) {
            modelAdi = null
            modelDenetlendi = true
            uyari = Uyari("Henüz dil modeli yok. Mim › Modeller'den bir dil modeli ekleyip etkinleştir.", modelSayfasi = true)
            return false
        }
        val app = context.applicationContext
        bostaIsi?.let { ana.removeCallbacks(it) }
        iptalIstendi = false
        uyari = null
        not = null
        canli = ""
        val o = oturum
        calisanOturum = o
        calisan = Is.Okuyor
        val baslangic = acikSohbet
        isci.execute {
            var isaret: ModelMerkezi.SohbetModeli? = null
            // Ekrandaki oturum bu işe bağlı mı (sekmeye dönüp "Göster"le yeniden bağlanabilir).
            fun ekranda() = oturum == calisanOturum
            try {
                val etkin = ModelMerkezi.etkinDilModeli(app)
                modelAdi = etkin?.ad
                modelDenetlendi = true
                if (etkin == null) {
                    uyari = Uyari("Henüz dil modeli yok. Mim › Modeller'den bir dil modeli ekleyip etkinleştir.", modelSayfasi = true)
                    return@execute
                }
                val g = gecmisi(app)
                val s = baslangic?.takeIf { g.sohbet(it.id) != null } ?: g.yeni(kip, soru)
                g.ekle(s.id, Rol.BEN, kip, soru)
                val kayitli = g.mesajlar(s.id)
                calisanSohbet = s
                calisanMesajlari = kayitli
                calisanSohbetId = s.id
                if (ekranda()) {
                    acikSohbet = s
                    mesajlar = kayitli
                }
                gecmis = g.liste(arama)

                if (DilModeli.yukluDosya?.absolutePath != etkin.dosya.absolutePath) calisan = Is.ModelHazirlaniyor(etkin.ad, null)
                val sm = ModelMerkezi.sohbetIcinYukle(app) { ad, b -> calisan = Is.ModelHazirlaniyor(ad, b) }
                    ?: run {
                        uyari = Uyari("Henüz dil modeli yok. Mim › Modeller'den bir dil modeli ekleyip etkinleştir.", modelSayfasi = true)
                        return@execute
                    }
                isaret = sm
                calisan = Is.Okuyor
                // Modele en çok son [EN_COK_TUR] mesaj gider; sığmayan eskileri motor ayrıca atar.
                val turlar = kayitli.takeLast(EN_COK_TUR).mapNotNull { m ->
                    when {
                        m.rol == Rol.BEN -> DilModeli.Tur(true, m.metin)
                        m.durum == Durum.HATA || m.metin.isBlank() -> null
                        else -> DilModeli.Tur(false, m.metin)
                    }
                }
                ModelMerkezi.sohbetIsareti(app, sm.modelId, sm.baglam, acik = true)
                DilModeli.iptaliSifirla()
                if (iptalIstendi) DilModeli.iptal()
                val u = DilModeli.sohbet(SOHBET_SISTEMI, turlar, EN_COK) { p ->
                    if (calisan != Is.Yaziyor) calisan = Is.Yaziyor
                    canli += p
                }
                val cevap = u.metin.trim()
                if (cevap.isNotEmpty()) {
                    g.ekle(
                        s.id, Rol.MODEL, kip, cevap,
                        durum = if (u.iptal) Durum.DURDURULDU else Durum.BITTI,
                        etiket = KAYNAK_DEGIL,
                        model = sm.ad,
                    )
                    if (ekranda()) mesajlar = g.mesajlar(s.id)
                    gecmis = g.liste(arama)
                } else if (!u.iptal && ekranda()) {
                    uyari = Uyari("Model cevap üretmedi. Yeniden sormayı dene.")
                }
                if (ekranda()) not = listOfNotNull(
                    u.atilanMesaj.takeIf { it > 0 }?.let { "Sohbet uzadı: ilk $it mesaj modele verilemedi (bağlam dolu). Yeni sohbet açmak daha iyi sonuç verir." },
                    "Cevap uzunluk sınırına geldi; devamı için “devam et” yazabilirsin.".takeIf { u.sinirdaKesildi },
                ).joinToString("\n").ifEmpty { null }
            } catch (e: ModelHatasi) {
                if (ekranda()) uyari = Uyari(e.message ?: "Model çalışmadı.", modelSayfasi = true)
            } catch (e: OutOfMemoryError) {
                runCatching { DilModeli.bosalt() }
                if (ekranda()) uyari = Uyari("Bellek yetmedi; model bellekten çıkarıldı.", modelSayfasi = true)
            } catch (t: Throwable) {
                Log.e(ETIKET, "sor", t)
                runCatching { DilModeli.bosalt() }
                if (ekranda()) uyari = Uyari("Cevap yazılamadı: ${t.javaClass.simpleName}")
            } finally {
                isaret?.let { ModelMerkezi.sohbetIsareti(app, it.modelId, it.baglam, acik = false) }
                canli = ""
                calisan = null
                calisanSohbetId = null
                calisanSohbet = null
                calisanMesajlari = emptyList()
                iptalIstendi = false
                bostaBosaltmayiKur(isaret)
            }
        }
        return true
    }

    /** Model Merkezi ya da Model denemesi motoru kullanacak: bekleyen "boşta bırak" iptal edilir. */
    fun bostaBirakmayiIptal() {
        ana.post { bostaIsi?.let { ana.removeCallbacks(it) }; bostaIsi = null }
    }

    /** Bir süre soru gelmezse model bellekten çıkar (başka iş onu kullanmıyorsa). */
    private fun bostaBosaltmayiKur(m: ModelMerkezi.SohbetModeli?) {
        if (m == null) return
        val r = Runnable {
            isci.execute {
                if (!mesgul && !ModelMerkezi.mesgul && !ModelDenemesi.mesgul) {
                    // Denetim ve boşaltma motorun kilidi içinde: arada başka iş yüklediyse dokunulmaz.
                    runCatching { DilModeli.bosaltEger(m.dosya) }
                }
            }
        }
        ana.post {
            bostaIsi?.let { ana.removeCallbacks(it) }
            bostaIsi = r
            ana.postDelayed(r, BOSTA_BOSALT_MS)
        }
    }
}
