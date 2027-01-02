package tr.mehaz.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.arama.SorGecmisi
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.EskiSorular
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.sor.SorServisi
import tr.mehaz.app.sor.SorSonucu
import tr.mehaz.app.sor.SorYeri

enum class LafizKipi(val label: String, val kip: AramaNormu.Kip) {
    TAM("Tam ifade", AramaNormu.Kip.TAM_IFADE),
    TUM("Tüm kelimeler", AramaNormu.Kip.TUM_KELIMELER),
}

/** Araştır'ın iki kipi: Bul kelimeyi arar, Sor soruyu kitaplardan cevaplar. */
enum class AraModu(val ad: String) { BUL("Bul"), SOR("Sor") }

/** Araştır'daki son aramanın durumu. */
sealed interface AramaSonucu {
    data object Yok : AramaSonucu
    /** Uzun süren aramada o ana kadar bulunan [sayfa]; Sor'da süren [adim]. */
    data class Calisiyor(val sayfa: Int = 0, val adim: String? = null) : AramaSonucu

    /** Arama yapılamadı veya yapılmadı; [mesaj] sebep ve yapılacak iş. [suzgeciKaldir]: sebep süzgeç (Görev 4.4). */
    data class Uyari(val mesaj: String, val suzgeciKaldir: Boolean = false) : AramaSonucu

    /** Sor'un sonucu (K101); [gosterilen]: kartlardaki yerler, metin ve sayfa veritabanından. */
    data class Cevap(val sor: SorSonucu, val kitaplar: List<KitapKaydi>, val gosterilen: List<SorYeri>, val gruplar: List<SonucDuzeni.AnaGrup>, val eski: Eski? = null) : AramaSonucu {
        /** Telefonda saklanan cevap; [yeniKitap]: o günden sonra eklenen kitap sayısı. */
        data class Eski(val zaman: Long, val yeniKitap: Int)
    }

    /**
     * [kitaplar]: sonuç anındaki kitap listesi (eser adı, müellif, dal). [gruplar]: ana dal → eser.
     * [kapsamBoyutu]: aranan kitap sayısı. [suzgecsizSayfa]: süzgeçle sonuç yoksa, süzgeçsiz kapsamdaki eşleşen
     * sayfa sayısı (Görev 4.4: "süzgeç yüzünden sonuç yok"); süzgeç yoksa veya sonuç varsa null.
     */
    data class Hazir(
        val sorgu: LafizSorgusu,
        val ozet: LafizArama.Ozet,
        val kitaplar: List<KitapKaydi>,
        val gruplar: List<SonucDuzeni.AnaGrup>,
        val kapsamBoyutu: Int,
        val nesil: Int,
        val suzgecsizSayfa: Int? = null,
    ) : AramaSonucu
}

/** Araştır sekmesindeki arama durumu (sekme değişince ve okuyucudan dönünce korunur). */
@Stable
class AraState {
    var sorgu by mutableStateOf("")
    var gonderildi by mutableStateOf(false)
    var kip by mutableStateOf(LafizKipi.TAM)
    var mod by mutableStateOf(AraModu.BUL)

    /** Yazılan sorunun devamı olduğu soru (4.3.0, K106); null ise soru tek başınadır. */
    var onceki by mutableStateOf<String?>(null)
        private set

    /** Ekran kutuya odaklanıp klavyeyi açsın; ekran yapınca sıfırlar. */
    var odakIste by mutableStateOf(false)

    /** Seçili alt dal kimlikleri; boşsa tüm kütüphane. */
    var dallar by mutableStateOf(setOf<String>())

    /** Kitap kapsamı: seçili kitap kimlikleri; boşsa tüm kitaplar ("Kitapta ara" tek kitapla açar). */
    var kitaplar by mutableStateOf(setOf<String>())

    /** Süzgeç: müellif, eser, dil (Görev 4.4). */
    var suzgec by mutableStateOf(AramaSuzgeci())

    var sonuc by mutableStateOf<AramaSonucu>(AramaSonucu.Yok)
        private set

    /** Eser başına yüklenmiş pasajlar (ilk üç + Devamı ile gelenler). */
    val bulgular = mutableStateMapOf<String, List<LafizArama.Bulgu>>()

    /** Devamı yüklenen eserler. */
    val yukleniyor = mutableStateMapOf<String, Boolean>()

    /** Sonuç listesinin kaydırma yeri; okuyucudan dönünce yerinde kalır. */
    val liste = LazyListState()

