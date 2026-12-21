package tr.mehaz.app.kutuphane

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import tr.mehaz.app.core.database.kitap.BelgeMetni
import tr.mehaz.app.core.database.kitap.IcindekilerSatiri
import tr.mehaz.app.core.database.kitap.IptalEdildi
import tr.mehaz.app.core.database.kitap.KitapDosyasiHatasi
import tr.mehaz.app.core.pdf.PdfAcilamadi
import tr.mehaz.app.core.pdf.PdfBelgesi
import tr.mehaz.app.core.pdf.PdfCozucu
import tr.mehaz.app.core.pdf.PdfParolali
import java.io.File
import java.io.IOException

/** PDF şifreli; açmak için parola gerekir. */
class SifreliPdf : Exception("Şifreli PDF")

/**
 * PDF'in metin katmanını okur (Paket A2, K74). Asıl yol pdfium + [PdfCozucu]: satırlar geometriden kurulur,
 * harekeler harfine bağlanır, eski Arapça kodlamalar çözülür, çözülemeyen yazı tipi "okunamadı" işaretlenir;
 * yer imleri içindekiler, sayfa etiketleri basılı sayfa numarası olur. Yerel kütüphane yüklenemezse (beklenmez)
 * Android'in kendi PDF motoruna (PdfRenderer, 2.4.0 yolu) düşülür. Ağ yok; taranmış sayfa boş döner, OCR'ı [PdfOcr] yapar.
 */
object PdfMetni {

    /** Okuma sonucu: kitap biçimine çevrilecek girdi ve rapor için sayılar. */
    class Okunan(
        val girdi: BelgeMetni.PdfGirdisi,
        /** Çözülen (eski kodlamalı) yazı tipi adları. */
        val cozulenYaziTipi: List<String>,
        /** Okunamayan yazı tipi adları. */
        val okunamayanYaziTipi: List<String>,
        /** Yedek motor kullanıldıysa true (Arapça onarımı ve yer imi yok). */
        val yedekMotor: Boolean,
        /** pdfium çözümü (satır kutuları ve sayfa boyutları; OCR bunları kullanır). Yedek motorda null. */
        val cozum: PdfCozucu.Sonuc? = null,
    ) {
        val sayfaSayisi get() = girdi.sayfalar.size
        /** Sayfanın düz metni (künye, dil ve boş sayfa sayımı için). */
        fun sayfaMetni(i: Int) = girdi.sayfalar[i].joinToString("\n") { it.metin }
    }

    fun sayfaSayisi(dosya: File, parola: String? = null): Int = try {
        PdfBelgesi.ac(dosya, parola).use { it.sayfaSayisi }
    } catch (e: LinkageError) {
        Log.w(ETIKET, "pdfium yüklenemedi; Android PDF motoru kullanılacak", e)
        renderer(dosya) { it.pageCount }
    } catch (e: PdfParolali) {
        throw SifreliPdf()
    } catch (e: PdfAcilamadi) {
        throw KitapDosyasiHatasi(e.message ?: "PDF açılamadı.")
    }

    /** [ilerleme] okunan sayfa sayısıyla çağrılır. */
    /** [ogretmen]: Arapça yazı tiplerini OCR ile denetleyip gerekirse glif tablosu öğrenmek için (Görev 11.4). */
    fun oku(
        dosya: File, iptalMi: () -> Boolean, ilerleme: (okunan: Int, toplam: Int) -> Unit,
        ogretmen: ((PdfBelgesi) -> tr.mehaz.app.core.pdf.Ogretmen)? = null,
        /** Parolalı PDF'in parolası (Görev 11.5); yalnız bu okumada kullanılır, saklanmaz. */
        parola: String? = null,
    ): Okunan {
        val belge = try {
            PdfBelgesi.ac(dosya, parola)
        } catch (e: LinkageError) {
            Log.w(ETIKET, "pdfium yüklenemedi; Android PDF motoru kullanılacak", e)
            return yedek(dosya, iptalMi, ilerleme)
        } catch (e: PdfParolali) {
            throw SifreliPdf()
        } catch (e: PdfAcilamadi) {
            throw KitapDosyasiHatasi(e.message ?: "PDF açılamadı.")
        }
        val sonuc = try {
            belge.use { b ->
                val og = ogretmen?.invoke(b)
                try {
                    PdfCozucu(PdfCozucu.kaynak(b), og).coz(iptalMi, ilerleme)
                } finally {
                    (og as? java.io.Closeable)?.close()
                }
            }
        } catch (e: InterruptedException) {
            throw IptalEdildi()
        }
        val sayfalar = sonuc.sayfalar.map { s -> s.satirlar.map { satiri(it) } }
        val yerImleri = sonuc.icindekiler.map { IcindekilerSatiri(it.duzey, it.baslik, it.sayfa + 1) }
        val etiketler = sonuc.etiketler?.mapIndexed { i, e -> e ?: (i + 1).toString() }
        return Okunan(
            // 3.0.0 (11.6): öğrenilmiş yazı tipi tablosuyla çözülen sayfa OCR türevidir: "OCR – kontrol edilmedi".
            BelgeMetni.PdfGirdisi(sayfalar, yerImleri, etiketler, ocrGuveni = sonuc.sayfalar.map { it.ogrenmeGuveni }.takeIf { l -> l.any { it != null } }),
            sonuc.rapor.cozulenYaziTipleri, sonuc.rapor.okunamazYaziTipleri, yedekMotor = false, cozum = sonuc,
        )
    }

    fun satiri(s: PdfCozucu.PdfSatiri) = BelgeMetni.PdfSatiri(s.metin, s.baslik, s.paragrafBasi)

    /** 2.4.0 yolu: Android'in PDF motoru (satır sınırları kaba, Arapça onarımı yok). */
    private fun yedek(dosya: File, iptalMi: () -> Boolean, ilerleme: (okunan: Int, toplam: Int) -> Unit): Okunan = renderer(dosya) { r ->
        val toplam = r.pageCount
        val sonuc = ArrayList<String>(toplam)
        for (i in 0 until toplam) {
            if (iptalMi()) throw IptalEdildi()
            val sayfa = r.openPage(i)
            try {
                sonuc += runCatching { sayfa.textContents.joinToString("\n") { it.text } }.getOrDefault("")
            } finally {
                sayfa.close()
            }
            if (i % 5 == 4 || i == toplam - 1) ilerleme(i + 1, toplam)
        }
        val sayfalar = sonuc.map { m -> BelgeMetni.temizle(m).replace('\u000C', '\n').split('\n').map { BelgeMetni.PdfSatiri(it) } }
        Okunan(BelgeMetni.PdfGirdisi(sayfalar), emptyList(), emptyList(), yedekMotor = true)
    }

    private fun <T> renderer(dosya: File, blok: (PdfRenderer) -> T): T {
        val pfd = ParcelFileDescriptor.open(dosya, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            val r = try {
                PdfRenderer(pfd)
            } catch (e: SecurityException) {
                throw SifreliPdf()
            } catch (e: IOException) {
                throw KitapDosyasiHatasi("PDF açılamadı; dosya bozuk ya da desteklenmeyen biçimde olabilir.")
            }
            try {
                return blok(r)
            } finally {
                r.close()
            }
        } finally {
            pfd.close()
        }
    }

    private const val ETIKET = "MehazPdf"
}
