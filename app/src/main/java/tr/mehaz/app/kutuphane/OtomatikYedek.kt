package tr.mehaz.app.kutuphane

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.yedek.YedekKapsami

/**
 * Haftalık yedek (3.5.0, K92): kişisel yedek, kullanıcının seçtiği klasöre. Uygulama açılınca bir hafta geçmişse alınır;
 * uygulama açılmadıkça veri de değişmez. Klasörde bu yolla alınan son [HaftalikYedek.SAKLANAN] yedek kalır, başka dosyaya dokunulmaz.
 */
object OtomatikYedek {
    private const val YARIM = ".yarim"
    /** Açılış yavaşlamasın diye bu kadar beklenir. */
    private const val BEKLE = 30_000L

    private var surum by mutableIntStateOf(0)
    private val ana = Handler(Looper.getMainLooper())
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("yedek", Context.MODE_PRIVATE)

    fun klasor(c: Context): Uri? { surum; return p(c).getString("oto_klasor", null)?.let(Uri::parse) }
    fun hata(c: Context): String? { surum; return p(c).getString("oto_hata", null) }

    /** "Hafızam da": yedeklerin ortak seçimi (elle alınan ve haftalık). */
    fun hafiza(c: Context): Boolean { surum; return p(c).getBoolean("hafiza", false) }
    fun hafizaSec(c: Context, y: Boolean) { p(c).edit().putBoolean("hafiza", y).apply(); surum++ }

    fun klasorAdi(c: Context): String? = klasor(c)?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() }?.substringAfterLast('/')?.substringAfterLast(':')?.ifBlank { "Telefon" }

    fun sec(c: Context, uri: Uri) {
        val app = c.applicationContext
        val izin = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val oldu = runCatching { app.contentResolver.takePersistableUriPermission(uri, izin) }.onFailure { Log.w(ETIKET, "Klasör izni alınamadı", it) }.isSuccess
        if (!oldu) return
        klasor(app)?.takeIf { it != uri }?.let { eski -> runCatching { app.contentResolver.releasePersistableUriPermission(eski, izin) } }
        p(app).edit().putString("oto_klasor", uri.toString()).remove("oto_son").remove("oto_deneme").remove("oto_hata").apply()
        surum++
        dene(app)
    }

    fun kapat(c: Context) {
        val app = c.applicationContext
        klasor(app)?.let { runCatching { app.contentResolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } }
        p(app).edit().remove("oto_klasor").remove("oto_hata").apply()
        surum++
    }

    /** Uygulama öne gelince. */
    fun bak(c: Context) {
        val app = c.applicationContext
        ana.removeCallbacksAndMessages(null)
        ana.postDelayed({ dene(app) }, BEKLE)
    }

    private fun dene(app: Context) {
        val k = klasor(app) ?: return
        val simdi = System.currentTimeMillis()
        if (!HaftalikYedek.vakti(simdi, p(app).getLong("oto_son", 0L), p(app).getLong("oto_deneme", 0L)) || YedekIsi.calisiyor || GeriYuklemeIsi.calisiyor || IceAktarma.calisiyor) return
        p(app).edit().putLong("oto_deneme", simdi).apply()
        Thread({
            val dosya = runCatching {
                val kok = DocumentsContract.buildDocumentUriUsingTree(k, DocumentsContract.getTreeDocumentId(k))
                liste(app, k).filter { it.second.startsWith(HaftalikYedek.ON_EK) && YARIM in it.second }.forEach { sil(app, it.first) }
                DocumentsContract.createDocument(app.contentResolver, kok, "application/octet-stream", yarimAd(simdi))
            }.onFailure { Log.w(ETIKET, "Yedek klasörü açılamadı", it) }.getOrNull()
            ana.post {
                if (dosya == null) yazSonuc(app, "Klasör açılamadı")
                else YedekIsi.baslat(app, YedekKapsami.KISISEL, dosya, hafiza(app)) { tamam -> bitti(app, k, dosya, simdi, tamam) }
            }
        }, "haftalik-yedek").start()
    }

    /** Yazılıp denetlenen dosya asıl adını alır; ancak ondan sonra en eskiler silinir. */
    private fun bitti(app: Context, klasor: Uri, dosya: Uri, simdi: Long, tamam: Boolean) {
        if (!tamam) { ana.post { yazSonuc(app, "Yedek alınamadı") }; return }
        val oldu = runCatching { DocumentsContract.renameDocument(app.contentResolver, dosya, HaftalikYedek.ON_EK + YedekIsi.gun(simdi) + ".zip") }.isSuccess
        if (oldu) runCatching { HaftalikYedek.fazlalar(liste(app, klasor)).forEach { sil(app, it) } }.onFailure { Log.w(ETIKET, "Eski yedek silinemedi", it) }
        ana.post {
            if (oldu) p(app).edit().putLong("oto_son", simdi).apply()
            yazSonuc(app, if (oldu) null else "Yedek alınamadı")
        }
    }

    private fun yarimAd(simdi: Long) = HaftalikYedek.ON_EK + YedekIsi.gun(simdi) + YARIM

    private fun yazSonuc(app: Context, hata: String?) {
        p(app).edit().apply { if (hata == null) remove("oto_hata") else putString("oto_hata", hata) }.apply()
        surum++
    }

    private fun liste(app: Context, k: Uri): List<Pair<Uri, String>> {
        val cocuklar = DocumentsContract.buildChildDocumentsUriUsingTree(k, DocumentsContract.getTreeDocumentId(k))
        val l = ArrayList<Pair<Uri, String>>()
        app.contentResolver.query(cocuklar, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
            while (it.moveToNext()) l += DocumentsContract.buildDocumentUriUsingTree(k, it.getString(0)) to (it.getString(1) ?: "")
        }
        return l
    }

    private fun sil(app: Context, u: Uri) { runCatching { DocumentsContract.deleteDocument(app.contentResolver, u) } }

    private const val ETIKET = "MehazYedek"
}

/** Haftalık yedeğin saf kuralları. */
internal object HaftalikYedek {
    const val ON_EK = "Mehaz-haftalik-"
    const val SAKLANAN = 4
    private const val HAFTA = 7L * 24 * 60 * 60 * 1000
    /** Başarısız olunca aynı gün yeniden denenmez. */
    private const val TEKRAR = 24L * 60 * 60 * 1000

    /** Şimdi yedek alınsın mı. Saat geri alınmışsa da alınır. */
    fun vakti(simdi: Long, son: Long, deneme: Long): Boolean = (simdi - son !in 0 until HAFTA) && (simdi - deneme !in 0 until TEKRAR)

    /** Silinecek eski haftalık yedekler; adları tarihle başladığı için sıralanır. */
    fun <T> fazlalar(l: List<Pair<T, String>>): List<T> = l.filter { it.second.startsWith(ON_EK) && it.second.endsWith(".zip") }.sortedByDescending { it.second }.drop(SAKLANAN).map { it.first }
}
