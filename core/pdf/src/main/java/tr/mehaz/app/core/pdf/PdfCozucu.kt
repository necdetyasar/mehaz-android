package tr.mehaz.app.core.pdf

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * PDF'i okunur satırlara çeviren "çakı" (Paket A2, K74). Belgeye özgü ayar yoktur; her belgede şu adımlar
 * kendi kanıtıyla karar verir:
 *  1. Örnek sayfalardan her yazı tipinin metni toplanır ve [DilOlcer] ile sınanır:
 *     düzgün → olduğu gibi; Latin yuvalarına gömülmüş eski Arapça → [KodCozucu] yollarından en iyisiyle çözülür;
 *     hiçbir yol tutmuyorsa → "okunamadı" (çöp metin yerine yer tutucu; satırın kutusu OCR ile okunur, K75).
 *  2. Arapça satırların hangi sırayla kurulacağı (çizim sırası / geometri) yine örnek sayfalarda ölçülerek seçilir.
 *  1b. (3.0.0, K76, Görev 11.4) [Ogretmen] verilmişse Arapça yazı tiplerinin okuması birkaç örnek sayfanın OCR'ıyla
 *     sınanır; bozuksa [YaziTipiOgrenici] glif → harf tablosu öğrenir, tablo ayrılmış sayfalarda tutarsa kullanılır,
 *     tutmazsa yazı tipi "okunamadı" sayılır (satırları OCR okur). Bozuk metin sessizce yazılmaz.
 *  3. Her sayfa [SatirKurucu] ile satırlara, başlık ipuçlarıyla birlikte çevrilir. İçindekiler PDF yer imlerinden,
 *     basılı sayfa numaraları sayfa etiketlerinden gelir.
 */
class PdfCozucu(private val kaynak: Kaynak, private val ogretmen: Ogretmen? = null) {

    /** pdfium'dan bağımsız girdi (testte uydurma kaynak verilebilir). */
    interface Kaynak {
        val sayfaSayisi: Int
        fun sayfa(no: Int): HamSayfa
        fun etiket(no: Int): String?
        fun yerImleri(): List<YerImi>
    }

    sealed class Karar {
        object Normal : Karar()
        data class Coz(val yol: KodCozucu.Yol) : Karar()
        object Okunamaz : Karar()
        /** Öğrenilmiş tablo (Görev 11.4): kod → karşılık ("" atılır). Tabloda olmayan kod [yedek] kararla okunur. */
        data class Tablo(val tablo: Map<Int, String>, val yedek: Karar, val hata: Double = 0.0) : Karar()
    }

    /** Satır kutusu (PDF noktası, y yukarı). */
    data class Kutu(val sol: Float, val alt: Float, val sag: Float, val ust: Float)

    /**
     * [okunamazKutu]: satırda okunamayan yer varsa satırın kutusu (OCR o bölgeyi okur); yoksa null.
     * [okunamazParca] (3.0.0, 11.6): okunamayan yer tek parçaysa ve metinde tek "okunamadı" işareti varsa yalnız o
     * parçanın kutusu; OCR'ın okuduğu yalnız işaretin yerine yazılır, satırın okunabilen kısmı korunur.
     */
    data class PdfSatiri(
        val metin: String, val baslik: Boolean, val paragrafBasi: Boolean, val okunamazKutu: Kutu? = null,
        val okunamazParca: Kutu? = null,
    )
    data class CozulmusSayfa(
        val satirlar: List<PdfSatiri>, val okunamazParca: Int, val arapSatir: Int,
        /** Sayfanın nokta cinsinden genişliği ve yüksekliği (görüntü kırpmak için). */
        val genislik: Float = 0f, val yukseklik: Float = 0f,
        /**
         * 3.0.0 (11.6, denetçi): sayfada OCR'dan öğrenilmiş yazı tipi tablosuyla çözülen harf varsa güven (0–100,
         * tablonun ayrılmış sayfalardaki doğruluğu). Bu metin OCR türevidir: sayfa "OCR – kontrol edilmedi" yazılır.
         */
        val ogrenmeGuveni: Int? = null,
    )

    data class Rapor(
        val siralama: SatirKurucu.Siralama,
        val cozulenYaziTipleri: List<String>,
        val okunamazYaziTipleri: List<String>,
        /** Tablosu öğrenilen yazı tipleri (Görev 11.4). */
        val ogrenilenYaziTipleri: List<String> = emptyList(),
        /** Öğrenmenin kısa kaydı (yazı tipi: harf, bugünkü hata, tablo hatası, karar); kullanıcıya gösterilmez. */
        val ogrenmeKaydi: List<String> = emptyList(),
    )

    data class Sonuc(
        val sayfalar: List<CozulmusSayfa>,
        val icindekiler: List<YerImi>,
        /** Basılı sayfa etiketleri (sayfa sırasıyla); PDF'te anlamlı etiket yoksa null. */
        val etiketler: List<String?>?,
        val rapor: Rapor,
    )

