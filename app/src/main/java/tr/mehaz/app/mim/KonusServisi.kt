package tr.mehaz.app.mim

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.kitap.KitapBulucu
import tr.mehaz.app.core.database.sohbet.Hafiza
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Mesaj
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.core.database.sohbet.Yollar
import tr.mehaz.app.ezber.EzberDefteri
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.motor.DilModeli
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.Executors

/**
 * Mim (3.3.0, K84). Sıra değişmez: önce ağır söz, sonra dinî soru (ikisi de modele gitmez), sonra model. Cevap
 * yazılırken [KonusKurallari.sizinti] bakar. Konuşma ve hafıza yalnız telefonda durur. Ekran kapansa da iş sürer.
 */
object KonusServisi {
    /** Karttaki etiketler (`chat_message.label`). */
    const val SOR = KonusGecmisi.SOR
    const val AGIR = KonusGecmisi.AGIR
    const val ONERI = "oneri"
    const val IS = KonusGecmisi.IS

    data class Durum(
        val sohbet: SohbetGecmisi.Sohbet? = null,
        val mesajlar: List<Mesaj> = emptyList(),
        /** Yazılmakta olan cevap; boş: düşünüyor, null: yazmıyor. */
        val yazilan: String? = null,
        val hata: String? = null,
        val modelGerek: Boolean = false,
    )

    var durum by mutableStateOf(Durum())
        private set
    var gecmis by mutableStateOf<List<SohbetGecmisi.Sohbet>>(emptyList())
        private set
    var hatiralar by mutableStateOf<List<Hafiza.Kayit>>(emptyList())
        private set

    /** "Bana iyi gelen": denenen yolların sonucu (3.3.2, K87). */
    var yollar by mutableStateOf<List<MimYolu.Ozet>>(emptyList())
        private set

    private val ana = Handler(Looper.getMainLooper())
    private val isci = Executors.newSingleThreadExecutor { Thread(it, "mim-konus").apply { isDaemon = true } }
    private val kilit = Any()
    private var yazan: DilModeli? = null

    /** Süren işin numarası; [durdur], başka konuşma ya da silme artırır. [kilit] altında değişir. */
    private var nesil = 0
    /** Her durdurmada artar: önceden hazırlama da ([isit]) bununla bırakılır. */
    private var kesim = 0
    /** Cevabı kaydedilmek üzere olan iş: bundan sonra "Durdur" yazılanı ikinci kez kaydetmez. */
    private var bitenNesil = -1
    /** Başka konuşmaya geçince artar (yalnız ana iş parçacığı). */
    private var sayfa = 0
    private var uyg: Context? = null

    /** Cevap beklenirken ne yapılıyor: "Model açılıyor · %40"; null: düşünüyor. */
    var asama by mutableStateOf<String?>(null)
        private set
    @Volatile private var acilan: Int? = null
    @Volatile private var parca = 0
    /** Yeni metin daha gelmedi. */
    var bekliyor by mutableStateOf(false)
        private set
    /** "Devam et" ile sürdürülen yarım cevap; bitince ya da kesilince aynı mesaj uzar (yalnız ana iş parçacığı). */
    private var surdurulen: Mesaj? = null
    private var sonIz = ""
    private var sonIlerleme = 0L

    /** Cevap beklenirken yarım saniyede bir bakar: aşamayı yazar, hiç ilerleme yoksa işi bırakır. */
    private val nabiz = object : Runnable {
        override fun run() {
            ana.removeCallbacks(this)
            if (durum.yazilan == null) { asama = null; return }
            val ac = acilan
            val oku = synchronized(kilit) { yazan }?.okunan()
            asama = KonusAsamasi.yazi(ac, oku, parca)
            bekliyor = parca == 0
            val iz = "$ac|$oku|$parca"
            val simdi = SystemClock.elapsedRealtime()
            if (iz != sonIz) { sonIz = iz; sonIlerleme = simdi }
            if (simdi - sonIlerleme > if (ac != null) KonusAsamasi.EN_COK_ACILIS else KonusAsamasi.EN_COK_BEKLEME) {
                durdur()
                uyg?.let { Sistem.olay(it, "MIM_CEVAPSIZ", mapOf("bos_ram_mb" to bosBellek(it))) }
                durum = durum.copy(hata = "Cevap gelmedi.")
                return
            }
            ana.postDelayed(this, 500)
        }
    }

    private fun nabizBasla() { parca = 0; bekliyor = true; sonIz = ""; sonIlerleme = SystemClock.elapsedRealtime(); asama = null; ana.post(nabiz) }

    private fun bosBellek(c: Context): Long = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.availMem shr 20

    /** Model yeni açılıyorsa yüzdesi görünür ve [devam] false olunca açma bırakılır. */
    private fun <T> dil(app: Context, k: ModelKaydi, devam: () -> Boolean, blok: (DilModeli) -> T): T = try {
        Motorlar.dil(app, k, { o -> acilan = (o * 100).toInt(); devam() }) { m -> acilan = null; blok(m) }
    } finally {
        acilan = null
    }

    private fun vt(c: Context) = KutuphaneDeposu.okuma(c)
    private fun gecmisi(c: Context) = SohbetGecmisi(vt(c))
    private fun ayar(c: Context) = c.getSharedPreferences("mim", Context.MODE_PRIVATE)

