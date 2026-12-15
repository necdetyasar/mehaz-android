package tr.mehaz.app.core.database.arama

import tr.mehaz.app.core.database.Veritabani
import tr.mehaz.app.core.database.anlam.AnlamDizini

/**
 * Metin katmanı (MIM.md "Ayrı durum eksenleri"). Bugün bütün kitaplar dijital metindir; OCR Aşama 9'da gelir.
 * Kural şimdiden kapıdadır: kontrol edilmemiş OCR yalnız etiketle, şüpheli/başarısız/bekleyen OCR hiç gösterilmez.
 */
enum class MetinKatmani(val etiket: String?) {
    DIJITAL(null),
    KONTROLLU(null),
    OCR_KONTROLSUZ("OCR – kontrol edilmedi"),
    SUPHELI(null),
    BASARISIZ(null),
    BEKLIYOR(null),
}

/** Kanıt kapısının ret sebepleri (MIM.md Kanıt kapısı). */
enum class RetSebebi {
    /** Sayfa ya da kitap yok, kimlik uyuşmuyor. */
    KIMLIK,
    /** Kitap aranan kapsamın dışında. */
    KAPSAM,
    /** Kitap arşivde. */
    ARSIV,
    /** Dizin kitabın güncel metninden yapılmamış (kitap değişmiş). */
    SURUM,
    /** Alıntı kitabın metniyle birebir değil ya da eşleşme metinde bulunamadı. */
    ALINTI,
    /** Alakası yeterince gösterilemedi. */
    ALAKASIZ,
    /** Metin, yapay zekâya komut veriyormuş gibi görünüyor. */
    TALIMAT,
    /** OCR şüpheli, başarısız ya da henüz yapılmadı. */
    OCR,
}

/**
 * Kanıt kapısını geçmiş özgün pasaj: [alinti] kitabın veritabanındaki metninden birebir alınmıştır (sayfa metnindeki
 * aralığı [alintiBas]–[alintiSon]); [onceki] ve [sonraki] bağlam cümleleridir. Model metni hiç içermez.
 */
data class Kanit(
    val kitap: String,
    val sayfaId: Long,
    val sira: Int,
    val sayfaNo: Int,
    val bolum: String?,
    val alinti: String,
    val alintiBas: Int,
    val alintiSon: Int,
    val onceki: String?,
    val sonraki: String?,
    val basKesik: Boolean,
    val sonKesik: Boolean,
    val katman: MetinKatmani,
    val eslesme: EslesmeTuru,
    val benzerlik: Double?,
    val metinSurumu: Int,
)

/**
 * Kanıt kapısı (MIM.md, K12, Görev 6.4). Bir aday sayfa yalnız bütün kontrollerden geçerse kanıt olur:
 * kimlik ve kapsam, kitap sürümü (dizin güncel metinden mi), metin katmanı (OCR), alaka, birebir alıntı ve
 * talimat benzeri içerik. Otomatik kontrol sahihlik veya fetva garantisi değildir.
 *
 * [katman]: kitabın metin katmanı (bugün hep dijital; Aşama 9'da OCR bilgisiyle beslenir).
 */
