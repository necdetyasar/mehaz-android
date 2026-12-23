package tr.mehaz.app

import tr.mehaz.app.core.database.yedek.GeriYukleme
import tr.mehaz.app.core.database.yedek.YedekKapsami
import tr.mehaz.app.core.database.yedek.YedekManifesti

/** Geri yüklemenin deneme gösterimi metinleri (Görev 4.2b). Sayılar gerçek plandan; Android'e bağlı değildir. */
object GeriYuklemeMetni {
    private val tr = java.util.Locale.forLanguageTag("tr")
    private fun sayi(n: Int) = java.text.NumberFormat.getIntegerInstance(tr).format(n)

    fun kapsamAdi(k: YedekKapsami) = if (k == YedekKapsami.TAM) "Tam kütüphane" else "Kişisel veri ve katalog"

    fun baslik(m: YedekManifesti, zamanDilimi: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
        val f = java.text.SimpleDateFormat("d MMMM yyyy HH:mm", tr).apply { timeZone = zamanDilimi }
        return listOfNotNull(
            f.format(java.util.Date(m.zaman)),
            m.uygulama.takeIf { it.isNotBlank() }?.let { "Me'haz $it" },
            kapsamAdi(m.kapsam),
        ).joinToString(" · ")
    }

    private fun degisim(ad: String, d: GeriYukleme.Degisim): String? {
        if (d.bos) return null
        val p = listOfNotNull(
            d.eklenecek.takeIf { it > 0 }?.let { "${sayi(it)} eklenecek" },
            d.degisecek.takeIf { it > 0 }?.let { "${sayi(it)} yedektekiyle değişecek" },
            d.silinecek.takeIf { it > 0 }?.let { "${sayi(it)} silinecek" },
        )
        return "$ad: ${p.joinToString(", ")}"
    }

    /** Ne değişeceği, satır satır. Değişiklik yoksa tek satır. */
    fun satirlar(p: GeriYukleme.Plan, ayarDegisecek: Boolean): List<String> {
        val l = ArrayList<String>()
        if (p.kapsam == YedekKapsami.TAM) {
            l += "Kütüphanenin tamamı yedektekiyle değiştirilecek: ${sayi(p.yedek.kitap)} kitap (${sayi(p.yedek.sayfa)} sayfa)."
            degisim("Kitaplar", p.kitap)?.let { l += it }
        } else {
            degisim("Kitap bilgisi", p.kitap.copy(eklenecek = 0))?.let { l += it }
        }
        degisim("Son sayfalar", p.konum)?.let { l += it }
        degisim("Yer imleri", p.yerImi)?.let { l += it }
        degisim("Vurgular ve notlar", p.vurgu)?.let { l += it }
        degisim("Pasajlar", p.pasaj)?.let { l += it }
        degisim("Etiketler", p.etiket)?.let { l += it }
        degisim("Konuşmalar", p.sohbet)?.let { l += it }
        degisim("Mim'in hafızası", p.hafiza)?.let { l += it }
        degisim("Ezber defteri", p.ezber)?.let { l += it }
        degisim("İçindekiler başlıkları", p.baslik)?.let { l += it }
        degisim("Düzeltilen ya da kontrol edilen sayfalar", p.duzeltme)?.let { l += it }
        degisim("Okuma ayarları", p.ayar)?.let { l += it }
        if (ayarDegisecek) l += "Görünüm ayarları yedektekiyle değişecek."
        if (p.degisiklikYok && !ayarDegisecek) {
            l.clear()
            l += "Bu yedek şimdiki verinle aynı; geri yüklemek bir şey değiştirmez."
        }
        return l
    }

    /** Uygulama için gereken boş yer (deneme gösteriminde). */
    fun yer(p: GeriYukleme.Plan): String {
        val mb = p.gerekenYer / 1048576 + 1
        return "Gereken boş yer: yaklaşık ${sayi(mb.toInt())} MB (şimdiki verinin kopyası dahil)."
    }

    /** Kayıp veya atlanacak şeyler (kırmızı gösterilir). */
    fun uyarilar(p: GeriYukleme.Plan): List<String> {
        val l = ArrayList<String>()
        if (p.gidecekKitaplar.isNotEmpty()) {
            l += "Yedekte olmayan ${sayi(p.gidecekKitaplar.size)} kitap silinecek: ${p.gidecekKitaplar.take(5).joinToString(", ")}" +
                (if (p.gidecekKitaplar.size > 5) " …" else "") + "."
        }
        if (p.kapsam == YedekKapsami.TAM && p.yedek.sayfa < p.mevcut.sayfa) {
            l += "Kitap sayfaları ${sayi(p.mevcut.sayfa)} → ${sayi(p.yedek.sayfa)} olacak."
        }
        val kisiselKayip = p.yerImi.silinecek + p.vurgu.silinecek + p.pasaj.silinecek + p.sohbet.silinecek + p.baslik.silinecek + p.duzeltme.silinecek
        if (kisiselKayip > 0) l += "Yedekte olmayan ${sayi(kisiselKayip)} kişisel kayıt (yer imi, vurgu, not, pasaj, sohbet, İçindekiler başlığı, düzeltilen sayfa) silinecek."
        if (p.kapsam == YedekKapsami.TAM && p.sohbet.degisecek > 0) {
            l += "${sayi(p.sohbet.degisecek)} konuşma yedekteki hâline döner; yedekten sonra yazılan mesajları gider."
        }
        if (p.eksikKitaplar.isNotEmpty()) {
            l += "${sayi(p.eksikKitaplar.size)} kitap kütüphanede yok (${p.eksikKitaplar.take(3).joinToString(", ")}" +
                (if (p.eksikKitaplar.size > 3) " …" else "") + "): bilgisi ve son sayfası atlanacak, işaretleri yine eklenecek; kitap eklenince görünür."
        }
        return l
    }
}