    /** Yazı tipi anahtarı → karar. Örnek sayfalarda görülmeyen yazı tipi ilk göründüğü sayfada karara bağlanır. */
    private val kararlar = HashMap<String, Karar>()
    private var siralama = SatirKurucu.Siralama.GEOMETRI

    fun coz(iptalMi: () -> Boolean = { false }, ilerleme: (okunan: Int, toplam: Int) -> Unit = { _, _ -> }): Sonuc {
        val toplam = kaynak.sayfaSayisi
        val ornekler = ornekSayfalar(toplam).map { it to kaynak.sayfa(it) }
        if (iptalMi()) throw InterruptedException()
        kararlar.clear()
        kararlar.putAll(yaziTipiKararlari(ornekler.map { it.second }))
        siralama = siralamaSec(ornekler.map { it.second })
        ogrenmeKaydi.clear()
        if (ogretmen != null) {
            ogren(ornekler, iptalMi)
            // Sıralama yolu bozuk metinle seçilmişti; tablo öğrenildiyse düzgün metinle yeniden seçilir.
            if (kararlar.values.any { it is Karar.Tablo }) siralama = siralamaSec(ornekler.map { it.second })
        }
        val ornekHazir = ornekler.toMap()
        val ham = ArrayList<List<SatirKurucu.Satir>>(toplam)
        val olculer = ArrayList<Pair<Float, Float>>(toplam)
        val tabloHatalari = ArrayList<Double>(toplam)
        for (i in 0 until toplam) {
            if (iptalMi()) throw InterruptedException()
            val s = ornekHazir[i] ?: kaynak.sayfa(i)
            ham += sayfaSatirlari(s, siralama)
            tabloHatalari += sayfaTabloHatasi
            olculer += s.genislik to s.yukseklik
            if (i % 5 == 4 || i == toplam - 1) ilerleme(i + 1, toplam)
        }
        // Gövde yazı boyutu: bütün satırların harf ağırlıklı ortancası. 2.6.0: binlerce sayfalık kitapta her harf için
        // ayrı sayı tutmak belleği bitiriyordu (2.433 sayfalık PDF'te "Bellek yetersiz"); 0,1 noktalık sayım tablosuyla.
        val govde = agirlikliOrtanca(ham)
        var satirSayisi = 0
        var kalinSayisi = 0
        for (l in ham) for (s in l) { satirSayisi++; if (s.kalin) kalinSayisi++ }
        val kalinOrani = if (satirSayisi == 0) 0.0 else kalinSayisi.toDouble() / satirSayisi
        val sayfalar = ham.mapIndexed { sayfaNo, satirlar ->
            var okunamaz = 0
            val donusmus = satirlar.mapIndexed { i, s ->
                okunamaz += s.metin.count { it == Yazi.OKUNAMADI }
                val kisa = s.metin.length in 2..150
                val buyuk = govde > 0 && s.boyut >= govde * 1.18f
                // Kalınlıkla başlık: yalnız kendi başına duran kısa satır (önünde aralık var, ardından kalın satır
                // gelmiyor ya da aralık var). Kalın dizilmiş Arapça metin paragrafı başlık sayılmaz.
                val sonraki = satirlar.getOrNull(i + 1)
                val tekBasina = (s.paragrafBasi || i == 0) && (sonraki == null || sonraki.paragrafBasi || !sonraki.kalin)
                val kalinBaslik = s.kalin && kalinOrani < 0.5 && s.metin.length in 2..90 && tekBasina
                // Harfi olmayan satır (okunamadı işareti, yalnız noktalama/rakam) başlık olmaz.
                val harfli = s.metin.any { Character.isLetter(it) }
                val kutu = if (s.okunamazVar && s.sag > s.sol) Kutu(s.sol, s.alt, s.sag, s.ust) else null
                val parca = s.okunamazParca?.takeIf { (a, b) -> kutu != null && b > a && s.metin.count { it == Yazi.OKUNAMADI } == 1 }
                    ?.let { (a, b) -> Kutu(a, s.alt, b, s.ust) }
                PdfSatiri(s.metin, kisa && (buyuk || kalinBaslik) && !s.okunamaz && harfli, s.paragrafBasi, kutu, parca)
            }
            val th = tabloHatalari[sayfaNo]
            CozulmusSayfa(
                donusmus, okunamaz, satirlar.count { it.arapca }, olculer[sayfaNo].first, olculer[sayfaNo].second,
                ogrenmeGuveni = if (th < 0) null else Math.round((1.0 - th) * 100).toInt().coerceIn(0, 100),
            )
        }
        val etiketler = (0 until toplam).map { runCatching { kaynak.etiket(it) }.getOrNull() }
        val anlamli = etiketler.withIndex().any { (i, e) -> e != null && e != (i + 1).toString() }
        val yerImleri = runCatching { kaynak.yerImleri() }.getOrDefault(emptyList()).filter { it.sayfa in 0 until toplam }
        return Sonuc(
            sayfalar, yerImleri, if (anlamli) etiketler else null,
            Rapor(
                siralama,
                kararlar.filterValues { it is Karar.Coz }.keys.sorted(),
                kararlar.filterValues { it is Karar.Okunamaz }.keys.sorted(),
                kararlar.filterValues { it is Karar.Tablo }.keys.sorted(),
                ogrenmeKaydi.toList(),
            ),
        )
    }