    /** Veritabanı işi [KutuphaneDeposu.yazici]'da; sonucu ana iş parçacığında. */
    private fun <T> vtIsi(is_: () -> T, sonra: (T) -> Unit = {}) {
        KutuphaneDeposu.yazici.execute {
            try {
                val r = is_()
                ana.post { sonra(r) }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Mim kaydı yapılamadı", t)
                ana.post { durum = durum.copy(yazilan = null, hata = "Kaydedilemedi.") }
            }
        }
    }

    /** Ekran açılınca: hafıza ve geçmiş okunur; model varsa sistem metni önceden işlenir (ilk cevap beklemesin). */
    fun ac(c: Context) {
        val app = c.applicationContext
        ayar(app).edit().remove("konus_ton").apply()
        vtIsi({
            ezberSozleri(app)
            Triple(Hafiza(vt(app)).liste(), gecmisi(app).liste().filter { it.kip == KIP }, yolOzeti(app))
        }) { (h, g, y) ->
            hatiralar = h
            gecmis = g
            yollar = y
            isit(app)
            HatirlamaServisi.hazirla(app)
        }
    }

    private fun gecmisiOku(app: Context) = vtIsi({ gecmisi(app).liste().filter { it.kip == KIP } }) { gecmis = it }
    /** Konuşmalar'daki arama: başlık ve mesajlarda. Sonuç ana iş parçacığında. */
    fun gecmisteAra(c: Context, soz: String, sonra: (String, List<SohbetGecmisi.Sohbet>) -> Unit) {
        val app = c.applicationContext
        if (soz.isBlank()) { sonra(soz, gecmis); return }
        vtIsi({ gecmisi(app).liste(soz.trim()).filter { it.kip == KIP } }) { sonra(soz, it) }
    }

    private fun hafizayiOku(app: Context) = vtIsi({ Hafiza(vt(app)).liste() to yolOzeti(app) }) { (h, y) -> hatiralar = h; yollar = y; tr.mehaz.app.hatirlatma.SozHatirlatma.yenile(app) }
    private fun yolOzeti(app: Context) = MimYolu.ozet(Yollar(vt(app)).liste().map { it.tur to it.sonuc })

    /** Vakti gelmiş ezber sözü, o arada ezber kaydı varsa tutulmuştur: ayrıca sorulmaz. */
    private fun ezberSozleri(app: Context) {
        val h = Hafiza(vt(app))
        val simdi = System.currentTimeMillis()
        for (k in h.liste()) {
            val v = k.vakit ?: continue
            if (k.tur != HafizaTuru.SOZ.ad || k.durum != "active" || v >= simdi || !KonusKurallari.ezberSozu(k.metin) || !Ezber(vt(app)).calistiMi(k.olusturma, v)) continue
            h.durumYaz(k.id, "done")
            k.sohbetId?.let { Yollar(vt(app)).sonuc(it, true) }
        }
    }

    fun yeni() {
        durdur()
        sayfa++
        durum = Durum()
    }

    fun sec(c: Context, s: SohbetGecmisi.Sohbet) {
        val app = c.applicationContext
        durdur()
        sayfa++
        durum = Durum(sohbet = s)
        vtIsi({ gecmisi(app).mesajlar(s.id) }) { if (durum.sohbet?.id == s.id) durum = durum.copy(mesajlar = it) }
    }

    fun sohbetSil(c: Context, id: String) {
        val app = c.applicationContext
        if (durum.sohbet?.id == id) yeni()
        vtIsi({ gecmisi(app).sil(id) }) { gecmisiOku(app) }
    }

    /** Konuşmaya kullanıcının verdiği ad (3.6.0, K93). */
    fun sohbetAdi(c: Context, id: String, ad: String) {
        val app = c.applicationContext
        vtIsi({ gecmisi(app).yenidenAdlandir(id, ad) }) { gecmisiOku(app) }
    }

    fun sohbetleriSil(c: Context) {
        val app = c.applicationContext
        yeni()
        vtIsi({ gecmisi(app).hepsiniSil() }) { gecmisiOku(app) }
    }

    fun hatiraSil(c: Context, id: String) = hafizaIsi(c) { it.sil(id) }
    fun hatiralariSil(c: Context) = hafizaIsi(c, { Yollar(vt(c)).hepsiniSil() }) { it.hepsiniSil() }
    fun yolSil(c: Context, y: MimYolu) = hafizaIsi(c) { Yollar(vt(c)).turuSil(y.anahtar) }
    fun hatiraDuzelt(c: Context, id: String, metin: String) = hafizaIsi(c) { it.duzelt(id, metin) }

    private fun hafizaIsi(c: Context, ek: () -> Unit = {}, is_: (Hafiza) -> Unit) {
        val app = c.applicationContext
        vtIsi({ ek(); is_(Hafiza(vt(app))) }) { hafizayiOku(app) }
    }

    /** Vakti gelmiş, sonucu sorulmamış söz (en eskisi). */
    fun sorulacakSoz(simdi: Long = System.currentTimeMillis()): Hafiza.Kayit? =
        hatiralar.firstOrNull { it.tur == HafizaTuru.SOZ.ad && it.durum == "active" && it.vakit != null && it.vakit!! < simdi }

