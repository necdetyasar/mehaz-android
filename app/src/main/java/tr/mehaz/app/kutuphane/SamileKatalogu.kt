package tr.mehaz.app.kutuphane

import android.content.Context
import tr.mehaz.app.core.database.kitap.SamileKitabi
import tr.mehaz.app.core.database.kitap.SamileListesi
import java.lang.ref.SoftReference

/**
 * Uygulamayla gelen Şamile kitap listesi (3.8.0, K95). Kitabı yardımcı uygulama indirir
 * ([IceAktarma.samileEkle]). İlk okuma yarım saniye kadar sürebilir; arka planda çağır.
 */
object SamileKatalogu {
    private var onbellek = SoftReference<SamileListesi>(null)

    @Synchronized fun liste(c: Context): SamileListesi =
        onbellek.get() ?: c.assets.open("samile/liste.tsv").use(SamileListesi::oku).also { onbellek = SoftReference(it) }

    /** Kütüphanede (arşivdekiler dahil) olan Şamile kitaplarının numaraları. */
    fun eklenenler(c: Context): Set<Int> = KutuphaneDeposu.yazici.submit<Set<Int>> {
        KutuphaneDeposu.vt(c).sorgu("SELECT DISTINCT source_name FROM book WHERE source_name LIKE '${SamileListesi.KAYNAK}%'") { SamileListesi.kaynakNo(it.metin(0)) }.filterNotNull().toSet()
    }.get()

    /** Dosyası telefonda duran (kaldırılmış olsa da) kitapların numaraları. */
    fun saklananlar(c: Context): Set<Int> = OzgunDosya.hepsi(c).mapNotNull { it.samile }.toSet()
}
