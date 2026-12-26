package tr.mehaz.app.kutuphane

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.util.Locale

/** Seçilen klasördeki eklenebilir dosyalar (K97), alt klasörleriyle, ad sırasında. Arka planda çağrılır. */
object KlasorOkuyucu {
    private val TURLER = setOf("pdf", "epub", "docx", "txt", "md", "html", "jsonl")

    fun kitaplar(c: Context, agac: Uri): List<Pair<String, Uri>> {
        // Dosyalar sırası geldikçe kopyalanır; uygulama kapansa da okunabilsin.
        runCatching { c.contentResolver.takePersistableUriPermission(agac, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val sonuc = ArrayList<Pair<String, Uri>>()
        val bakilacak = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(agac)))
        val bakilan = HashSet<String>()
        while (bakilacak.isNotEmpty()) {
            val k = bakilacak.removeFirst()
            if (!bakilan.add(k)) continue
            val l = ArrayList<Pair<String, Uri>>()
            c.contentResolver.query(
                DocumentsContract.buildChildDocumentsUriUsingTree(agac, k),
                arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE), null, null, null,
            )?.use { s ->
                while (s.moveToNext()) {
                    val id = s.getString(0) ?: continue
                    val ad = s.getString(1) ?: continue
                    if (s.getString(2) == Document.MIME_TYPE_DIR) bakilacak += id
                    else if (eklenir(ad)) l += ad to DocumentsContract.buildDocumentUriUsingTree(agac, id)
                }
            }
            sonuc += l.sortedBy { it.first }
        }
        return sonuc
    }

    internal fun eklenir(ad: String): Boolean = !ad.startsWith(".") && ad.substringAfterLast('.', "").lowercase(Locale.ROOT) in TURLER
}
