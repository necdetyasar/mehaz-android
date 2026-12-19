package tr.mehaz.app.mim

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.BuildConfig
import tr.mehaz.app.anlam.AnlamMotoru
import tr.mehaz.app.mim.AramaOlcumu.Soru
import tr.mehaz.app.mim.AramaOlcumu.Sonuc
import tr.mehaz.app.mim.AramaOlcumu.Yontem
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Arama ölçümünü çalıştırır (1.24.1, K67; 1.25.0 kanal izi, yöntem seçimi, geçmiş): her soru seçilen yöntemlerle,
 * bütün kütüphanede (arşiv hariç) aranır; Sor ile aynı arama ve sıralama yolu ([KaynakBulucu.bul],
 * [KaynakBulucu.sirala]); ölçümde ayrıca kanal izi ve ham anlam araması. Model metin yazmaz. Sorular ve ölçüm
 * geçmişi (yalnız sayılar) cihazda saklanır; sonuçlar yalnız bellekte.
 */
object AramaOlcumuIsi {
    private const val PREFS = "arama_olcumu"
    private const val SORULAR = "sorular"
    private const val GECMIS = "gecmis"
    private const val ETIKET = "AramaOlcumu"

    var sorular: List<Soru> by mutableStateOf(emptyList())
        private set
    /** Yöntem başına, soru sırasıyla sonuçlar (henüz ölçülmeyen null). */
    var sonuclar: Map<Yontem, List<Sonuc?>> by mutableStateOf(emptyMap())
        private set
    /** Sürerken ilerleme yazısı; boştayken null. */
    var ilerleme: String? by mutableStateOf(null)
        private set
    /** Ölçülecek yöntemler (ekrandan seçilir). */
    var secilenler: Set<Yontem> by mutableStateOf(Yontem.VARSAYILAN_OLCUM)
    /** Ölçüm geçmişi (en yeni sonda). */
    var gecmis: List<AramaOlcumu.Gecmis> by mutableStateOf(emptyList())
        private set
    /** Son ölçümün anlam modeli adı (yoksa null). */
    var model: String? by mutableStateOf(null)
        private set
    @Volatile private var iptal = false
    private val isci = Executors.newSingleThreadExecutor { r -> Thread(r, "arama-olcumu") }
    private var yuklendi = false

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun yukle(context: Context) {
        if (yuklendi) return
        yuklendi = true
        sorular = AramaOlcumu.oku(prefs(context).getString(SORULAR, null))
        gecmis = AramaOlcumu.gecmisOku(prefs(context).getString(GECMIS, null))
    }

    fun kaydet(context: Context, l: List<Soru>) {
        sorular = l
        sonuclar = emptyMap()
        prefs(context).edit().putString(SORULAR, AramaOlcumu.yaz(l)).apply()
    }

    fun gecmisiSil(context: Context) {
        gecmis = emptyList()
        prefs(context).edit().remove(GECMIS).apply()
    }

    fun durdur() {
        iptal = true
    }

    /**
     * [eserler]: kitap kimliğinden (eser adı, müellif); [arapcaKitaplar]: Arapça kitap kimlikleri (özette Arapça
     * cevaplı sorular). Sürüyorsa yeniden başlamaz.
     */
    fun olc(context: Context, eserler: Map<String, Pair<String, String?>>, arapcaKitaplar: Set<String>) {
        if (ilerleme != null || sorular.isEmpty() || secilenler.isEmpty()) return
        val app = context.applicationContext
        val l = sorular
        val yontemler = Yontem.entries.filter { it in secilenler }
        iptal = false
        sonuclar = yontemler.associateWith { List<Sonuc?>(l.size) { null } }
        ilerleme = "Başlıyor…"
        model = runCatching { AnlamMotoru.etkin(app)?.manifest?.name }.getOrNull()
        isci.execute {
            var tamam = false
            try {
                val eserBilgisi = { id: String -> eserler[id] ?: ("Bilinmeyen eser" to null) }
                for (y in yontemler) {
                    val yontem = AramaAyari.yontem(app, y, ayrinti = true)
                    for ((i, s) in l.withIndex()) {
                        if (iptal) return@execute
                        ilerleme = "${y.ad} · soru ${i + 1}/${l.size}"
                        val r = olcBir(app, s, yontem, eserBilgisi)
                        sonuclar = sonuclar + (y to sonuclar[y].orEmpty().toMutableList().also { it[i] = r })
                    }
                }
                tamam = true
            } catch (t: Throwable) {
                Log.e(ETIKET, "ölçüm", t)
            } finally {
                if (tamam) gecmiseYaz(app, l, arapcaKitaplar)
                ilerleme = null
                iptal = false
            }
        }
    }

