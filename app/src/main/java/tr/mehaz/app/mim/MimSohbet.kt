package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.AraState
import tr.mehaz.app.Asistan
import tr.mehaz.app.MimKip
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Durum
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.llm.DilModeli
import tr.mehaz.app.llm.ModelHatasi
import tr.mehaz.app.model.ModelDenemesi
import tr.mehaz.app.model.merkez.ModelKaydi
import tr.mehaz.app.model.merkez.ModelMerkezi
import java.util.concurrent.Executors
import kotlin.random.Random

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
    /** TranslateGemma tek grup çevirisinde en çok belirteç (1.24.1). */
    private const val TG_GRUP_BELIRTEC = 64
    const val KAYNAK_DEGIL = "Kütüphane kaynağı değil"
    /** Bir cevapta en çok belirteç (telefonda ~2 belirteç/sn: birkaç dakika). */
    const val EN_COK = 768
    /** Sor cevabının en çok belirteci (K62: telefonda ~5 belirteç/sn yazılır; kısa cevap istenir). */
    const val EN_COK_SOR = 400

    /** "Süre: 12 sn (arama 1 sn, yazma 11 sn)"; tek aşamada ayraç yazılmaz (1.23.1: "Süre: 1 sn (arama 1 sn)" çift görünüyordu). */
    private fun sureNotu(tToplam: Long, sureler: List<String>): String =
        "Süre: ${saniye(tToplam)}" + (if (sureler.size < 2) "" else " (${sureler.joinToString(", ")})")

    private fun saniye(t0: Long): String = "${(System.nanoTime() - t0 + 500_000_000L) / 1_000_000_000L} sn"

    /** Sor: sıralanan kaynaklar, model yazarken ekranda (K62); iş bitince boşalır. */
    var canliKaynaklar: List<Tahkik.Kaynak> by mutableStateOf(emptyList())
        private set
    /** "Modeli bellekte tut" seçenekleri (dakika). Son cevaptan bu kadar sonra model bellekten çıkar (1.14.3). */
    val BELLEKTE_TUT_SECENEKLERI = listOf(3, 10, 30)
    private const val PREFS = "mim_sohbet"
    private const val BELLEKTE_TUT = "bellekte_tut_dk"
    private const val VARSAYILAN_BELLEKTE_TUT = 10
    private const val SON_SOHBET = "son_sohbet"
    private const val ACILIS_KIPI = "acilis_kipi"
    /** Modele gönderilen en çok geçmiş mesaj (uzun sohbette şablon işi büyümesin). */
    private const val EN_COK_TUR = 40

    /** Sohbet kipinin sistem metni (1.15.0: her asistanın kendi metni [Asistan.sistemMetni]'ndedir). */
    val SOHBET_SISTEMI: String get() = Asistan.MIM.sistemMetni

    sealed interface Is {
        /** Model belleğe alınıyor (ilk soruda ya da model değişince). */
        data class ModelHazirlaniyor(val ad: String, val baglam: Int?) : Is
        /** Soru ve önceki turlar modelde işleniyor (ilk kelime gelmeden önce). */
        data object Okuyor : Is
        /** Sor: kütüphanede kanıt aranıyor (Görev 6.5c). */
        data object KaynakAraniyor : Is
        data object Yaziyor : Is
    }

    /** Ekranda gösterilecek uyarı; [modelSayfasi] true ise "Modeller'e git" düğmesi çıkar. */
    /** [modelSayfasi]: uyarıda "Modeller ›" düğmesi; [yuva] hangi asistanın model sayfası (1.15.0). */
    data class Uyari(val metin: String, val modelSayfasi: Boolean = false, val yuva: String = ModelMerkezi.ROL)

    private fun modelYokUyarisi(a: Asistan) =
        Uyari("Henüz ${a.ad} için dil modeli yok. ${a.modelYeri}'nden bir dil modeli ekleyip etkinleştir.", modelSayfasi = true, yuva = a.modelYuvasi)

    var acikSohbet: SohbetGecmisi.Sohbet? by mutableStateOf(null)
        private set
    var mesajlar: List<SohbetGecmisi.Mesaj> by mutableStateOf(emptyList())
        private set
    var gecmis: List<SohbetGecmisi.Sohbet> by mutableStateOf(emptyList())
        private set
    var arama: String by mutableStateOf("")
        private set
    private var calisanDurumu: Is? by mutableStateOf(null)
    var calisan: Is?
        get() = calisanDurumu
        private set(v) {
            // Aşama değişince saniye sayacı sıfırlanır (ekranda "Kütüphanede aranıyor… 3 sn"; 1.22.0).
            if (v != calisanDurumu) asamaBaslangici = android.os.SystemClock.elapsedRealtime()
            calisanDurumu = v
        }
    /** Aşamanın başladığı an (SystemClock.elapsedRealtime). */
    var asamaBaslangici: Long by mutableStateOf(0L)
        private set
    /** Yazılmakta olan cevap. */
    var canli: String by mutableStateOf("")
    /** Akan cevabın etiketi: sabit cevapta "Mim hakkında", modelde null ("Kütüphane kaynağı değil"). */
    var canliEtiket: String? by mutableStateOf(null)
        private set
    /** Yazılmakta olan cevabın kipi (bekleyen cevabın başlığı; sohbetin ilk kipi değil — 6.6a). */
    var calisanKip: String? by mutableStateOf(null)
        private set
    var uyari: Uyari? by mutableStateOf(null)
        private set
    /** Bu sohbetteki son cevabın notu (ör. eski turlar bağlama sığmadı). */
    var not: String? by mutableStateOf(null)
        private set
    /** Yuva → etkin dil modelinin adı; yoksa null. İlk denetimden önce de null'dır ([modelDenetlendi]). */
    private var modelAdlari: Map<String, String?> by mutableStateOf(emptyMap())
    /** Mim ve Vird'in etkin dil modeli. */
    val modelAdi: String? get() = modelAdlari[ModelMerkezi.ROL]
    fun modelAdi(yuva: String): String? = modelAdlari[yuva]
    private fun modelAdiYaz(yuva: String, ad: String?) { modelAdlari = modelAdlari + (yuva to ad) }
    var modelDenetlendi: Boolean by mutableStateOf(false)
        private set

    val mesgul: Boolean get() = calisan != null
    /** Dil modeli motoru kullanımda mı: sohbet cevabı ya da Arapça kart aracı (denetim 1.21.0; Model Merkezi, deneme, geri yükleme bunu bekler). */
    val motorMesgul: Boolean get() = calisan != null || aracAnahtari != null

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
    private val lugatIsci = Executors.newSingleThreadExecutor()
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
        ayarlariOku(app)
        is_ {
            modelAdlari = Asistan.entries.map { it.modelYuvasi }.distinct().associateWith { ModelMerkezi.etkinDilModeli(app, it)?.ad }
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

    /** Boş sohbet (kayıt ilk soruyla açılır). Boş ekranla çıkılırsa dönüşte eski sohbet açılmaz. */
    fun yeni() {
        // Yalnız ekrandaki cevap durur; sekmeden çıkınca arka planda süren cevap bitip kaydedilir (1.14.1).
        if (bekleniyor) durdur()
        oturum++
        acikSohbet = null
        mesajlar = emptyList()
        uyari = null
        not = null
    }

    /**
     * Sekmeye dönünce yeniden açılacak sohbet (1.22.0, kullanıcı: "sohbet siliniyor" sanılıyordu). Yazılan cevap
     * varsa o, yoksa en son ekranda olan sohbet. Uygulama kapanıp açılsa da hatırlansın diye ayarlara da yazılır.
     */
    fun donulecekSohbet(context: Context): String? {
        // Cevap yazılırken: o sohbet. Kaydı henüz açılmadıysa (yeni sohbetin ilk sorusu) eskisi açılmaz; kayıt
        // açılınca üstte "Arka planda yazıyor · Göster" çıkar.
        if (mesgul) return calisanSohbetId
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SON_SOHBET, null)
    }

    private fun sonSohbetiYaz(context: Context, id: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .apply { if (id == null) remove(SON_SOHBET) else putString(SON_SOHBET, id) }.apply()
    }

    /** Mim sekmesinden çıkıldı: ekrandaki sohbet kapanır (silinmez); yazılan cevap durmaz, bitince kaydedilir. */
    fun ekrandanCik(context: Context) {
        sonSohbetiYaz(context.applicationContext, acikSohbet?.id ?: calisanSohbetId)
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

    /** Ne yazdırılacak: yeni soru (Düzenle'de [kesSira] ve sonrası silinir), son cevabı yeniden yaz, yarım cevaba devam. */
    private sealed interface Istek {
        data class Soru(val metin: String, val kesSira: Int?) : Istek
        data class YenidenYaz(val mesaj: SohbetGecmisi.Mesaj) : Istek
        data class DevamEt(val mesaj: SohbetGecmisi.Mesaj) : Istek
    }

    /** "Devam et" sürerken devam ettirilen cevap (ekranda metninin sonuna [canli] eklenir). */
    var devamEdilenId: String? by mutableStateOf(null)
        private set
    /** "Yeniden yaz" sürerken eski cevap (yenisi gelene dek ekranda gizlenir; iş boş biterse geri görünür). */
    var yenidenYazilanId: String? by mutableStateOf(null)
        private set

    /**
     * Soruyu kaydeder ve cevabı yazdırır. Model yoksa soru kaydedilmez, uyarı çıkar. [kip] bu parçada yalnız "sohbet".
     * Kimlik, amaç, gizlilik ve selam soruları modele gitmez: kod sabit cevap verir ([SabitCevap], 1.14.2).
     * [kesSira]: "Düzenle" ile gönderildiyse açık sohbette bu sıradaki mesaj ve sonrası önce silinir.
     * Soru kabul edilmezse false döner (yazma kutusu boşaltılmaz).
     */
    fun sor(context: Context, metin: String, kip: String = "sohbet", kesSira: Int? = null): Boolean {
        val soru = metin.trim()
        if (soru.isEmpty() || mesgul) return false
        // Sabit cevap yalnız Sohbet kipinde (Mim'in kimliğiyle).
        val asistan = Asistan.kayittan(kip)
        val kimlik = asistan.kimlik.takeIf { kip == MimKip.SOHBET.kayitAdi || kip == "ayn" }
        val sabit = kimlik?.let { SabitCevap.bul(soru, modelAdi(asistan.modelYuvasi), it) }
        if (sabit != null && kimlik != null) return sabitCevapla(context, soru, kip, sabit, kesSira, kimlik.etiket)
        return baslat(context, kip, Istek.Soru(soru, kesSira))
    }

    /**
     * Son cevabı yeniden yazdırır (başka tohumla). Yeni cevap tamamlanınca eskisinin yerini alır; durdurulursa ya da
     * boş gelirse eskisi kalır. [m] cevapsız kalmış son soruysa (rol BEN) o soru yeniden cevaplanır, hiçbir şey silinmez.
     */
    fun yenidenYaz(context: Context, m: SohbetGecmisi.Mesaj): Boolean =
        !mesgul && baslat(context, m.kip, Istek.YenidenYaz(m))

    /** Durdurulan ya da sınırda kesilen son cevaba kaldığı yerden devam eder; devamı aynı mesaja eklenir. */
    fun devamEt(context: Context, m: SohbetGecmisi.Mesaj): Boolean =
        m.rol == Rol.MODEL && !mesgul && baslat(context, m.kip, Istek.DevamEt(m))

    private fun sabitCevapla(context: Context, soru: String, kip: String, cevap: String, kesSira: Int?, etiket: String): Boolean {
        val app = context.applicationContext
        uyari = null
        not = null
        val baslangic = acikSohbet
        val o = oturum
        // Kayıt bitene kadar başka soru gönderilmesin (denetim 1.14.2: sabit cevap ile yeni soru yarışı).
        iptalIstendi = false
        canli = ""
        canliEtiket = etiket
        calisanOturum = o
        calisan = Is.Okuyor
        is_ {
          try {
            val g = gecmisi(app)
            // Başka asistanın sohbetine eklenmez: asistanlar birbirinin geçmişini görmez (denetim 1.15.0).
            val s = baslangic?.takeIf { g.sohbet(it.id) != null && Asistan.kayittan(it.kip) == Asistan.kayittan(kip) } ?: g.yeni(kip, soru)
            if (kesSira != null && s.id == baslangic?.id) g.kes(s.id, kesSira)
            g.ekle(s.id, Rol.BEN, kip, soru)
            val kayitli = g.mesajlar(s.id)
            calisanSohbet = s
            calisanMesajlari = kayitli
            calisanSohbetId = s.id
            if (oturum == calisanOturum) {
                acikSohbet = g.sohbet(s.id)
                mesajlar = kayitli
            }
            gecmis = g.liste(arama)
            // 1.14.3 (kullanıcı): sabit metin bir anda değil, yazılır gibi akar (~1,5–2 sn). Metin yine koddan gelir.
            calisan = Is.Yaziyor
            val parcalar = Regex("\\S+\\s*").findAll(cevap).map { it.value }.toList()
            val bekle = (1800L / parcalar.size.coerceAtLeast(1)).coerceIn(12L, 40L)
            for (p in parcalar) {
                if (iptalIstendi) break
                canli += p
                Thread.sleep(bekle)
            }
            // Durdurulsa da cevabın tamamı kaydedilir (sabit cevap yarım kalmaz).
            g.ekle(s.id, Rol.MODEL, kip, cevap, etiket = etiket)
            if (oturum == calisanOturum) {
                acikSohbet = g.sohbet(s.id)
                mesajlar = g.mesajlar(s.id)
            }
            gecmis = g.liste(arama)
          } finally {
            canli = ""
            canliEtiket = null
            calisan = null
            calisanSohbetId = null
            calisanSohbet = null
            calisanMesajlari = emptyList()
            iptalIstendi = false
          }
        }
        return true
    }

    private fun turlar(l: List<SohbetGecmisi.Mesaj>): List<DilModeli.Tur> = l.takeLast(EN_COK_TUR).mapNotNull { m ->
        when {
            m.rol == Rol.BEN -> DilModeli.Tur(true, m.metin)
            m.durum == Durum.HATA || m.metin.isBlank() -> null
            else -> DilModeli.Tur(false, m.metin)
        }
    }

    private fun baslat(context: Context, kip: String, istek: Istek): Boolean {
        if (mesgul) return false
        if (aracAnahtari != null) {
            uyari = Uyari("Mana yazılıyor; bitince ya da durdurunca yeniden sor.")
            return false
        }
        if (ModelMerkezi.mesgul || ModelDenemesi.mesgul) {
            uyari = Uyari("Modeller sayfasında bir iş sürüyor; bitince yeniden sor.")
            return false
        }
        val app = context.applicationContext
        // Model yuvası: Mim ve Vird ortak.
        val asistan = Asistan.kayittan(kip)
        val yuva = asistan.modelYuvasi
        // Sor (K59; eski Tahkik ve Mütalaa) kütüphaneden kanıtla cevaplar. Kapsam şimdi (ana iş parçacığında) çözülür.
        val kaynakli = MimKip.kayittan(kip) == MimKip.SOR
        val raf = Kitaplar.liste as? KitapListesi.Hazir
        var kitapKapsami: Collection<String>? = null
        if (kaynakli) {
            if (raf == null) {
                // Künyeler (eser, müellif) kitap listesinden gelir; liste okunmadan kaynak kaydedilmez (denetim 6.5c).
                uyari = Uyari("Kitaplar okunuyor; biraz sonra yeniden sor.")
                return false
            }
            // K59: Bul ile aynı Kapsam ve Süzgeç (Araştır › + › Kapsam ve süzgeç).
            kitapKapsami = AraState.SUREC.sorKapsami(raf.kitaplar)
            if (kitapKapsami != null && kitapKapsami.isEmpty()) {
                uyari = Uyari("Seçili kapsamda kitap yok. + › Kapsam ve süzgeç'ten değiştir.")
                return false
            }
        }
        val eserler: Map<String, Pair<String, String?>> = raf?.let { r -> (r.kitaplar + r.arsiv).associate { it.id to (it.baslik to it.muellif) } }.orEmpty()
        // K66: Sor yalnız kaynak gösterir; model hiç yazmaz (Katı mod ayarı kalktı).
        val kati = kaynakli
        // Kaynaklı kipte dil modeli yoksa da kütüphane pasajları gösterilir (model hiç yazmaz).
        if (!kaynakli && ModelMerkezi.etkinDilModeli(app, yuva) == null) {
            modelAdiYaz(yuva, null)
            modelDenetlendi = true
            uyari = modelYokUyarisi(asistan)
            return false
        }
        bostaIsi?.let { ana.removeCallbacks(it) }
        iptalIstendi = false
        uyari = null
        not = null
        canli = ""
        val o = oturum
        calisanOturum = o
        calisan = Is.Okuyor
        when (istek) {
            is Istek.DevamEt -> devamEdilenId = istek.mesaj.id
            is Istek.YenidenYaz -> yenidenYazilanId = istek.mesaj.id
            is Istek.Soru -> Unit
        }
        val baslangic = acikSohbet
        calisanKip = kip
        MimHizmeti.baslat(app)
        isci.execute {
            var isaret: ModelMerkezi.SohbetModeli? = null
            // Ekrandaki oturum bu işe bağlı mı (sekmeye dönüp "Göster"le yeniden bağlanabilir).
            fun ekranda() = oturum == calisanOturum
            try {
                val etkin = ModelMerkezi.etkinDilModeli(app, yuva)
                modelAdiYaz(yuva, etkin?.ad)
                modelDenetlendi = true
                if (etkin == null && !kaynakli) {
                    uyari = modelYokUyarisi(asistan)
                    return@execute
                }
                val g = gecmisi(app)
                // Modele gidecek geçmiş, cevabın verilen başı (Devam et) ve örnekleyici tohumu.
                val s: SohbetGecmisi.Sohbet
                val gidecek: List<SohbetGecmisi.Mesaj>
                var onek = ""
                var tohum = -1
                when (istek) {
                    is Istek.Soru -> {
                        // Başka asistanın sohbetindeyken soru yeni sohbet açar (geçmiş karışmaz; denetim 1.15.0).
                        s = baslangic?.takeIf { g.sohbet(it.id) != null && Asistan.kayittan(it.kip) == asistan } ?: g.yeni(kip, istek.metin)
                        if (istek.kesSira != null && s.id == baslangic?.id) g.kes(s.id, istek.kesSira)
                        g.ekle(s.id, Rol.BEN, kip, istek.metin)
                        gidecek = g.mesajlar(s.id)
                    }
                    is Istek.YenidenYaz -> {
                        s = g.sohbet(istek.mesaj.sohbetId) ?: return@execute
                        gidecek = g.mesajlar(s.id).filter {
                            if (istek.mesaj.rol == Rol.BEN) it.sira <= istek.mesaj.sira else it.sira < istek.mesaj.sira
                        }
                        tohum = Random.nextInt(0, Int.MAX_VALUE)
                    }
                    is Istek.DevamEt -> {
                        s = g.sohbet(istek.mesaj.sohbetId) ?: return@execute
                        val hepsi = g.mesajlar(s.id)
                        val m = hepsi.lastOrNull()?.takeIf { it.id == istek.mesaj.id }
                        if (m == null) {
                            if (ekranda()) uyari = Uyari("Yalnız son cevaba devam edilebilir.")
                            return@execute
                        }
                        gidecek = hepsi.dropLast(1)
                        onek = m.metin
                    }
                }
                if (gidecek.lastOrNull()?.rol != Rol.BEN) {
                    if (ekranda()) uyari = Uyari("Cevaplanacak soru bulunamadı.")
                    return@execute
                }
                val kayitli = g.mesajlar(s.id)
                calisanSohbet = s
                calisanMesajlari = kayitli
                calisanSohbetId = s.id
                if (ekranda()) {
                    acikSohbet = g.sohbet(s.id) ?: s
                    mesajlar = kayitli
                }
                gecmis = g.liste(arama)

                // Görev 6.5c: kanıt (yeniden yazma ve devamda kayıtlı kaynaklar kullanılır; sayılar değişmesin).
                var kaynaklar: List<Tahkik.Kaynak> = emptyList()
                var tur = IstekTuru.SORU
                var eksikDizin = 0
                // 6.6: ekranda söylenecek notlar (terim modelden alınamadı, eleme yapılamadı, kısmî dizin) ve aranan terimler.
                val notlar = ArrayList<String>()
                var aranan: String? = null
                // K62: aşama süreleri (telefonda ölçüm, 6.6d) ve toplam süre.
                val sureler = ArrayList<String>()
                val tToplam = System.nanoTime()
                // Model etkin görünüp yüklenemediyse (denetim 6.6): pasajlar modelsiz gösterilir.
                var modelYuklenemedi = false
                if (kaynakli) {
                    // K66: modelin eski sürümde yazdığı Sor cevabı silinmez (kullanıcı verisi); yeniden sormak gerekir.
                    val eskiModel = (istek as? Istek.YenidenYaz)?.mesaj?.takeIf { it.rol == Rol.MODEL && it.model.isNotEmpty() }
                    if (eskiModel != null || istek is Istek.DevamEt) {
                        if (ekranda()) uyari = Uyari("Bu cevap yeniden yazılamaz; soruyu yeniden sor.")
                        return@execute
                    }
                    val kayitliKaynak = when (istek) {
                        is Istek.DevamEt -> Tahkik.oku(istek.mesaj.kaynaklar)
                        is Istek.YenidenYaz -> if (istek.mesaj.rol == Rol.MODEL) Tahkik.oku(istek.mesaj.kaynaklar) else emptyList()
                        is Istek.Soru -> emptyList()
                    }
                    aranan = when (istek) {
                        is Istek.DevamEt -> Tahkik.aranan(istek.mesaj.kaynaklar)
                        is Istek.YenidenYaz -> Tahkik.aranan(istek.mesaj.kaynaklar)
                        is Istek.Soru -> null
                    }
                    // Yeniden yaz: önceki cevapta hiçbir pasaj kullanılmadıysa (hepsi elendi) baştan aranır (denetim 6.6).
                    // K66: Sor'da Yeniden yaz baştan arar (dizinler o arada tamamlanmış olabilir; istek türü korunur).
                    val yeniden = if (istek is Istek.DevamEt) kayitliKaynak else emptyList()
                    kaynaklar = if (istek is Istek.DevamEt) kayitliKaynak else yeniden.ifEmpty {
                        // K63: anlam araması (soru vektörü, iki dil) + Türkçe kelime araması → kod sıralar. Model arama
                        // yapmaz; yalnız en sonda özet yazar. Kartlar model yüklenmeden önce ekranda. Durdur her aşamada.
                        val soru = gidecek.last().metin
                        canliEtiket = Tahkik.aramaEtiketi(kip)
                        DilModeli.iptaliSifirla()
                        if (iptalIstendi) DilModeli.iptal()
                        val tArama = System.nanoTime()
                        calisan = Is.KaynakAraniyor
                        // 6.9 (K66): istek türü yazılıştan anlaşılır (model yok); tahric tam ifadeyle, ötekiler aynı aramayla.
                        val istekTuru = IstekTuru.coz(soru)
                        tur = istekTuru.tur
                        val eserBilgisi = { id: String -> eserler[id] ?: ("Bilinmeyen eser" to null) }
                        val b = if (tur == IstekTuru.TAHRIC) {
                            KaynakBulucu.tahric(app, istekTuru.sorgu, kitapKapsami, eserBilgisi, { iptalIstendi })
                        } else {
                            // 1.24.1 (K67): yöntem ayardan (yeni sıralama, sözlük); varsayılan 1.24.0.
                            KaynakBulucu.bul(app, istekTuru.sorgu, kitapKapsami, eserBilgisi, { iptalIstendi }, yontem = AramaAyari.yontem(app))
                        }
                        if (b.zamanAsimi) {
                            if (ekranda()) uyari = Uyari("Kütüphane araması çok uzun sürdü. Kapsamı daraltıp yeniden dene.")
                            return@execute
                        }
                        if (iptalIstendi) return@execute
                        eksikDizin = b.eksik
                        aranan = b.aranan.joinToString(" ").ifEmpty { null }?.let { if (b.anlamVar) "$it · anlam araması" else it }
                            ?.let { a -> if (b.arapcaTerimler.isEmpty()) a else "$a · Arapça (sözlük): ${b.arapcaTerimler.joinToString("، ")}" }
                        val sirali = KaynakBulucu.sirala(b, tur, istekTuru.sorgu)
                        notlar += Tahkik.istekNotu(tur, istekTuru.sorgu, sirali, tr.mehaz.app.core.database.arama.NakilArama.ESER_BASINA, b.taranan)
                        if (tur != IstekTuru.TAHRIC) {
                            notlar += Tahkik.adayNotu(
                                b.kaynaklar, b.anlamVar, b.arapcaKitap, b.enYakinArapca,
                                if (b.yeni) KaynakBulucu.ARAPCA_SIRA_TABAN else KaynakBulucu.ARAPCA_TABAN,
                                sozlukVar = b.arapcaTerimler.isNotEmpty(),
                            )
                            // 1.25.0 (denetim): anlam eşikleri EmbeddingGemma'ya göre; Qwen3-Embedding'de söylenir.
                            if (b.anlamVar && tr.mehaz.app.anlam.AnlamMotoru.etkin(app)?.manifest?.architecture.let(tr.mehaz.app.model.merkez.AnlamDosyalari::qwenMi)) {
                                notlar += "Anlam modeli Qwen3-Embedding: eşikler EmbeddingGemma'ya göre ayarlı; isabeti Ayarlar › Arama ölçümüyle karşılaştır."
                            }
                        }
                        sureler += "arama ${saniye(tArama)}"
                        canliKaynaklar = sirali.filterNot { it.elendi }
                        sirali
                    }
                    if (iptalIstendi) return@execute
                    if (istek !is Istek.DevamEt) canliKaynaklar = kaynaklar.filterNot { it.elendi }
                    if (eksikDizin > 0) notlar += "$eksikDizin kitabın arama dizini henüz bitmedi; sonuç kısmî olabilir."
                    val gonderilen = kaynaklar.count { !it.elendi }
                    // Model kartlardan sonra yüklenir (kartlar beklemez). Yüklenemezse kartlar modelsiz kaydedilir (denetim 6.6).
                    if (gonderilen > 0 && !kati && etkin != null) {
                        val tModel = System.nanoTime()
                        val yukluydu = DilModeli.yukluDosya?.absolutePath == etkin.dosya.absolutePath
                        if (!yukluydu) calisan = Is.ModelHazirlaniyor(etkin.ad, null)
                        val on = try {
                            ModelMerkezi.sohbetIcinYukle(app, yuva) { ad, bg -> calisan = Is.ModelHazirlaniyor(ad, bg) }
                        } catch (e: ModelHatasi) {
                            Log.w(ETIKET, "Sor model yükleme", e)
                            notlar += "Dil modeli yüklenemedi (${e.message ?: "hata"}); cevap yazılmadı, bulunan pasajlar aşağıda."
                            null
                        }
                        if (on == null) modelYuklenemedi = true else if (!yukluydu) sureler += "model hazırlığı ${saniye(tModel)}"
                        if (iptalIstendi) return@execute
                    }
                    if (gonderilen == 0 || kati || etkin == null || modelYuklenemedi) {
                        // Model çalışmaz: kanıt yok, katı mod ya da dil modeli yok. Metin koddan, kaynaklar veritabanından.
                        if (istek is Istek.DevamEt) {
                            if (ekranda()) uyari = if (etkin == null) modelYokUyarisi(asistan) else Uyari("Bu cevaba devam edilemez.")
                        } else {
                            // K66: ek metin yok; yalnız kaynak bulunamadıysa ve kısa arama notları.
                            val metin = ((if (gonderilen == 0) listOf(Tahkik.KAYNAK_YOK +
                                (if (kaynaklar.isNotEmpty()) " Bulunan pasajlar soruyla ilgili görülmedi; aşağıda kapalı duruyor." else "") +
                                " Kapsamı genişletmeyi (+ › Kapsam ve süzgeç) ya da başka kelimelerle sormayı dene.") else emptyList()) +
                                notlar + sureNotu(tToplam, sureler)).filter { it.isNotBlank() }.joinToString("\n\n")
                            val yeniden = istek as? Istek.YenidenYaz
                            if (yeniden != null && yeniden.mesaj.rol == Rol.MODEL) g.kes(s.id, yeniden.mesaj.sira)
                            g.ekle(
                                s.id, Rol.MODEL, kip, metin,
                                etiket = if (gonderilen == 0) Tahkik.KAYNAK_YOK_ETIKETI else Tahkik.etiket(kip, gonderilen, tur),
                                kaynaklar = Tahkik.yaz(kaynaklar, aranan),
                            )
                        }
                        if (ekranda()) mesajlar = g.mesajlar(s.id)
                        gecmis = g.liste(arama)
                        return@execute
                    }
                    canliEtiket = Tahkik.modelEtiketi(kip, gonderilen)
                }
                val n = kaynaklar.count { !it.elendi }
                etkin ?: return@execute

                if (DilModeli.yukluDosya?.absolutePath != etkin.dosya.absolutePath) calisan = Is.ModelHazirlaniyor(etkin.ad, null)
                val sm = ModelMerkezi.sohbetIcinYukle(app, yuva) { ad, b -> calisan = Is.ModelHazirlaniyor(ad, b) }
                    ?: run {
                        uyari = modelYokUyarisi(asistan)
                        return@execute
                    }
                isaret = sm
                calisan = Is.Okuyor
                ModelMerkezi.sohbetIsareti(app, sm.modelId, sm.baglam, acik = true)
                DilModeli.iptaliSifirla()
                if (iptalIstendi) DilModeli.iptal()
                if (iptalIstendi) return@execute
                // Modele en çok son [EN_COK_TUR] mesaj gider; sığmayan eskileri motor ayrıca atar.
                // Kaynaklı kipte son soru numaralı kaynaklarla gider (geçmişteki eski sorular kaynaksız).
                // Önceki turlar gitmez: eski [n] numaraları ve Sohbet kipindeki model bilgisi karışmasın (denetim 6.5c).
                val giden = if (kaynakli) listOf(gidecek.last().let { it.copy(metin = Tahkik.istem(it.metin, kaynaklar, Tahkik.butce(sm.baglam, EN_COK_SOR))) }) else gidecek
                val sistem = if (kaynakli) Tahkik.sistem(kip) else asistan.sistemMetni
                val tYazma = System.nanoTime()
                val u = DilModeli.sohbet(sistem, turlar(giden), if (kaynakli) EN_COK_SOR else EN_COK, onek = onek, tohum = tohum) { p ->
                    if (calisan != Is.Yaziyor) calisan = Is.Yaziyor
                    canli += p
                }
                val durum = if (u.iptal || u.sinirdaKesildi) Durum.DURDURULDU else Durum.BITTI
                when (istek) {
                    is Istek.DevamEt -> {
                        // Devamı olduğu gibi eklenir (boşluk modelin yazdığı gibi kalır).
                        val ek = u.metin.trimEnd()
                        val tam = (onek + ek).trimEnd().let { if (kaynakli) Tahkik.atiflariDuzelt(it, n) else it }
                        if (ek.isNotEmpty() || !u.iptal) g.guncelle(istek.mesaj.id, tam, durum)
                    }
                    else -> {
                        val ham = u.metin.trim().let { if (kaynakli) Tahkik.atiflariDuzelt(it, n) else it }
                        // 1.23.1 (C): model "pasajlarda bilgi yok" dediyse kaynak sayısı yazılmaz, atıflar silinir.
                        val cevapYok = kaynakli && !u.iptal && Tahkik.cevapYok(ham)
                        val cevap = if (cevapYok) Tahkik.atiflariSil(ham) else ham
                        val yenidenYaz = istek as? Istek.YenidenYaz
                        if (yenidenYaz != null && u.iptal && yenidenYaz.mesaj.rol == Rol.MODEL) {
                            // Yeniden yazma durduruldu: eski tam cevap kalır, yarım yeni cevap atılır (denetim 1.14.2).
                        } else if (cevap.isNotEmpty()) {
                            if (yenidenYaz != null && yenidenYaz.mesaj.rol == Rol.MODEL) g.kes(s.id, yenidenYaz.mesaj.sira)
                            g.ekle(
                                s.id, Rol.MODEL, kip, cevap, durum = durum,
                                etiket = if (!kaynakli) KAYNAK_DEGIL else if (cevapYok) Tahkik.CEVAP_YOK_ETIKETI else Tahkik.modelEtiketi(kip, n),
                                model = sm.ad,
                                // 1.23.1 (B): kartta cevabın dayandığı cümle (paragraftan, veritabanı metni).
                                kaynaklar = if (kaynakli) Tahkik.yaz(if (cevapYok) kaynaklar.map { it.copy(elendi = true) } else Tahkik.alintiyiCevabaGore(kaynaklar, cevap), aranan) else "[]",
                            )
                        } else if (!u.iptal && ekranda()) {
                            uyari = Uyari("Model cevap üretmedi. Yeniden sormayı dene.")
                        }
                    }
                }
                if (ekranda()) mesajlar = g.mesajlar(s.id)
                gecmis = g.liste(arama)
                if (kaynakli) {
                    sureler += "yazma ${saniye(tYazma)}" + (DilModeli.arkaUc?.let { " · $it" } ?: "")
                    notlar += sureNotu(tToplam, sureler)
                }
                if (ekranda()) not = (notlar + listOfNotNull(
                    u.atilanMesaj.takeIf { it > 0 }?.let { "Sohbet uzadı: ilk $it mesaj modele verilemedi (bağlam dolu). Yeni sohbet açmak daha iyi sonuç verir." },
                    "Cevap uzunluk sınırına geldi; devamı için “Devam et”e bas.".takeIf { u.sinirdaKesildi },
                )).joinToString("\n").ifEmpty { null }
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
                // "Göster"le iş sürerken yeniden bağlanıldıysa ekran kayıttan tazelenir (denetim 1.14.2).
                val biten = calisanSohbetId
                if (biten != null && ekranda() && acikSohbet?.id == biten) {
                    runCatching { mesajlar = gecmisi(app).mesajlar(biten) }
                }
                canli = ""
                calisan = null
                canliEtiket = null
                canliKaynaklar = emptyList()
                calisanKip = null
                devamEdilenId = null
                yenidenYazilanId = null
                calisanSohbetId = null
                calisanSohbet = null
                calisanMesajlari = emptyList()
                iptalIstendi = false
                bostaBosaltmayiKur(isaret, yuva)
            }
        }
        return true
    }

    // ───────────── Arapça kart araçları (Görev 6.7b) ─────────────

    /** Bir kartın araç sonucu; kaydedilmez. [anahtar]: kart + araç. */
    data class AracSonucu(val arac: ArapcaArac, val metin: String, val bitti: Boolean, val model: String?, val hata: String? = null, val durduruldu: Boolean = false)

    var aracSonuclari: Map<String, AracSonucu> by mutableStateOf(emptyMap())
        private set
    /** Çalışan aracın anahtarı; yoksa null. */
    var aracAnahtari: String? by mutableStateOf(null)
        private set
    @Volatile private var aracIptal = false

    fun aracAnahtari(k: Tahkik.Kaynak, a: ArapcaArac) = "${k.kitap}|${k.sayfaNo}|${k.alinti.hashCode()}|${a.name}"

    fun aracDurdur() {
        if (aracAnahtari == null) return
        aracIptal = true
        DilModeli.iptal()
    }

    fun aracKapat(anahtar: String) {
        aracSonuclari = aracSonuclari - anahtar
        lugatSonuclari = lugatSonuclari - anahtar
    }

    /** Kartın Arapça alıntısında Mana aracını çalıştırır (yalnız alıntı gider; model metni kaynak değildir). Sohbet cevabı sürerken çalışmaz. */
    fun aracCalistir(context: Context, k: Tahkik.Kaynak, arac: ArapcaArac): Boolean =
        aracCalistir(context, aracAnahtari(k, arac), k.alinti, k.bolum, arac)

    /**
     * Mana (1.24.0): kaynak kartından ya da okuyucudaki seçimden ([anahtar] sonucu tutar). Mana modeli seçiliyse
     * (Model Merkezi › Mana modeli, ör. TranslateGemma) o, değilse Mim'in dil modeli çalışır. [bolum] bağlam içindir.
     */
    fun aracCalistir(context: Context, anahtar: String, arapca: String, bolum: String?, arac: ArapcaArac): Boolean {
        if (mesgul || aracAnahtari != null) {
            uyari = Uyari("Mim şu an başka bir iş yapıyor; bitince yeniden dene.")
            return false
        }
        if (ModelMerkezi.mesgul || ModelDenemesi.mesgul) {
            uyari = Uyari("Modeller sayfasında bir iş sürüyor; bitince yeniden dene.")
            return false
        }
        val app = context.applicationContext
        aracAnahtari = anahtar
        aracIptal = false
        aracSonuclari = aracSonuclari + (anahtar to AracSonucu(arac, "", false, null))
        bostaIsi?.let { ana.removeCallbacks(it) }
        MimHizmeti.baslat(app)
        isci.execute {
            val yuva = if (ModelMerkezi.etkinDilModeli(app, ModelKaydi.YUVA_TERCUME) != null) ModelKaydi.YUVA_TERCUME else ModelMerkezi.ROL
            var isaret: ModelMerkezi.SohbetModeli? = null
            fun yaz(s: AracSonucu) { aracSonuclari = aracSonuclari + (anahtar to s) }
            try {
                if (ModelMerkezi.etkinDilModeli(app, yuva) == null) {
                    yaz(AracSonucu(arac, "", true, null, "Dil modeli yok. Ayarlar › Kurulum › Modeller'den ekle."))
                    return@execute
                }
                val sm = ModelMerkezi.sohbetIcinYukle(app, yuva) ?: run {
                    yaz(AracSonucu(arac, "", true, null, "Model yüklenemedi."))
                    return@execute
                }
                isaret = sm
                ModelMerkezi.sohbetIsareti(app, sm.modelId, sm.baglam, acik = true)
                DilModeli.iptaliSifirla()
                if (aracIptal) return@execute
                val metin = StringBuilder()
                if (ArapcaArac.translateGemmaMi(sm.dosya.name)) {
                    // 1.24.1 (K67): TranslateGemma kendi istem biçimiyle; gruplar koddan, satır satır. Satırlar tutmazsa
                    // her grup ayrı çevrilir (toplu tercüme gösterilmez).
                    val gruplar = ArapcaArac.gruplar(arapca)
                    val u = DilModeli.cevapla("", ArapcaArac.tgIstem(gruplar.joinToString("\n")), arac.belirtec) { p ->
                        metin.append(p)
                        yaz(AracSonucu(arac, metin.toString(), false, sm.ad))
                    }
                    if (u.iptal) {
                        yaz(AracSonucu(arac, u.metin.trim(), true, sm.ad, durduruldu = true))
                        return@execute
                    }
                    val birlesik = ArapcaArac.birlestir(gruplar, u.metin) ?: run {
                        val sb = StringBuilder()
                        for (g in gruplar) {
                            if (aracIptal) break
                            val t = DilModeli.cevapla("", ArapcaArac.tgIstem(g), TG_GRUP_BELIRTEC).metin.trim().lines().firstOrNull { it.isNotBlank() }.orEmpty()
                            if (sb.isNotEmpty()) sb.append('\n')
                            sb.append(g).append(" — ").append(t.trim())
                            yaz(AracSonucu(arac, sb.toString(), false, sm.ad))
                        }
                        sb.toString()
                    }
                    yaz(AracSonucu(arac, birlesik, true, sm.ad, durduruldu = aracIptal))
                    modelAdiYaz(yuva, sm.ad)
                    return@execute
                }
                val u = DilModeli.cevapla(arac.sistem, arac.istem(arapca, bolum), arac.belirtec) { p ->
                    metin.append(p)
                    yaz(AracSonucu(arac, metin.toString(), false, sm.ad))
                }
                yaz(AracSonucu(arac, u.metin.trim(), true, sm.ad, durduruldu = u.iptal))
                modelAdiYaz(yuva, sm.ad)
            } catch (e: ModelHatasi) {
                yaz(AracSonucu(arac, "", true, null, e.message ?: "Model çalışmadı."))
            } catch (e: OutOfMemoryError) {
                runCatching { DilModeli.bosalt() }
                yaz(AracSonucu(arac, "", true, null, "Bellek yetmedi; model bellekten çıkarıldı."))
            } catch (t: Throwable) {
                Log.e(ETIKET, "arac", t)
                runCatching { DilModeli.bosalt() }
                yaz(AracSonucu(arac, "", true, null, "Çalışmadı: ${t.javaClass.simpleName}"))
            } finally {
                isaret?.let { ModelMerkezi.sohbetIsareti(app, it.modelId, it.baglam, acik = false) }
                if (aracIptal) aracSonuclari[anahtar]?.let { if (!it.bitti) yaz(it.copy(bitti = true, durduruldu = true)) }
                aracAnahtari = null
                aracIptal = false
                bostaBosaltmayiKur(isaret, yuva)
            }
        }
        return true
    }

    // ───────────── Lügat (Görev 6.7c) ─────────────

    /** Bir Mana sonucunda dokunulan kelimenin lügat maddeleri (kütüphaneden; model yok). Kaydedilmez. */
    data class LugatSonucu(val kelime: String, val araniyor: Boolean, val maddeler: List<Tahkik.Kaynak> = emptyList(), val mesaj: String? = null)

    var lugatSonuclari: Map<String, LugatSonucu> by mutableStateOf(emptyMap())
        private set

    /**
     * [kelime]'yi kütüphanedeki lügatlerde (ilim dalı Sözlük, cat-10) arar; sonuç [anahtar]'ın (Mana kutusu) altında.
     * Model kullanılmaz; maddeler kanıt kapısından geçmiş özgün metindir.
     */
    fun lugatAra(context: Context, anahtar: String, kelime: String) {
        val app = context.applicationContext
        val raf = Kitaplar.liste as? KitapListesi.Hazir
        val lugatlar = raf?.kitaplar.orEmpty().filter { it.dal?.startsWith(SOZLUK_DALI) == true }
        if (lugatlar.isEmpty()) {
            lugatSonuclari = lugatSonuclari + (anahtar to LugatSonucu(kelime, false, mesaj = "Kütüphanede lügat yok. Bir kitabı lügat saymak için Kütüphane'de kitap bilgisinden ilim dalını Sözlük yap."))
            return
        }
        val eserler = lugatlar.associate { it.id to (it.baslik to it.muellif) }
        lugatSonuclari = lugatSonuclari + (anahtar to LugatSonucu(kelime, true))
        // Ayrı iş parçacığı: model cevap yazarken de lügat açılır (lügat modeli kullanmaz).
        lugatIsci.execute {
            val sonuc = try {
                val l = KaynakBulucu.lugat(app, kelime, eserler.keys) { id -> eserler[id] ?: ("Bilinmeyen eser" to null) }
                if (l.isEmpty()) LugatSonucu(kelime, false, mesaj = "Lügatlerde bulunamadı (${lugatlar.size} lügat arandı).") else LugatSonucu(kelime, false, l)
            } catch (t: Throwable) {
                Log.e(ETIKET, "lügat", t)
                LugatSonucu(kelime, false, mesaj = if (t is java.util.concurrent.TimeoutException) "Lügat araması vaktinde bitmedi (dizin hazırlanıyor olabilir); biraz sonra yeniden dokun." else "Lügat araması yapılamadı: ${t.javaClass.simpleName}")
            }
            // Bu arada başka kelimeye dokunulduysa eski sonuç yazılmaz.
            if (lugatSonuclari[anahtar]?.kelime == kelime) lugatSonuclari = lugatSonuclari + (anahtar to sonuc)
        }
    }

    /** Lügat sayılan ilim dalı (IlimDallari: cat-10 Sözlük). */
    private const val SOZLUK_DALI = "cat-10"

    /** Model Merkezi ya da Model denemesi motoru kullanacak: bekleyen "boşta bırak" iptal edilir. */
    fun bostaBirakmayiIptal() {
        ana.post { bostaIsi?.let { ana.removeCallbacks(it) }; bostaIsi = null }
    }

    /**
     * Model son cevaptan kaç dakika sonra bellekten çıkar (anlam dizinlemesi ve öbür uygulamalar yer bulsun).
     * Model yuvası başına ayrı (1.15.1, kullanıcı: Mim ve Ayn ayrı ayarlanır); Mim ve Vird ortak yuvadadır.
     */
    var bellekteTut: Map<String, Int> by mutableStateOf(emptyMap())
        private set
    @Volatile private var ayarOkundu = false

    /** Eski (1.14.3) anahtar Mim ve Vird yuvasınındır; öbür yuvalar ".yuva" ekiyle. */
    private fun bellekteTutAnahtari(yuva: String) = if (yuva == ModelMerkezi.ROL) BELLEKTE_TUT else "$BELLEKTE_TUT.$yuva"

    fun bellekteTutDk(yuva: String): Int = bellekteTut[yuva] ?: VARSAYILAN_BELLEKTE_TUT

    fun ayarlariOku(context: Context) {
        if (ayarOkundu) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        bellekteTut = Asistan.entries.map { it.modelYuvasi }.distinct().associateWith { y ->
            p.getInt(bellekteTutAnahtari(y), VARSAYILAN_BELLEKTE_TUT).takeIf { it in BELLEKTE_TUT_SECENEKLERI } ?: VARSAYILAN_BELLEKTE_TUT
        }
        acilisKipi = p.getString(ACILIS_KIPI, null).let { if (it == MimKip.BUL.kayitAdi) MimKip.BUL else MimKip.kayittan(it ?: "") }.takeIf { it != MimKip.VIRD } ?: MimKip.SOHBET
        ayarOkundu = true
    }

    fun bellekteTutSec(context: Context, yuva: String, dk: Int) {
        if (dk !in BELLEKTE_TUT_SECENEKLERI) return
        ayarlariOku(context)
        bellekteTut = bellekteTut + (yuva to dk)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(bellekteTutAnahtari(yuva), dk).apply()
    }

    /** Açılış kipi (Görev 6.5c; K60): Araştır girişinde seçili kip (Bul · Sor · Sohbet). */
    var acilisKipi: MimKip by mutableStateOf(MimKip.SOHBET)
        private set

    fun acilisKipiSec(context: Context, k: MimKip) {
        acilisKipi = k
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ACILIS_KIPI, k.kayitAdi).apply()
    }

    /**
     * K60 yeni düzen temizliği (kullanıcı onayıyla, bir kez): bütün sohbetler silinir. Yazılan cevap varsa önce durur.
     * Kitaplar, Defterim, okuma yerleri ve ayarlar dokunulmaz. [bitti] ana iş parçacığında, silinen sayıyla çağrılır.
     */
    fun hepsiniSil(context: Context, bitti: (Int) -> Unit) {
        val app = context.applicationContext
        durdur()
        yeni()
        isci.execute {
            val n = runCatching { gecmisi(app).hepsiniSil() }.onFailure { Log.e(ETIKET, "sohbet temizliği", it) }.getOrNull()
            ana.post {
                gecmis = emptyList()
                bitti(n ?: -1)
            }
        }
    }

    /** Bir süre soru gelmezse model bellekten çıkar (başka iş onu kullanmıyorsa). */
    private fun bostaBosaltmayiKur(m: ModelMerkezi.SohbetModeli?, yuva: String) {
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
            ana.postDelayed(r, bellekteTutDk(yuva) * 60_000L)
        }
    }
}