    /** "Yaptım" / "Yapamadım": kayıt kapanır, konuşma bunun üstünden başlar. */
    fun sozCevabi(c: Context, k: Hafiza.Kayit, yapti: Boolean) {
        val app = c.applicationContext
        hatiralar = hatiralar.map { if (it.id == k.id) it.copy(durum = if (yapti) "done" else "failed") else it }
        vtIsi({
            Hafiza(vt(app)).durumYaz(k.id, if (yapti) "done" else "failed")
            k.sohbetId?.let { Yollar(vt(app)).sonuc(it, yapti) }
            yolOzeti(app)
        }) { yollar = it; tr.mehaz.app.hatirlatma.SozHatirlatma.yenile(app) }
        gonder(app, "“${k.metin}” demiştim, ${if (yapti) "yaptım" else "yapamadım"}.", oneriAra = false)
    }

    /** Karttaki "Hatırla" / "Gerek yok". */
    fun oneriCevabi(c: Context, m: Mesaj, hatirla: Boolean) {
        val app = c.applicationContext
        val o = kart(m) ?: return
        val yeni = kartJson(o.first, if (hatirla) KABUL else RET)
        durum = durum.copy(mesajlar = durum.mesajlar.map { if (it.id == m.id) it.copy(kaynaklar = yeni) else it })
        vtIsi({
            gecmisi(app).isaretle(m.id, ONERI, yeni)
            if (hatirla) hatirla(app, o.first, m)
        }) { hafizayiOku(app) }
    }

    /** "Söz kaydedildi · Geri al" (3.3.2, K87): kayıt silinir, mesaj kalır. */
    fun geriAl(c: Context, m: Mesaj) {
        val app = c.applicationContext
        val o = kart(m)?.first ?: return
        val yeni = kartJson(o, RET)
        durum = durum.copy(mesajlar = durum.mesajlar.map { if (it.id == m.id) it.copy(kaynaklar = yeni) else it })
        vtIsi({
            gecmisi(app).isaretle(m.id, ONERI, yeni)
            val h = Hafiza(vt(app))
            h.liste().firstOrNull { it.sohbetId == m.sohbetId && it.tur == o.tur.ad && it.soz == o.soz }?.let { h.sil(it.id) }
        }) { hafizayiOku(app) }
    }

    private fun hatirla(app: Context, o: KonusKurallari.Oneri, m: Mesaj) {
        Hafiza(vt(app)).ekle(o.tur.ad, o.soz, m.sohbetId, if (o.tur == HafizaTuru.SOZ) KonusKurallari.sozVakti(o.soz, m.zaman) else null)
        // Söz, Mim'in bir önceki önerisi üzerine verildiyse denenen yol odur.
        if (o.tur == HafizaTuru.SOZ) gecmisi(app).mesajlar(m.sohbetId).lastOrNull { it.rol == Rol.MODEL && it.sira < m.sira }
            ?.let { MimYolu.bul(it.metin) }?.let { Yollar(vt(app)).kullanildi(m.sohbetId, it.anahtar) }
    }

    /** Mesajdaki hafıza kartı ve durumu ([BEKLIYOR], [KABUL], [RET]). */
    fun kart(m: Mesaj): Pair<KonusKurallari.Oneri, String>? {
        if (m.etiket != ONERI) return null
        val k = (runCatching { MiniJson.oku(m.kaynaklar) }.getOrNull() as? List<*>)?.firstOrNull() as? Map<*, *> ?: return null
        return KonusKurallari.Oneri(HafizaTuru.of(k["tur"] as? String), k["soz"] as? String ?: return null) to (k["durum"] as? String ?: BEKLIYOR)
    }

    private fun kartJson(o: KonusKurallari.Oneri, d: String) = MiniJson.yaz(listOf(linkedMapOf("tur" to o.tur.ad, "soz" to o.soz, "durum" to d)))

    /**
     * Süren cevabı hemen bırakır: ekran beklemez, arkadaki iş (model açma, okuma, yazma) ilk adımında kesilir. Görünen
     * kısım kaydedilir (3.3.3, K88).
     */
    fun durdur() {
        val d = durum
        val y = d.yazilan ?: return
        val kaydet = synchronized(kilit) {
            val k = bitenNesil != nesil
            nesil++
            kesim++
            yazan?.durdur()
            k
        }
        durum = d.copy(yazilan = null)
        asama = null
        val app = uyg ?: return
        val s = d.sohbet ?: return
        val eski = surdurulen
        surdurulen = null
        when {
            !kaydet -> {}
            eski != null -> uzat(app, eski, y, SohbetGecmisi.Durum.DURDURULDU) { m -> cevapGoster(s.id, m) }
            y.isNotBlank() -> cevapYaz(app, s.id, y, SohbetGecmisi.Durum.DURDURULDU, "") { m -> cevapGoster(s.id, m) }
        }
    }

    /** Yarım cevabın kaydı, devamıyla birlikte aynı mesajda. */
    private fun uzat(app: Context, m: Mesaj, metin: String, d: SohbetGecmisi.Durum, sonra: (Mesaj?) -> Unit) = vtIsi({
        val yeni = if (metin.length > m.metin.length) metin else m.metin
        if (gecmisi(app).guncelle(m.id, yeni, d)) m.copy(metin = yeni, durum = d) else null
    }, sonra)