    /** Arama kutusundaki özet hap: "Lafız · Tam ifade" (+ kapsam ve dal). */
    val ozet: String
        get() = buildString {
            when (mod) {
                AraModu.SOR -> append("Sor")
                AraModu.BUL -> append("Bul · ").append(kip.label)
            }
            kapsamOzeti()?.let { append(" · ").append(it) }
            if (dallar.isNotEmpty()) append(" · ").append(KapsamSecimi.ozet(dallar))
            suzgec.ozet((Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty())?.let { append(" · ").append(it) }
        }

    private fun kapsamOzeti(): String? {
        if (kitaplar.isEmpty()) return null
        val hepsi = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
        val secili = hepsi.filter { it.id in kitaplar }
        return when (secili.size) {
            0 -> null
            1 -> secili.single().baslik.let { if (it.length > 28) it.take(27) + "…" else it }
            else -> "${secili.size} kitap"
        }
    }

    /** "Devam sorusu": kutu boşalır, yazılan soru ekrandaki cevabın sorusuyla birlikte anlaşılır. */
    fun devamSor() {
        onceki = (sonuc as? AramaSonucu.Cevap)?.sor?.soru ?: return
        sorgu = ""
        odakIste = true
    }

    /** Devam sorusu yazılmadan kutudan çıkıldı. */
    fun devamBirak() {
        if (sorgu.isBlank()) onceki?.let { sorgu = it; onceki = null }
    }

    /** Simge kısayolu ya da başka uygulamada seçilen yazı: yazı varsa bütün kütüphanede aranır, yoksa kutu açılır. */
    fun disaridan(context: Context, kip: AraModu, metin: String) {
        kapat()
        mod = kip
        sorgu = metin
        if (metin.isEmpty()) { odakIste = true; return }
        kitaplar = emptySet()
        dallar = emptySet()
        suzgec = AramaSuzgeci()
        ara(context)
    }

    /** Hazır bir soruyu (örnek) sorar; kip ne olursa olsun Sor'dur. */
    fun soruSor(context: Context, soru: String) {
        mod = AraModu.SOR
        onceki = null
        sorgu = soru
        ara(context)
    }

    /** Eski sorunun saklı cevabını açar; cevap o günkü kitap kapsamındandır. */
    fun eskiSoru(context: Context, s: SorGecmisi.Soru) {
        eskiKapsam = s.kapsam
        soruSor(context, s.yazi)
    }

    private var eskiKapsam: String? = null

    /** Saklı cevabı bırakıp yeniden arar. */
    fun sorYenile(context: Context) {
        liste.requestScrollToItem(0)
        sor(context, yenile = true)
    }

    /** Sorguyu çalıştırır. Kısa sorgu, boş kütüphane veya boş kapsamda sebebini yazar. */
    fun ara(context: Context) {
        if (sorgu.isBlank()) return
        gonderildi = true
        bulgular.clear()
        yukleniyor.clear()
        liste.requestScrollToItem(0)
        SorServisi.birak()
        if (mod == AraModu.SOR) {
            sor(context)
            return
        }
        onceki = null
        val s = LafizSorgusu.olustur(sorgu, kip.kip)
        if (s == null) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("En az ${LafizSorgusu.EN_AZ_HARF} harf yaz.")
            return
        }
        val (hepsi, dalKapsami, kapsam) = kapsamiBul() ?: return
        sonuc = AramaSonucu.Calisiyor()
        var no = 0
        no = AramaServisi.ara(
            context, s, kapsam?.map { it.id }, SonucDuzeni.ILK,
            suzgecsizKapsam = if (suzgec.bos) null else (dalKapsami?.map { it.id } ?: emptyList()),
            sayac = { sonuc = AramaSonucu.Calisiyor(it) },
        ) { r ->
            r.fold(
                onSuccess = { ilk ->
                    bulgular.putAll(ilk.bulgular)
                    sonuc = AramaSonucu.Hazir(
                        sorgu = s,
                        ozet = ilk.ozet,
                        kitaplar = hepsi,
                        gruplar = SonucDuzeni.grupla(hepsi, ilk.ozet.kitaplar, ayniEser = ayniEser()),
                        kapsamBoyutu = kapsam?.size ?: hepsi.size,
                        nesil = no,
                        suzgecsizSayfa = ilk.suzgecsizSayfa,
                    )
                },
                onFailure = {
                    sonuc = AramaSonucu.Uyari("Arama yapılamadı.")
                },
            )
        }
    }

    private data class Kapsam(val hepsi: List<KitapKaydi>, val dalKapsami: List<KitapKaydi>?, val kapsam: List<KitapKaydi>?)

