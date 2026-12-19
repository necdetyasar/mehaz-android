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

enum class LafizKipi(val label: String, val kip: AramaNormu.Kip) {
    TAM("Tam ifade", AramaNormu.Kip.TAM_IFADE),
    TUM("Tüm kelimeler", AramaNormu.Kip.TUM_KELIMELER),
}

/** Araştır'daki son aramanın durumu. */
sealed interface AramaSonucu {
    data object Yok : AramaSonucu
    data object Calisiyor : AramaSonucu

    /** Arama yapılamadı veya yapılmadı; [mesaj] sebep ve yapılacak iş. [suzgeciKaldir]: sebep süzgeç (Görev 4.4). */
    data class Uyari(val mesaj: String, val suzgeciKaldir: Boolean = false) : AramaSonucu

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
            append("Lafız · ").append(kip.label)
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
        if (sorgu.isBlank()) return
        gonderildi = true
        bulgular.clear()
        yukleniyor.clear()
        liste.requestScrollToItem(0)
        val s = LafizSorgusu.olustur(sorgu, kip.kip)
        if (s == null) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("En az ${LafizSorgusu.EN_AZ_HARF} harf veya rakam yazın.")
            return
        }
        val hepsi = when (val l = Kitaplar.liste) {
            // K69: arama yalnız Türkçe kitaplarda (Arapça kitaplar okunur, aranmaz).
            is KitapListesi.Hazir -> l.kitaplar.filter { it.dil != "ar" }
            is KitapListesi.Hata -> {
                AramaServisi.birak()
                sonuc = AramaSonucu.Uyari(l.mesaj)
                return
            }
            KitapListesi.Yukleniyor -> {
                AramaServisi.birak()
                sonuc = AramaSonucu.Uyari("Kütüphane hâlâ açılıyor. Birkaç saniye sonra yeniden arayın.")
                return
            }
        }
        suzgec = suzgec.copy(diller = emptySet())
        if (hepsi.isEmpty()) {
            AramaServisi.birak()
            val arapcaVar = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty().isNotEmpty()
            sonuc = AramaSonucu.Uyari(
                if (arapcaVar) "Kütüphanede Türkçe kitap yok. Arama Türkçe kitaplarda yapılır; Arapça kitaplar Kütüphane'den okunur."
                else "Kütüphanede kitap yok. Ayarlar › Kütüphane › Kitap ekle'den kitap dosyanı ekle.",
            )
            return
        }
        // Arşivdeki kitapta aranmaz (Görev 4.5): okuyucudaki "Kitapta ara" arşivdeki kitaptan geldiyse sebebi yazılır.
        val arsivde = (Kitaplar.liste as? KitapListesi.Hazir)?.arsiv.orEmpty().filter { it.id in kitaplar }
        if (arsivde.isNotEmpty() && kitaplar.all { id -> arsivde.any { it.id == id } }) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("“${arsivde.first().baslik}” arşivde; arşivdeki kitapta aranmaz. Kütüphane › Arşiv'den geri alınca aranabilir.")
            return
        }
        // Kütüphanede artık olmayan kitap kapsamda kalmasın (panelde görünmez, kaldırılamaz).
        kitaplar = kitaplar.filter { id -> hepsi.any { it.id == id } }.toSet()
        val dalKapsami = SonucDuzeni.kapsam(hepsi, kitaplar, dallar)
        if (dalKapsami != null && dalKapsami.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("Seçili kapsamda kitap yok. Arama seçeneklerinden (+) Kapsam seçimini değiştirin.")
            return
        }
        // Süzgeç (Görev 4.4) kapsamın içinden süzer; kütüphanede kalmayan seçimler düşer.
        suzgec = suzgec.temizle(hepsi)
        val suzulmus = suzgec.uygula(dalKapsami ?: hepsi)
        if (!suzgec.bos && suzulmus.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari(
                "Süzgece uyan kitap yok (${suzgec.ozet(hepsi)}). Kapsamdaki kitapların hiçbiri bu müellif, eser ve dil seçimine uymuyor.",
                suzgeciKaldir = true,
            )
            return
        }
        val kapsam = if (suzgec.bos) dalKapsami else suzulmus.takeIf { it.size < hepsi.size }
        sonuc = AramaSonucu.Calisiyor
        var no = 0
        no = AramaServisi.ara(
            context, s, kapsam?.map { it.id }, SonucDuzeni.ILK,
            suzgecsizKapsam = if (suzgec.bos) null else (dalKapsami?.map { it.id } ?: emptyList()),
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
                    sonuc = AramaSonucu.Uyari("Arama şimdi yapılamadı. Uygulamayı kapatıp yeniden açmayı deneyin; kitapların etkilenmedi.")
                },
            )
        }
    }

    /** Eserin sonraki [SonucDuzeni.DEVAM] pasajı. */
    fun devam(context: Context, kitap: String) {
        val h = sonuc as? AramaSonucu.Hazir ?: return
        if (yukleniyor[kitap] == true) return
        val son = bulgular[kitap]?.lastOrNull()?.sira ?: -1
        yukleniyor[kitap] = true
        AramaServisi.devam(context, h.nesil, h.sorgu, kitap, son, SonucDuzeni.DEVAM) { r ->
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
