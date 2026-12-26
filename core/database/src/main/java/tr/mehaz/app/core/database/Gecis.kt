package tr.mehaz.app.core.database

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Bir şema adımı: [surum]'a geçer. Bir kez yayımlanan geçiş değiştirilmez; yenisi eklenir. */
class Gecis(val surum: Int, val aciklama: String, val uygula: (Veritabani) -> Unit)

/** Veritabanı uygulamanın bildiğinden yeni bir şemada; dokunulmaz (eski sürüme dönüş). */
class SemaYeniHatasi(val dosyadaki: Int, val bilinen: Int) :
    IllegalStateException("Veritabanı şeması $dosyadaki, uygulama en çok $bilinen biliyor")

/**
 * Şema geçişleri (Görev 2.2a, CLAUDE.md: "Şema değişikliği = geçiş + test + öncesinde yedek").
 *
 * - Sürüm `PRAGMA user_version` içindedir; geçişler 1'den başlayarak boşluksuz sıralanır.
 * - İçinde veri olan bir veritabanı yükseltilmeden önce `yedekKlasoru`na kopyası yazılır (tam; çok büyük
 *   kütüphanede kişisel kayıtlar ve katalog); yedek alınamazsa geçiş yapılmaz.
 * - Her geçiş kendi işleminde çalışır; hata olursa o geçiş tamamen geri alınır, sürüm değişmez.
 * - Dosyadaki sürüm bilinenden büyükse hiçbir şey yapılmaz, [SemaYeniHatasi] fırlatılır.
 */
object GecisYoneticisi {

    data class Sonuc(val onceki: Int, val sonraki: Int, val yedek: File?)

    fun uygula(
        vt: Veritabani,
        gecisler: List<Gecis>,
        yedekKlasoru: File? = null,
        saat: () -> Long = System::currentTimeMillis,
        kopyala: (Veritabani, File) -> Unit = { v, hedef -> v.yedekle(hedef) },
    ): Sonuc {
        gecisler.forEachIndexed { i, g ->
            require(g.surum == i + 1) { "Geçişler 1'den boşluksuz sıralı olmalı (${i + 1}. sırada ${g.surum})" }
        }
        val hedef = gecisler.size
        val mevcut = vt.semaSurumu
        if (mevcut > hedef) throw SemaYeniHatasi(mevcut, hedef)
        if (mevcut == hedef) return Sonuc(mevcut, mevcut, null)

        var yedek: File? = null
        if (mevcut > 0 && vt.dosya != null) {
            val klasor = requireNotNull(yedekKlasoru) { "Veri içeren veritabanı yedeksiz yükseltilmez" }
            val damga = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .format(Date(saat()))
            yedek = File(klasor, "${vt.dosya.nameWithoutExtension}-v$mevcut-$damga.db")
            kopyala(vt, yedek)
        }

        for (g in gecisler.drop(mevcut)) {
            vt.islem {
                g.uygula(vt)
                vt.semaSurumu = g.surum
            }
        }
        return Sonuc(mevcut, hedef, yedek)
    }
}