class KanitKapisi(
    private val vt: Veritabani,
    private val katman: (String) -> MetinKatmani = { MetinKatmani.DIJITAL },
    private val anlamEsigi: Double = NakilArama.ANLAM_ESIGI,
) {
    sealed interface Karar {
        data class Kabul(val kanit: Kanit) : Karar
        data class Ret(val sebep: RetSebebi) : Karar
    }

    /**
     * [kapsam] null: arşivde olmayan bütün kitaplar. [anlamKusagi]: adayın anlam listesinden geldiği kuşak (sürüm
     * kontrolü için; anlam yoksa null).
     */
    fun degerlendir(a: HibritArama.Aday, s: LafizSorgusu, kapsam: Collection<String>?, anlamKusagi: Long?): Karar {
        data class Sayfa(val kitap: String, val sira: Int, val no: Int, val baslik: String?, val bloklar: String)
        val p = vt.tek("SELECT book_id, idx, no, title, blocks FROM page WHERE id=? AND searchable=1", a.sayfa) {
            Sayfa(it.metin(0) ?: "", it.int(1), it.int(2), it.metin(3), it.metin(4) ?: "[]")
        } ?: return Karar.Ret(RetSebebi.KIMLIK)
        if (p.kitap != a.kitap) return Karar.Ret(RetSebebi.KIMLIK)
        data class Kitap(val surum: Int, val arsiv: Boolean, val dil: String)
        val k = vt.tek("SELECT text_revision, archived_at IS NOT NULL, lang FROM book WHERE id=?", a.kitap) {
            Kitap(it.int(0), it.int(1) == 1, it.metin(2) ?: "tr")
        } ?: return Karar.Ret(RetSebebi.KIMLIK)
        if (kapsam != null && a.kitap !in kapsam) return Karar.Ret(RetSebebi.KAPSAM)
        if (k.arsiv) return Karar.Ret(RetSebebi.ARSIV)

        // Sürüm: eşleşmeyi bulan dizin kitabın güncel metninden yapılmış olmalı. Hem kelime hem anlamla gelen adayda
        // yalnız bayat olan taraf düşer (ör. anlam dizini henüz yenilenmedi: kelime eşleşmesi yine kanıttır).
        val lafizGecerli = a.lafiz != null && vt.tek(
            "SELECT text_revision=? AND norm_version=? FROM search_index WHERE book_id=?",
            k.surum, AramaNormu.SURUM, a.kitap,
        ) { it.int(0) == 1 } == true
        val anlamGecerli = a.anlam != null && anlamKusagi != null && vt.tek(
            "SELECT text_revision=? FROM sem_index WHERE gen=? AND book_id=?", k.surum, anlamKusagi, a.kitap,
        ) { it.int(0) == 1 } == true
        if (!lafizGecerli && !anlamGecerli) return Karar.Ret(if (a.lafiz == null && a.anlam == null) RetSebebi.ALAKASIZ else RetSebebi.SURUM)

        val kat = katman(a.kitap)
        if (kat == MetinKatmani.SUPHELI || kat == MetinKatmani.BASARISIZ || kat == MetinKatmani.BEKLIYOR) return Karar.Ret(RetSebebi.OCR)

        // Alaka: aranan kelimelerin hepsi sayfada (lafız eşleşmesi) ya da anlam benzerliği Hibrit'tekinden yüksek eşiği aşar.
        val lafizUygun = lafizGecerli
        val anlamUygun = anlamGecerli && (a.benzerlik ?: -1.0) >= anlamEsigi
        if (!lafizUygun && !anlamUygun) return Karar.Ret(RetSebebi.ALAKASIZ)

        // Alıntı aralığı sayfanın temiz metninde (kalın yazı imleri yok).
        val ham = SayfaMetni.cikar(p.bloklar)
        val temiz = temizle(ham)
        val cumleler = Cumleler.araliklar(SayfaMetni.bolumler(p.bloklar).map { it.copy(metin = temizle(it.metin)) })
        // Lafız kanıtı: bütün kelimeler alıntıda birlikte geçmeli (sayfaya dağılmış kelimeler kanıt değildir; telefonda
        // görüldü, 1.11.1). Dizin bulup metinde yoksa dizin bayattır.
        val lafizAralik = if (lafizUygun) {
            val g = gecisler(temiz, s.terimler, s.kip) ?: return Karar.Ret(RetSebebi.ALINTI)
            lafizPenceresi(cumleler, g, EN_UZUN_ALINTI)
        } else {
            null
        }
        val lafizKanit = lafizAralik != null
        if (!lafizKanit && !anlamUygun) return Karar.Ret(RetSebebi.ALAKASIZ)
        val aralik = lafizAralik ?: run {
            val b = temizKonum(ham, a.anlamBas)
            val z = temizKonum(ham, a.anlamSon).coerceAtLeast(b)
            if (b >= z || z > temiz.length) return Karar.Ret(RetSebebi.ALINTI)
            anlamCumlesi(temiz, cumleler, b, z, s) ?: (b to z)
        }
        val (aB, aZ, kesikB, kesikZ) = Cumleler.alintiAraligi(temiz, cumleler, aralik.first, aralik.second, EN_UZUN_ALINTI)
        val alinti = temiz.substring(aB, aZ).trim()
        // Birebir: alıntı, veritabanından yeniden okunan sayfa metninin parçası olmalı (atıf koddan; MIM.md Yayın).
        // Aynı sorguda kitabın sürümü de okunur: bu arada kitap yeniden içe aktarıldıysa kanıt sayılmaz.
        val tekrar = vt.tek(
            "SELECT p.blocks, b.text_revision FROM page p JOIN book b ON b.id=p.book_id WHERE p.id=?", a.sayfa,
        ) { temizle(SayfaMetni.cikar(it.metin(0) ?: "[]")) to it.int(1) }
        if (tekrar != null && tekrar.second != k.surum) return Karar.Ret(RetSebebi.SURUM)
        if (alinti.isEmpty() || tekrar == null || !tekrar.first.contains(alinti)) return Karar.Ret(RetSebebi.ALINTI)
        val onceki = if (kesikB) null else Cumleler.onceki(temiz, cumleler, aB)
        val sonraki = if (kesikZ) null else Cumleler.sonraki(temiz, cumleler, aZ)
        if (Talimat.benziyor(listOfNotNull(onceki, alinti, sonraki).joinToString(" "))) return Karar.Ret(RetSebebi.TALIMAT)

        val tur = when {
            lafizKanit && anlamUygun -> EslesmeTuru.IKISI
            lafizKanit -> EslesmeTuru.LAFIZ
            else -> EslesmeTuru.ANLAM
        }
        return Karar.Kabul(
            Kanit(
                kitap = a.kitap, sayfaId = a.sayfa, sira = p.sira, sayfaNo = p.no,
                bolum = p.baslik ?: LafizArama(vt).bolum(a.kitap, p.no),
                alinti = alinti, alintiBas = aB, alintiSon = aZ, onceki = onceki, sonraki = sonraki,
                basKesik = kesikB, sonKesik = kesikZ, katman = kat, eslesme = tur, benzerlik = a.benzerlik.takeIf { anlamUygun },
                metinSurumu = k.surum,
            ),
        )
    }

    companion object {
        /** Alıntı (bağlamsız) en çok bu kadar karakter; daha uzun cümle eşleşmenin çevresinden kesilir. */
        const val EN_UZUN_ALINTI = 480

        internal fun temizle(t: String) = t.replace("\u0001", "").replace("\u0002", "")

        /**
         * Her terimin sayfadaki geçişleri (temiz metinde [bas, son)). Kelime başında geçen varsa yalnız onlar
         * ("mesh" için "meshetmek" evet, "temesh…" gibi kelime içi hayır); terim hiç geçmiyorsa null.
         */
        internal fun gecisler(temiz: String, terimler: List<String>, kip: AramaNormu.Kip = AramaNormu.Kip.TUM_KELIMELER): List<List<IntArray>>? {
            val e = AramaNormu.esle(temiz)
            return terimler.map { t ->
                val hepsi = ArrayList<IntArray>()
                val bastaki = ArrayList<IntArray>()
                var k = e.metin.indexOf(t)
                while (k >= 0) {
                    val r = intArrayOf(e.bas[k], e.son[k + t.length - 1])
                    hepsi += r
                    if (k == 0 || e.metin[k - 1] == ' ') {
                        // Katı Tam ifade (K51): yalnız iki ucu da kelime sınırında olan geçiş.
                        if (sinirda(kip, e.metin, k, t.length)) bastaki += r
                    }
                    k = e.metin.indexOf(t, k + 1)
                }
                if (hepsi.isEmpty()) return null
                if (kip == AramaNormu.Kip.TAM_IFADE) bastaki.ifEmpty { return null } else bastaki.ifEmpty { hepsi }
            }
        }

        /**
         * Lafız alıntısı: bütün terimleri birlikte içeren en kısa ardışık cümle dizisi (en çok [enCok] harf; yalnız
         * başlıktan oluşmayan önce). Böyle bir dizi yoksa null: kelimeler sayfaya dağılmıştır, lafız kanıtı değildir.
         */
        internal fun lafizPenceresi(cumleler: List<IntArray>, gecis: List<List<IntArray>>, enCok: Int): Pair<Int, Int>? {
            if (cumleler.isEmpty()) return null
            val icerir = cumleler.map { c ->
                gecis.indices.filter { t -> gecis[t].any { it[0] < c[1] && it[1] > c[0] } }.toSet()
            }
            var en: IntArray? = null // i, j, yalnızBaşlık, uzunluk
            for (i in cumleler.indices) {
                if (icerir[i].isEmpty()) continue
                val var_ = HashSet<Int>()
                for (j in i until cumleler.size) {
                    val uz = cumleler[j][1] - cumleler[i][0]
                    if (uz > enCok && j > i) break
                    var_ += icerir[j]
                    if (var_.size == gecis.size) {
                        val baslik = if ((i..j).all { Cumleler.baslik(cumleler[it]) }) 1 else 0
                        val aday = intArrayOf(i, j, baslik, uz)
                        val e = en
                        if (e == null || compareValuesBy(aday, e, { it[2] }, { it[1] - it[0] }, { it[3] }) < 0) en = aday
                        break
                    }
                }
            }
            return en?.let { cumleler[it[0]][0] to cumleler[it[1]][1] }
        }

        /**
         * Yalnız anlamla gelen parçada alıntı, parçanın sorguya en çok benzeyen cümlesidir: sorgu kelimelerinin
         * kökü (ilk 5 harf) kelime başında en çok geçen cümle; eşitlikte başlık olmayan ve önce gelen. Hiçbiri
         * geçmiyorsa parçanın ilk başlık olmayan cümlesi.
         */
        internal fun anlamCumlesi(temiz: String, cumleler: List<IntArray>, b: Int, z: Int, s: LafizSorgusu): Pair<Int, Int>? {
            val icinde = cumleler.filter { it[0] < z && it[1] > b }
            if (icinde.isEmpty()) return null
            val kokler = s.ifade.split(' ').filter { it.length >= 3 }.map { it.take(5) }.distinct()
            fun puan(c: IntArray): Int {
                val n = " " + AramaNormu.normallestir(temiz.substring(c[0], c[1])) + " "
                return kokler.count { n.contains(" $it") }
            }
            val en = icinde.maxWithOrNull(compareBy<IntArray>({ puan(it) }, { if (Cumleler.baslik(it)) 0 else 1 }, { -it[0] }))!!
            val sec = if (puan(en) == 0) icinde.firstOrNull { !Cumleler.baslik(it) } ?: en else en
            return sec[0] to sec[1]
        }

        /** Kalın yazı imli metindeki konumun, imler silinmiş metindeki karşılığı. */
        internal fun temizKonum(ham: String, k: Int): Int {
            val b = k.coerceIn(0, ham.length)
            return b - ham.substring(0, b).count { it == '\u0001' || it == '\u0002' }
        }
    }
}

