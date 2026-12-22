package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.AyniMetin
import tr.mehaz.app.core.database.anlam.Ilgililik
import tr.mehaz.app.core.database.arama.SayfaMetni
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.motor.DilModeli
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Okuyucuda seçilen Arapçanın manası (3.2.0, K82). Her parça için model önce toplu manayı, sonra ona bakarak kırık
 * manayı yazar. Karttaki Arapça her zaman seçilen metindir ([KirikMana.hizala]); model metni kaynak sayılmaz.
 */
object ManaServisi {
    /** [satirlar] null: sırası gelmedi; boş: model bu parçayı ibarelere ayıramadı. */
    data class Parca(val arapca: String, val toplu: String? = null, val satirlar: List<KirikMana.Satir>? = null)

    data class Durum(
        val metin: String,
        val parcalar: List<Parca>,
        /** Kullanıcının kitaplarından anlamca yakın yerler. */
        val yerler: List<AnlamDizini.Yer> = emptyList(),
        /** Sayfa OCR ile okundu, kontrol edilmedi. */
        val ocr: Boolean = false,
        /** Seçim, veritabanındaki sayfa metninde harfi harfine bulundu. */
        val sayfadaVar: Boolean = true,
        /** Süren iş; bitince null. */
        val asama: String? = "Hazırlanıyor",
        /** Bitiş sebebi başarı değilse. */
        val not: String? = null,
    ) {
        val biten: Int get() = parcalar.count { it.toplu != null && it.satirlar != null }

        /** Her kısım iki iştir: toplu ve kırık mana. */
        val ilerleme: Float get() = if (parcalar.isEmpty()) 0f else parcalar.sumOf { (if (it.toplu != null) 1 else 0) + (if (it.satirlar != null) 1 else 0) } / (2f * parcalar.size)
    }

    const val EN_COK_HARF = 400
    private const val YAKIN = 4
    private const val TOPLU_BELIRTEC = 300
    private const val KIRIK_BELIRTEC = 500

    private val nesil = AtomicInteger()
    private val isci = Executors.newSingleThreadExecutor { Thread(it, "mim-mana").apply { isDaemon = true } }
    private val ana = Handler(Looper.getMainLooper())
    private val kesilsin = Any()
    private var yazan: DilModeli? = null

    fun birak() {
        nesil.incrementAndGet()
        synchronized(kesilsin) { yazan?.durdur() }
    }