    private fun gecmiseYaz(app: Context, l: List<Soru>, arapcaKitaplar: Set<String>) {
        val tarih = LocalDate.now().toString()
        val yeni = sonuclar.map { (y, r) ->
            val o = AramaOlcumu.ozet(l, r, { it in arapcaKitaplar })
            AramaOlcumu.Gecmis(tarih, BuildConfig.VERSION_NAME, model ?: "anlam modeli yok", y.name, l.size, o.ilkBes, o.beklenenli, o.mrr, o.kontrolDogru, o.kontrol)
        }
        gecmis = (gecmis + yeni).takeLast(AramaOlcumu.GECMIS_EN_COK)
        prefs(app).edit().putString(GECMIS, AramaOlcumu.gecmisYaz(gecmis)).apply()
    }

    private fun olcBir(app: Context, s: Soru, yontem: KaynakBulucu.Yontem, eserBilgisi: (String) -> Pair<String, String?>): Sonuc {
        val t0 = System.nanoTime()
        return try {
            val istek = IstekTuru.coz(s.soru)
            val b = if (istek.tur == IstekTuru.TAHRIC) {
                KaynakBulucu.tahric(app, istek.sorgu, null, eserBilgisi, { iptal })
            } else {
                KaynakBulucu.bul(app, istek.sorgu, null, eserBilgisi, { iptal }, yontem = yontem)
            }
            val ms = (System.nanoTime() - t0) / 1_000_000
            if (b.zamanAsimi) return Sonuc(null, 0, 0, false, sureMs = ms, hata = "arama çok uzun sürdü")
            val sirali = KaynakBulucu.sirala(b, istek.tur, istek.sorgu)
            AramaOlcumu.degerlendir(s, sirali, b.kaynaklar, iz(b), ms, b.kanal)
        } catch (t: Throwable) {
            Log.e(ETIKET, "soru", t)
            Sonuc(null, 0, 0, false, sureMs = (System.nanoTime() - t0) / 1_000_000, hata = t.javaClass.simpleName)
        }
    }

    /** Kısa iz: adımlarda aday sayıları, en yakın Arapça benzerlik, sözlük satırları ve atılan terimler. */
    private fun iz(b: KaynakBulucu.Bulgu): String = buildString {
        val iz = b.iz
        append("Türkçe aday ${iz.turkceAday} · Arapça: sözlükle ${iz.sozlukAday}, anlamla ${iz.arapcaAnlamAday}")
        if (!b.yeni) append(" (K65 eşiği)")
        b.enYakinArapca?.let { append(" · en yakın Arapça %.2f".format(Locale.forLanguageTag("tr"), it)) }
        if (!b.anlamVar) append(" · anlam modeli yok")
        if (iz.sozlukSatiri.isNotEmpty()) append("\nSözlük: ").append(iz.sozlukSatiri.joinToString(" · "))
        if (iz.atilanTerim.isNotEmpty()) append("\nAtılan terim (kütüphanede yok ya da çok sık): ").append(iz.atilanTerim.joinToString("، "))
    }

    /** Sonuç tablosu (CSV) — kullanıcının seçtiği dosyaya yazılır. */
    fun csv(): String = AramaOlcumu.csvYaz(sorular, sonuclar, model)
}