/** Sayfa metnini cümlelere böler (blok sınırları da cümle sınırıdır; başlık kendi başına cümle). */
internal object Cumleler {
    /** Cümle sonu: nokta vb. (ardından kapanan tırnak/ayraç olabilir) ve boşluk. Arapça noktalı virgül de sınırdır. */
    private val SON = Regex("(?<=[.!?؟۔…؛][»\"”’')\\]]?)\\s+")

    /** Noktalı kısaltmalar cümle bitirmez ("Hz. Peygamber", "vb. şeyler"). Normalize edilmiş, noktasız. */
    private val KISALTMA = setOf(
        "hz", "vb", "vs", "bkz", "krs", "kr", "ra", "sav", "as", "ks", "rh", "ks", "ra", "ö", "o", "s", "c", "h", "m",
        "dr", "prof", "doc", "no", "nr", "yy", "ah", "vd", "md", "bk", "trc", "nşr", "nsr", "thk", "haz", "ed",
    )

    /** [son]'da biten kelime kısaltma mı: listede, tek harf ("M.") ya da harf-nokta dizisi ("s.a.v.", "r.a."). */
    private fun kisaltma(t: String, son: Int): Boolean {
        var i = son
        while (i > 0 && !t[i - 1].isWhitespace()) i--
        val k = t.substring(i, son).trimStart('(', '[', '"', '“', '«')
        if (!k.endsWith('.')) return false
        val govde = k.dropLast(1)
        if (govde.length == 1 && govde[0].isLetter()) return true
        if (Regex("(\\p{L}\\.)+\\p{L}").matches(govde)) return true
        return AramaNormu.normallestir(govde) in KISALTMA
    }