    /** [yayinla] ana iş parçacığında, her adımda çağrılır. */
    fun baslat(c: Context, kitap: String, sayfaNo: Int, metin: String, yayinla: (Durum) -> Unit) {
        val app = c.applicationContext
        birak()
        val no = nesil.get()
        var d = Durum(metin, KirikMana.parcala(metin).map { Parca(it) })
        fun gonder(yeni: Durum) {
            d = yeni
            ana.post { if (no == nesil.get()) yayinla(yeni) }
        }
        gonder(d)
        // Veritabanı işi arama iş parçacığında; bitince model işi kendi iş parçacığında.
        AramaServisi.sirada {
            if (no != nesil.get()) return@sirada
            runCatching {
                KutuphaneDeposu.arama(app).tek("SELECT blocks, ocr FROM page WHERE book_id=? AND no=?", kitap, sayfaNo) { (it.metin(0) ?: "[]") to it.int(1) }
            }.onFailure { Log.w(ETIKET, "Sayfa okunamadı", it) }.getOrNull()?.let { (bloklar, ocr) ->
                gonder(d.copy(ocr = ocr == 1, sayfadaVar = KirikMana.harfler(metin) in KirikMana.harfler(SayfaMetni.cikar(bloklar))))
            }
            val dil = runCatching { Modeller.model(app, ModelRolu.DIL) }.getOrNull()
            if (dil == null) {
                gonder(d.copy(asama = null, not = "Mana için bir Dil modeli gerekli. Ayarlar › Mim'den ekleyebilirsin; model telefonda çalışır, internete çıkmaz."))
                return@sirada
            }
            gonder(d.copy(yerler = runCatching { yakinlar(app, kitap, sayfaNo, metin) }.onFailure { Log.w(ETIKET, "Yakın yer aranamadı", it) }.getOrDefault(emptyList())))
            isci.execute {
                if (no != nesil.get()) return@execute
                try {
                    for (i in d.parcalar.indices) {
                        fun parca(f: (Parca) -> Parca) = d.parcalar.mapIndexed { j, p -> if (j == i) f(p) else p }
                        val arapca = d.parcalar[i].arapca
                        gonder(d.copy(asama = "Toplu mana yazılıyor"))
                        val toplu = MimIstemleri.manayiDenetle(yaz(app, dil, MimIstemleri.topluMana(arapca), TOPLU_BELIRTEC, no))
                            ?: throw ModelHatasi("Bu model bu metne Türkçe mana veremedi. Daha kısa bir yer seçmeyi ya da başka bir Dil modelini dene.")
                        gonder(d.copy(parcalar = parca { it.copy(toplu = toplu) }, asama = "Kırık mana yazılıyor"))
                        val satirlar = KirikMana.hizala(arapca, yaz(app, dil, MimIstemleri.kirikMana(arapca, toplu), KIRIK_BELIRTEC, no))
                        gonder(d.copy(parcalar = parca { it.copy(satirlar = satirlar.orEmpty()) }))
                    }
                    gonder(d.copy(asama = null))
                } catch (t: Throwable) {
                    if (no != nesil.get()) return@execute
                    if ((t as? ModelHatasi)?.durduruldu != true) Log.e(ETIKET, "Mana verilemedi", t)
                    gonder(d.copy(asama = null, not = (t as? ModelHatasi)?.message ?: "Mana şimdi verilemedi. Biraz sonra yeniden dene."))
                }
            }
        }
    }

    private fun yaz(app: Context, dil: ModelKaydi, mesajlar: List<Pair<DilModeli.Rol, String>>, enCok: Int, no: Int): String {
        val l = mesajlar.map { DilModeli.Mesaj(it.first, it.second) }
        repeat(3) {
            try {
                return Motorlar.dil(app, dil) { m ->
                    synchronized(kesilsin) {
                        if (no != nesil.get()) throw ModelHatasi("Durduruldu.", durduruldu = true)
                        m.surdur()
                        yazan = m
                    }
                    try {
                        m.yaz(l, enCok)
                    } finally {
                        synchronized(kesilsin) { yazan = null }
                    }
                }
            } catch (t: ModelHatasi) {
                // Aynı modeli kullanan Sor bırakılınca bu iş de kesilmiş olabilir; kart açıksa yeniden denenir.
                if (!t.durduruldu || no != nesil.get()) throw t
            }
        }
        throw ModelHatasi("Mana yarıda kaldı. Yeniden dene.")
    }

    /** Aynı konudaki yerler yalnız kullanıcıya gösterilir; modele vermek manayı düzeltmedi (K82 ölçümü). */
    private fun yakinlar(app: Context, kitap: String, sayfaNo: Int, metin: String): List<AnlamDizini.Yer> {
        val model = Modeller.aramaModeli(app) ?: return emptyList()
        val dizin = AnlamDizini(KutuphaneDeposu.arama(app))
        if (dizin.durum(model.id).hazirSayfa == 0) return emptyList()
        val sinir = IlgiSiniri.al(app, model, dizin) ?: return emptyList()
        val v = Motorlar.soruVektoru(app, model, metin)
        return listOf("tr", "ar").flatMap { dil ->
            // Seçilen metnin kendisi başka kitapta (kopyada) da olabilir; o ve birbirinin kopyaları gösterilmez.
            val ham = dizin.ara(model.id, v, dil, null, YAKIN * 5)
                .filter { (it.bulgu.kitap != kitap || it.bulgu.sayfaNo != sayfaNo) && !AyniMetin.mi(metin, it.metin) }
            AyniMetin.birlestir(IlgiSuzgeci.suz(ham, metin, null, sinir.al(Ilgililik.Bicim.AR, dil)).kalan).map { it.first }.take(YAKIN / 2)
        }
    }

    private const val ETIKET = "MehazMana"
}
