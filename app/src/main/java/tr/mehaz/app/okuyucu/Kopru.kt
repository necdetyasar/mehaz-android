package tr.mehaz.app.okuyucu

import tr.mehaz.app.core.database.MiniJson

/**
 * Okuyucu (WebView) ile uygulama arasındaki mesajlar (ANDROID_UYARLAMA "Güvenlik": her mesaj doğrulanır).
 * Okuyucudan gelen her mesaj [cozumle] ile tür, alan ve boyut bakımından denetlenir;
 * uymayan mesaj yok sayılır.
 */
sealed interface KopruIstegi {
    /** Açılış: meta, kayıtlı durum, açılacak kitap, üst/alt boşluk. */
    data class Baslat(val id: Int) : KopruIstegi

    /** `pi` sıradaki sayfa. */
    data class Sayfa(val id: Int, val kitap: String, val pi: Int) : KopruIstegi

    /** Okuyucu durumu (ayar, konum, yer imi, vurgu); doğrulanmış ve yeniden yazılmış JSON. */
    data class Kaydet(val durumJson: String) : KopruIstegi

    data object Geri : KopruIstegi

    /** Okuyucu, uygulamanın gönderdiği geri tuşunu aldı (K28). */
    data object GeriAlindi : KopruIstegi

    data class KitaptaAra(val kitap: String) : KopruIstegi

    /**
     * Okuyucunun içinde kitapta arama (1.7.0): [sorgu] 1–200 karakter, [tumKelimeler] kip, [sonraki] son gösterilen
     * sonucun sırası (ilk sayfa için -1). Cevap [Kopru.bulYaniti].
     */
    data class KitaptaBul(val id: Int, val kitap: String, val sorgu: String, val tumKelimeler: Boolean, val sonraki: Int) : KopruIstegi

    data class Kopyala(val metin: String) : KopruIstegi

    /** Seçilen metin kaynağıyla başka uygulamaya gönderilir (3.0.3, K80); kullanıcı uygulamayı kendisi seçer. */
    data class Paylas(val metin: String) : KopruIstegi

    /** Seçilen Arapça için Mana kartı (3.2.0, K82). */
    data class Mana(val kitap: String, val sayfaNo: Int, val metin: String) : KopruIstegi

    /**
     * Sesli okuma (3.6.0, K93): sayfanın paragrafları. [oturum] okumanın numarası; [ilk] ise yeni okuma başlar, değilse süren
     * okumanın sonuna eklenir. [son]: kitapta okunacak başka yer yok.
     */
    data class Dinle(val kitap: String, val oturum: Int, val parcalar: List<Parca>, val ilk: Boolean, val son: Boolean) : KopruIstegi {
        /** [pi] sayfa sırası, [b] ekrandaki paragraf; [atla]: baştan bu kadar cümle atlanır (kaldığı yerden sürerken). */
        data class Parca(val pi: Int, val b: Int, val metin: String, val atla: Int)
    }

    data object Sus : KopruIstegi

    data object SifirlamaOnayi : KopruIstegi

    data class EkranAcik(val acik: Boolean) : KopruIstegi

    data class Tema(val koyu: Boolean, val ad: String? = null) : KopruIstegi

    data class Panel(val acik: Boolean) : KopruIstegi

    /** Paket B (K75): sayfanın özgün PDF görüntüsü ([duzelt] ise OCR metnini kontrol/düzeltme ekranı). */
    data class OzgunSayfa(val kitap: String, val sayfaNo: Int, val duzelt: Boolean) : KopruIstegi

    /** İki kitap birlikte (3.8.0, K95): ikinci kitabı seç. */
    data object IkinciKitapSec : KopruIstegi

    /** Alttaki kitapta üsttekinin bahsine git. */
    data object AyniBahis : KopruIstegi

    /** Okuyucuda yakalanmamış JS hatası (günlüğe yazılır; okuyucu ekranda da bildirir). */
    data class Hata(val mesaj: String) : KopruIstegi

    /**
     * İçindekiler'de kullanıcı başlığı (3.0.0, K76): [islem] add (sayfa + başlık), ren (kimlik + başlık), del (kimlik),
     * hide (sayfa + başlık; otomatik başlığı gizler), unhide (gizlenenler geri gelir). Yanıt güncel İçindekiler'dir.
     */
    data class Baslik(val id: Int, val kitap: String, val islem: String, val sayfa: Int?, val baslik: String?, val kimlik: String?) : KopruIstegi
}