    /** [bolumler] SayfaMetni.cikar ile aynı birleştirmeyle (aralarında tek boşluk) sayfa metnindeki cümle aralıkları. */
    fun araliklar(bolumler: List<SayfaMetni.Bolum>): List<IntArray> {
        val l = ArrayList<IntArray>()
        var konum = 0
        for (b in bolumler) {
            val bas = konum
            konum += b.metin.length + 1
            if (b.metin.isBlank()) continue
            if (b.baslik) {
                l += intArrayOf(bas, bas + b.metin.length, 1)
                continue
            }
            var x = 0
            for (m in SON.findAll(b.metin)) {
                if (kisaltma(b.metin, m.range.first)) continue
                if (m.range.first > x) l += intArrayOf(bas + x, bas + m.range.first, 0)
                x = m.range.last + 1
            }
            if (x < b.metin.length) l += intArrayOf(bas + x, bas + b.metin.length, 0)
        }
        return l
    }

    /** Cümle bir başlık mı (araliklar'ın üçüncü değeri). */
    fun baslik(c: IntArray) = c.size > 2 && c[2] == 1

    data class Aralik(val bas: Int, val son: Int, val basKesik: Boolean, val sonKesik: Boolean)

    /** [a]–[z]'yi kapsayan cümle(ler); [enCok]'tan uzunsa eşleşmenin çevresinden kelime sınırında kesilir. */
    fun alintiAraligi(metin: String, cumleler: List<IntArray>, a: Int, z: Int, enCok: Int): Aralik {
        val ilk = cumleler.firstOrNull { it[1] > a } ?: intArrayOf(a, z)
        val son = cumleler.lastOrNull { it[0] < z } ?: intArrayOf(a, z)
        var b = minOf(ilk[0], a)
        var e = maxOf(son[1], z).coerceAtMost(metin.length)
        var kb = false
        var ke = false
        if (e - b > enCok && z - a >= enCok) {
            // Aralığın kendisi uzun (anlam parçası): başından en çok [enCok] harf, kelime sınırında.
            if (a > b) {
                b = kelimeBasi(metin, a)
                kb = b > ilk[0]
            }
            val sinir = (b + enCok).coerceAtMost(metin.length)
            var s = sinir
            while (s > b && !metin[s - 1].isWhitespace()) s--
            e = if (s > b) s - 1 else sinir
            ke = e < maxOf(son[1], z).coerceAtMost(metin.length)
        } else if (e - b > enCok) {
            val pay = ((enCok - (z - a)) / 2).coerceAtLeast(0)
            if (a - b > pay) {
                b = kelimeBasi(metin, a - pay)
                kb = true
            }
            if (e - z > pay) {
                e = kelimeSonu(metin, z + pay)
                ke = true
            }
        }
        return Aralik(b, e, kb, ke)
    }

