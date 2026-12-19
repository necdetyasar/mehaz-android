package tr.mehaz.app

import tr.mehaz.app.core.database.arama.LafizArama
import tr.mehaz.app.core.database.kitap.KitapKaydi

/**
 * Araştır sonuç düzeni (ARAMA.md 5, K25 + Görev 3.2 kullanıcı kararı): ana dal → alt dal kartı → eser eser.
 * Her eserin eşleşen sayfa sayısı ve en çok [ILK] pasajı; "Devamı (N)" [DEVAM]'er pasaj yükler.
 * Kitap birincil dalında bir kez görünür; yalnız ana dalı olan kitap o dalın "Genel" kartında, dalı
 * belirlenmemiş kitaplar en sonda ayrı başlıkta. Sonucu olmayan dal görünmez.
 */
object SonucDuzeni {
    const val ILK = 3
    const val DEVAM = 20
    const val GENEL = "Genel"

    data class EserGrubu(val kitap: KitapKaydi, val sayfa: Int)

    /** [baslik] null: dalı belirlenmemiş kitapların kartı (başlıksız). */
    data class AltGrup(val id: String, val baslik: String?, val eserler: List<EserGrubu>) {
        val toplam: Int get() = eserler.sumOf { it.sayfa }
    }

    data class AnaGrup(val id: String, val baslik: String, val altGruplar: List<AltGrup>) {
        val toplam: Int get() = altGruplar.sumOf { it.toplam }
    }

    private val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr")).apply {
        strength = java.text.Collator.PRIMARY
    }

    /**
     * [sayilar]: kitap başına eşleşen sayfa; listede olmayan kitap (ör. bu arada silinmiş) atlanır. [sirali]: eserler
     * verilen sırada kalır (Hibrit: en ilgili sonucu olan eser önce); değilse çok eşleşen önce.
     */
    fun grupla(kitaplar: List<KitapKaydi>, sayilar: List<LafizArama.KitapSayisi>, sirali: Boolean = false): List<AnaGrup> {
        val kayit = kitaplar.associateBy { it.id }
        val eserler = sayilar.filter { it.sayfa > 0 }.mapNotNull { s -> kayit[s.kitap]?.let { EserGrubu(it, s.sayfa) } }
            .let { l -> if (sirali) l else l.sortedWith(compareByDescending<EserGrubu> { it.sayfa }.thenBy(collator) { it.kitap.baslik }) }
        val dallar = IlimDallari.all.mapNotNull { dal ->
            val bu = eserler.filter { KutuphaneListesi.anaDal(it.kitap)?.id == dal.id }
            if (bu.isEmpty()) return@mapNotNull null
            val altlar = dal.children.mapNotNull { alt ->
                bu.filter { KutuphaneListesi.altDal(it.kitap)?.id == alt.id }.takeIf { it.isNotEmpty() }?.let { AltGrup(alt.id, alt.title, it) }
            }
            val genel = bu.filter { KutuphaneListesi.altDal(it.kitap) == null }
            AnaGrup(dal.id, dal.title, if (genel.isEmpty()) altlar else altlar + AltGrup("${dal.id}-genel", GENEL, genel))
        }
        val dalsiz = eserler.filter { KutuphaneListesi.anaDal(it.kitap) == null }
        return if (dalsiz.isEmpty()) dallar
        else dallar + AnaGrup(KutuphaneListesi.DALSIZ_ID, KutuphaneListesi.DALSIZ, listOf(AltGrup(KutuphaneListesi.DALSIZ_ID, null, dalsiz)))
    }

    /**
     * Aranacak kitaplar: seçili kitaplar (boşsa hepsi), ilim dalı süzgecinden geçenler.
     * Kapsam bütün kütüphaneyse null (sorgu kitap süzmeden çalışır).
     */
    fun kapsam(kitaplar: List<KitapKaydi>, seciliKitaplar: Set<String>, dallar: Set<String>): List<KitapKaydi>? {
        val secili = if (seciliKitaplar.isEmpty()) kitaplar else kitaplar.filter { it.id in seciliKitaplar }
        val sonuc = KutuphaneListesi.dalaGore(secili, dallar)
        return if (sonuc.size == kitaplar.size) null else sonuc
    }

    /** Sonuç listesinin satırları (LazyColumn): her alt dal kartı baş, eser, pasaj, devamı ve son satırlarından oluşur. */
    sealed interface Satir {
        val anahtar: String

        data class AnaBaslik(val grup: AnaGrup) : Satir {
            override val anahtar get() = "a:${grup.id}"
        }
        /** [baslikli] false: sonuçta tek kart var; dal başlıkları gösterilmez, yalnız kartın üst kenarı (K71). */
        data class KartBasi(val grup: AltGrup, val baslikli: Boolean = true) : Satir {
            override val anahtar get() = "k:${grup.id}"
        }
        /** [kismi]: kitabın arama dizini bitmemiş; sayı "en az"dır. */
        data class Eser(val eser: EserGrubu, val ilk: Boolean, val kismi: Boolean = false) : Satir {
            override val anahtar get() = "e:${eser.kitap.id}"
        }
        data class Pasaj(val eser: EserGrubu, val bulgu: LafizArama.Bulgu) : Satir {
            override val anahtar get() = "p:${eser.kitap.id}:${bulgu.sira}"
        }
        /** [kalan]: henüz gösterilmeyen eşleşen sayfa sayısı. */
        data class Devami(val eser: EserGrubu, val kalan: Int, val yukleniyor: Boolean) : Satir {
            override val anahtar get() = "d:${eser.kitap.id}"
        }
        data class KartSonu(val grup: AltGrup) : Satir {
            override val anahtar get() = "s:${grup.id}"
        }
    }

    fun satirlar(
        gruplar: List<AnaGrup>,
        bulgular: Map<String, List<LafizArama.Bulgu>>,
        yukleniyor: Set<String>,
        eksik: Collection<String> = emptyList(),
    ): List<Satir> {
        val l = ArrayList<Satir>()
        // K71: tek kart varsa "Dalı belirlenmemiş › Kitaplar" gibi başlıklar kalabalık eder; yalnız eserler görünür.
        val tek = gruplar.sumOf { it.altGruplar.size } == 1
        for (g in gruplar) {
            if (!tek) l += Satir.AnaBaslik(g)
            for (alt in g.altGruplar) {
                l += Satir.KartBasi(alt, baslikli = !tek)
                alt.eserler.forEachIndexed { i, e ->
                    l += Satir.Eser(e, i == 0, e.kitap.id in eksik)
                    val b = bulgular[e.kitap.id].orEmpty()
                    b.forEach { l += Satir.Pasaj(e, it) }
                    val kalan = e.sayfa - b.size
                    if (kalan > 0) l += Satir.Devami(e, kalan, e.kitap.id in yukleniyor)
                }
                l += Satir.KartSonu(alt)
            }
        }
        return l
    }
}