    /** Son cevap "Durdur" ile yarım kaldıysa. */
    fun surdurulebilir(): Boolean = durum.yazilan == null && durum.mesajlar.lastOrNull()?.let { it.rol == Rol.MODEL && it.etiket.isEmpty() && it.durum == SohbetGecmisi.Durum.DURDURULDU } == true &&
        durum.mesajlar.getOrNull(durum.mesajlar.size - 2)?.rol == Rol.BEN

    /** Yarım cevap kaldığı kelimeden sürer (3.7.0, K94). */
    fun devamEt(c: Context) {
        if (!surdurulebilir()) return
        val app = c.applicationContext
        uyg = app
        val m = durum.mesajlar.last()
        surdurulen = m
        durum = durum.copy(mesajlar = durum.mesajlar.dropLast(1), yazilan = m.metin, hata = null, modelGerek = false)
        nabizBasla()
        yazdir(app, synchronized(kilit) { ++nesil }, yarim = m)
    }

    /** Kullanıcının mesajına verilen cevap; yoksa null. */
    fun cevabi(m: Mesaj): Mesaj? = durum.mesajlar.let { l -> l.getOrNull(l.indexOfFirst { it.id == m.id } + 1) }?.takeIf { it.rol == Rol.MODEL }

    /** Mesajı siler; kullanıcının mesajıysa cevabını da. Hafızam değişmez. */
    fun mesajSil(c: Context, m: Mesaj) {
        val app = c.applicationContext
        if (durum.yazilan != null) durdur()
        val idler = listOfNotNull(m.id, cevabi(m)?.id.takeIf { m.rol == Rol.BEN })
        durum = durum.copy(mesajlar = durum.mesajlar.filter { it.id !in idler }, hata = null, modelGerek = false)
        vtIsi({ gecmisi(app).mesajSil(idler) })
    }

    // ---- Mim'in işleri (3.8.0, K95) ----

    /** Karttaki iş. [kitaplar]: açılacak kitap (birden çoksa kullanıcı seçer); [kurulan]: kurulan hatırlatmanın kimliği. */
    data class IsKarti(val is_: MimIsi, val durum: String, val kitaplar: List<Pair<String, String>> = emptyList(), val kurulan: Long? = null)

    fun isKarti(m: Mesaj): IsKarti? {
        if (m.etiket != IS) return null
        val k = (runCatching { MiniJson.oku(m.kaynaklar) }.getOrNull() as? List<*>)?.firstOrNull() as? Map<*, *> ?: return null
        fun sayi(ad: String) = (k[ad] as? Number)?.toLong()
        val i = when (k["is"]) {
            "hatirlat" -> MimIsi.Hatirlat(k["ne"] as? String ?: "", sayi("an") ?: return null, MimIsi.Tekrar.entries.firstOrNull { it.name == k["tekrar"] } ?: return null, k["uyandir"] == true)
            "saat" -> MimIsi.SaatSor(k["ne"] as? String ?: "", k["uyandir"] == true)
            "ac" -> MimIsi.KitapAc(k["ad"] as? String, sayi("sayfa")?.toInt(), null, true)
            "ara" -> MimIsi.Ara(k["soru"] as? String ?: return null)
            "ders" -> MimIsi.Ders(k["ingilizce"] == true)
            "ezber" -> MimIsi.EzberAc
            else -> return null
        }
        val l = (k["kitaplar"] as? List<*>).orEmpty().mapNotNull { x -> (x as? List<*>)?.let { (it.getOrNull(0) as? String ?: return@mapNotNull null) to (it.getOrNull(1) as? String ?: "") } }
        return IsKarti(i, k["durum"] as? String ?: BEKLIYOR, l, sayi("kurulan"))
    }

    private fun isJson(k: IsKarti): String = MiniJson.yaz(listOf(linkedMapOf<String, Any?>().also { m ->
        when (val i = k.is_) {
            is MimIsi.Hatirlat -> { m["is"] = "hatirlat"; m["ne"] = i.ne; m["an"] = i.an; m["tekrar"] = i.tekrar.name; m["uyandir"] = i.uyandir }
            is MimIsi.SaatSor -> { m["is"] = "saat"; m["ne"] = i.ne; m["uyandir"] = i.uyandir }
            is MimIsi.KitapAc -> { m["is"] = "ac"; m["ad"] = i.ad; m["sayfa"] = i.sayfa; m["kitaplar"] = k.kitaplar.map { listOf(it.first, it.second) } }
            is MimIsi.Ara -> { m["is"] = "ara"; m["soru"] = i.soru }
            is MimIsi.Ders -> { m["is"] = "ders"; m["ingilizce"] = i.ingilizce }
            MimIsi.EzberAc -> m["is"] = "ezber"
        }
        m["durum"] = k.durum
        k.kurulan?.let { m["kurulan"] = it }
    }))