    /** Satır boyutlarının harf sayısıyla ağırlıklı ortancası (satır başına en çok 200 harf sayılır). */
    private fun agirlikliOrtanca(ham: List<List<SatirKurucu.Satir>>): Float {
        val sayim = java.util.TreeMap<Int, Long>()
        var toplam = 0L
        for (l in ham) for (s in l) {
            if (s.okunamaz) continue
            val w = minOf(s.metin.length, 200).toLong()
            if (w == 0L) continue
            sayim.merge(Math.round(s.boyut * 10f), w, Long::plus)
            toplam += w
        }
        if (toplam == 0L) return 0f
        // Eski yöntemle aynı sıradaki eleman (toplam/2, 0'dan), 0,1 nokta hassasiyetle.
        val hedef = toplam / 2
        var birikim = 0L
        for ((k, w) in sayim) {
            birikim += w
            if (birikim > hedef) return k / 10f
        }
        return sayim.lastKey() / 10f
    }

    // ------------------------------------------------------------ yazı tipi kararları

    private class YaziTipiOrnegi { val kodlar = ArrayList<Int>(); var toplam = 0; var eslemeHatasi = 0 }

    internal fun yaziTipiKararlari(ornekler: List<HamSayfa>): Map<String, Karar> = topla(ornekler).mapValues { (ad, o) -> karar(ad, o) }

    private fun topla(ornekler: List<HamSayfa>): Map<String, YaziTipiOrnegi> {
        val toplanan = HashMap<String, YaziTipiOrnegi>()
        for (s in ornekler) {
            val latin = temizLatin(s)
            for (g in s.glifler.sortedBy { it.sira }) {
                if (g.kod <= 0x0D && g.kod != 0x09 || g.sira in latin) continue
                val ad = anahtar(s, g)
                val o = toplanan.getOrPut(ad) { YaziTipiOrnegi() }
                o.toplam++
                if (g.eslemeHatasi) o.eslemeHatasi++
                if (o.kodlar.size < 40_000) o.kodlar += if (Yazi.bosluk(g.kod)) 0x20 else g.kod
            }
        }
        return toplanan
    }

    /**
     * Kararın anahtarı: yazı tipi adı, alt küme öneki ("ABCDEF+") atılmış. Bölüm bölüm üretilip birleştirilmiş
     * PDF'te aynı yazı tipinin her bölümde farklı öneki olur; karar yine paylaşılır.
     */
    private fun anahtar(s: HamSayfa, g: Glif): String = (s.yaziTipleri.getOrNull(g.yaziTipi) ?: "").replace(ONEK, "")

    /** Örnek sayfalarda hiç görülmemiş yazı tipi (ör. yalnız birkaç sayfadaki dua yazısı) bu sayfanın metniyle sınanır. */
    private fun eksikKararlar(s: HamSayfa) {
        if (s.glifler.all { anahtar(s, it) in kararlar }) return
        for ((ad, o) in topla(listOf(s))) {
            if (ad in kararlar) continue
            val k = karar(ad, o)
            // Az metinle "normal" kararı kesin değildir: sonraki sayfada yeniden sınanır.
            if (k != Karar.Normal || o.kodlar.size >= 40) kararlar[ad] = k
        }
    }

