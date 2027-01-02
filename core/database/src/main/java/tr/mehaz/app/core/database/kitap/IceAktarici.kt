package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.SqliteHatasi
import tr.mehaz.app.core.database.Veritabani
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Kullanıcı iptal etti. */
class IptalEdildi : RuntimeException("İptal edildi")

/** Bir kitabın içe aktarma sonucu (rapor satırı). */
data class KitapSonucu(val id: String, val baslik: String, val sayfaSayisi: Int, val durum: Durum, val aciklama: String? = null) {
    enum class Durum { EKLENDI, ZATEN_VAR, ATLANDI, HATA, IPTAL, YENILENDI }
}

data class IceAktarmaRaporu(val kitaplar: List<KitapSonucu>, val iptalEdildi: Boolean, val temizlenenOge: Int, val bilinmeyenBlok: Int) {
    val eklenenKitap: Int get() = kitaplar.count { it.durum == KitapSonucu.Durum.EKLENDI }
    val eklenenSayfa: Int get() = kitaplar.filter { it.durum == KitapSonucu.Durum.EKLENDI }.sumOf { it.sayfaSayisi }
    /** Eski dönüştürücüyle eklenmiş olup yerinde yenilenen kitaplar (Paket A2). */
    val yenilenenKitap: Int get() = kitaplar.count { it.durum == KitapSonucu.Durum.YENILENDI }
}

/** İlerleme: [islenenSayfa] / [toplamSayfa], şu an işlenen kitap. */
data class IceAktarmaIlerlemesi(val kitapSirasi: Int, val kitapSayisi: Int, val kitapAdi: String, val islenenSayfa: Int, val toplamSayfa: Int)

/**
 * Kütüphane.html'i `library.db`'ye aktarır (Görev 2.2c, KITAP_BICIMI.md "İçe aktarma kuralları").
 *
 * - Kitap kitap işlenir; her kitap tek işlemdir. Hata veya iptalde o kitap tamamen geri alınır,
 *   tamamlanan kitaplar kalır.
 * - Aynı dosya tekrar seçilirse (SHA-256) kopya oluşmaz: kitap "zaten var" olarak raporlanır.
 *   Aynı kimlikli kitap başka bir dosyadan eklenmişse üzerine yazılmaz, atlanır (kişisel veri korunur).
 * - Bloklar olduğu gibi saklanır; yalnız H ve F güvenlik temizliğinden geçer.
 */