    /** Açık istek varsa kartı ve Mim'in sözü; yoksa null (söz modele gider). Kitabı kod kütüphanede bulur. */
    private fun isBul(metin: String): Pair<IsKarti, String>? {
        val soru = durum.mesajlar.lastOrNull()?.let(::isKarti)?.is_ as? MimIsi.SaatSor
        val i = soru?.let { MimIsKurali.saatCevabi(metin, it) } ?: MimIsKurali.coz(metin) ?: return null
        val hepsi = (tr.mehaz.app.kutuphane.Kitaplar.liste as? tr.mehaz.app.kutuphane.KitapListesi.Hazir)?.kitaplar.orEmpty()
        return when (i) {
            is MimIsi.Hatirlat -> IsKarti(i, BEKLIYOR) to if (i.uyandir) "Uyandırayım mı?" else "Hatırlatayım mı?"
            is MimIsi.SaatSor -> IsKarti(i, BEKLIYOR) to if (i.uyandir) "Saat kaçta uyandırayım?" else "Saat kaçta hatırlatayım?"
            is MimIsi.Ara -> IsKarti(i, BEKLIYOR) to "Kitaplarına bakalım."
            is MimIsi.Ders, MimIsi.EzberAc -> IsKarti(i, BEKLIYOR) to "Açayım mı?"
            is MimIsi.KitapAc -> {
                val l = if (i.ad == null) listOfNotNull(hepsi.filter { it.konumZamani != null }.maxByOrNull { it.konumZamani!! })
                else KitapBulucu.bul(i.ad, hepsi.map { KitapBulucu.Kitap(it.id, it.baslik, it.arapcaBaslik, it.muellif, it.cilt) }, i.cilt).mapNotNull { b -> hepsi.firstOrNull { it.id == b.id } }
                when {
                    l.isNotEmpty() -> IsKarti(i, BEKLIYOR, l.take(EN_COK_KITAP).map { it.id to listOfNotNull(it.baslik, it.cilt).joinToString(" · ") }) to if (l.size > 1) "Hangisini açayım?" else "Açayım mı?"
                    i.kesin -> IsKarti(i, RET) to "Bu kitap kütüphanende bulunamadı."
                    else -> null
                }
            }
        }
    }

    /** Karttaki "Kur": hatırlatma ancak burada kurulur. Dönüş: kurulamadıysa sebebi. */
    fun hatirlatmaKur(c: Context, m: Mesaj): String? {
        val k = isKarti(m) ?: return null
        val h = k.is_ as? MimIsi.Hatirlat ?: return null
        val id = tr.mehaz.app.hatirlatma.MimHatirlatma.ekle(c, h) ?: return if (h.an <= System.currentTimeMillis()) "Saati geçmiş" else "Çok fazla hatırlatma var"
        isYaz(c, m, k.copy(durum = KABUL, kurulan = id))
        return null
    }

    /** "Vazgeç" ya da kurulmuş hatırlatmada "Geri al". */
    fun isBirak(c: Context, m: Mesaj) {
        val k = isKarti(m) ?: return
        k.kurulan?.let { tr.mehaz.app.hatirlatma.MimHatirlatma.sil(c, it) }
        isYaz(c, m, k.copy(durum = RET, kurulan = null))
    }

    private fun isYaz(c: Context, m: Mesaj, k: IsKarti) {
        val app = c.applicationContext
        val yeni = isJson(k)
        durum = durum.copy(mesajlar = durum.mesajlar.map { if (it.id == m.id) it.copy(kaynaklar = yeni) else it })
        vtIsi({ gecmisi(app).isaretle(m.id, IS, yeni) })
    }

    private fun cevapYaz(app: Context, sohbet: String, metin: String, d: SohbetGecmisi.Durum, model: String, sonra: (Mesaj?) -> Unit) = vtIsi({
        val g = gecmisi(app)
        // Konuşma bu arada silinmiş olabilir.
        if (g.sohbet(sohbet) == null) null else {
            // Yalnız kullanıcının bir sözü ya da hedefi olan konuşmada denenen yol sayılır.
            if (sozVar(app, sohbet)) MimYolu.bul(metin)?.let { Yollar(vt(app)).kullanildi(sohbet, it.anahtar) }
            g.ekle(sohbet, Rol.MODEL, KIP, metin, d, model = model)
        }
    }, sonra)

    private fun cevapGoster(sohbet: String, m: Mesaj?) {
        if (m != null && durum.sohbet?.id == sohbet && durum.mesajlar.none { it.id == m.id }) durum = durum.copy(mesajlar = durum.mesajlar + m)
    }