    private fun karar(ad: String, o: YaziTipiOrnegi): Karar {
        val metin = buildString { for (k in o.kodlar) appendCodePoint(k) }
        val harfler = o.kodlar.filter { Character.isLetter(it) }
        val arapHarf = harfler.count { Yazi.arapHarfMi(it) }
        val eslemeOrani = if (o.toplam == 0) 0.0 else o.eslemeHatasi.toDouble() / o.toplam
        if (harfler.size >= 40 && arapHarf * 2 >= harfler.size) {
            // Unicode Arapça ama harf eşlemesi yanlış olabilir: hiçbir yönde Arapça kuralına uymuyorsa okunamaz.
            // Edat listesi Arapçaya göredir; Osmanlıca, Farsça, Urduca metinde düşük çıkar. Bu yüzden yalnız eşleme
            // hatası da yüksekse okunamaz denir.
            val o2 = DilOlcer.arapca(metin)
            val tutmuyor = o2.kelime >= 40 && (o2.duz + o2.ters).toDouble() / o2.kelime < 0.02
            return if (tutmuyor && eslemeOrani >= 0.3) Karar.Okunamaz else Karar.Normal
        }
        val latin = DilOlcer.latin(metin)
        val semboller = o.kodlar.count { it in 0xF000..0xF0FF }
        val supheli = latin.cop >= 0.08 || eslemeOrani >= 0.3 || semboller * 3 >= o.kodlar.size
        if (!supheli || o.kodlar.size < 15) return Karar.Normal
        // Eski kodlama yolları: en düzgün Arapça veren seçilir; yeterince düzgün değilse çözülmez.
        val dizi = o.kodlar.toIntArray()
        class Aday(val yol: KodCozucu.Yol, val oran: Double, val bozuk: Int)
        var enIyi: Aday? = null
        for (yol in KodCozucu.YOLLAR) {
            val c = KodCozucu.cozDizi(dizi, yol)
            val bozuk = c.count { it == '\uFFFD' }
            val harf = c.count { Character.isLetter(it) }
            if (harf == 0 || bozuk * 10 > harf) continue
            val olc = DilOlcer.arapca(c)
            if (!olc.arapcaGibi) continue
            val oran = (olc.duz + olc.ters).toDouble() / olc.kelime
            // Harf bölgesi aynı kod sayfalarında (ISO-8859-6 / Mac Arabic) puan eşit çıkar: çözülemeyen glifi az olan
            // (noktalama ve rakamı da çözen) yol seçilir.
            if (enIyi == null || oran > enIyi.oran + 0.005 || (oran > enIyi.oran - 0.005 && bozuk < enIyi.bozuk)) enIyi = Aday(yol, oran, bozuk)
        }
        if (enIyi != null) return Karar.Coz(enIyi.yol)
        val anlamsiz = latin.cop >= 0.2 || eslemeOrani >= 0.5 || (semboller * 3 >= o.kodlar.size && latin.edat < 0.02)
        return if (anlamsiz && o.kodlar.size >= 30) Karar.Okunamaz else Karar.Normal
    }

    // ------------------------------------------------------------ sıralama yolu

    private fun siralamaSec(ornekler: List<HamSayfa>): SatirKurucu.Siralama {
        var geo = 0.0
        var ciz = 0.0
        var arapVar = false
        for (s in ornekler) {
            val gs = SatirKurucu.Siralama.values().associateWith { sayfaSatirlari(s, it) }
            for ((yol, satirlar) in gs) {
                val metin = satirlar.filter { it.arapca }.joinToString("\n") { it.metin }
                if (metin.isEmpty()) continue
                arapVar = true
                val o = DilOlcer.arapca(metin)
                val p = o.puan * o.kelime
                if (yol == SatirKurucu.Siralama.GEOMETRI) geo += p else ciz += p
            }
        }
        if (!arapVar) return SatirKurucu.Siralama.GEOMETRI
        // Çizim sırası ancak açıkça daha iyiyse seçilir; geometri her üreticide aynı davranır.
        return if (ciz > geo + maxOf(abs(geo) * 0.1, 5.0)) SatirKurucu.Siralama.CIZIM else SatirKurucu.Siralama.GEOMETRI
    }

    // ------------------------------------------------------------ sayfa

    /** Son [sayfaSatirlari] çağrısında tabloyla çözülen yazı tiplerinin en büyük sınama hatası; tablo yoksa -1. */
    private var sayfaTabloHatasi = -1.0

