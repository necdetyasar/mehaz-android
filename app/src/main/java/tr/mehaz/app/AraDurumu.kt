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

/** Araştır'daki son aramanın durumu. */
sealed interface AramaSonucu {
    data object Yok : AramaSonucu
    data object Calisiyor : AramaSonucu

    /** Arama yapılamadı veya yapılmadı; [mesaj] sebep ve yapılacak iş. [suzgecYuzunden]: "Süzgeci kaldır" gösterilir. */
    data class Uyari(val mesaj: String, val suzgecYuzunden: Boolean = false) : AramaSonucu

    /**
     * [kitaplar]: sonuç anındaki kitap listesi (eser adı, müellif, dal). [gruplar]: ana dal → alt dal → eser.
     * [kapsamBoyutu]: aranan kitap sayısı. [suzgec]: arama anındaki süzgeç (boşsa yok). [suzgecsiz]: sonuç
     * yoksa ve süzgeç seçiliyse, süzgeç olmadan çıkacak sonuç (Görev 4.4).
     */
    data class Hazir(
        val sorgu: LafizSorgusu,
        val ozet: LafizArama.Ozet,
        val kitaplar: List<KitapKaydi>,
        val gruplar: List<SonucDuzeni.AnaGrup>,
        val kapsamBoyutu: Int,
        val nesil: Int,
        val suzgec: AramaSuzgeci = AramaSuzgeci(),
        val suzgecsiz: LafizArama.Ozet? = null,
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

    /** Süzgeç: müellif, eser, dil (Görev 4.4); Kapsam'ın altında. */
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
            if (dallar.isNotEmpty()) append(" · ").append(IlimDallari.ozet(dallar))
            val hepsi = (Kitaplar.liste as? KitapListesi.Hazir)?.kitaplar.orEmpty()
            suzgec.ozet(hepsi)?.let { append(" · Süzgeç: ").append(it) }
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
            sonuc = AramaSonucu.Uyari("Kütüphanede kitap yok. Menü › Yönetim › Kitap Ekle'den Kütüphane.html dosyanızı ekleyin.")
            return
        }
        // Kütüphanede artık olmayan kitap kapsamda kalmasın (panelde görünmez, kaldırılamaz).
        kitaplar = kitaplar.filter { id -> hepsi.any { it.id == id } }.toSet()
        suzgec = suzgec.temizle(hepsi)
        val sz = suzgec
        val suzgecsiz = SonucDuzeni.kapsam(hepsi, kitaplar, dallar)
        val kapsam = SonucDuzeni.kapsam(hepsi, kitaplar, dallar, sz)
        if (suzgecsiz != null && suzgecsiz.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari("Seçili kapsamda kitap yok. Arama seçeneklerinden (+) Kapsam seçimini değiştirin.")
            return
        }
        if (kapsam != null && kapsam.isEmpty()) {
            AramaServisi.birak()
            sonuc = AramaSonucu.Uyari(
                "Süzgece uyan kitap yok (${sz.ozet(hepsi)}). Seçili kapsamda ${suzgecsiz?.size ?: hepsi.size} kitap var ama hiçbiri bu süzgece uymuyor.",
                suzgecYuzunden = true,
            )
            return
        }
        sonuc = AramaSonucu.Calisiyor
        var no = 0
        val genis = if (sz.bos) null else AramaServisi.SuzgecsizKapsam(suzgecsiz?.map { it.id })
        no = AramaServisi.ara(context, s, kapsam?.map { it.id }, SonucDuzeni.ILK, genis) { r ->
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
                        suzgec = sz,
                        suzgecsiz = ilk.suzgecsiz,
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

    /** Okuyucudaki "Kitapta ara": kapsam yalnız o kitap, başlangıç ekranı (dal ve süzgeç kalkar). */
    fun kitaptaAra(kitap: String) {
        kapat()
        kitaplar = setOf(kitap)
        dallar = emptySet()
        suzgec = AramaSuzgeci()
    }

    /** "Süzgeci kaldır": süzgeç boşalır; sonuç ekranındaysa aynı arama yeniden yapılır. */
    fun suzgeciKaldir(context: Context) {
        suzgec = AramaSuzgeci()
        if (gonderildi) ara(context)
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
