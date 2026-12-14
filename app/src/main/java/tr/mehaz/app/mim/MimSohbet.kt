package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.Asistan
import tr.mehaz.app.MimKapsami
import tr.mehaz.app.MimKip
import tr.mehaz.app.SonucDuzeni
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Durum
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.llm.DilModeli
import tr.mehaz.app.llm.ModelHatasi
import tr.mehaz.app.model.ModelDenemesi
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
    const val KAYNAK_DEGIL = "Kütüphane kaynağı değil"
    /** Bir cevapta en çok belirteç (telefonda ~2 belirteç/sn: birkaç dakika). */
    const val EN_COK = 768
    /** "Modeli bellekte tut" seçenekleri (dakika). Son cevaptan bu kadar sonra model bellekten çıkar (1.14.3). */
    val BELLEKTE_TUT_SECENEKLERI = listOf(3, 10, 30)
    private const val PREFS = "mim_sohbet"
    private const val BELLEKTE_TUT = "bellekte_tut_dk"
    private const val VARSAYILAN_BELLEKTE_TUT = 10
    private const val KAPSAM_DALLAR = "kapsam_dallar"
    private const val KATI_MOD = "kati_mod"
    private const val ACILIS_KIPI = "acilis_kipi"
    private const val KAPSAM_KITAPLAR = "kapsam_kitaplar"
    /** Modele gönderilen en çok geçmiş mesaj (uzun sohbette şablon işi büyümesin). */
    private const val EN_COK_TUR = 40

    /** Sohbet kipinin sistem metni (1.15.0: her asistanın kendi metni [Asistan.sistemMetni]'ndedir). */
    val SOHBET_SISTEMI: String get() = Asistan.MIM.sistemMetni

    sealed interface Is {
        /** Model belleğe alınıyor (ilk soruda ya da model değişince). */
        data class ModelHazirlaniyor(val ad: String, val baglam: Int?) : Is
        /** Soru ve önceki turlar modelde işleniyor (ilk kelime gelmeden önce). */
        data object Okuyor : Is
        /** Tahkik/Mütalaa: kütüphanede kanıt aranıyor (Görev 6.5c). */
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
    var calisan: Is? by mutableStateOf(null)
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
        // Sabit cevap yalnız çalışan sohbet kiplerinde (Mim Sohbet, Ayn); her asistan kendi kimliğiyle (1.15.0).
        val asistan = Asistan.kayittan(kip)
        val kimlik = asistan.kimlik.takeIf { kip == MimKip.SOHBET.kayitAdi || kip == MimKip.AYN.kayitAdi }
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
        if (ModelMerkezi.mesgul || ModelDenemesi.mesgul) {
            uyari = Uyari("Modeller sayfasında bir iş sürüyor; bitince yeniden sor.")
            return false
        }
        val app = context.applicationContext
        // Her asistan kendi model yuvasından yükler (Ayn'ın modeli Mim'inkinden bağımsız; 1.15.0).
        val asistan = Asistan.kayittan(kip)
        val yuva = asistan.modelYuvasi
        // Görev 6.5c: Tahkik ve Mütalaa kütüphaneden kanıtla cevaplar. Kapsam şimdi (ana iş parçacığında) çözülür.
        val kaynakli = kip == MimKip.TAHKIK.kayitAdi || kip == MimKip.MUTALAA.kayitAdi
        val raf = Kitaplar.liste as? KitapListesi.Hazir
        var kitapKapsami: Collection<String>? = null
        if (kaynakli) {
            kapsamOku(app)
            if (raf == null) {
                // Künyeler (eser, müellif) kitap listesinden gelir; liste okunmadan kaynak kaydedilmez (denetim 6.5c).
                uyari = Uyari("Kitaplar okunuyor; biraz sonra yeniden sor.")
                return false
            }
            if (kip == MimKip.MUTALAA.kayitAdi) {
                val secili = kapsam.kitaplar intersect raf.kitaplar.map { it.id }.toSet()
                if (secili.isEmpty()) {
                    uyari = Uyari("Mütalaa için önce kitap seç: + › Kapsam.")
                    return false
                }
                kitapKapsami = secili
            } else if (kapsam.dallar.isNotEmpty()) {
                kitapKapsami = SonucDuzeni.kapsam(raf.kitaplar, emptySet(), kapsam.dallar)?.map { it.id }
                if (kitapKapsami != null && kitapKapsami.isEmpty()) {
                    uyari = Uyari("Seçili kapsamda kitap yok. + › Kapsam'dan değiştir.")
                    return false
                }
            }
        }
        val eserler: Map<String, Pair<String, String?>> = raf?.let { r -> (r.kitaplar + r.arsiv).associate { it.id to (it.baslik to it.muellif) } }.orEmpty()
        val kati = katiMod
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
                var eksikDizin = 0
                if (kaynakli) {
                    val kayitliKaynak = when (istek) {
                        is Istek.DevamEt -> Tahkik.oku(istek.mesaj.kaynaklar)
                        is Istek.YenidenYaz -> if (istek.mesaj.rol == Rol.MODEL) Tahkik.oku(istek.mesaj.kaynaklar) else emptyList()
                        is Istek.Soru -> emptyList()
                    }
                    val yenidenModel = (istek as? Istek.YenidenYaz)?.mesaj?.takeIf { it.rol == Rol.MODEL }
                    if (yenidenModel != null && yenidenModel.model.isNotEmpty() && (kati || etkin == null)) {
                        // Modelin yazdığı cevap, model çalışmayacakken silinmez (denetim 6.5c; 1.14.2 ilkesi).
                        if (ekranda()) uyari = if (etkin == null) modelYokUyarisi(asistan) else Uyari("Katı mod açık: cevap yeniden yazılmaz. Mim ayarlarından kapatabilirsin.")
                        return@execute
                    }
                    kaynaklar = if (istek is Istek.DevamEt) kayitliKaynak else kayitliKaynak.ifEmpty {
                        calisan = Is.KaynakAraniyor
                        canliEtiket = Tahkik.aramaEtiketi(kip)
                        val b = KaynakBulucu.bul(app, gidecek.last().metin, kitapKapsami, { id -> eserler[id] ?: ("Bilinmeyen eser" to null) }) { iptalIstendi }
                        if (b.zamanAsimi) {
                            if (ekranda()) uyari = Uyari("Kütüphane araması çok uzun sürdü. Kapsamı daraltıp yeniden dene.")
                            return@execute
                        }
                        eksikDizin = b.eksik
                        b.kaynaklar
                    }
                    if (iptalIstendi) return@execute
                    if (kaynaklar.isEmpty() || kati || etkin == null) {
                        // Model çalışmaz: kanıt yok, katı mod ya da dil modeli yok. Metin koddan, kaynaklar veritabanından.
                        if (istek is Istek.DevamEt) {
                            if (ekranda()) uyari = if (etkin == null) modelYokUyarisi(asistan) else Uyari("Bu cevaba devam edilemez.")
                        } else {
                            val metin = when {
                                kaynaklar.isEmpty() -> Tahkik.KAYNAK_YOK +
                                    (if (eksikDizin > 0) "\n\n$eksikDizin kitabın arama dizini henüz bitmedi; sonuç kısmî olabilir." else "") +
                                    "\n\nKapsamı genişletmeyi (+ › Kapsam) ya da başka kelimelerle sormayı dene."
                                kati -> Tahkik.KATI_METIN
                                else -> "Dil modeli yüklü değil; cevap yazılmadı. Kütüphanede bulunan özgün pasajlar aşağıda."
                            }
                            val yeniden = istek as? Istek.YenidenYaz
                            if (yeniden != null && yeniden.mesaj.rol == Rol.MODEL) g.kes(s.id, yeniden.mesaj.sira)
                            g.ekle(
                                s.id, Rol.MODEL, kip, metin,
                                etiket = if (kaynaklar.isEmpty()) Tahkik.KAYNAK_YOK_ETIKETI else Tahkik.etiket(kip, kaynaklar.size),
                                kaynaklar = Tahkik.yaz(kaynaklar),
                            )
                        }
                        if (ekranda()) mesajlar = g.mesajlar(s.id)
                        gecmis = g.liste(arama)
                        return@execute
                    }
                    canliEtiket = Tahkik.modelEtiketi(kip, kaynaklar.size)
                }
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
                // Modele en çok son [EN_COK_TUR] mesaj gider; sığmayan eskileri motor ayrıca atar.
                // Kaynaklı kipte son soru numaralı kaynaklarla gider (geçmişteki eski sorular kaynaksız).
                // Önceki turlar gitmez: eski [n] numaraları ve Sohbet kipindeki model bilgisi karışmasın (denetim 6.5c).
                val giden = if (kaynakli) listOf(gidecek.last().let { it.copy(metin = Tahkik.istem(it.metin, kaynaklar)) }) else gidecek
                val sistem = if (kaynakli) Tahkik.sistem(kip) else asistan.sistemMetni
                val u = DilModeli.sohbet(sistem, turlar(giden), EN_COK, onek = onek, tohum = tohum) { p ->
                    if (calisan != Is.Yaziyor) calisan = Is.Yaziyor
                    canli += p
                }
                val durum = if (u.iptal || u.sinirdaKesildi) Durum.DURDURULDU else Durum.BITTI
                when (istek) {
                    is Istek.DevamEt -> {
                        // Devamı olduğu gibi eklenir (boşluk modelin yazdığı gibi kalır).
                        val ek = u.metin.trimEnd()
                        val tam = (onek + ek).trimEnd().let { if (kaynakli) Tahkik.atiflariDuzelt(it, kaynaklar.size) else it }
                        if (ek.isNotEmpty() || !u.iptal) g.guncelle(istek.mesaj.id, tam, durum)
                    }
                    else -> {
                        val cevap = u.metin.trim().let { if (kaynakli) Tahkik.atiflariDuzelt(it, kaynaklar.size) else it }
                        val yenidenYaz = istek as? Istek.YenidenYaz
                        if (yenidenYaz != null && u.iptal && yenidenYaz.mesaj.rol == Rol.MODEL) {
                            // Yeniden yazma durduruldu: eski tam cevap kalır, yarım yeni cevap atılır (denetim 1.14.2).
                        } else if (cevap.isNotEmpty()) {
                            if (yenidenYaz != null && yenidenYaz.mesaj.rol == Rol.MODEL) g.kes(s.id, yenidenYaz.mesaj.sira)
                            g.ekle(
                                s.id, Rol.MODEL, kip, cevap, durum = durum,
                                etiket = if (kaynakli) Tahkik.modelEtiketi(kip, kaynaklar.size) else KAYNAK_DEGIL,
                                model = sm.ad,
                                kaynaklar = if (kaynakli) Tahkik.yaz(kaynaklar) else "[]",
                            )
                        } else if (!u.iptal && ekranda()) {
                            uyari = Uyari("Model cevap üretmedi. Yeniden sormayı dene.")
                        }
                    }
                }
                if (ekranda()) mesajlar = g.mesajlar(s.id)
                gecmis = g.liste(arama)
                if (ekranda()) not = listOfNotNull(
                    u.atilanMesaj.takeIf { it > 0 }?.let { "Sohbet uzadı: ilk $it mesaj modele verilemedi (bağlam dolu). Yeni sohbet açmak daha iyi sonuç verir." },
                    "Cevap uzunluk sınırına geldi; devamı için “Devam et”e bas.".takeIf { u.sinirdaKesildi },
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
                // "Göster"le iş sürerken yeniden bağlanıldıysa ekran kayıttan tazelenir (denetim 1.14.2).
                val biten = calisanSohbetId
                if (biten != null && ekranda() && acikSohbet?.id == biten) {
                    runCatching { mesajlar = gecmisi(app).mesajlar(biten) }
                }
                canli = ""
                calisan = null
                canliEtiket = null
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
        katiMod = p.getBoolean(KATI_MOD, false)
        acilisKipi = MimKip.kayittan(p.getString(ACILIS_KIPI, null) ?: "").takeIf { Asistan.kayittan(it.kayitAdi) == Asistan.MIM } ?: MimKip.SOHBET
        ayarOkundu = true
    }

    fun bellekteTutSec(context: Context, yuva: String, dk: Int) {
        if (dk !in BELLEKTE_TUT_SECENEKLERI) return
        ayarlariOku(context)
        bellekteTut = bellekteTut + (yuva to dk)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(bellekteTutAnahtari(yuva), dk).apply()
    }

    /**
     * Katı mod (MIM.md "Modlar", Görev 6.5c): açıkken Tahkik ve Mütalaa'da model hiç metin yazmaz; yalnız kanıt
     * kapısından geçmiş özgün pasajlar gösterilir.
     */
    var katiMod: Boolean by mutableStateOf(false)
        private set

    fun katiModSec(context: Context, acik: Boolean) {
        katiMod = acik
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KATI_MOD, acik).apply()
    }

    /** Açılış kipi (Görev 6.5c): Müzakere girişinde Mim'in seçili kipi (Tahkik · Mütalaa · Sohbet). */
    var acilisKipi: MimKip by mutableStateOf(MimKip.SOHBET)
        private set

    fun acilisKipiSec(context: Context, k: MimKip) {
        acilisKipi = k
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(ACILIS_KIPI, k.kayitAdi).apply()
    }

    /** Mim'in kapsamı (Görev 6.5b): Tahkik dalı ve Mütalaa kitapları; cihazda saklanır. */
    var kapsam: MimKapsami by mutableStateOf(MimKapsami())
        private set
    @Volatile private var kapsamOkundu = false

    fun kapsamOku(context: Context) {
        if (kapsamOkundu) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        kapsam = MimKapsami(
            dallar = p.getStringSet(KAPSAM_DALLAR, null)?.toSet().orEmpty(),
            kitaplar = p.getStringSet(KAPSAM_KITAPLAR, null)?.toSet().orEmpty(),
        )
        kapsamOkundu = true
    }

    fun kapsamSec(context: Context, k: MimKapsami) {
        kapsam = k
        kapsamOkundu = true
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KAPSAM_DALLAR, k.dallar.toSet())
            .putStringSet(KAPSAM_KITAPLAR, k.kitaplar.toSet())
            .apply()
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