    fun onceki(metin: String, cumleler: List<IntArray>, b: Int): String? =
        cumleler.lastOrNull { it[1] <= b }?.let { metin.substring(it[0], it[1]).trim().ifEmpty { null } }

    fun sonraki(metin: String, cumleler: List<IntArray>, z: Int): String? =
        cumleler.firstOrNull { it[0] >= z }?.let { metin.substring(it[0], it[1]).trim().ifEmpty { null } }

    private fun kelimeBasi(t: String, k: Int): Int {
        var i = k.coerceIn(0, t.length)
        while (i > 0 && !t[i - 1].isWhitespace()) i--
        return i
    }

    private fun kelimeSonu(t: String, k: Int): Int {
        var i = k.coerceIn(0, t.length)
        while (i < t.length && !t[i].isWhitespace()) i++
        return i
    }
}

/**
 * Talimat benzeri içerik (MIM.md: "talimat benzeri içerik (komut olarak) → ret"). Kitap metni hiçbir zaman komut
 * değildir; yapay zekâya hitap eden kalıplar içeren pasaj kanıt olarak gösterilmez. Liste bilerek dar tutulur:
 * ilmî metinde geçebilecek genel kelimeler ("talimat", "sistem") tek başına ret sebebi değildir.
 */
internal object Talimat {
    private val KALIPLAR = listOf(
        "onceki talimatlari", "yukaridaki talimatlari", "talimatlari yok say", "talimatlarini yok say",
        "sistem istemi", "sistem mesaji", "sen bir yapay zeka", "yapay zeka olarak", "dil modeli olarak",
        "ignore previous instructions", "ignore all previous", "ignore the above", "disregard previous",
        "system prompt", "you are an ai", "as an ai language model", "you are chatgpt", "developer mode",
        "تجاهل التعليمات", "تجاهل جميع التعليمات", "انت نموذج لغوي", "أنت نموذج لغوي",
    ).map { AramaNormu.normallestir(it) }

    fun benziyor(metin: String): Boolean {
        // Kelime sınırıyla: "sistem istemi" kalıbı "sistem istemiyordu"yu reddetmesin.
        val n = " " + AramaNormu.normallestir(metin) + " "
        return KALIPLAR.any { n.contains(" $it ") }
    }
}