    fun gonder(c: Context, ham: String, oneriAra: Boolean = true) {
        val metin = ham.trim().take(EN_UZUN_YAZI)
        if (metin.isEmpty() || durum.yazilan != null) return
        val app = c.applicationContext
        uyg = app
        val agir = KonusKurallari.agir(metin)
        val isi = if (agir == null && oneriAra) isBul(metin) else null
        val dini = agir == null && isi == null && oneriAra && KonusKurallari.diniSoru(metin)
        val bilinen = hatiralar.map { it.soz } + durum.mesajlar.mapNotNull { kart(it)?.first?.soz }
        val oneri = if (oneriAra && agir == null && isi == null && !dini) KonusKurallari.oneri(metin, bilinen) else null
        val yazilir = oneri != null && KonusKurallari.kendiliginden(oneri)
        val no = synchronized(kilit) { ++nesil }
        val once = durum
        val yer = sayfa
        durum = once.copy(yazilan = "", hata = null, modelGerek = false)
        nabizBasla()
        vtIsi({
            val g = gecmisi(app)
            val s = once.sohbet ?: g.yeni(KIP, metin)
            val m = g.ekle(
                s.id, Rol.BEN, KIP, metin, etiket = if (oneri != null) ONERI else "",
                kaynaklar = if (oneri != null) kartJson(oneri, if (yazilir) KABUL else BEKLIYOR) else "[]",
            )
            if (oneri != null && yazilir) hatirla(app, oneri, m)
            val hazir = when {
                agir != null -> g.ekle(s.id, Rol.MODEL, KIP, KonusKurallari.agirMetin(agir), etiket = AGIR + agir.name)
                isi != null -> g.ekle(s.id, Rol.MODEL, KIP, isi.second, etiket = IS, kaynaklar = isJson(isi.first))
                dini -> g.ekle(s.id, Rol.MODEL, KIP, SOR_METNI, etiket = SOR)
                else -> null
            }
            Triple(s, listOfNotNull(m, hazir), hazir == null)
        }) { (s, yeni, modele) ->
            if (yazilir) hafizayiOku(app)
            gecmisiOku(app)
            // Bu arada başka konuşmaya geçildiyse ekrana dokunulmaz; mesaj kayıtlıdır.
            if (yer != sayfa) return@vtIsi
            // Hemen durdurulduysa mesaj görünür, cevap yazılmaz.
            val surer = synchronized(kilit) { no == nesil }
            durum = durum.copy(sohbet = s, mesajlar = durum.mesajlar + yeni, yazilan = if (!surer) durum.yazilan else if (modele) "" else null)
            if (modele && surer) yazdir(app, no, hatirlansin = oneriAra)
        }
    }

    /** Hatadan sonra: son mesaja yeniden cevap yazılır. */
    fun yeniden(c: Context) {
        if (durum.yazilan != null || durum.mesajlar.lastOrNull()?.rol != Rol.BEN) return
        uyg = c.applicationContext
        durum = durum.copy(yazilan = "", hata = null, modelGerek = false)
        nabizBasla()
        yazdir(c.applicationContext, synchronized(kilit) { ++nesil })
    }

    /** Kullanıcının mesajı düzenlenebilir (3.5.0, K92; 3.7.0, K94: hepsi); sonrasında ağır söz cevabı varsa düzenlenmez. */
    fun duzeltilebilir(m: Mesaj): Boolean = durum.yazilan == null && m.rol == Rol.BEN && durum.mesajlar.none { it.sira > m.sira && it.etiket.startsWith(AGIR) }

    /** Mesajın eski hali ve cevabı silinir, yenisi gönderilir. Eski halinden alınan söz, yenisinde geçmiyorsa unutulur. */
    fun duzelt(c: Context, m: Mesaj, ham: String) {
        val metin = ham.trim().take(EN_UZUN_YAZI)
        if (metin.isEmpty() || !duzeltilebilir(m)) return
        val app = c.applicationContext
        val eski = kart(m)?.takeIf { it.second == KABUL && it.first.soz !in metin }?.first
        fun ondan(k: Hafiza.Kayit) = eski != null && k.sohbetId == m.sohbetId && k.tur == eski.tur.ad && k.soz == eski.soz
        durum = durum.copy(mesajlar = durum.mesajlar.filter { it.sira < m.sira }, hata = null, modelGerek = false)
        hatiralar = hatiralar.filterNot(::ondan)
        vtIsi({
            val g = gecmisi(app)
            g.kes(m.sohbetId, m.sira)
            // İlk mesaj düzeltilince ad da değişir; kullanıcının kendi verdiği ad kalır.
            if (m.sira == 0 && g.sohbet(m.sohbetId)?.baslik == SohbetGecmisi.baslikYap(m.metin)) g.yenidenAdlandir(m.sohbetId, SohbetGecmisi.baslikYap(metin))
            if (eski != null) Hafiza(vt(app)).let { h -> h.liste().filter(::ondan).forEach { h.sil(it.id) } }
        }) { if (eski != null) hafizayiOku(app) }
        gonder(app, metin)
    }

    /** Son cevap Mim'in kendi yazdığıysa ya da son mesaj cevapsızsa yeniden yazdırılabilir. */
    fun yenidenYazilabilir(): Boolean {
        val son = durum.mesajlar.lastOrNull() ?: return false
        return durum.yazilan == null && (son.rol == Rol.BEN || son.etiket.isEmpty() && durum.mesajlar.getOrNull(durum.mesajlar.size - 2)?.rol == Rol.BEN)
    }

    fun yenidenYaz(c: Context) {
        if (!yenidenYazilabilir()) return
        val app = c.applicationContext
        durum.mesajlar.last().takeIf { it.rol == Rol.MODEL }?.let { m ->
            durum = durum.copy(mesajlar = durum.mesajlar.dropLast(1))
            vtIsi({ gecmisi(app).kes(m.sohbetId, m.sira) })
        }
        yeniden(app)
    }