    internal fun sayfaSatirlari(s: HamSayfa, yol: SatirKurucu.Siralama): List<SatirKurucu.Satir> {
        sayfaTabloHatasi = -1.0
        val duz = ArrayList<SatirKurucu.G>(s.glifler.size)
        val donuk = ArrayList<Glif>()
        eksikKararlar(s)
        val komsuYol = komsuCozumleri(s)
        val latin = temizLatin(s)
        for (g in s.glifler) {
            if (g.kod == 0 || g.kod == 0x0D || g.kod == 0x0A || g.kod == 0xFFFE || g.kod == 0xFFFF) continue
            if (abs(sin(g.aci.toDouble())) > 0.1) { donuk += g; continue }
            val ad = s.yaziTipleri.getOrNull(g.yaziTipi) ?: ""
            val k = if (g.sira in latin) Karar.Normal else komsuYol[g.sira]?.let { Karar.Coz(it) } ?: kararlar[anahtar(s, g)] ?: Karar.Normal
            val kalin = g.kalinlik >= 600 || ad.contains("Bold", true) || ad.contains("Black", true) || ad.contains("Heavy", true)
            // pdfium'un tahmin ettiği boşluklar atılır: kelime aralığını satır kurucu kendi ölçer.
            if (g.uretilmis) continue
            if (k is Karar.Tablo) {
                if (tabloGlifi(g, k, kalin, duz)) {
                    if (!Yazi.bosluk(g.kod)) sayfaTabloHatasi = maxOf(sayfaTabloHatasi, k.hata)
                    continue
                }
            }
            if (k !is Karar.Coz && k !is Karar.Tablo && Yazi.bosluk(g.kod)) {
                duz += SatirKurucu.G(0x20, g.sol, g.sag, g.alt, g.ust, g.x, g.y, g.boyut, g.sira, kalin, false, bosluk = true, genisSol = g.genisSol, genisSag = g.genisSag)
                continue
            }
            // pdfium satır sonunda kelime bölen tireyi U+0002 olarak verir (3.0.1): tire atılırsa kelimenin iki yarısı
            // birleşemez ("ar-" + "kasından"). Yalnız mürekkebi olan ve tanınan yazı tipindeki kod tiredir.
            var kod = if (g.kod == SATIR_SONU_TIRESI && k == Karar.Normal && g.sag - g.sol > 0.05f * g.boyut) '-'.code else g.kod
            var okunamaz = false
            when (k) {
                is Karar.Coz -> {
                    // Eski yazı tipinde boşluk yuvasına (Mac Roman 0xCA, 1252 0xA0) konmuş harf: pdfium boşluk verir ama
                    // glifin mürekkebi vardır. Mürekkepli "boşluk" o yuvanın baytıyla çözülür.
                    val murekkep = (g.sag - g.sol) > g.boyut * 0.15f && (g.ust - g.alt) > g.boyut * 0.15f
                    val c = if (Yazi.bosluk(g.kod) && murekkep) KodCozucu.bosYuva(k.yol).takeIf { it > 0 } ?: KodCozucu.coz(g.kod, k.yol) else KodCozucu.coz(g.kod, k.yol)
                    if (c < 0) okunamaz = true else kod = c
                }
                // Tanınmayan yazı tipinde rakam ve simge de güvenilmez (uydurma sayı gibi görünür): hepsi işaretlenir.
                Karar.Okunamaz -> okunamaz = true
                // tabloGlifi yalnız tablodaki kodu işler; buraya düşen kodun yedeği eski karar (Normal ya da okunamaz).
                is Karar.Tablo -> if (k.yedek == Karar.Okunamaz) okunamaz = true else if (g.kod in 0xE000..0xF8FF || g.kod == 0xFFFD) okunamaz = true
                Karar.Normal -> if (g.kod in 0xE000..0xF8FF || g.kod == 0xFFFD || g.eslemeHatasi && g.kod !in 0x20..0x7E && !Character.isLetter(g.kod)) continue
            }
            if (Yazi.bosluk(kod)) {
                duz += SatirKurucu.G(0x20, g.sol, g.sag, g.alt, g.ust, g.x, g.y, g.boyut, g.sira, kalin, false, bosluk = true, genisSol = g.genisSol, genisSag = g.genisSag)
                continue
            }
            // Yalnız hareke olan sunum biçimi (ﱣ, ﹼ…) harf gibi ayrı birim olmasın: harekeleri harfine bağlanır.
            val isaret = if (okunamaz) null else Yazi.isaretBicimi(kod)
            if (isaret != null) {
                for (m in isaret) duz += SatirKurucu.G(m, g.sol, g.sag, g.alt, g.ust, g.x, g.y, g.boyut, g.sira, kalin, false, genisSol = g.genisSol, genisSag = g.genisSag)
                continue
            }
            duz += SatirKurucu.G(kod, g.sol, g.sag, g.alt, g.ust, g.x, g.y, g.boyut, g.sira, kalin, okunamaz, genisSol = g.genisSol, genisSag = g.genisSag)
        }
        val satirlar = SatirKurucu(yol).kur(duz).toMutableList()
        // Döndürülmüş yazı (kenar notu, filigran): çizim sırasıyla sona eklenir.
        if (donuk.isNotEmpty()) {
            val m = buildString { for (g in donuk.sortedBy { it.sira }) if (!g.uretilmis || g.kod == 0x20) appendCodePoint(g.kod) }
            val t = Yazi.sonHal(m)
            if (t.isNotEmpty()) satirlar += SatirKurucu.Satir(t, donuk[0].boyut, false, 0f, 0f, 0f, t.any { Yazi.arapHarfMi(it.code) }, true, false)
        }
        return satirlar
    }