class IceAktarici(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    fun aktar(
        dosya: File,
        kaynakOzeti: String,
        iptalMi: () -> Boolean = { false },
        ilerleme: (IceAktarmaIlerlemesi) -> Unit = {},
    ): IceAktarmaRaporu {
        require(kaynakOzeti.matches(Regex("^[0-9a-f]{64}$"))) { "SHA-256 özeti geçersiz" }
        if (iptalMi()) throw IptalEdildi()
        val tarama = KutuphaneDosyasi.tara(dosya)
        val toplam = tarama.kitaplar.sumOf { it.sayfaSayisi }
        val sonuclar = ArrayList<KitapSonucu>()
        val sayac = KutuphaneDosyasi.Sayac()
        var islenen = 0
        var iptal = false
        var durdur = false

        tarama.kitaplar.forEachIndexed { i, kitap ->
            if (durdur) {
                sonuclar += KitapSonucu(kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.HATA, "Yer kalmadığı için denenmedi.")
                return@forEachIndexed
            }
            if (iptal || iptalMi()) {
                iptal = true
                sonuclar += KitapSonucu(kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.IPTAL)
                return@forEachIndexed
            }
            ilerleme(IceAktarmaIlerlemesi(i + 1, tarama.kitaplar.size, kitap.baslik, islenen, toplam))
            val mevcutOzet = vt.tek("SELECT source_sha256 FROM book WHERE id=?", kitap.id) { it.metin(0) }
            if (mevcutOzet != null) {
                sonuclar += if (mevcutOzet == kaynakOzeti) {
                    KitapSonucu(kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.ZATEN_VAR, "Bu dosyadan daha önce eklenmiş; kopya oluşturulmadı.")
                } else {
                    KitapSonucu(
                        kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.ATLANDI,
                        "Aynı kitap başka bir dosyadan eklenmiş; üzerine yazılmadı.",
                    )
                }
                islenen += kitap.sayfaSayisi
                return@forEachIndexed
            }
            try {
                val kitapSayaci = KutuphaneDosyasi.Sayac()
                vt.islem { kitapYaz(dosya, tarama, kitap, kaynakOzeti, kitapSayaci, iptalMi) { n -> ilerleme(IceAktarmaIlerlemesi(i + 1, tarama.kitaplar.size, kitap.baslik, islenen + n, toplam)) } }
                sayac.silinenEtiket += kitapSayaci.silinenEtiket
                sayac.silinenNitelik += kitapSayaci.silinenNitelik
                sayac.bilinmeyenBlok += kitapSayaci.bilinmeyenBlok
                sonuclar += KitapSonucu(kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.EKLENDI)
            } catch (e: IptalEdildi) {
                iptal = true
                sonuclar += KitapSonucu(kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.IPTAL, "Yarıda kaldı; bu kitaptan hiçbir şey eklenmedi.")
            } catch (e: KitapDosyasiHatasi) {
                sonuclar += KitapSonucu(kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.HATA, e.message)
            } catch (e: SqliteHatasi) {
                // Yer kalmadıysa sonraki kitaplar da yazılamaz: dur, raporu ver.
                val yerYok = e.birincilKod == SQLITE_FULL
                sonuclar += KitapSonucu(
                    kitap.id, kitap.baslik, kitap.sayfaSayisi, KitapSonucu.Durum.HATA,
                    if (yerYok) "Telefonda yer kalmadı; bu kitaptan hiçbir şey eklenmedi." else "Veritabanına yazılamadı (kod ${e.kod}); bu kitaptan hiçbir şey eklenmedi.",
                )
                if (yerYok) durdur = true
            }
            islenen += kitap.sayfaSayisi
        }
        return IceAktarmaRaporu(sonuclar, iptal, sayac.silinenEtiket + sayac.silinenNitelik, sayac.bilinmeyenBlok)
    }

    private fun kitapYaz(
        dosya: File,
        tarama: KutuphaneDosyasi.Tarama,
        k: KitapMeta,
        ozet: String,
        sayac: KutuphaneDosyasi.Sayac,
        iptalMi: () -> Boolean,
        sayfaIslendi: (Int) -> Unit,
    ) {
        vt.calistir(
            "INSERT INTO book(id,title,title_ar,author,lang,unit,hue,source_sha256,text_revision,added_at) VALUES(?,?,?,?,?,?,?,?,1,?)",
            k.id, k.baslik, k.arapcaBaslik, k.muellif, k.dil, k.birim, k.renk, ozet, saat(),
        )
        vt.hazirla("INSERT INTO page(book_id,idx,no,title,blocks,searchable) VALUES(?,?,?,?,?,?)").use { ekle ->
            KutuphaneDosyasi.sayfalariOku(dosya, tarama, k, sayac) { s ->
                if (s.sira % 50 == 0 && iptalMi()) throw IptalEdildi()
                ekle.calistir(k.id, s.sira, s.no, s.baslik, s.bloklarJson, s.aranabilir)
                if (s.sira % 50 == 49) sayfaIslendi(s.sira + 1)
            }
        }
        vt.hazirla("INSERT INTO toc(book_id,ord,level,title,page_no) VALUES(?,?,?,?,?)").use { ekle ->
            k.icindekiler.forEachIndexed { ord, t -> ekle.calistir(k.id, ord, t.duzey, t.baslik, t.sayfaNo) }
        }
        BekleyenKitaplar(vt).uygula(k.id)
        KitapSayilari.tamamla(vt, k.id)
        if (iptalMi()) throw IptalEdildi()
        sayfaIslendi(k.sayfaSayisi)
    }

    companion object {
        private const val SQLITE_FULL = 13

        /**
         * Seçilen dosyayı uygulamanın özel alanına kopyalar ve SHA-256 özetini hesaplar. İptal veya hata
         * olursa yarım dosya silinir. [okundu] okunan bayt sayısıyla çağrılır.
         */
        fun kopyalaVeOzetle(girdi: InputStream, hedef: File, iptalMi: () -> Boolean = { false }, okundu: (Long) -> Unit = {}): String {
            val md = MessageDigest.getInstance("SHA-256")
            hedef.parentFile?.mkdirs()
            var tamam = false
            try {
                hedef.outputStream().use { cikti: OutputStream ->
                    val tampon = ByteArray(256 * 1024)
                    var toplam = 0L
                    var sonBildirim = 0L
                    while (true) {
                        if (iptalMi()) throw IptalEdildi()
                        val n = girdi.read(tampon)
                        if (n < 0) break
                        md.update(tampon, 0, n)
                        cikti.write(tampon, 0, n)
                        toplam += n
                        if (toplam - sonBildirim >= 4L * 1024 * 1024) {
                            okundu(toplam)
                            sonBildirim = toplam
                        }
                    }
                    okundu(toplam)
                }
                tamam = true
            } finally {
                if (!tamam) hedef.delete()
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

/** `library.db`'deki kitapların özeti (Yönetim ekranı ve raporlar için). */
data class KutuphaneOzeti(val kitapSayisi: Int, val sayfaSayisi: Int, val kitaplar: List<Pair<String, Int>>)

fun Veritabani.kutuphaneOzeti(): KutuphaneOzeti {
    val kitaplar = sorgu(
        "SELECT b.title, (SELECT count(*) FROM page p WHERE p.book_id=b.id) FROM book b ORDER BY b.added_at, b.rowid",
    ) { (it.metin(0) ?: "") to it.int(1) }
    return KutuphaneOzeti(kitaplar.size, kitaplar.sumOf { it.second }, kitaplar)
}