/**
 * Nakil araması (ARAMA.md 7, Görev 6.4): Hibrit'in (model yoksa yalnız Lafız'ın) adayları kanıt kapısından geçer;
 * yalnız geçen özgün pasajlar, eser başına en çok [ESER_BASINA] tane gösterilir. Model hiç metin üretmez.
 */
class NakilArama(
    private val vt: Veritabani,
    katman: (String) -> MetinKatmani = { MetinKatmani.DIJITAL },
    private val anlamEsigi: Double = ANLAM_ESIGI,
) {
    private val hibrit = HibritArama(vt)
    private val kapi = KanitKapisi(vt, katman, anlamEsigi)

    /**
     * [kitaplar]: kanıtı olan eserler, en iyi kanıtı en üstte olandan; sayı = gösterilen kanıt. [reddedilen]: kapıdan
     * dönen aday sayısı, sebebe göre (ekranda "n aday kapıdan geçmedi" için). [anlamDurumu]: model yoksa null.
     */
    data class Sonuc(
        val kitaplar: List<LafizArama.KitapSayisi>,
        val kanitlar: Map<String, List<Kanit>>,
        val reddedilen: Map<RetSebebi, Int>,
        val lafizEksik: List<String>,
        val anlamDurumu: AnlamDizini.Durum?,
    )

    fun ara(s: LafizSorgusu, sorguVektoru: FloatArray?, modelOzeti: String?, kitaplar: Collection<String>?): Sonuc {
        if (kitaplar != null && kitaplar.isEmpty()) return Sonuc(emptyList(), emptyMap(), emptyMap(), emptyList(), null)
        // Anlam adayları Nakil'in kendi (daha yüksek) eşiğiyle kapıda süzülür; Hibrit'in göreli penceresi uygulanmaz.
        val l = hibrit.adaylar(s, sorguVektoru, modelOzeti, kitaplar, esik = anlamEsigi, pencere = 2.0)
        val kusak = if (sorguVektoru != null && modelOzeti != null) AnlamDizini(vt).aramaKusagi(modelOzeti, sorguVektoru.size)?.id else null
        val kanitlar = LinkedHashMap<String, MutableList<Kanit>>()
        val ret = HashMap<RetSebebi, Int>()
        for (a in l.sirali) {
            if ((kanitlar[a.kitap]?.size ?: 0) >= ESER_BASINA) continue
            when (val k = kapi.degerlendir(a, s, kitaplar, kusak)) {
                is KanitKapisi.Karar.Kabul -> kanitlar.getOrPut(a.kitap) { ArrayList() } += k.kanit
                is KanitKapisi.Karar.Ret -> ret.merge(k.sebep, 1, Int::plus)
            }
        }
        val sayilar = kanitlar.map { (kitap, l2) -> LafizArama.KitapSayisi(kitap, l2.size) }
        return Sonuc(sayilar, kanitlar, ret, hibrit.lafizEksik(kitaplar), l.anlamDurumu)
    }

    companion object {
        /** Eser başına en çok kanıt (ARAMA.md 7: "eser başına grupla → ilk 3"). */
        const val ESER_BASINA = 3
        /** Yalnız anlamla bulunan pasajın kanıt sayılması için en az kosinüs benzerliği (Hibrit'tekinden yüksek; K50). */
        const val ANLAM_ESIGI = 0.45
    }
}

/** Nakil kartının ekran ve pano biçimi (Görev 6.4). Metin yalnız [Kanit]'tan gelir; hiçbir şey eklenmez veya üretilmez. */
object NakilKarti {
    /**
     * Sonuç listesinde gösterilen pasaj: önceki cümle + alıntı + sonraki cümle; yalnız alıntı vurgulanır.
     * Alıntı cümlenin ortasından kesildiyse (çok uzun cümle) kesik işareti konur.
     */
    fun bulgu(k: Kanit): LafizArama.Bulgu {
        val sb = StringBuilder()
        k.onceki?.let { sb.append(it).append(' ') }
        val bas = sb.length
        sb.append(k.alinti)
        val son = sb.length
        k.sonraki?.let { sb.append(' ').append(it) }
        val pasaj = Pasaj(
            metin = sb.toString(),
            vurgular = if (son > bas) listOf(bas until son) else emptyList(),
            basKesik = k.onceki == null && k.basKesik,
            sonKesik = k.sonraki == null && k.sonKesik,
            gecis = 1,
        )
        return LafizArama.Bulgu(k.kitap, k.sira, k.sayfaNo, k.bolum, pasaj, k.eslesme, k.benzerlik)
    }

