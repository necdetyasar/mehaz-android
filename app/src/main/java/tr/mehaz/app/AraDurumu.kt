package tr.mehaz.app

import android.content.Context
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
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

/** Arama türü (ARAMA.md 7, K27): açılışta her zaman Lafız; Hibrit yalnız anlam modeli etkinse seçilebilir. */
enum class AramaTuru(val label: String) {
    LAFIZ("Lafız"),
    HIBRIT("Hibrit"),
    /** Görev 6.4: yalnız kanıt kapısından geçen özgün pasajlar, eser başına en çok 3. */
    NAKIL("Nakil"),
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
        /** Hibrit (Görev 6.3c): bütün sonuçlar bellekte (en çok 100+100 aday); Devamı buradan açılır. */
        val tur: AramaTuru = AramaTuru.LAFIZ,
        val hibritTumu: Map<String, List<LafizArama.Bulgu>> = emptyMap(),
        val anlamDurumu: tr.mehaz.app.core.database.anlam.AnlamDizini.Durum? = null,
        /** Nakil (Görev 6.4): (eser, sayfa sırası) → kanıt (künye ve metin katmanı için); kapıdan dönen aday sayısı. */
        val nakil: Map<Pair<String, Int>, tr.mehaz.app.core.database.arama.Kanit> = emptyMap(),
        val nakilReddi: Int = 0,
    ) : AramaSonucu
}