object Kopru {
    /** Okuyucunun sunulduğu tek köken; köprü yalnız buna açıktır. */
    const val KOKEN = "https://appassets.androidplatform.net"
    const val NESNE_ADI = "mehaz"
    const val GIRIS_ADRESI = "$KOKEN/okuyucu/index.html"

    const val EN_BUYUK_MESAJ = 4 * 1024 * 1024
    const val EN_BUYUK_KOPYA = 200_000
    const val EN_BUYUK_MANA = 4000
    const val EN_COK_PARCA = 2000
    const val EN_BUYUK_SES = 500_000

    private val KIMLIK = Regex("[A-Za-z0-9_-]{1,64}")
    private val DURUM_ALANLARI = setOf("prefs", "pos", "last", "marks", "hls")

    fun cozumle(ham: String?): KopruIstegi? {
        if (ham == null || ham.length > EN_BUYUK_MESAJ) return null
        val m = try {
            MiniJson.oku(ham)
        } catch (e: IllegalArgumentException) {
            return null
        } as? Map<*, *> ?: return null
        return when (m["t"]) {
            "init" -> tamsayi(m["id"])?.let { KopruIstegi.Baslat(it) }
            "page" -> {
                val id = tamsayi(m["id"]) ?: return null
                val kitap = kimlik(m["bk"]) ?: return null
                val pi = tamsayi(m["pi"])?.takeIf { it >= 0 } ?: return null
                KopruIstegi.Sayfa(id, kitap, pi)
            }
            "save" -> durum(m["state"])?.let { KopruIstegi.Kaydet(it) }
            "back" -> KopruIstegi.Geri
            "ack" -> KopruIstegi.GeriAlindi
            "search" -> kimlik(m["bk"])?.let { KopruIstegi.KitaptaAra(it) }
            "find" -> {
                val id = tamsayi(m["id"]) ?: return null
                val kitap = kimlik(m["bk"]) ?: return null
                val q = (m["q"] as? String)?.takeIf { it.isNotBlank() && it.length <= 200 } ?: return null
                val tum = when (m["kip"]) {
                    "tam" -> false
                    "tum" -> true
                    else -> return null
                }
                val sonraki = tamsayi(m["after"])?.takeIf { it >= -1 } ?: return null
                KopruIstegi.KitaptaBul(id, kitap, q, tum, sonraki)
            }
            "toc" -> {
                val id = tamsayi(m["id"]) ?: return null
                val kitap = kimlik(m["bk"]) ?: return null
                val islem = (m["op"] as? String)?.takeIf { it in setOf("add", "ren", "del", "hide", "unhide") } ?: return null
                val sayfa = tamsayi(m["n"])?.takeIf { it >= 1 }
                val baslik = (m["title"] as? String)?.takeIf { it.isNotBlank() && it.length <= 2000 }
                val k = (m["k"] as? String)?.takeIf { it.startsWith("u:") && it.length in 3..64 }?.removePrefix("u:")
                val gecerli = when (islem) {
                    "add", "hide" -> sayfa != null && baslik != null
                    "ren" -> k != null && baslik != null
                    "del" -> k != null
                    else -> true
                }
                if (!gecerli) return null
                KopruIstegi.Baslik(id, kitap, islem, sayfa, baslik, k)
            }
            "copy" -> (m["text"] as? String)
                ?.takeIf { it.isNotEmpty() && it.length <= EN_BUYUK_KOPYA }
                ?.let { KopruIstegi.Kopyala(it) }
            "share" -> (m["text"] as? String)
                ?.takeIf { it.isNotBlank() && it.length <= EN_BUYUK_KOPYA }
                ?.let { KopruIstegi.Paylas(it) }
            "mana" -> {
                val kitap = kimlik(m["bk"]) ?: return null
                val n = tamsayi(m["n"]) ?: return null
                val metin = (m["text"] as? String)?.takeIf { t -> t.length <= EN_BUYUK_MANA && t.any { it in '\u0621'..'\u064A' } } ?: return null
                KopruIstegi.Mana(kitap, n, metin.trim())
            }
            "say" -> {
                val kitap = kimlik(m["bk"]) ?: return null
                val s = tamsayi(m["s"])?.takeIf { it >= 1 } ?: return null
                val l = m["parts"] as? List<*> ?: return null
                if (l.size > EN_COK_PARCA) return null
                val p = l.map { o ->
                    val x = o as? List<*> ?: return null
                    KopruIstegi.Dinle.Parca(
                        tamsayi(x.getOrNull(0))?.takeIf { it >= 0 } ?: return null, tamsayi(x.getOrNull(1))?.takeIf { it >= 0 } ?: return null,
                        x.getOrNull(2) as? String ?: return null, tamsayi(x.getOrNull(3) ?: 0.0)?.takeIf { it >= 0 } ?: return null,
                    )
                }
                if (p.sumOf { it.metin.length } > EN_BUYUK_SES) return null
                KopruIstegi.Dinle(kitap, s, p, m["first"] == true, m["last"] == true)
            }
            "hush" -> KopruIstegi.Sus
            "second" -> KopruIstegi.IkinciKitapSec
            "same" -> KopruIstegi.AyniBahis
            "confirmReset" -> KopruIstegi.SifirlamaOnayi
            "wake" -> (m["on"] as? Boolean)?.let { KopruIstegi.EkranAcik(it) }
            "theme" -> (m["dark"] as? Boolean)?.let { KopruIstegi.Tema(it, m["name"] as? String) }
            "sheet" -> (m["open"] as? Boolean)?.let { KopruIstegi.Panel(it) }
            "error" -> (m["msg"] as? String)?.let { KopruIstegi.Hata(it.take(500)) }
            "orig", "fix" -> {
                val kitap = kimlik(m["bk"]) ?: return null
                val n = tamsayi(m["n"]) ?: return null
                KopruIstegi.OzgunSayfa(kitap, n, m["t"] == "fix")
            }
            else -> null
        }
    }

