package tr.mehaz.app.mim

import android.content.Context
import android.util.Log

/**
 * Sor'un arama yöntemi ayarı (1.24.1, K67; 1.25.0 yöntem seçimi): [AramaOlcumu.Yontem] — eski sıralama, yeni
 * sıralama, yeni + sözlük ve ölçümle seçilecek ayarlı biçimleri. Varsayılan eski sıralama; Ayarlar › Arama
 * ölçümü'nden seçilir ya da ölçümden sonra "En iyisini Sor'da kullan". Cihazda kalır (kullanıcı tercihi; yedeğe girmez).
 */
object AramaAyari {
    private const val PREFS = "arama_ayari"
    private const val YONTEM = "yontem"
    /** 1.24.1 anahtarları (yontem yoksa bunlardan okunur). */
    private const val YENI = "yeni_siralama"
    private const val SOZLUK = "sozluk"

    fun secili(context: Context): AramaOlcumu.Yontem {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        AramaOlcumu.Yontem.adla(p.getString(YONTEM, null))?.let { return it }
        val yeni = p.getBoolean(YENI, false)
        return when {
            yeni && p.getBoolean(SOZLUK, false) -> AramaOlcumu.Yontem.SOZLUK
            yeni -> AramaOlcumu.Yontem.YENI
            else -> AramaOlcumu.Yontem.ESKI
        }
    }

    fun yaz(context: Context, y: AramaOlcumu.Yontem) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(YONTEM, y.name).apply()
    }

    /** Ayara göre yöntem (Sor). */
    fun yontem(context: Context): KaynakBulucu.Yontem = yontem(context, secili(context))

    /** [ayrinti]: ölçümde kanal izi ve ham anlam araması. */
    fun yontem(context: Context, y: AramaOlcumu.Yontem, ayrinti: Boolean = false): KaynakBulucu.Yontem =
        KaynakBulucu.Yontem(
            yeni = y.yeni,
            sozluk = if (y.yeni && y.sozluk) sozlukYukle(context) else null,
            arapcaAday = y.arapcaAday,
            enCokAday = y.enCokAday,
            sorguBasina = y.sorguBasina,
            siralama = y.siralama,
            ayrinti = ayrinti,
        )

    @Volatile private var onbellek: Sozluk? = null

    /** Sözlük varlıktan bir kez okunur (≈0,7 MB); okunamazsa null (arama sözlüksüz sürer). */
    fun sozlukYukle(context: Context): Sozluk? {
        onbellek?.let { return it }
        return synchronized(this) {
            onbellek ?: runCatching {
                Sozluk.oku(context.applicationContext.assets.open(Sozluk.VARLIK).bufferedReader(Charsets.UTF_8).use { it.readText() })
            }.onFailure { Log.e("AramaAyari", "sözlük okunamadı", it) }.getOrNull()?.also { onbellek = it }
        }
    }
}