/** Araştır sekmesindeki arama durumu (sekme değişince ve okuyucudan dönünce korunur). */
@Stable
class AraState {
    var sorgu by mutableStateOf("")
    var gonderildi by mutableStateOf(false)
    var kip by mutableStateOf(LafizKipi.TAM)
    /** Süreç başında hep Lafız (K27); kaydedilmez. */
    var tur by mutableStateOf(AramaTuru.LAFIZ)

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
            append(tur.label).append(" · ").append(kip.label)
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
        AramaGecmisi.ekle(context, sorgu.trim())
        val hepsi = when (val l = Kitaplar.liste) {
            is KitapListesi.Hazir -> l.kitaplar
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
        if (hepsi.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("Kütüphanede kitap yok. Kütüphane › ⚙ › Kitap Ekle'den Kütüphane.html dosyanızı ekleyin.")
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
        if (tur == AramaTuru.HIBRIT) {
            hibritAra(context, s, kapsam, hepsi)
            return
        }
        if (tur == AramaTuru.NAKIL) {
            nakilAra(s, kapsam, hepsi, context)
            return
        }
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

    /** Hibrit arama (Görev 6.3c): sonuç sırası RRF; eser kartlarında ilk [SonucDuzeni.ILK] pasaj, Devamı bellekten. */
    private fun hibritAra(context: Context, s: LafizSorgusu, kapsam: List<KitapKaydi>?, hepsi: List<KitapKaydi>) {
        sonuc = AramaSonucu.Calisiyor
        var no = 0
        no = AramaServisi.hibrit(context, s, kapsam?.map { it.id }) { r ->
            r.fold(
                onSuccess = { h ->
                    h.bulgular.forEach { (k, l) -> bulgular[k] = l.take(SonucDuzeni.ILK) }
                    val ozet = LafizArama.Ozet(h.kitaplar, h.lafizEksik)
                    sonuc = AramaSonucu.Hazir(
                        sorgu = s,
                        ozet = ozet,
                        kitaplar = hepsi,
                        gruplar = SonucDuzeni.grupla(hepsi, h.kitaplar, sirali = true),
                        kapsamBoyutu = kapsam?.size ?: hepsi.size,
                        nesil = no,
                        tur = AramaTuru.HIBRIT,
                        hibritTumu = h.bulgular,
                        anlamDurumu = h.anlamDurumu,
                    )
                },
                onFailure = {
                    sonuc = AramaSonucu.Uyari(
                        (it as? tr.mehaz.app.anlam.AnlamModeliHatasi)?.message
                            ?: "Hibrit arama şimdi yapılamadı. Lafız ile arayabilirsiniz; kitapların etkilenmedi.",
                    )
                },
            )
        }
    }

    /** Nakil (Görev 6.4): kanıtlar eser başına en çok 3; Devamı yok. */
    private fun nakilAra(s: LafizSorgusu, kapsam: List<KitapKaydi>?, hepsi: List<KitapKaydi>, context: Context) {
        sonuc = AramaSonucu.Calisiyor
        var no = 0
        no = AramaServisi.nakil(context, s, kapsam?.map { it.id }) { r ->
            r.fold(
                onSuccess = { n ->
                    n.kanitlar.forEach { (k, l) -> bulgular[k] = l.map(tr.mehaz.app.core.database.arama.NakilKarti::bulgu) }
                    sonuc = AramaSonucu.Hazir(
                        sorgu = s,
                        ozet = LafizArama.Ozet(n.kitaplar, n.lafizEksik),
                        kitaplar = hepsi,
                        gruplar = SonucDuzeni.grupla(hepsi, n.kitaplar, sirali = true),
                        kapsamBoyutu = kapsam?.size ?: hepsi.size,
                        nesil = no,
                        tur = AramaTuru.NAKIL,
                        anlamDurumu = n.anlamDurumu,
                        nakil = n.kanitlar.values.flatten().associateBy { it.kitap to it.sira },
                        nakilReddi = n.reddedilen.values.sum(),
                    )
                },
                onFailure = {
                    sonuc = AramaSonucu.Uyari("Nakil araması şimdi yapılamadı. Lafız ile arayabilirsiniz; kitapların etkilenmedi.")
                },
            )
        }
    }

    /** Eserin sonraki [SonucDuzeni.DEVAM] pasajı. */
    fun devam(context: Context, kitap: String) {
        val h = sonuc as? AramaSonucu.Hazir ?: return
        if (yukleniyor[kitap] == true) return
        if (h.tur == AramaTuru.NAKIL) return
        if (h.tur == AramaTuru.HIBRIT) {
            val eski = bulgular[kitap].orEmpty()
            bulgular[kitap] = h.hibritTumu[kitap].orEmpty().take(eski.size + SonucDuzeni.DEVAM)
            return
        }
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

/**
 * Arama geçmişi (EKRANLAR "Geçmiş ve öneriler yereldir, kapatılabilir, silinebilir"). Yalnız telefonda,
 * uygulamanın kendi ayar dosyasında tutulur; en çok [EN_COK] arama. Kapatılınca kayıt durur ve liste silinir.
 */
object AramaGecmisi {
    const val EN_COK = 20
    private const val DOSYA = "arama"
    private const val ACIK = "gecmis_acik"
    private const val LISTE = "gecmis"

    var acik by mutableStateOf(true)
        private set
    var liste by mutableStateOf(emptyList<String>())
        private set
    private var yuklendi = false

    /** Yedekten geri yüklemeden sonra (Görev 4.2b): ayar dosyası yeniden okunur. */
    fun yenidenYukle(context: Context) {
        yuklendi = false
        yukle(context)
    }

    fun yukle(context: Context) {
        if (yuklendi) return
        yuklendi = true
        val p = context.getSharedPreferences(DOSYA, Context.MODE_PRIVATE)
        acik = p.getBoolean(ACIK, true)
        liste = runCatching {
            val a = JSONArray(p.getString(LISTE, "[]"))
            (0 until a.length()).map { a.getString(it) }
        }.getOrDefault(emptyList()).take(EN_COK)
    }

    /** En yeni başta; aynı sorgu (büyük/küçük harf farkı gözetmeden) bir kez. */
    fun eklenmis(liste: List<String>, sorgu: String): List<String> {
        val s = sorgu.trim().take(200)
        if (s.isEmpty()) return liste
        val tr = java.util.Locale.forLanguageTag("tr")
        return (listOf(s) + liste.filter { it.lowercase(tr) != s.lowercase(tr) }).take(EN_COK)
    }

    fun ekle(context: Context, sorgu: String) {
        yukle(context)
        if (!acik) return
        liste = eklenmis(liste, sorgu)
        yaz(context)
    }

    fun sil(context: Context, sorgu: String) {
        liste = liste - sorgu
        yaz(context)
    }

    fun temizle(context: Context) {
        liste = emptyList()
        yaz(context)
    }

    fun acikYap(context: Context, deger: Boolean) {
        acik = deger
        if (!deger) liste = emptyList()
        yaz(context)
    }

    private fun yaz(context: Context) {
        context.getSharedPreferences(DOSYA, Context.MODE_PRIVATE).edit()
            .putBoolean(ACIK, acik)
            .putString(LISTE, JSONArray(liste).toString())
            .apply()
    }
}