    /** Durum yalnız bilinen alanları ve doğru türleri taşıyabilir; yeniden yazılarak saklanır. */
    fun durum(o: Any?): String? {
        val m = o as? Map<*, *> ?: return null
        if (!DURUM_ALANLARI.containsAll(m.keys)) return null
        if (m["prefs"] != null && m["prefs"] !is Map<*, *>) return null
        val pos = m["pos"]
        if (pos != null && (pos !is Map<*, *> || pos.values.any { it !is Double })) return null
        if (m["last"] != null && m["last"] !is String) return null
        for (alan in listOf("marks", "hls")) {
            val l = m[alan]
            if (l != null && (l !is List<*> || l.any { it !is Map<*, *> })) return null
        }
        return MiniJson.yaz(m)
    }

    /** Kayıtlı durumu okuyucuya vermeden önce aynı denetimden geçirir; bozuksa null (varsayılanlar). */
    fun kayitliDurum(json: String?): String? {
        if (json == null || json.length > EN_BUYUK_MESAJ) return null
        return try {
            durum(MiniJson.oku(json))
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /**
     * Okuyucuya giden durum: ayar, yer imi, vurgu ve not (Görev 2.4) ile son konum veritabanından;
     * konum yalnız açılan kitap için. İkisi de yoksa null (okuyucu varsayılanlarla açılır).
     */
    fun okuyucuDurumu(kayitliDurum: String?, kitap: String, konum: Int?): String? {
        val kayitli = kayitliDurum?.let { runCatching { MiniJson.oku(it) as? Map<*, *> }.getOrNull() }
        if (kayitli == null && konum == null) return null
        val m = LinkedHashMap<String, Any?>()
        kayitli?.forEach { (k, v) -> if (k != "pos" && k != "last") m[k as String] = v }
        m["pos"] = if (konum != null) mapOf(kitap to konum) else emptyMap<String, Any?>()
        m["last"] = if (konum != null) kitap else null
        return MiniJson.yaz(m)
    }

    /** Okuyucunun kaydı ikiye ayrılır: açık kitabın son konumu (`position`) ve kalan durum (ayar, yer imi, vurgu, not). */
    data class AyrilmisKayit(val durumJson: String, val konum: Int?)

    /** [durumJson] önceden [durum] ile doğrulanmış olmalıdır. */
    fun kaydiAyir(durumJson: String, kitap: String): AyrilmisKayit {
        val m = MiniJson.oku(durumJson) as Map<*, *>
        val konum = ((m["pos"] as? Map<*, *>)?.get(kitap) as? Double)
            ?.takeIf { it == Math.rint(it) && it >= Int.MIN_VALUE && it <= Int.MAX_VALUE }
            ?.toInt()
        val kalan = LinkedHashMap<String, Any?>()
        m.forEach { (k, v) -> if (k != "pos" && k != "last") kalan[k as String] = v }
        return AyrilmisKayit(MiniJson.yaz(kalan), konum)
    }

    fun baslatYaniti(
        id: Int,
        metaJson: String,
        durumJson: String?,
        kitap: String,
        sayfaNo: Int?,
        ustBosluk: Int,
        altBosluk: Int,
        kitaptaAra: Boolean,
        aramaTerimleri: List<String>? = null,
        defterden: Boolean = false,
        vurguId: String? = null,
        kapakRengi: Long? = null,
        cilt: String? = null,
        /** Paket B (K75): kitabın özgün PDF'i cihazda; okuyucu "Özgün sayfa" düğmesini gösterir. */
        ozgunSayfa: Boolean = false,
        /** 3.0.0 (11.6): PDF kitabı ama özgün dosya cihazda yok (yedekten dönmüş); OCR şeridinde not çıkar. */
        ozgunYok: Boolean = false,
        /** İki kitap birlikte (3.8.0, K95): bu, alttaki okuyucudur; ayar, vurgu ve dinleme düğmeleri görünmez. */
        ikinci: Boolean = false,
    ): String = buildString {
        append("{\"id\":").append(id).append(",\"ok\":true")
        append(",\"meta\":").append(metaJson)
        append(",\"state\":").append(durumJson ?: "null")
        append(",\"open\":{\"bk\":").append(MiniJson.tirnakla(kitap))
        append(",\"n\":").append(sayfaNo?.toString() ?: "null")
        val q = aramaTerimleri(aramaTerimleri)
        if (q != null && sayfaNo != null) append(",\"q\":").append(MiniJson.yaz(q))
        // Görev 4.1: Defterim'den açılış; geri o sayfada Defterim'e döner, vurgu varsa ona kaydırılır.
        if (defterden && sayfaNo != null) {
            append(",\"df\":true")
            kimlik(vurguId)?.let { append(",\"hl\":").append(MiniJson.tirnakla(it)) }
        }
        append('}')
        append(",\"sa\":{\"top\":").append(ustBosluk).append(",\"bottom\":").append(altBosluk).append('}')
        append(",\"features\":{\"search\":").append(kitaptaAra).append(",\"orig\":").append(ozgunSayfa)
            .append(",\"origNone\":").append(ozgunYok).append(",\"listen\":").append(!ikinci).append(",\"second\":").append(ikinci).append('}')
        // 1.7.0: kapak Kütüphane'deki gibi ilim dalının renginde; cilt bilgisi kapağın içinde.
        append(",\"cover\":{\"bg\":").append(kapakRengi?.let { MiniJson.tirnakla("#%06X".format(it and 0xFFFFFF)) } ?: "null")
        append(",\"vol\":").append(cilt?.take(80)?.let { MiniJson.tirnakla(it) } ?: "null").append("}}")
    }

    /** Sesli okumada hoparlörden çıkmaya başlayan cümle: sayfa sırası, paragraf, paragraftaki cümle ve cümle sayısı. */
    fun okunanYer(oturum: Int, pi: Int, b: Int, cumle: Int, sayi: Int): String = "{\"t\":\"say\",\"s\":$oturum,\"pi\":$pi,\"b\":$b,\"c\":$cumle,\"k\":$sayi}"

    /** Sesli okuma bitti ([sonaGeldi]) ya da kesildi. */
    fun okumaBitti(oturum: Int, sonaGeldi: Boolean): String = "{\"t\":\"say\",\"s\":$oturum,\"end\":${if (sonaGeldi) "true" else "false"}}"

    /** Eklenen paragraflarda okunacak Türkçe çıkmadı; okuyucu sonraki sayfayı gönderir. */
    fun okunacakYok(oturum: Int): String = "{\"t\":\"say\",\"s\":$oturum,\"none\":true}"

    /**
     * Okuyucuya giden arama terimleri (Görev 3.2): en çok 20 terim, her biri 1–200 karakter, yalnız normalize
     * metin (harf, rakam, tek boşluk). Uymayan terim atılır; hiç kalmazsa null.
     */
    fun aramaTerimleri(l: List<String>?): List<String>? =
        l?.filter { t -> t.length in 1..200 && t.all { it == ' ' || Character.isLetterOrDigit(it) } && t.trim() == t && "  " !in t }
            ?.take(20)
            ?.takeIf { it.isNotEmpty() }

    /** Kitapta bulunan bir sayfa: numara, sıra, bölüm, kesit ve kesitteki eşleşmeler (başlangıç dahil, bitiş hariç). */
    data class BulSonucu(val sayfaNo: Int, val sira: Int, val bolum: String?, val metin: String, val vurgular: List<IntRange>, val basKesik: Boolean, val sonKesik: Boolean)

    /** Kitapta arama cevabı. [uyari] verilirse yalnız o gösterilir (ör. sorgu çok kısa). */
    fun bulYaniti(
        id: Int,
        uyari: String? = null,
        toplam: Int = 0,
        kismi: Boolean = false,
        terimler: List<String> = emptyList(),
        sonuclar: List<BulSonucu> = emptyList(),
        devami: Boolean = false,
    ): String {
        val m = LinkedHashMap<String, Any?>()
        m["id"] = id
        m["ok"] = true
        if (uyari != null) {
            m["warn"] = uyari
        } else {
            m["total"] = toplam
            m["partial"] = kismi
            m["terms"] = aramaTerimleri(terimler) ?: emptyList<String>()
            m["more"] = devami
            m["hits"] = sonuclar.map { s ->
                mapOf(
                    "n" to s.sayfaNo,
                    "si" to s.sira,
                    "sec" to s.bolum,
                    "txt" to s.metin,
                    "mk" to s.vurgular.filter { it.first >= 0 && it.last < s.metin.length }.map { listOf(it.first, it.last + 1) },
                    "bk" to s.basKesik,
                    "ek" to s.sonKesik,
                )
            }
        }
        return MiniJson.yaz(m)
    }

    fun sayfaYaniti(id: Int, sayfaJson: String): String = "{\"id\":$id,\"ok\":true,\"page\":$sayfaJson}"

    fun hataYaniti(id: Int): String = "{\"id\":$id,\"ok\":false}"

    /** İçindekiler yanıtı (3.0.0, K76): [tocJson] okuyucu meta biçiminde dizi ([[düzey, başlık, sayfa, kimlik?], …]). */
    fun basliklarYaniti(id: Int, tocJson: String): String = "{\"id\":$id,\"ok\":true,\"toc\":$tocJson}"

    const val PANELI_KAPAT = "{\"t\":\"closeSheet\"}"

    /** Sayfa metni değişti (OCR düzeltmesi): okuyucu önbelleğini boşaltıp açık sayfayı yeniden okur. */
    const val YENILE = "{\"t\":\"reload\"}"
    /** Alttaki kitap [sayfaNo]ya gider (3.8.0, K95). */
    fun sayfayaGit(sayfaNo: Int): String = "{\"t\":\"goto\",\"n\":$sayfaNo}"

    /** Üstteki okuyucunun ayarları alttakine de uygulanır; [durumJson] doğrulanmış kayıttır. */
    fun ayarlar(durumJson: String): String? = (runCatching { MiniJson.oku(durumJson) as? Map<*, *> }.getOrNull()?.get("prefs") as? Map<*, *>)?.let { "{\"t\":\"prefs\",\"prefs\":${MiniJson.yaz(it)}}" }

    /** İki kitap açıldı ya da kapandı: dar alanda çubuklar gizli başlar. */
    fun ikili(acik: Boolean): String = "{\"t\":\"split\",\"on\":$acik}"

    const val SIFIRLA = "{\"t\":\"reset\"}"

    /** Okuyucu bekleyen kaydı gönderir, sonra "back" yollar. */
    const val KAPAT = "{\"t\":\"close\"}"

    /**
     * Android geri tuşu (K28). Okuyucu "ack" ile alındığını bildirir, sonra kendisi karar verir:
     * panel açıksa kapatır, önceki sayfaya veya kitap kapağına gider, kapakta ikinci basışta çıkar.
     */
    const val GERI_TUSU = "{\"t\":\"navBack\"}"

    fun bosluklar(ust: Int, alt: Int): String = "{\"t\":\"sa\",\"top\":$ust,\"bottom\":$alt}"

    private fun tamsayi(o: Any?): Int? {
        val d = o as? Double ?: return null
        if (d != Math.rint(d) || d < Int.MIN_VALUE || d > Int.MAX_VALUE) return null
        return d.toInt()
    }

    private fun kimlik(o: Any?): String? = (o as? String)?.takeIf { KIMLIK.matches(it) }
}