    /**
     * Tablodaki glifi satır birimlerine çevirir; işlediyse true. Birden çok harfli karşılık (ﻻ, ﷲ bağı) glifin kutusu
     * harf sayısınca bölünerek yazılır: Arapçada ilk harf sağdadır.
     */
    private fun tabloGlifi(g: Glif, k: Karar.Tablo, kalin: Boolean, duz: MutableList<SatirKurucu.G>): Boolean {
        val s = k.tablo[g.kod] ?: return false
        if (s.isEmpty()) return true
        val kodlar = s.codePoints().toArray()
        if (kodlar.size == 1 || kodlar.all { Yazi.isaretMi(it) }) {
            for (c in kodlar) duz += SatirKurucu.G(c, g.sol, g.sag, g.alt, g.ust, g.x, g.y, g.boyut, g.sira, kalin, false, genisSol = g.genisSol, genisSag = g.genisSag)
            return true
        }
        val harfler = kodlar.filter { !Yazi.isaretMi(it) }
        val rtl = Yazi.arapMi(harfler.first())
        val w = (g.sag - g.sol) / harfler.size
        val gw = (g.genisSag - g.genisSol) / harfler.size
        var h = -1
        for (c in kodlar) {
            if (!Yazi.isaretMi(c)) h++
            val n = h.coerceAtLeast(0)
            val sol = if (rtl) g.sag - (n + 1) * w else g.sol + n * w
            val gsol = if (rtl) g.genisSag - (n + 1) * gw else g.genisSol + n * gw
            duz += SatirKurucu.G(c, sol, sol + w, g.alt, g.ust, sol + if (rtl) w else 0f, g.y, g.boyut, g.sira, kalin, false, genisSol = gsol, genisSag = gsol + gw)
        }
        return true
    }

    // ------------------------------------------------------------ yazı tipi öğrenme (Görev 11.4)

    private val ogrenmeKaydi = ArrayList<String>()

    /** Glifin bugünkü kararla okunuşu (öğrenme ve sınama için); okunamıyorsa null. */
    private fun mevcutOkuma(k: Karar, g: Glif): String? = when (k) {
        is Karar.Coz -> KodCozucu.coz(g.kod, k.yol).takeIf { it > 0 }?.let { String(Character.toChars(it)) }
        Karar.Okunamaz -> null
        is Karar.Tablo -> k.tablo[g.kod] ?: mevcutOkuma(k.yedek, g)
        Karar.Normal -> if (g.kod in 0xE000..0xF8FF || g.kod == 0xFFFD || g.kod < 0x20) null else String(Character.toChars(g.kod))
    }

    /** Öğrenmeye aday yazı tipi: Arapça okunan, eski kodlamayla çözülen, okunamayan ya da özel alan kodlu. */
    private fun ogrenmeAdaylari(ornekler: List<HamSayfa>): Set<String> {
        val aday = HashSet<String>()
        for ((ad, o) in topla(ornekler)) {
            val k = kararlar[ad] ?: continue
            if (o.kodlar.size < 30) continue
            val harf = o.kodlar.count { Character.isLetter(it) }
            val arap = o.kodlar.count { Yazi.arapMi(it) }
            val ozel = o.kodlar.count { it in 0xE000..0xF8FF }
            if (k != Karar.Normal || arap * 10 >= max(harf, 1) * 3 || ozel * 10 >= o.kodlar.size * 3) aday += ad
        }
        return aday
    }

    /** Sayfanın OCR satırlarına düşen glifler (Arapça satırlar; sağdan sola). */
    private fun ornekSatirlari(s: HamSayfa, ocr: List<OgretmenSatiri>): List<YaziTipiOgrenici.Ornek> {
        val satirlar = ocr.filter { it.ust > it.alt && YaziTipiOgrenici.arapPayi(it.metin) >= 0.6 && YaziTipiOgrenici.harfler(it.metin).length >= 4 }
        if (satirlar.isEmpty()) return emptyList()
        val kovalar = Array(satirlar.size) { ArrayList<YaziTipiOgrenici.Parca>() }
        for (g in s.glifler) {
            if (g.uretilmis || g.kod == 0 || g.kod == 0x0D || g.kod == 0x0A || g.kod == 0xFFFE || g.kod == 0xFFFF) continue
            if (abs(sin(g.aci.toDouble())) > 0.1) continue
            val murekkep = (g.sag - g.sol) > g.boyut * 0.15f && (g.ust - g.alt) > g.boyut * 0.15f
            if (Yazi.bosluk(g.kod) && !murekkep) continue
            val cx = (g.sol + g.sag) / 2f
            val cy = (g.alt + g.ust) / 2f
            var en = -1
            var enUzak = Float.MAX_VALUE
            satirlar.forEachIndexed { i, l ->
                val h = l.ust - l.alt
                if (cx < l.sol - h * 0.5f || cx > l.sag + h * 0.5f || cy < l.alt - h * 0.25f || cy > l.ust + h * 0.25f) return@forEachIndexed
                val u = abs(cy - (l.alt + l.ust) / 2f)
                if (u < enUzak) { enUzak = u; en = i }
            }
            if (en < 0) continue
            val ad = anahtar(s, g)
            val k = kararlar[ad] ?: Karar.Normal
            kovalar[en] += YaziTipiOgrenici.Parca(ad, g.kod, mevcutOkuma(k, g), g.sol, g.sag, g.alt, g.ust, g.sira, (g.genisSol + g.genisSag) / 2f)
        }
        return satirlar.indices.mapNotNull { i ->
            val p = kovalar[i]
            if (p.size < 3) null else YaziTipiOgrenici.Ornek(YaziTipiOgrenici.sirala(p), satirlar[i].metin)
        }
    }

