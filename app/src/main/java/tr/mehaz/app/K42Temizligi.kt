package tr.mehaz.app

import android.content.Context
import java.io.File

/**
 * K42 (Görev T.1 b): Hıfz, Kur'an metni ve tilavet kaldırıldı. Telefonda kalan `hifz.db`
 * (yalnız yeniden yüklenebilir Kur'an metni ve tilavet kaydı), tilavet ses dosyaları ve tilavet
 * ayarı bir kez silinir. Kitaplara, Defterim'e ve ayarlara dokunulmaz.
 */
object K42Temizligi {
    private const val PREFS = "mehaz_temizlik"
    private const val ANAHTAR = "k42_hifz_silindi"

    /** Silinecek yollar `files/` altına göredir. */
    val dosyalar = listOf("hifz.db", "hifz.db-wal", "hifz.db-shm", "hifz.db-journal")
    const val KLASOR = "tilavet"

    fun calistir(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(ANAHTAR, false)) return
        val kok = context.filesDir
        sil(kok)
        context.deleteSharedPreferences("hifz_tilavet")
        // Bayrak yalnız gerçekten silindiyse yazılır; silinemediyse sonraki açılışta yeniden denenir.
        if (kaldi(kok)) return
        prefs.edit().putBoolean(ANAHTAR, true).apply()
    }

    /** Test edilebilir çekirdek: [kok] altındaki Hıfz dosyalarını ve tilavet klasörünü siler. */
    fun sil(kok: File) {
        dosyalar.forEach { File(kok, it).delete() }
        File(kok, KLASOR).deleteRecursively()
    }

    fun kaldi(kok: File): Boolean = dosyalar.any { File(kok, it).exists() } || File(kok, KLASOR).exists()
}
