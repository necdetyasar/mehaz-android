package tr.mehaz.app

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.arama.AramaNormu
import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.arama.LafizSorgusu
import tr.mehaz.app.core.database.kitap.KitapKaydi
import tr.mehaz.app.kutuphane.AramaServisi
import tr.mehaz.app.kutuphane.KitapListesi
import tr.mehaz.app.kutuphane.Kitaplar
import tr.mehaz.app.model.SorServisi
import tr.mehaz.app.model.SorSonucu

enum class LafizKipi(val label: String, val kip: AramaNormu.Kip) {
    TAM("Tam ifade", AramaNormu.Kip.TAM_IFADE),
    TUM("Tüm kelimeler", AramaNormu.Kip.TUM_KELIMELER),
}

/** Me'haz'ın üç kipi (K96): Bul kelimeyi, Sor anlamı arar; Tercüme Arapça kitabı Türkçesiyle açar. */
enum class AraModu(val ad: String) { BUL("Bul"), SOR("Sor"), TERCUME("Tercüme") }

/** Uyarının altındaki düğmenin açtığı ayar sayfası (3.3.1, K86). */
enum class UyariAyari { MODELLER, ARAMA }

/** Araştır'daki son aramanın durumu. */
sealed interface AramaSonucu {
    data object Yok : AramaSonucu
    /** Uzun süren aramada o ana kadar bulunan [sayfa]. */
    data class Calisiyor(val sayfa: Int = 0) : AramaSonucu

    /** Arama yapılamadı veya yapılmadı; [mesaj] sebep ve yapılacak iş. [suzgeciKaldir]: sebep süzgeç (Görev 4.4). */
    data class Uyari(val mesaj: String, val suzgeciKaldir: Boolean = false, val ayar: UyariAyari? = null) : AramaSonucu

    /** Sor'un sonucu (3.1.0): [bulgular] eser başına yerler; metin ve sayfa veritabanından. */
    data class Anlam(val sor: tr.mehaz.app.model.SorSonucu, val kitaplar: List<KitapKaydi>, val gruplar: List<SonucDuzeni.AnaGrup>, val kapsamBoyutu: Int) : AramaSonucu

    /**
     * [kitaplar]: sonuç anındaki kitap listesi (eser adı, müellif, dal). [gruplar]: ana dal → alt dal → eser.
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


    /** Sor: Arapça soruyla yenilenmiş, gösterilmeyi bekleyen sonuç (kullanıcı listede aşağıdaysa kendiliğinden değişmez). */
    var bekleyen by mutableStateOf<AramaSonucu.Anlam?>(null)
        private set

    /** Sor: "Daha fazla göster" sürüyor. */
    var dahaYukleniyor by mutableStateOf(false)
        private set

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
                AraModu.TERCUME -> { append("Tercüme"); return@buildString }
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

    /** Sorguyu çalıştırır. Kısa sorgu, boş kütüphane veya boş kapsamda sebebini yazar. */
    fun ara(context: Context) {
        if (sorgu.isBlank() || mod == AraModu.TERCUME) return
        gonderildi = true
        bulgular.clear()
        yukleniyor.clear()
        bekleyen = null
        dahaYukleniyor = false
        liste.requestScrollToItem(0)
        SorServisi.birak()
        if (mod == AraModu.SOR) {
            sor(context)
            return
        }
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
                        gruplar = SonucDuzeni.grupla(hepsi, ilk.ozet.kitaplar),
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

    /** Sor (3.1.0, K81): anlamca yakın yerler. Türkçe soruyla hemen, Arapça çevirisi hazır olunca ikisiyle birlikte. */
    private fun sor(context: Context) {
        if (sorgu.count { it.isLetterOrDigit() } < 3) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("Sorunu biraz uzat.")
            return
        }
        val (hepsi, _, kapsam) = kapsamiBul() ?: return
        AramaServisi.birak()
        sonuc = AramaSonucu.Calisiyor()
        val diller = suzgec.diller.ifEmpty { setOf("tr", "ar") }
        SorServisi.sor(context, sorgu.trim(), kapsam?.map { it.id }, diller) { r ->
            when (r) {
                is SorServisi.Yanit.Olmadi -> sonuc = AramaSonucu.Uyari(r.mesaj, ayar = r.ayar)
                is SorServisi.Yanit.Sonuc -> {
                    val yeni = AramaSonucu.Anlam(r.sonuc, hepsi, SorDuzeni.grupla(hepsi, r.sonuc.yerler), kapsam?.size ?: hepsi.size)
                    val eski = sonuc as? AramaSonucu.Anlam
                    dahaYukleniyor = false
                    // Kullanıcı sonuçlarda aşağı indiyse liste elinin altında değişmez; yeni sıra düğmeyle açılır.
                    if (eski != null && r.yenidenSiralandi && (liste.firstVisibleItemIndex > 1 || liste.isScrollInProgress)) {
                        sonuc = eski.copy(sor = eski.sor.copy(ceviri = r.sonuc.ceviri))
                        bekleyen = yeni
                    } else {
                        bekleyen = null
                        yerlestir(yeni)
                    }
                }
            }
        }
    }

    private fun yerlestir(a: AramaSonucu.Anlam) {
        bulgular.clear()
        bulgular.putAll(a.sor.yerler.groupBy({ it.bulgu.kitap }, { it.bulgu }))
        sonuc = a
    }

    /** Sor: Arapça soruyla yenilenen sıralamayı göster. */
    fun bekleyeniGoster() {
        val b = bekleyen ?: return
        bekleyen = null
        yerlestir(b)
        liste.requestScrollToItem(0)
    }

    /** Sor: her dilde on yer daha. */
    fun dahaFazla(context: Context) {
        if (dahaYukleniyor || sonuc !is AramaSonucu.Anlam) return
        dahaYukleniyor = SorServisi.daha(context)
    }

    /** Sor: ilgisiz görülüp gösterilmeyen yerler de gelsin (3.2.0, K82). */
    fun elenenleriGoster(context: Context) {
        if (dahaYukleniyor || sonuc !is AramaSonucu.Anlam) return
        dahaYukleniyor = SorServisi.hepsiniGoster(context)
    }

    /** Bul ↔ Sor; sonuç ekranı açıksa aynı yazı yeni kiple yeniden aranır. */
    fun modSec(context: Context, yeni: AraModu) {
        if (mod == yeni) return
        mod = yeni
        if (gonderildi && sorgu.isNotBlank() && yeni != AraModu.TERCUME) ara(context) else kapat()
    }

    /** Eser ekrana gelince ilk pasajları (K97). */
    fun ilkler(context: Context, kitap: String) {
        if (kitap !in bulgular) devam(context, kitap, SonucDuzeni.ILK)
    }

    /** Eserin sonraki [adet] pasajı. */
    fun devam(context: Context, kitap: String, adet: Int = SonucDuzeni.DEVAM) {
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
        bekleyen = null
        dahaYukleniyor = false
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