    private fun ogren(ornekler: List<Pair<Int, HamSayfa>>, iptalMi: () -> Boolean) {
        val og = ogretmen ?: return
        val adaylar = ogrenmeAdaylari(ornekler.map { it.second })
        if (adaylar.isEmpty()) return
        // En çok aday glif taşıyan sayfalar (en çok OGRENME_SAYFA); her üçüncüsü sınamaya ayrılır.
        val secilen = ornekler
            .map { (no, s) -> Triple(no, s, s.glifler.count { anahtar(s, it) in adaylar }) }
            .filter { it.third >= 30 }
            .sortedByDescending { it.third }
            .take(OGRENME_SAYFA)
            .sortedBy { it.first }
        if (secilen.size < 2) return
        val ogrenme = ArrayList<YaziTipiOgrenici.Ornek>()
        val sinama = ArrayList<YaziTipiOgrenici.Ornek>()
        secilen.forEachIndexed { i, (no, s, _) ->
            if (iptalMi()) throw InterruptedException()
            val ocr = runCatching { og.satirlar(no) }.getOrNull()
            if (ocr == null) { ogrenmeKaydi += "öğretmen sayfa ${no + 1}'i okuyamadı; öğrenme yapılmadı"; return }
            val l = ornekSatirlari(s, ocr)
            if (i % 3 == 2) sinama += l else ogrenme += l
        }
        if (ogrenme.isEmpty()) return
        // Metin katmanı belirgin biçimde yanlışsa (harfleri karışmış yazı tipi) onun okuması ipucu olarak kullanılmaz:
        // yoksa öğrenme yanlış harfe yapışır. Ölçü: öğrenme satırlarında bugünkü okumanın OCR'a uzaklığı.
        val guvenilmez = YaziTipiOgrenici.sina(ogrenme, emptyMap()).filterValues { it.harf >= 80 && it.mevcutHata > GUVENILMEZ }.keys
        if (guvenilmez.isNotEmpty()) {
            val temiz = { l: List<YaziTipiOgrenici.Ornek> -> l.map { o -> YaziTipiOgrenici.Ornek(o.parcalar.map { if (it.yt in guvenilmez) it.mevcutsuz() else it }, o.ocr) } }
            val o2 = temiz(ogrenme); ogrenme.clear(); ogrenme += o2
            val s2 = temiz(sinama); sinama.clear(); sinama += s2
        }
        val tablolar = YaziTipiOgrenici.ogren(ogrenme)
        var sonuc = YaziTipiOgrenici.sina(sinama, tablolar)
        // Sınama satırı az kalan yazı tipi bütün satırlarla ölçülür (yine de tablonun gördüğü glif dışı hata sayılır).
        val tumu by lazy { YaziTipiOgrenici.sina(ogrenme + sinama, tablolar) }
        for (ad in adaylar.sorted()) {
            val olc = sonuc[ad]?.takeIf { it.harf >= 80 } ?: tumu[ad] ?: continue
            if (olc.harf < 80) continue
            val eski = kararlar[ad] ?: Karar.Normal
            val tablo = tablolar[ad]
            val yeni: Karar = when {
                olc.mevcutHata <= IYI && olc.tabloHata >= olc.mevcutHata - 0.003 -> eski
                tablo != null && olc.tabloKapsam >= 0.3 && olc.tabloHata <= KABUL && olc.tabloHata < olc.mevcutHata -> Karar.Tablo(tablo, if (ad in guvenilmez) Karar.Okunamaz else eski, olc.tabloHata)
                olc.mevcutHata <= KABUL -> eski
                else -> Karar.Okunamaz
            }
            kararlar[ad] = yeni
            ogrenmeKaydi += "$ad: ${olc.harf} harf, bugünkü %.1f%%, tablo %.1f%% (kapsam %.0f%%) → %s".format(
                java.util.Locale.ROOT, olc.mevcutHata * 100, olc.tabloHata * 100, olc.tabloKapsam * 100,
                when (yeni) { is Karar.Tablo -> "tablo"; Karar.Okunamaz -> "OCR"; else -> "aynen" },
            )
        }
    }

