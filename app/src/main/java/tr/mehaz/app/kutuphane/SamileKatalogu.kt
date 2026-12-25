package tr.mehaz.app.kutuphane

import android.content.Context
import android.content.Intent
import android.net.Uri
import tr.mehaz.app.core.database.kitap.SamileKitabi
import tr.mehaz.app.core.database.kitap.SamileListesi
import java.lang.ref.SoftReference

/**
 * Uygulamayla gelen Şamile kitap listesi (3.8.0, K95). Uygulama internete bağlanmaz: [indir] kitabın adresini
 * telefonun tarayıcısında açar, inen dosyayı kullanıcı ekler. İlk okuma yarım saniye kadar sürebilir; arka planda çağır.
 */
object SamileKatalogu {
    private var onbellek = SoftReference<SamileListesi>(null)

    @Synchronized fun liste(c: Context): SamileListesi =
        onbellek.get() ?: c.assets.open("samile/liste.tsv").use(SamileListesi::oku).also { onbellek = SoftReference(it) }

    /** Kütüphanede (arşivdekiler dahil) olan Şamile kitaplarının numaraları. */
    fun eklenenler(c: Context): Set<Int> = KutuphaneDeposu.yazici.submit<Set<Int>> {
        KutuphaneDeposu.vt(c).sorgu("SELECT DISTINCT source_name FROM book WHERE source_name LIKE '${SamileListesi.KAYNAK}%'") { SamileListesi.kaynakNo(it.metin(0)) }.filterNotNull().toSet()
    }.get()

    /** Tarayıcı açıldı mı. */
    fun indir(c: Context, k: SamileKitabi): Boolean = runCatching {
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SamileListesi.adres(k))).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