    private fun sistem(d: Durum, kitap: String?, agirGecti: Boolean): String {
        // Bu konuşmada söylenen zaten geçmiştedir; kart onaylanınca sistem metni değişip baştan işlenmesin.
        val h = hatiralar.filter { it.sohbetId == null || it.sohbetId != d.sohbet?.id }
        val soz = h.filter { it.tur == HafizaTuru.SOZ.ad }.takeLast(4)
        val hedef = h.filter { it.tur == HafizaTuru.HEDEF.ad }.takeLast(4)
        val diger = h.filter { it !in soz && it.tur != HafizaTuru.SOZ.ad && it.tur != HafizaTuru.HEDEF.ad }.takeLast(6)
        return KonusIstemi.sistem(
            (hedef + soz + diger).map { KonusIstemi.Hatira(HafizaTuru.of(it.tur), it.metin, it.olusturma, it.durum) },
            kitap, d.sohbet?.olusturma ?: System.currentTimeMillis(), agirGecti, EZBER_YERI, yollar,
        )
    }

    private fun kitap(app: Context): String? = runCatching {
        vt(app).tek("SELECT b.title, p.page_no FROM position p JOIN book b ON b.id=p.book_id WHERE b.archived_at IS NULL ORDER BY p.updated_at DESC LIMIT 1") { "${it.metin(0)} (s. ${it.int(1)})" }
    }.getOrNull()

    private fun ezber(app: Context): String? = runCatching {
        val e = Ezber(vt(app))
        val bugun = EzberDefteri.bugun()
        EzberOzeti.yaz(e.gun(bugun, EzberDefteri.ESKI_SINIR), e.liste().size, bugun, e.calisilanGun(bugun))
    }.getOrNull()

    /** Yeni konuşmanın sistem metni önceden işlenir; hiçbir şey yazılmaz. */
    private fun isit(app: Context) {
        if (durum.mesajlar.isNotEmpty() || durum.yazilan != null) return
        val d = durum
        val h = sistemHazir(app, d)
        val (no, kes) = synchronized(kilit) { nesil to kesim }
        fun surer() = synchronized(kilit) { kes == kesim }
        isci.execute {
            // Mesaj gelmişse aynı işi cevap zaten yapar. Başlamış hazırlık sürer: cevap onun üstünden devam eder.
            if (synchronized(kilit) { nesil } != no) return@execute
            runCatching {
                val k = Modeller.model(app, ModelRolu.DIL) ?: return@runCatching
                dil(app, k, ::surer) { m ->
                    synchronized(kilit) {
                        if (kes != kesim) return@dil
                        m.surdur()
                        yazan = m
                    }
                    try {
                        m.yaz(listOf(DilModeli.Mesaj(DilModeli.Rol.SISTEM, h()), DilModeli.Mesaj(DilModeli.Rol.KULLANICI, "Merhaba")), 0)
                    } finally {
                        synchronized(kilit) { yazan = null }
                    }
                }
            }
        }
    }

    /** Ana iş parçacığındaki durumla kurulur; kitap adı ve ezber özeti arka planda okunur. */
    private fun sistemHazir(app: Context, d: Durum): () -> String {
        val agirGecti = d.mesajlar.takeLast(12).any { it.etiket.startsWith(AGIR) }
        val kalip = sistem(d, KITAP_YERI, agirGecti)
        return {
            fun koy(metin: String, yer: String, deger: String?) = if (deger != null) metin.replace(yer, deger) else metin.lineSequence().filter { yer !in it }.joinToString("\n")
            koy(koy(kalip, KITAP_YERI, kitap(app)), EZBER_YERI, ezber(app))
        }
    }