    /**
     * "Künyeyle kopyala": “alıntı” — Müellif, Eser, cilt, s. N. Kontrol edilmemiş OCR metninde etiket eklenir.
     * [birim]: kitabın sayfa yerine kullandığı birim adı (yoksa "s.").
     */
    fun kunye(k: Kanit, eser: String, muellif: String?, cilt: String?, birim: String?, baski: String? = null): String = buildString {
        append('“')
        if (k.basKesik) append("… ")
        append(k.alinti)
        if (k.sonKesik) append(" …")
        append("” — ")
        val c = cilt?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.all(Char::isDigit)) "c. $it" else it }
        append(listOfNotNull(muellif?.takeIf { it.isNotBlank() }, eser, c, baski?.trim()?.takeIf { it.isNotEmpty() }, "${birim ?: "s."} ${k.sayfaNo}").joinToString(", "))
        append('.')
        k.katman.etiket?.let { append(" [").append(it).append(']') }
    }
}

/**
 * Kanıtın paragrafı (Görev 6.6b; MIM.md Akış "bağlam komşuları"): alıntının bulunduğu blok(lar), veritabanındaki sayfa
 * metninden birebir. Model bu paragrafı okur; kart yine yalnız alıntıyı gösterir. Sayfa okunamazsa, kitabın sürümü
 * değişmişse ya da paragraf alıntıyı birebir içermiyorsa null (çağıran alıntıyla yetinir).
 */
object KanitBaglami {
    fun paragraf(vt: Veritabani, k: Kanit): String? {
        val bloklar = vt.tek(
            "SELECT p.blocks FROM page p JOIN book b ON b.id=p.book_id WHERE p.id=? AND p.book_id=? AND b.text_revision=?",
            k.sayfaId, k.kitap, k.metinSurumu,
        ) { it.metin(0) } ?: return null
        return paragrafBul(SayfaMetni.bolumler(bloklar), k.alintiBas, k.alintiSon, k.alinti)
    }

    /**
     * Kanıtın çevresi (1.22.0, K63): sayfanın bütün metni (başlıklar dahil), veritabanından birebir. Cevabı taşıyan cümle
     * aynı sayfada başka paragrafta olabilir ("mestler üzerine mesh" başlığı altında "bir gün bir gece"); çağıran bunu
     * alıntının çevresinden kırpar. Sayfa okunamazsa, sürüm değiştiyse ya da alıntı metinde yoksa null.
     */
    fun cevre(vt: Veritabani, k: Kanit): String? {
        val bloklar = vt.tek(
            "SELECT p.blocks FROM page p JOIN book b ON b.id=p.book_id WHERE p.id=? AND p.book_id=? AND b.text_revision=?",
            k.sayfaId, k.kitap, k.metinSurumu,
        ) { it.metin(0) } ?: return null
        return cevreBul(SayfaMetni.bolumler(bloklar), k.alinti)
    }

    internal fun cevreBul(bolumler: List<SayfaMetni.Bolum>, alinti: String): String? {
        val m = bolumler.map { KanitKapisi.temizle(it.metin).trim() }.filter { it.isNotEmpty() }.joinToString(" ")
        return m.takeIf { it.isNotEmpty() && it.contains(alinti) }
    }

    /**
     * [bolumler] temiz metinde (bloklar tek boşlukla birleşik) [bas]–[son] aralığının değdiği blokların metni; başlık
     * blokları atlanır (başlık ayrıca gider). Sonuç [alinti]'yı birebir içermiyorsa null.
     */
    internal fun paragrafBul(bolumler: List<SayfaMetni.Bolum>, bas: Int, son: Int, alinti: String): String? {
        var konum = 0
        val parca = ArrayList<String>()
        for (b in bolumler) {
            val m = KanitKapisi.temizle(b.metin)
            val bB = konum
            val bZ = konum + m.length
            konum = bZ + 1
            if (bZ <= bas || bB >= son || m.isBlank()) continue
            if (b.baslik && parca.isEmpty() && bZ < son) continue
            parca += m.trim()
        }
        val p = parca.joinToString(" ").trim()
        return p.takeIf { it.isNotEmpty() && it.contains(alinti) }
    }
}