    /** Bul ve Sor için ortak: aranacak kitaplar (null: hepsi). Aranamıyorsa sebebini yazar ve null döner. */
    private fun kapsamiBul(): Kapsam? {
        val hepsi = when (val l = Kitaplar.liste) {
            // 3.0.0 (K76): Türkçe ve Arapça kitaplarda; dil seçimi süzgeçte.
            is KitapListesi.Hazir -> l.kitaplar
            is KitapListesi.Hata -> {
                AramaServisi.birak()
                sonuc = AramaSonucu.Uyari(l.mesaj)
                return null
            }
            KitapListesi.Yukleniyor -> {
                AramaServisi.birak()
                sonuc = AramaSonucu.Uyari("Kütüphane açılıyor, birazdan dene.")
                return null
            }
        }
        if (hepsi.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("Henüz kitap yok.")
            return null
        }
        // Arşivdeki kitapta aranmaz (Görev 4.5): okuyucudaki "Kitapta ara" arşivdeki kitaptan geldiyse sebebi yazılır.
        val arsivde = (Kitaplar.liste as? KitapListesi.Hazir)?.arsiv.orEmpty().filter { it.id in kitaplar }
        if (arsivde.isNotEmpty() && kitaplar.all { id -> arsivde.any { it.id == id } }) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("“${arsivde.first().baslik}” arşivde; aranmaz.")
            return null
        }
        // Kütüphanede artık olmayan kitap kapsamda kalmasın (panelde görünmez, kaldırılamaz).
        kitaplar = kitaplar.filter { id -> hepsi.any { it.id == id } }.toSet()
        val dalKapsami = SonucDuzeni.kapsam(hepsi, kitaplar, dallar)
        if (dalKapsami != null && dalKapsami.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("Kapsamda kitap yok.")
            return null
        }
        // Süzgeç (Görev 4.4) kapsamın içinden süzer; kütüphanede kalmayan seçimler düşer.
        suzgec = suzgec.temizle(hepsi)
        val suzulmus = suzgec.uygula(dalKapsami ?: hepsi)
        if (!suzgec.bos && suzulmus.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari(
                "Süzgece uyan kitap yok (${suzgec.ozet(hepsi)}).",
                suzgeciKaldir = true,
            )
            return null
        }
        return Kapsam(hepsi, dalKapsami, if (suzgec.bos) dalKapsami else suzulmus.takeIf { it.size < hepsi.size })
    }

    /** Sor (4.1.0, K101): cevap ve dayandığı yerler. Aynı soru sorulduysa saklı cevabı hemen gelir (K104). */
    private fun sor(context: Context, yenile: Boolean = false) {
        val kayitliKapsam = eskiKapsam
        eskiKapsam = null
        if (sorgu.count { it.isLetterOrDigit() } < 3) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("Sorunu biraz uzat.")
            return
        }
        val (hepsi, _, kapsam) = kapsamiBul() ?: return
        AramaServisi.birak()
        onceki?.takeIf { !yenile }?.let { o ->
            onceki = null
            val bekleyen = AramaSonucu.Calisiyor(adim = SorServisi.Adim.SORU.yazi)
            sonuc = bekleyen
            return SorServisi.birlestir(context, o, sorgu.trim()) { tam ->
                if (sonuc === bekleyen) { sorgu = tam; sor(context) }
            }
        }
        val soru = sorgu.trim()
        val idler = kapsam?.map { it.id }
        val bekleyen = AramaSonucu.Calisiyor()
        sonuc = bekleyen
        fun eskiyiGoster(c: SorGecmisi.Cevap) {
            val l = c.yerler.map { SorYeri(it.bulgu, it.terimler, it.cumleler) }
            yerlestir(SorSonucu(soru, l), hepsi, l, AramaSonucu.Cevap.Eski(c.zaman, hepsi.count { it.eklenme > c.zaman }))
        }
        EskiSorular.oku(context, SorGecmisi.anahtar(soru), kayitliKapsam ?: SorGecmisi.kapsamOzeti(idler)) { eski ->
            // Bu arada geri dönüldüyse ya da başka şey arandıysa bırakılır.
            if (sonuc !== bekleyen) return@oku
            if (eski != null && !yenile) return@oku eskiyiGoster(eski)
            SorServisi.sor(context, soru, idler, adim = { sonuc = AramaSonucu.Calisiyor(adim = it.yazi) }) { r ->
                r.fold(
                    onSuccess = { s ->
                        if (eski != null && s.not != null) {
                            // Yenilenemedi: eldeki cevap kaybolmaz.
                            Toast.makeText(context, s.not.message.orEmpty(), Toast.LENGTH_LONG).show()
                            eskiyiGoster(eski)
                        } else {
                            EskiSorular.yaz(context, soru, idler, if (s.not != null) emptyList() else s.yerler.map { SorGecmisi.Yer(it.bulgu, it.terimler, it.cumleler) })
                            // Yapay zekâya ulaşılamadıysa bulunan yakın yerler doğrudan görünür.
                            yerlestir(s, hepsi, s.gosterilecek)
                        }
                    },
                    onFailure = { sonuc = AramaSonucu.Uyari("Soru aranamadı.") },
                )
            }
        }
    }

    private fun ayniEser() = (Kitaplar.liste as? KitapListesi.Hazir)?.ayniEser.orEmpty()

    private fun yerlestir(s: SorSonucu, kitaplar: List<KitapKaydi>, yerler: List<SorYeri>, eski: AramaSonucu.Cevap.Eski? = null) {
        val eser = yerler.groupBy { it.bulgu.kitap }
        bulgular.clear()
        eser.forEach { (k, l) -> bulgular[k] = l.take(maxOf(SonucDuzeni.ILK, l.count { it.cumleler.isNotEmpty() })).map { it.bulgu } }
        sonuc = AramaSonucu.Cevap(s, kitaplar, yerler, SonucDuzeni.grupla(kitaplar, eser.map { (k, l) -> LafizArama.KitapSayisi(k, l.size) }, sirali = true, ayniEser = ayniEser()), eski)
    }

    /** Sor: cevap bulunamayınca aranan en yakın yerler. */
    fun yakinlariGoster() {
        val c = sonuc as? AramaSonucu.Cevap ?: return
        yerlestir(c.sor, c.kitaplar, c.sor.yakin)
    }

    /** Bul ↔ Sor; sonuç ekranı açıksa aynı yazı yeni kiple yeniden aranır. */
    fun modSec(context: Context, yeni: AraModu) {
        if (mod == yeni) return
        mod = yeni
        if (gonderildi && sorgu.isNotBlank()) ara(context) else kapat()
    }

    /** Eser ekrana gelince ilk pasajları (K97). */
    fun ilkler(context: Context, kitap: String) {
        if (kitap !in bulgular) devam(context, kitap, SonucDuzeni.ILK)
    }

    /** Eserin sonraki [adet] pasajı. */
    fun devam(context: Context, kitap: String, adet: Int = SonucDuzeni.DEVAM) {
        // Sor'un yerleri zaten elde; Devamı hepsini açar.
        (sonuc as? AramaSonucu.Cevap)?.let { c -> bulgular[kitap] = c.gosterilen.map { it.bulgu }.filter { it.kitap == kitap }; return }
        val h = sonuc as? AramaSonucu.Hazir ?: return
        if (yukleniyor[kitap] == true) return
        val son = bulgular[kitap]?.lastOrNull()?.sira ?: -1
        yukleniyor[kitap] = true
        AramaServisi.devam(context, h.nesil, h.sorgu, kitap, son, adet) { r ->
            yukleniyor.remove(kitap)
            r.onSuccess { yeni ->
                // Aynı sayfa iki kez görünmez (çift dokunuş): sıra numarası artan olmalı.
                val eski = bulgular[kitap].orEmpty()
                val sinir = eski.lastOrNull()?.sira ?: -1
                bulgular[kitap] = eski + yeni.filter { it.sira > sinir }
            }
        }
    }

    /** Başlangıca dönüş (geri veya ✕): sonuçlar bırakılır, sorgu kutuda kalır. */
    fun kapat() {
        gonderildi = false
        onceki = null
        SorServisi.birak()
        AramaServisi.birak()
        sonuc = AramaSonucu.Yok
        bulgular.clear()
        yukleniyor.clear()
    }

    companion object {
        /** Uygulama süreci boyunca tek arama durumu (ana ekran yeniden kurulsa da korunur). */
        val SUREC = AraState()
    }

    /** Okuyucudaki "Kitapta ara": kapsam yalnız o kitap, başlangıç ekranı. */
    fun kitaptaAra(kitap: String) {
        kapat()
        mod = AraModu.BUL
        kitaplar = setOf(kitap)
        dallar = emptySet()
        suzgec = AramaSuzgeci()
    }

    /** "Süzgeci kaldır": süzgeç boşalır, aynı sorgu yeniden aranır. */
    fun suzgeciKaldir(context: Context) {
        suzgec = AramaSuzgeci()
        ara(context)
    }
}
