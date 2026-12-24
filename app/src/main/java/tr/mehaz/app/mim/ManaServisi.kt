package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import tr.mehaz.app.core.database.arama.SayfaMetni
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.motor.DilModeli
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Okuyucuda seçilen Arapçanın kırık manası (3.2.0, K82; 3.7.0, K94: yalnız kırık mana, durunca kaldığı yerden sürer).
 * Karttaki Arapça her zaman seçilen metindir ([KirikMana.hizala]); model metni kaynak sayılmaz.
 */
object ManaServisi {
    /** [satirlar] null: sırası gelmedi; boş: model bu parçayı ibarelere ayıramadı. */
    data class Parca(val arapca: String, val satirlar: List<KirikMana.Satir>? = null)

    data class Durum(
        val metin: String,
        val parcalar: List<Parca>,
        /** Sayfa OCR ile okundu, kontrol edilmedi. */
        val ocr: Boolean = false,
        /** Seçim, veritabanındaki sayfa metninde harfi harfine bulundu. */
        val sayfadaVar: Boolean = true,
        /** Süren iş; bitince null. */
        val asama: String? = "Hazırlanıyor",
        /** Bitiş sebebi başarı değilse. */
        val not: String? = null,
    ) {
        val biten: Int get() = parcalar.count { it.satirlar != null }
        val bitti: Boolean get() = asama == null && biten == parcalar.size
    }

    const val EN_COK_HARF = 400
    private const val BELIRTEC = 800

    private val nesil = AtomicInteger()
    private val isci = Executors.newSingleThreadExecutor { Thread(it, "mim-mana").apply { isDaemon = true } }
    private val ana = Handler(Looper.getMainLooper())
    private val kesilsin = Any()
    private var yazan: DilModeli? = null

    /** Yarıda kesilen parça ve modelin o ana kadar yazdığı; [kesilsin] altında. */
    private var yarim: Pair<String, String>? = null

    fun birak() {
        nesil.incrementAndGet()
        synchronized(kesilsin) { yazan?.durdur() }
    }

    /** [yayinla] ana iş parçacığında, her adımda çağrılır. [onceki]: durdurulan iş; biten kısımlar yeniden yazılmaz. */
    fun baslat(c: Context, kitap: String, sayfaNo: Int, metin: String, onceki: Durum? = null, yayinla: (Durum) -> Unit) {
        val app = c.applicationContext
        birak()
        val no = nesil.get()
        if (onceki == null) synchronized(kesilsin) { yarim = null }
        var d = onceki?.copy(asama = "Hazırlanıyor", not = null) ?: Durum(metin, KirikMana.parcala(metin).map { Parca(it) })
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
                gonder(d.copy(asama = null, not = "Dil modeli pasif."))
                return@sirada
            }
            isci.execute {
                if (no != nesil.get()) return@execute
                try {
                    for (i in d.parcalar.indices) {
                        if (d.parcalar[i].satirlar != null) continue
                        val arapca = d.parcalar[i].arapca
                        gonder(d.copy(asama = "Yazılıyor"))
                        val satirlar = KirikMana.hizala(arapca, yaz(app, dil, arapca, no)).orEmpty()
                        gonder(d.copy(parcalar = d.parcalar.mapIndexed { j, p -> if (j == i) p.copy(satirlar = satirlar) else p }))
                    }
                    gonder(d.copy(asama = null))
                } catch (t: Throwable) {
                    if (no != nesil.get()) return@execute
                    if ((t as? ModelHatasi)?.durduruldu != true) Log.e(ETIKET, "Mana verilemedi", t)
                    gonder(d.copy(asama = null, not = (t as? ModelHatasi)?.message ?: "Mana verilemedi."))
                }
            }
        }
    }

    private fun yaz(app: Context, dil: ModelKaydi, arapca: String, no: Int): String {
        repeat(3) {
            // Parçalar arasında pasif yapılan model yeniden açılmaz.
            if (!Modeller.aktifMi(dil)) throw ModelHatasi("Dil modeli pasif.")
            // Yalnız bitmiş satırlardan sürer: yarım satırın devamı bozuk olabilir.
            val bas = synchronized(kesilsin) { yarim }?.takeIf { it.first == arapca }?.second.orEmpty().let { it.substring(0, it.lastIndexOf('\n') + 1) }
            val yazilan = StringBuilder(bas)
            try {
                val kalan = Motorlar.dil(app, dil) { m ->
                    synchronized(kesilsin) {
                        if (no != nesil.get()) throw ModelHatasi("Durduruldu.", durduruldu = true)
                        m.surdur()
                        yazan = m
                    }
                    try {
                        m.yaz(MimIstemleri.kirikMana(arapca, bas).map { DilModeli.Mesaj(it.first, it.second) }, BELIRTEC, akis = { b ->
                            yazilan.append(String(b, Charsets.UTF_8))
                            synchronized(kesilsin) { if (no == nesil.get()) yarim = arapca to yazilan.toString() }
                            no == nesil.get()
                        })
                    } finally {
                        synchronized(kesilsin) { yazan = null }
                    }
                }
                return bas + kalan
            } catch (t: ModelHatasi) {
                // Aynı modeli kullanan Sor bırakılınca bu iş de kesilmiş olabilir; kart açıksa yeniden denenir.
                if (!t.durduruldu || no != nesil.get()) throw t
            }
        }
        throw ModelHatasi("Yarıda kaldı.")
    }

    private const val ETIKET = "MehazMana"
}
