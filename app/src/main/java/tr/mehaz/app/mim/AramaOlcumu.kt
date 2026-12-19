package tr.mehaz.app.mim

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Arama ölçümü (1.24.1, K67; 1.25.0 iz zinciri ve ölçütler): kullanıcının soruları ve beklenen kitap/sayfaları; her
 * soru seçilen yöntemlerle aranır; doğru pasajın kaçıncı geldiği, her kanaldaki sırası (soru kelimesi, soru anlamı,
 * Arapça kelime, Arapça anlam, ham anlam) ve **ilk kayıp noktası** gösterilir. Saf mantık (Android'den bağımsız);
 * arama ve ekran [AramaOlcumuIsi] ve Ayarlar'da.
 *
 * Sorular cihazda saklanır (kullanıcının girdiği set; depoya girmez). Sonuçlar yalnız bellekte; özetler (sayılar) ölçüm
 * geçmişine yazılır. Dosyaya aktarma kullanıcının seçtiği yere (ağ yok).
 */
object AramaOlcumu {
    /** Beklenen yer: kitap kimliği ve sayfa numaraları (kitaptaki sayfa no; okuyucunun gösterdiği). */
    data class Beklenen(val kitap: String, val sayfalar: Set<Int>)

    /** Ayar grubu ayar yapmak için, rapor grubu yalnız sonucu bildirmek için (aynı sorularla ayarlayıp raporlamamak). */
    enum class Grup(val ad: String) { AYAR("Ayar"), RAPOR("Rapor") }

    /**
     * Ölçüm sorusu; [beklenen] boşsa kontrol sorusudur (cevabı kütüphanede yok: kart seçilmemeli). [ibare]: beklenen
     * kartta görünmesi gereken cevap ibaresi (isteğe bağlı; cevap cümlesi isabeti için).
     */
    data class Soru(val soru: String, val beklenen: List<Beklenen>, val ibare: String = "", val grup: Grup = Grup.AYAR) {
        val kontrol: Boolean get() = beklenen.isEmpty()
    }

    /**
     * Ölçülen yöntemler (1.25.0): ilk üçü 1.24.1'in; ötekiler yeni + sözlük üstüne birer ayar. [arapcaAday] Arapça
     * aramadan en çok kanıt, [enCokAday] sıralamaya giden en çok aday, [sorguBasina] bir kelime aramasından en çok kanıt.
     */
    enum class Yontem(
        val ad: String,
        val yeni: Boolean,
        val sozluk: Boolean,
        val aciklama: String,
        val arapcaAday: Int = 6,
        val enCokAday: Int = 18,
        val sorguBasina: Int = 9,
        val siralama: Tahkik.SiralamaAyari = Tahkik.SiralamaAyari.VARSAYILAN,
    ) {
        /** K65 sıralaması (1.24.0'ın arama yolu; 1.24.1'deki "… nedir" düzeltmesi bunda da geçerli). */
        ESKI("Eski sıralama", false, false, "1.24.0: Arapça sabit eşik ve pencereyle."),
        YENI("Yeni sıralama", true, false, "Türkçe ve Arapça ayrı sıralanır; Arapça pasaj varsa ilk üçte en az bir tane."),
        SOZLUK("Yeni + sözlük", true, true, "Sorudaki terimler Arapçaya çevrilip Arapça kitaplarda da aranır."),
        GENIS("Yeni + sözlük · geniş aday", true, true, "Daha çok aday: Arapçadan 12, toplam 30 (yavaşlayabilir).", arapcaAday = 12, enCokAday = 30, sorguBasina = 12),
        ANLAM("Yeni + sözlük · anlam ağırlıklı", true, true, "Anlam sırası kelime sırasından ağır basar (anlam 1,3 · kelime 0,7).", siralama = Tahkik.SiralamaAyari(lafizAgirlik = 0.7, anlamAgirlik = 1.3)),
        CESIT("Yeni + sözlük · çeşitli", true, true, "Aynı şeyi söyleyen pasajlar arka arkaya gelmez (MMR 0,7).", siralama = Tahkik.SiralamaAyari(mmr = 0.7)),
        YAZIM("Yeni + sözlük · Arapça yazım", true, true, "Terimin yazımı (ة/ه, ى/ي) pasajla birebir tutarsa öne alınır.", siralama = Tahkik.SiralamaAyari(yazim = true)),
        ;

        companion object {
            /** Ölçümde varsayılan seçili yöntemler. */
            val VARSAYILAN_OLCUM = setOf(ESKI, YENI, SOZLUK)
            fun adla(ad: String?): Yontem? = entries.firstOrNull { it.name == ad }

            /** Kayıtlı ayar: 1.25.0 yöntem adı; yoksa 1.24.1'in iki anahtarı (yeni sıralama, sözlük). */
            fun ayardan(ad: String?, eskiYeni: Boolean, eskiSozluk: Boolean): Yontem = adla(ad) ?: when {
                eskiYeni && eskiSozluk -> SOZLUK
                eskiYeni -> YENI
                else -> ESKI
            }
        }
    }

    /** İlk kayıp noktası (ekranda tek cümle). */
    enum class Kayip(val ad: String) {
        ILK5("İlk 5 içinde"),
        GERIDE("Sıralamada geride"),
        BIRLESIMDE("Kanalda bulundu, aday listesine girmedi"),
        ESIKTE("Arapça anlamda bulundu, güvenlik tabanının altında kaldı"),
        KANITTA("Ham anlam aramasında var, kanıt olarak alınmadı"),
        YOK("Hiçbir kanalda yok"),
    }

    /** Kanal adları (ekranda ve dışa aktarımda). */
    const val KANAL_TR_KELIME = "Soru kelimesi"
    const val KANAL_TR_ANLAM = "Soru anlamı"
    const val KANAL_AR_KELIME = "Arapça kelime"
    const val KANAL_AR_ANLAM = "Arapça anlam"
    const val KANAL_HAM = "Ham anlam"

    /**
     * Aramanın izi (yalnız ölçümde; anahtarlar "kitap|sayfa"): her kanalın sıralı sayfaları, aday listesi, Arapça anlamda
     * tabanın altında kalanlar ve ham anlam araması (kanıt kapısından önce, ilk [HAM_ADAY]).
     */
    data class Iz(
        val kanallar: Map<String, List<String>> = emptyMap(),
        val adaylar: List<String> = emptyList(),
        val esikAlti: List<String> = emptyList(),
        val ham: List<String> = emptyList(),
    )
    const val HAM_ADAY = 50

    fun anahtar(kitap: String, sayfa: Int) = "$kitap|$sayfa"

    /**
     * Bir sorunun bir yöntemdeki sonucu. [sira]: beklenen yerdeki ilk kartın sırası (1'den; seçilenler önce, sonra
     * "Diğer"); yoksa null. [secilen]: seçilen (numaralı) kart sayısı; [arapca]: seçilenlerde Arapça kart; [adayda]:
     * beklenen yer aday listesinde var mı; [seciliDogru]: beklenen yer seçilen kartlarda mı; [kanalSirasi]: kanal adı →
     * beklenen yerin o kanaldaki sırası; [ibareVar]: beklenen kartın alıntısı cevap ibaresini taşıyor mu (ibare yoksa null);
     * [iz]: kısa not (sözlük satırları, en yakın Arapça…); [sureMs]: süre.
     */
    data class Sonuc(
        val sira: Int?,
        val secilen: Int,
        val arapca: Int,
        val adayda: Boolean,
        val iz: String = "",
        val sureMs: Long = 0,
        val hata: String? = null,
        val seciliDogru: Boolean = false,
        val kanalSirasi: Map<String, Int?> = emptyMap(),
        val kayipNoktasi: Kayip? = null,
        val ibareVar: Boolean? = null,
    ) {
        val ilkBeste: Boolean get() = sira != null && sira <= ILK

        /** İlk kayıp noktası (ekranda). */
        fun kayip(kontrol: Boolean): String = when {
            hata != null -> "Hata: $hata"
            kontrol -> if (secilen == 0) "Kontrol: kart seçilmedi (doğru)." else "Kontrol: $secilen kart seçildi (0 beklenirdi)."
            ilkBeste -> "İlk $ILK içinde ($sira. sırada)."
            sira != null -> "Adaylarda var ama sıralamada geride ($sira. sırada)."
            kayipNoktasi == Kayip.KANITTA -> "${Kayip.KANITTA.ad} (ham sırası ${kanalSirasi[KANAL_HAM]})."
            kayipNoktasi != null -> "${kayipNoktasi.ad}."
            else -> "Aday listesinde yok: arama, eşik ya da kanıt kapısında kaldı."
        }

        /** Kanal sıraları tek satır: "Soru kelimesi 3 · Arapça anlam – · Ham anlam 12". */
        fun kanalYazisi(): String = kanalSirasi.entries.joinToString(" · ") { (k, v) -> "$k ${v ?: "–"}" }
    }

    const val ILK = 5

    /** "10", "111-112", "73, 75" → sayfalar; anlaşılmazsa null. En çok 50 sayfa. */
    fun sayfalar(yazi: String): Set<Int>? {
        val s = HashSet<Int>()
        for (p in yazi.split(',', ';', ' ').map { it.trim() }.filter { it.isNotEmpty() }) {
            val ar = p.split('-', '–')
            if (ar.size == 2) {
                val a = ar[0].trim().toIntOrNull() ?: return null
                val b = ar[1].trim().toIntOrNull() ?: return null
                if (a < 1 || b < a || b - a > 50) return null
                s += a..b
            } else {
                s += p.toIntOrNull()?.takeIf { it >= 1 } ?: return null
            }
        }
        return s.takeIf { it.isNotEmpty() && it.size <= 50 }
    }

    fun sayfaYazisi(s: Set<Int>): String {
        val l = s.sorted()
        val parca = ArrayList<String>()
        var i = 0
        while (i < l.size) {
            var j = i
            while (j + 1 < l.size && l[j + 1] == l[j] + 1) j++
            parca += if (j > i) "${l[i]}–${l[j]}" else "${l[i]}"
            i = j + 1
        }
        return parca.joinToString(", ")
    }

    private fun Soru.uyar(kitap: String, sayfa: Int) = beklenen.any { b -> b.kitap == kitap && sayfa in b.sayfalar }
    private fun Soru.uyar(anahtar: String): Boolean {
        val i = anahtar.lastIndexOf('|')
        if (i < 0) return false
        val s = anahtar.substring(i + 1).toIntOrNull() ?: return false
        return uyar(anahtar.substring(0, i), s)
    }

    /**
     * [sirali]: sıralamanın çıktısı (seçilenler numara sırasıyla, sonra elenenler); [adaylar]: sıralamaya giren adaylar;
     * [kanal]: kanal izi (ölçümde; yoksa yalnız sıra ve aday bakılır).
     */
    fun degerlendir(
        s: Soru,
        sirali: List<Tahkik.Kaynak>,
        adaylar: List<Tahkik.Kaynak>,
        iz: String = "",
        sureMs: Long = 0,
        kanal: Iz? = null,
    ): Sonuc {
        val duz = sirali.filterNot { it.elendi }.sortedBy { it.no } + sirali.filter { it.elendi }
        val i = duz.indexOfFirst { s.uyar(it.kitap, it.sayfaNo) }
        val sira = if (i >= 0) i + 1 else null
        val adayda = adaylar.any { s.uyar(it.kitap, it.sayfaNo) }
        val kanalSirasi = kanal?.let { z ->
            (z.kanallar + (KANAL_HAM to z.ham)).mapValues { (_, l) -> l.indexOfFirst { s.uyar(it) }.takeIf { it >= 0 }?.plus(1) }
        }.orEmpty()
        val kayip = if (s.kontrol) null else when {
            sira != null && sira <= ILK -> Kayip.ILK5
            sira != null || adayda -> Kayip.GERIDE
            kanal == null -> null
            kanal.kanallar.values.any { l -> l.any { s.uyar(it) } } || kanal.adaylar.any { s.uyar(it) } -> Kayip.BIRLESIMDE
            kanal.esikAlti.any { s.uyar(it) } -> Kayip.ESIKTE
            kanal.ham.any { s.uyar(it) } -> Kayip.KANITTA
            else -> Kayip.YOK
        }
        val ibareVar = s.ibare.takeIf { it.isNotBlank() && i >= 0 }?.let { ib ->
            val n = AramaNormu.normallestir(ib).trim()
            n.isNotEmpty() && AramaNormu.normallestir(duz[i].alinti).contains(n)
        }
        return Sonuc(
            sira = sira,
            secilen = sirali.count { !it.elendi },
            arapca = sirali.count { !it.elendi && it.arapcaKaynak },
            adayda = adayda,
            iz = iz,
            sureMs = sureMs,
            seciliDogru = sirali.any { !it.elendi && s.uyar(it.kitap, it.sayfaNo) },
            kanalSirasi = kanalSirasi,
            kayipNoktasi = kayip,
            ibareVar = ibareVar,
        )
    }

    /**
     * Yöntemin özeti (beklenenli sorularda): ilk 1/3/5/10'da bulunan, MRR (ilk doğru kartın sırasının tersi, ortalama),
     * Arapça cevaplı sorularda ilk 5, yanlış ret (doğru kart seçilmedi), cevap ibaresi isabeti; kontrol sorularında
     * yanlış kabul (kart seçildi); süre p50/p95.
     */
    data class Ozet(
        val ilkBes: Int,
        val beklenenli: Int,
        val arapcaGelen: Int,
        val kontrolDogru: Int,
        val kontrol: Int,
        val ilkBir: Int = 0,
        val ilkUc: Int = 0,
        val ilkOn: Int = 0,
        val mrr: Double = 0.0,
        val arapcaBeklenen: Int = 0,
        val arapcaIlkBes: Int = 0,
        val yanlisRet: Int = 0,
        val ibare: Int = 0,
        val ibareli: Int = 0,
        val p50Ms: Long = 0,
        val p95Ms: Long = 0,
    ) {
        val yanlisKabul: Int get() = kontrol - kontrolDogru
    }

    /** [arapcaKitap]: kitap Arapça mı (Arapça cevaplı soru: beklenen yerlerin hepsi Arapça kitapta); [grup]: yalnız o grup. */
    fun ozet(sorular: List<Soru>, sonuclar: List<Sonuc?>, arapcaKitap: (String) -> Boolean = { false }, grup: Grup? = null): Ozet {
        var ilk = 0; var bek = 0; var ar = 0; var kd = 0; var k = 0
        var i1 = 0; var i3 = 0; var i10 = 0; var mrr = 0.0; var arB = 0; var arI = 0; var ret = 0; var ib = 0; var ibl = 0
        val sureler = ArrayList<Long>()
        for ((i, s) in sorular.withIndex()) {
            if (grup != null && s.grup != grup) continue
            val r = sonuclar.getOrNull(i) ?: continue
            if (r.hata != null) continue
            sureler += r.sureMs
            if (r.arapca > 0) ar++
            if (s.kontrol) { k++; if (r.secilen == 0) kd++; continue }
            bek++
            val sira = r.sira
            if (sira != null) {
                if (sira <= 1) i1++
                if (sira <= 3) i3++
                if (sira <= ILK) ilk++
                if (sira <= 10) i10++
                mrr += 1.0 / sira
            }
            if (!r.seciliDogru) ret++
            if (s.beklenen.all { arapcaKitap(it.kitap) }) { arB++; if (r.ilkBeste) arI++ }
            r.ibareVar?.let { ibl++; if (it) ib++ }
        }
        sureler.sort()
        fun yuzde(p: Double) = if (sureler.isEmpty()) 0L else sureler[((sureler.size - 1) * p).toInt().coerceIn(0, sureler.size - 1)]
        return Ozet(
            ilk, bek, ar, kd, k, i1, i3, i10, if (bek == 0) 0.0 else mrr / bek, arB, arI, ret, ib, ibl,
            yuzde(0.5), yuzde(0.95),
        )
    }

    /**
     * En iyi yöntem: önce ilk 5'te bulunan çok olan, eşitse MRR'si yüksek, eşitse kontrol doğrusu çok olan, eşitse
     * Arapça kart gelen çok olan; yine eşitse listede önce gelen (az değişiklik) yöntem. Hiç ölçülmemişse null.
     */
    fun enIyi(ozetler: Map<Yontem, Ozet>): Yontem? =
        ozetler.entries.sortedWith(
            compareByDescending<Map.Entry<Yontem, Ozet>> { it.value.ilkBes }
                .thenByDescending { it.value.mrr }
                .thenByDescending { it.value.kontrolDogru }
                .thenByDescending { it.value.arapcaGelen }
                .thenBy { it.key.ordinal },
        ).firstOrNull()?.key

    // ───────────── Saklama ─────────────

    fun yaz(l: List<Soru>): String = MiniJson.yaz(
        l.map { s ->
            buildMap {
                put("soru", s.soru)
                put("beklenen", s.beklenen.map { b -> mapOf("kitap" to b.kitap, "sayfalar" to b.sayfalar.sorted().map { it.toDouble() }) })
                if (s.ibare.isNotBlank()) put("ibare", s.ibare)
                if (s.grup != Grup.AYAR) put("grup", s.grup.name)
            }
        },
    )

    fun oku(json: String?): List<Soru> {
        if (json.isNullOrBlank()) return emptyList()
        val l = runCatching { MiniJson.oku(json) as? List<*> }.getOrNull() ?: return emptyList()
        return l.mapNotNull { o ->
            val m = o as? Map<*, *> ?: return@mapNotNull null
            val soru = (m["soru"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val bek = (m["beklenen"] as? List<*>).orEmpty().mapNotNull { b ->
                val bm = b as? Map<*, *> ?: return@mapNotNull null
                val kitap = bm["kitap"] as? String ?: return@mapNotNull null
                val sayfa = (bm["sayfalar"] as? List<*>).orEmpty().mapNotNull { (it as? Double)?.toInt() }.toSet()
                if (sayfa.isEmpty()) null else Beklenen(kitap, sayfa)
            }
            Soru(soru, bek, (m["ibare"] as? String).orEmpty(), Grup.entries.firstOrNull { it.name == m["grup"] } ?: Grup.AYAR)
        }
    }

    // ───────────── Dosyaya aktarma (TSV; kullanıcının seçtiği yere) ─────────────

    const val TSV_BASLIK = "# Me'haz arama ölçümü · soru\tgrup\tibare\tyerler (kitap:sayfalar | …)\tkitap adları (bilgi)"

    /** Soru setini TSV'ye yazar. Sekme ve satır sonu metinden atılır. [kitapAdi]: kimlikten ad (yalnız bilgi). */
    fun tsvYaz(l: List<Soru>, kitapAdi: (String) -> String? = { null }): String = buildString {
        append(TSV_BASLIK).append('\n')
        for (s in l) {
            val yerler = s.beklenen.joinToString(" | ") { "${it.kitap}:${sayfaYazisi(it.sayfalar)}" }
            val adlar = s.beklenen.joinToString(" | ") { kitapAdi(it.kitap).orEmpty() }
            append(listOf(s.soru, s.grup.ad, s.ibare, yerler, adlar).joinToString("\t") { temiz(it) }).append('\n')
        }
    }

    /** TSV'den soru seti; anlaşılmayan satırlar atlanır (kaç satır atlandığı ikinci değer). */
    fun tsvOku(metin: String): Pair<List<Soru>, Int> {
        val l = ArrayList<Soru>()
        var atlanan = 0
        for (satir in metin.lineSequence()) {
            if (satir.isBlank() || satir.startsWith("#")) continue
            val p = satir.split('\t')
            val soru = p[0].trim()
            if (soru.isEmpty()) { atlanan++; continue }
            val g = p.getOrNull(1)?.trim()
            val grup = Grup.entries.firstOrNull { it.ad.equals(g, true) || it.name.equals(g, true) } ?: Grup.AYAR
            val ibare = p.getOrNull(2)?.trim().orEmpty()
            val yerler = p.getOrNull(3)?.split('|')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
            var bozuk = false
            val bek = yerler.mapNotNull { y ->
                val i = y.lastIndexOf(':')
                val sayfa = if (i > 0) sayfalar(y.substring(i + 1)) else null
                if (sayfa == null) { bozuk = true; null } else Beklenen(y.substring(0, i).trim(), sayfa)
            }
            if (bozuk) { atlanan++; continue }
            l += Soru(soru, bek, ibare, grup)
        }
        return l to atlanan
    }

    /** Sonuçları CSV'ye (tablo programında açılır): soru, grup, yöntem, sıra, kayıp, kanallar, süre. */
    fun csvYaz(sorular: List<Soru>, sonuclar: Map<Yontem, List<Sonuc?>>, model: String?): String = buildString {
        append("soru;grup;yontem;sira;secilen;arapca_kart;dogru_secildi;kayip;kanallar;ibare;sure_ms;anlam_modeli\n")
        for ((y, l) in sonuclar) for ((i, s) in sorular.withIndex()) {
            val r = l.getOrNull(i) ?: continue
            append(
                listOf(
                    s.soru, s.grup.ad, y.ad, r.sira?.toString().orEmpty(), r.secilen.toString(), r.arapca.toString(),
                    if (s.kontrol) "" else if (r.seciliDogru) "evet" else "hayır", r.kayip(s.kontrol), r.kanalYazisi(),
                    when (r.ibareVar) { null -> ""; true -> "evet"; false -> "hayır" }, r.sureMs.toString(), model.orEmpty(),
                ).joinToString(";") { csv(it) },
            ).append('\n')
        }
    }

    private fun temiz(t: String) = t.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    private fun csv(t: String): String {
        val x = t.replace('\n', ' ').replace('\r', ' ')
        return if (x.any { it == ';' || it == '"' }) "\"" + x.replace("\"", "\"\"") + "\"" else x
    }

    // ───────────── Ölçüm geçmişi (yalnız sayılar) ─────────────

    /** Bir ölçümün bir yöntemdeki özeti; farklı anlam modelleri ve sürümler arasında kıyas için saklanır. */
    data class Gecmis(
        val tarih: String,
        val surum: String,
        val model: String,
        val yontem: String,
        val soru: Int,
        val ilkBes: Int,
        val beklenenli: Int,
        val mrr: Double,
        val kontrolDogru: Int,
        val kontrol: Int,
    )
    const val GECMIS_EN_COK = 40

    fun gecmisYaz(l: List<Gecmis>): String = MiniJson.yaz(
        l.takeLast(GECMIS_EN_COK).map { g ->
            mapOf(
                "tarih" to g.tarih, "surum" to g.surum, "model" to g.model, "yontem" to g.yontem, "soru" to g.soru.toDouble(),
                "ilkBes" to g.ilkBes.toDouble(), "beklenenli" to g.beklenenli.toDouble(), "mrr" to g.mrr,
                "kontrolDogru" to g.kontrolDogru.toDouble(), "kontrol" to g.kontrol.toDouble(),
            )
        },
    )

    fun gecmisOku(json: String?): List<Gecmis> {
        if (json.isNullOrBlank()) return emptyList()
        val l = runCatching { MiniJson.oku(json) as? List<*> }.getOrNull() ?: return emptyList()
        return l.mapNotNull { o ->
            val m = o as? Map<*, *> ?: return@mapNotNull null
            fun t(k: String) = m[k] as? String ?: ""
            fun n(k: String) = (m[k] as? Double)?.toInt() ?: 0
            Gecmis(t("tarih"), t("surum"), t("model"), t("yontem"), n("soru"), n("ilkBes"), n("beklenenli"), (m["mrr"] as? Double) ?: 0.0, n("kontrolDogru"), n("kontrol"))
                .takeIf { it.yontem.isNotEmpty() }
        }
    }
}