    /**
     * Eski Arapça yazı bazen birkaç yazı tipine bölünür (eksik harfler yardımcı yazı tipinden çizilir). Çözülen bir
     * yazı tipinin iki glifi arasına sıkışmış, kendi kararı "normal" olan glif aynı yolla çözülüp Arapça bir harf
     * veriyorsa o yolla çözülür. Döner: glif sırası → yol.
     */
    private fun komsuCozumleri(s: HamSayfa): Map<Int, KodCozucu.Yol> {
        val sonuc = HashMap<Int, KodCozucu.Yol>()
        val sirali = s.glifler.filter { it.kod > 0x20 && !it.uretilmis }.sortedBy { it.sira }
        fun yolu(g: Glif) = (kararlar[anahtar(s, g)] as? Karar.Coz)?.yol
        for (i in 1 until sirali.size - 1) {
            val g = sirali[i]
            if (yolu(g) != null || kararlar[anahtar(s, g)] == Karar.Okunamaz) continue
            val once = yolu(sirali[i - 1]) ?: continue
            val sonra = yolu(sirali[i + 1]) ?: continue
            if (once != sonra || abs(sirali[i - 1].y - g.y) > g.boyut || abs(sirali[i + 1].y - g.y) > g.boyut) continue
            val c = KodCozucu.coz(g.kod, once)
            if (c > 0 && (Yazi.arapMi(c) || (g.kod >= 0x80 && c < 0x80 && !Character.isLetter(c)))) sonuc[g.sira] = once
            else if (g.kod in 0x2200..0x25FF || g.kod in 0xF000..0xF0FF) {
                // Sembol yazı tipindeki glif Mac Roman/1252 tablosunda olmayabilir: Mac Roman'daki karşılığıyla dene.
                val alt = KodCozucu.YOLLAR.firstOrNull { y -> y.hedef == once.hedef && KodCozucu.coz(g.kod, y).let { it > 0 && Yazi.arapMi(it) } }
                if (alt != null) sonuc[g.sira] = alt
            }
        }
        return sonuc
    }

    /**
     * Aynı yazı tipiyle çizilmiş kesintisiz bir parça kendi başına temiz Türkçe okunuyorsa (çöp karakter yok, edat ya
     * da Türkçeye özgü harf var) o parça yazı tipinin genel kararından muaf tutulur. Aynı adı taşıyan iki ayrı yazı
     * tipi (biri eski kodlamalı Arapça, biri Türkçe) ya da karışık kullanılan yazı tipi bu sayede birbirini bozmaz.
     * Döner: muaf gliflerin sıraları.
     */
    private fun temizLatin(s: HamSayfa): Set<Int> {
        val sonuc = HashSet<Int>()
        val sirali = s.glifler.sortedBy { it.sira }
        var i = 0
        while (i < sirali.size) {
            val bas = sirali[i]
            if (bas.uretilmis || Yazi.bosluk(bas.kod) || bas.kod < 0x20) { i++; continue }
            var j = i + 1
            var son = bas
            while (j < sirali.size) {
                val g = sirali[j]
                val ara = g.uretilmis || Yazi.bosluk(g.kod) || g.kod < 0x20
                if (!ara && (g.yaziTipi != bas.yaziTipi || abs(g.y - son.y) > maxOf(g.boyut, son.boyut))) break
                if (!ara) son = g
                j++
            }
            val metin = buildString { for (k in i until j) sirali[k].let { if (it.uretilmis || Yazi.bosluk(it.kod) || it.kod < 0x20) append(' ') else appendCodePoint(it.kod) } }
            val o = DilOlcer.latin(metin)
            val turkHarf = metin.any { it in "ğşĞŞİ" }
            if (o.kelime >= 3 && o.cop == 0.0 && (o.edat > 0.0 || turkHarf) && metin.none { Yazi.arapHarfMi(it.code) }) {
                for (k in i until j) sonuc += sirali[k].sira
            }
            i = j
        }
        return sonuc
    }

    private fun ornekSayfalar(toplam: Int): List<Int> {
        if (toplam <= ORNEK_SAYFA) return (0 until toplam).toList()
        val adim = toplam.toDouble() / ORNEK_SAYFA
        return (0 until ORNEK_SAYFA).map { (it * adim).toInt() }.distinct()
    }

    companion object {
        const val ORNEK_SAYFA = 40
        /** pdfium'un satır sonu tiresi için verdiği kod. */
        const val SATIR_SONU_TIRESI = 0x02
        /** Öğrenme için OCR'la okunan en çok sayfa (Waraqa ile telefonda sayfa başına birkaç saniye). */
        const val OGRENME_SAYFA = 9
        /** Bu hata oranının altındaki metin katmanı iyi sayılır (OCR'ın kendi hatası da bu paya girer). */
        const val IYI = 0.03
        /** Tablo ya da metin katmanı en çok bu hata oranında kabul edilir; üstü OCR'a bırakılır. */
        const val KABUL = 0.08
        /** Bu hata oranının üstündeki metin katmanı öğrenmede ipucu sayılmaz. */
        const val GUVENILMEZ = 0.2
        private val ONEK = Regex("^[A-Z]{6}\\+")

        /** pdfium belgesini kaynak olarak sarar. */
        fun kaynak(b: PdfBelgesi): Kaynak = object : Kaynak {
            override val sayfaSayisi get() = b.sayfaSayisi
            override fun sayfa(no: Int) = b.sayfa(no)
            override fun etiket(no: Int) = b.etiket(no)
            override fun yerImleri() = b.yerImleri()
        }
    }
}