    private fun yazdir(app: Context, no: Int, hatirlansin: Boolean = true, yarim: Mesaj? = null) {
        val d = durum
        val sohbet = d.sohbet ?: return
        val sistem = sistemHazir(app, d)
        isci.execute {
            var ham = ""
            var kesildi = false
            var hata: Throwable? = null
            var model: ModelKaydi? = null
            val bas = SystemClock.elapsedRealtime()
            val pil = PilOlcumu(app)
            var acildi = 0L
            var ilkParca = 0L
            var acildiMi = false
            fun gecerli() = synchronized(kilit) { no == nesil }
            if (!gecerli()) return@execute
            try {
                val k = Modeller.model(app, ModelRolu.DIL) ?: throw ModelYok()
                model = k
                // Eski sözler son mesajın önüne konur; sistem metni değişmez, işlenmiş baş yeniden işlenmez (3.4.0, K90).
                val hatirlanan = d.mesajlar.lastOrNull { it.rol == Rol.BEN }?.takeIf { hatirlansin && d.mesajlar.takeLast(12).none { m -> m.etiket.startsWith(AGIR) } }
                    ?.let { HatirlamaServisi.not(app, it.metin, sohbet.id) }
                var sinir = ((k.tarif.baglam - AYRILAN) * HARF_BELIRTEC).toInt().coerceAtLeast(1200)
                var deneme = 0
                while (true) {
                    if (!Modeller.aktifMi(k)) throw ModelYok()
                    ham = yarim?.metin.orEmpty()
                    try {
                        val istem = listOf(DilModeli.Mesaj(DilModeli.Rol.SISTEM, sistem())) + KonusGecmisi.modele(d.mesajlar, sinir).let { KonusGecmisi.notla(it, hatirlanan) } + listOfNotNull(yarim?.let { DilModeli.Mesaj(DilModeli.Rol.MODEL, it.metin) })
                        var son = 0L
                        dil(app, k, { acildiMi = true; gecerli() }) { m ->
                            if (acildiMi && acildi == 0L) acildi = SystemClock.elapsedRealtime() - bas
                            synchronized(kilit) {
                                if (no != nesil) throw ModelHatasi("Durduruldu.", durduruldu = true)
                                m.surdur()
                                yazan = m
                            }
                            try {
                                m.yaz(istem, CEVAP_BELIRTEC, SICAKLIK, akis = { b ->
                                    ham += String(b, Charsets.UTF_8)
                                    if (ilkParca == 0L) ilkParca = SystemClock.elapsedRealtime() - bas
                                    parca++
                                    val s = KonusKurallari.sizinti(ham)
                                    if (s >= 0) kesildi = true
                                    val simdi = System.nanoTime()
                                    if (!kesildi && simdi - son > 60_000_000L) {
                                        son = simdi
                                        val g = KonusGecmisi.gosterilecek(ham)
                                        ana.post { if (gecerli() && durum.sohbet?.id == sohbet.id && durum.yazilan != null) durum = durum.copy(yazilan = g) }
                                    }
                                    !kesildi && gecerli()
                                })
                            } finally {
                                synchronized(kilit) { yazan = null }
                            }
                        }
                        break
                    } catch (t: ModelHatasi) {
                        if (kesildi || !gecerli()) break
                        // Aynı modeli kullanan başka bir iş kesilince bu da kesilmiş olabilir; uzun geçmiş yarıya iner.
                        if (++deneme >= 3) throw t
                        if (!t.durduruldu) sinir /= 2
                    }
                }
            } catch (t: Throwable) {
                hata = t
                if (t !is ModelYok) Log.e(ETIKET, "Cevap yazılamadı", t)
            }
            // Durdurulduysa ekranı ve kaydı [durdur] kapattı.
            if (!synchronized(kilit) { (no == nesil).also { if (it) bitenNesil = no } }) return@execute
            val s = KonusKurallari.sizinti(ham)
            val metin = KonusKurallari.temizle(if (s >= 0) ham.substring(0, s) else ham)
            if (hata !is ModelYok) Sistem.olay(
                app, if (hata == null) "MIM_CEVAP" else "MIM_CEVAPSIZ",
                mapOf("acilis_sn" to acildi / 1000, "ilk_sn" to ilkParca / 1000, "sure_sn" to (SystemClock.elapsedRealtime() - bas) / 1000, "parca" to parca.toLong(), "bos_ram_mb" to bosBellek(app)) +
                    (pil.mah()?.let { mapOf("mah" to it) } ?: emptyMap()),
            )
            val sonra: (Mesaj?) -> Unit = { m ->
                cevapGoster(sohbet.id, m)
                // Bu arada durdurulduysa ya da yeni mesaj yazıldıysa onun durumuna dokunulmaz.
                if (synchronized(kilit) { no == nesil }) surdurulen = null.also { durum = durum.copy(
                    yazilan = null, modelGerek = hata is ModelYok,
                    hata = when {
                        hata is ModelYok -> "Dil modeli pasif."
                        hata != null -> (hata as? ModelHatasi)?.message ?: "Cevap yazılamadı."
                        m == null -> "Boş cevap geldi."
                        else -> null
                    },
                ) }
                HatirlamaServisi.hazirla(app)
            }
            when {
                // Yarım cevap hata yüzünden kaybolmaz.
                yarim != null -> uzat(app, yarim, if (hata == null) metin else yarim.metin, if (hata == null) SohbetGecmisi.Durum.BITTI else SohbetGecmisi.Durum.DURDURULDU, sonra)
                hata != null -> ana.post { sonra(null) }
                metin.isNotEmpty() -> cevapYaz(app, sohbet.id, metin, SohbetGecmisi.Durum.BITTI, model?.ad.orEmpty(), sonra)
                s >= 0 -> vtIsi({ gecmisi(app).let { g -> if (g.sohbet(sohbet.id) == null) null else g.ekle(sohbet.id, Rol.MODEL, KIP, SOR_METNI, etiket = SOR) } }, sonra)
                else -> ana.post { sonra(null) }
            }
        }
    }

    private fun sozVar(app: Context, sohbetId: String) = Hafiza(vt(app)).liste().any { it.sohbetId == sohbetId && it.tur == HafizaTuru.SOZ.ad }

    private class ModelYok : Exception()

    const val BEKLIYOR = "bekliyor"
    const val KABUL = "kabul"
    const val RET = "ret"
    const val EN_UZUN_YAZI = 2000
    private const val EN_COK_KITAP = 8
    private const val KIP = "sohbet"
    private const val SOR_METNI = "Bunu ben cevaplamam, kitaplarına bakalım."
    private const val KITAP_YERI = "\u0001"
    private const val EZBER_YERI = "\u0002"
    private const val CEVAP_BELIRTEC = 350
    private const val SICAKLIK = 0.7f
    /** Sistem metni ve cevap için ayrılan belirteç; geri kalanı geçmişindir. */
    private const val AYRILAN = 1900
    private const val HARF_BELIRTEC = 2.4f
    private const val ETIKET = "MehazKonus"
}
