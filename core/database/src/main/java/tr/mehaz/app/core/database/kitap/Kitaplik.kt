package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.Satir
import tr.mehaz.app.core.database.Veritabani

/** Kütüphanedeki bir kitabın özeti: raf, kapak, devam kartı ve okuyucu için (Görev 2.3). */
data class KitapKaydi(
    val id: String,
    val baslik: String,
    val arapcaBaslik: String?,
    val muellif: String?,
    /** "tr" veya "ar". */
    val dil: String,
    /** Sayfa yerine kullanılan birim adı (ör. "yazı"); yoksa null. */
    val birim: String?,
    /** Birincil ilim dalı kimliği (cat-NN veya cat-NN-MM); null = dalı belirlenmemiş. */
    val dal: String?,
    val cilt: String?,
    val sayfaSayisi: Int,
    val ilkSayfa: Int,
    val sonSayfa: Int,
    val eklenme: Long,
    /** Son okunan sayfa numarası; hiç açılmadıysa null. */
    val konum: Int?,
    /** Son okunan sayfanın sırası (0'dan). */
    val konumSirasi: Int?,
    val konumZamani: Long?,
    /** Arşive kaldırıldığı an (epoch ms); rafta ise null (Görev 4.5). */
    val arsivlenme: Long? = null,
    /** Baskı bilgisi (1.24.0, K66); künyede cilt ile birlikte. */
    val baski: String? = null,
    /** Şerh ettiği kitabın kimliği (1.24.0, K66; elle girilir). */
    val serhEttigi: String? = null,
    /** İlim dalı içe aktarmada kendiliğinden seçildi, kullanıcı henüz onaylamadı (2.4.0, K73). */
    val dalOtomatik: Boolean = false,
    /** Kitabın üretildiği dosya türü: "txt", "md", "pdf"; Kütüphane.html'den geldiyse null (K73). */
    val kaynakTuru: String? = null,
    /** Kullanıcı dili "Karma" seçti (3.0.0, 11.6): [dil] "tr", Araştır'da Arapça süzgecinde de görünür. */
    val karma: Boolean = false,
    /** Aynı eserin öbür dildeki kitabı (v22): null uygulama bulur, "" yok, değilse kimlik ([AyniEser]). */
    val ayniEser: String? = null,
    /** OCR ile okunmuş sayfa sayısı ve özgün sayfayla kontrol edilmiş olanları (3.0.3). */
    val ocrSayfa: Int = 0,
    val kontrolSayfa: Int = 0,
    /** Şamile kitabının listedeki numarası (K95). */
    val samile: Int? = null,
    /** Kitap Kürtçedir (v23); [dil] yazının yönünü söyler. */
    val kurtce: Boolean = false,
    /** Kullanıcının kendi kitap deposundaki yolu (v23). */
    val depoYolu: String? = null,
) {
    /** Kullanıcının gördüğü dil: "tr", "ar" ya da "ku". */
    val dilKodu: String get() = if (kurtce) "ku" else dil

    /** Okunan kısım yüzdesi (son okunan sayfa dahil); hiç açılmadıysa null. */
    val yuzde: Int?
        get() = konumSirasi?.let { if (sayfaSayisi <= 0) null else ((it + 1) * 100 / sayfaSayisi).coerceIn(0, 100) }
}

/** Kullanıcının düzenleyebildiği kitap bilgisi (Görev 2.3: ad, müellif, ilim dalı, cilt; 1.24.0: baskı, şerh ettiği kitap). */
data class KitapBilgisi(
    val baslik: String,
    val muellif: String?,
    val dal: String?,
    val cilt: String?,
    val baski: String? = null,
    val serhEttigi: String? = null,
    /** Kitabın dili elle: "tr", "ar", "ku" (yazının yönü değişmez); null = değişmez. [karma] yalnız "tr" ile. */
    val dil: String? = null,
    val karma: Boolean = false,
    /** [KitapKaydi.ayniEser] gibi. */
    val ayniEser: String? = null,
) {
    /** Geçersizse sade Türkçe sebep; geçerliyse null. */
    fun hata(): String? = when {
        baslik.isBlank() -> "Eser adı boş olamaz."
        baslik.trim().length > EN_UZUN_AD -> "Eser adı en çok $EN_UZUN_AD harf olabilir."
        (muellif?.trim()?.length ?: 0) > EN_UZUN_MUELLIF -> "Müellif en çok $EN_UZUN_MUELLIF harf olabilir."
        (cilt?.trim()?.length ?: 0) > EN_UZUN_CILT -> "Cilt bilgisi en çok $EN_UZUN_CILT harf olabilir."
        (baski?.trim()?.length ?: 0) > EN_UZUN_BASKI -> "Baskı bilgisi en çok $EN_UZUN_BASKI harf olabilir."
        serhEttigi != null && !KIMLIK.matches(serhEttigi) -> "Şerh ettiği kitap geçersiz."
        !ayniEser.isNullOrEmpty() && !KIMLIK.matches(ayniEser) -> "Aynı eser geçersiz."
        dal != null && !DAL.matches(dal) -> "İlim dalı geçersiz."
        dil != null && dil !in setOf("tr", "ar", "ku") -> "Dil geçersiz."
        karma && dil != "tr" -> "Karma dil yalnız Türkçe metinle seçilir."
        listOfNotNull(baslik, muellif, cilt, baski).any { s -> s.any { it.isISOControl() } } -> "Satır sonu ve görünmez karakter kullanılamaz."
        else -> null
    }

    /** Baştaki/sondaki boşluklar atılmış; boş alanlar null. */
    fun duzenlenmis() = KitapBilgisi(
        baslik = baslik.trim(),
        muellif = muellif?.trim()?.takeIf { it.isNotEmpty() },
        dal = dal,
        cilt = cilt?.trim()?.takeIf { it.isNotEmpty() },
        baski = baski?.trim()?.takeIf { it.isNotEmpty() },
        serhEttigi = serhEttigi,
        dil = dil,
        karma = karma,
        ayniEser = ayniEser,
    )

    companion object {
        const val EN_UZUN_AD = 300
        const val EN_UZUN_MUELLIF = 200
        const val EN_UZUN_CILT = 40
        const val EN_UZUN_BASKI = 120
        /** Kitap kimliği biçimi (okuyucu köprüsüyle aynı). */
        val KIMLIK = Regex("[A-Za-z0-9_-]{1,64}")
        val DAL = Regex("cat-[0-9]{2}(-[0-9]{2})?")
    }
}

/**
 * `library.db`'deki kitaplara okuma ve bilgi erişimi (Görev 2.3). Kütüphane rafları, okuyucunun
 * sayfa/içindekiler/konum istekleri ve kitap bilgisi düzenleme buradan geçer.
 * Kitap metnine (sayfa blokları) hiçbir zaman yazmaz.
 */
class Kitaplik(private val vt: Veritabani, private val saat: () -> Long = System::currentTimeMillis) {

    private val listeSql = """
        SELECT b.id, b.title, b.title_ar, b.author, b.lang, b.unit, b.category, b.volume,
               ${KitapSayilari.sutun("pages")}, ${KitapSayilari.sutun("first_no")}, ${KitapSayilari.sutun("last_no")},
               b.added_at, pos.page_no,
               (SELECT idx FROM page p WHERE p.book_id=b.id AND p.no=pos.page_no),
               pos.updated_at, b.archived_at, b.edition, b.commentary_of, b.category_auto, b.source_kind, b.lang_mixed,
               ${KitapSayilari.sutun("ocr")}, ${KitapSayilari.sutun("checked")}, b.source_name, b.same_work, b.kurdish, b.repo_path
        FROM book b LEFT JOIN book_stat bs ON bs.book_id=b.id LEFT JOIN position pos ON pos.book_id=b.id
    """.trimIndent()

    private fun kayit(s: Satir) = KitapKaydi(
        id = s.metin(0) ?: "",
        baslik = s.metin(1) ?: "",
        arapcaBaslik = s.metin(2),
        muellif = s.metin(3),
        dil = s.metin(4) ?: "tr",
        birim = s.metin(5),
        dal = s.metin(6),
        cilt = s.metin(7),
        sayfaSayisi = s.int(8),
        ilkSayfa = s.intVeyaBos(9) ?: 0,
        sonSayfa = s.intVeyaBos(10) ?: 0,
        eklenme = s.long(11),
        konum = s.intVeyaBos(12),
        // Konum kitapta olmayan bir sayfayı gösteriyorsa (olmamalı) yüzde hesaplanmaz.
        konumSirasi = s.intVeyaBos(13),
        konumZamani = s.longVeyaBos(14),
        arsivlenme = s.longVeyaBos(15),
        baski = s.metin(16),
        serhEttigi = s.metin(17),
        dalOtomatik = s.int(18) == 1,
        kaynakTuru = s.metin(19),
        karma = s.int(20) == 1,
        ocrSayfa = s.int(21),
        kontrolSayfa = s.int(22),
        samile = SamileListesi.kaynakNo(s.metin(23)),
        ayniEser = s.metin(24),
        kurtce = s.int(25) == 1,
        depoYolu = s.metin(26),
    )

    /** Bütün kitaplar, eklenme sırasıyla. */
    fun liste(): List<KitapKaydi> = vt.sorgu("$listeSql ORDER BY b.added_at, b.rowid") { kayit(it) }

    fun kitap(id: String): KitapKaydi? = vt.tek("$listeSql WHERE b.id=?", id) { kayit(it) }

    /**
     * Kitabı arşive kaldırır ([arsivde] = true) veya rafa geri alır (Görev 4.5). Yalnız `archived_at` değişir;
     * sayfalar, arama dizini, konum ve kişisel kayıtlar olduğu gibi kalır. Kitap yoksa false.
     */
    fun arsivle(id: String, arsivde: Boolean): Boolean =
        saat().let { an -> vt.calistir("UPDATE book SET archived_at=?, edited_at=? WHERE id=?", if (arsivde) an else null, an, id) == 1 }

    /** Kitap bilgisini değiştirir. Geçersiz bilgide [IllegalArgumentException]; kitap yoksa false. */
    fun bilgiGuncelle(id: String, bilgi: KitapBilgisi): Boolean {
        bilgi.hata()?.let { throw IllegalArgumentException(it) }
        require(bilgi.serhEttigi != id) { "Kitap kendisinin şerhi olamaz." }
        require(bilgi.ayniEser != id) { "Kitap kendisiyle eşlenemez." }
        val b = bilgi.duzenlenmis()
        // Tek UPDATE (11.6): dil verilmezse (null) değişmez. Dil değişince okuyucu yönü ve Araştır süzgeci değişir;
        // kitap metni ve arama dizini değişmez. Kullanıcı bilgiyi kaydedince dal onaylanmış sayılır (K73).
        return vt.calistir(
            "UPDATE book SET title=?, author=?, category=?, volume=?, edition=?, commentary_of=?, same_work=?, category_auto=0, " +
                "lang=coalesce(?, lang), lang_mixed=coalesce(?, lang_mixed), kurdish=coalesce(?, kurdish), edited_at=? WHERE id=?",
            b.baslik, b.muellif, b.dal, b.cilt, b.baski, b.serhEttigi, b.ayniEser, b.dil?.takeIf { it != "ku" }, b.dil?.let { if (b.karma) 1 else 0 }, b.dil?.let { if (it == "ku") 1 else 0 }, saat(), id,
        ) == 1
    }

    /**
     * Okuyucuya giden kitap bilgisi (Kütüphane.html meta biçimi, KITAP_BICIMI.md): id, title, ar, author,
     * lang, hue, ch, nums, toc, ns; varsa unit ve at. Kitap yoksa veya sayfası yoksa null.
     * `ch` okuyucuda kullanılmaz (sayfalar tek tek istenir); biçim gereği 1 verilir.
     * [ton] verilirse kapak rengi (`hue`) olarak dosyadakinin yerine geçer (ilim dalı rengi).
     */
    fun okuyucuMeta(id: String, ton: Int? = null): String? {
        data class Kitap(val baslik: String, val ar: String?, val muellif: String?, val dil: String, val birim: String?, val renk: Int?)
        val k = vt.tek("SELECT title, title_ar, author, lang, unit, hue FROM book WHERE id=?", id) {
            Kitap(it.metin(0) ?: "", it.metin(1), it.metin(2), it.metin(3) ?: "tr", it.metin(4), it.intVeyaBos(5))
        } ?: return null

        val numaralar = ArrayList<Int>()
        val aranmaz = ArrayList<Int>()
        val basliklar = HashMap<Int, String>()
        vt.sorgu("SELECT no, searchable, title FROM page WHERE book_id=? ORDER BY idx", id) { s ->
            val no = s.int(0)
            numaralar += no
            if (s.int(1) == 0) aranmaz += no
            s.metin(2)?.let { basliklar[no] = it }
        }
        if (numaralar.isEmpty()) return null

        val sb = StringBuilder(numaralar.size * 8 + 256)
        sb.append("[{\"id\":").append(MiniJson.tirnakla(id))
        sb.append(",\"title\":").append(MiniJson.tirnakla(k.baslik))
        k.ar?.let { sb.append(",\"ar\":").append(MiniJson.tirnakla(it)) }
        k.muellif?.let { sb.append(",\"author\":").append(MiniJson.tirnakla(it)) }
        sb.append(",\"lang\":").append(MiniJson.tirnakla(k.dil))
        (ton ?: k.renk)?.let { sb.append(",\"hue\":").append(it) }
        sb.append(",\"ch\":1,\"nums\":[")
        numaralar.forEachIndexed { i, n -> if (i > 0) sb.append(','); sb.append(n) }
        sb.append("],\"toc\":[")
        var ilk = true
        // 3.0.0 (K76): otomatik başlıklar (gizlenenler hariç) + kullanıcı başlıkları; kullanıcı başlığının 4. öğesi kimliğidir.
        for (t in KullaniciBasliklari(vt).birlesik(id)) {
            if (!ilk) sb.append(',')
            ilk = false
            sb.append('[').append(t.duzey).append(',').append(MiniJson.tirnakla(t.baslik)).append(',').append(t.sayfa)
            t.kimlik?.let { sb.append(',').append(MiniJson.tirnakla(it)) }
            sb.append(']')
        }
        sb.append("],\"ns\":[")
        aranmaz.forEachIndexed { i, n -> if (i > 0) sb.append(','); sb.append(n) }
        sb.append(']')
        k.birim?.let { sb.append(",\"unit\":").append(MiniJson.tirnakla(it)) }
        if (basliklar.isNotEmpty()) {
            // Okuyucu sayfa başlığını sayfa NUMARASIYLA arar: at[n-1] (KutuphaneDosyasi ile aynı).
            // Bozuk numarada dev dizi oluşmasın (içe aktarma da at'ı 2 milyonla sınırlar).
            val son = basliklar.keys.max().coerceAtMost(2_000_000)
            sb.append(",\"at\":[")
            for (n in 1..son) {
                if (n > 1) sb.append(',')
                val t = basliklar[n]
                if (t == null) sb.append("null") else sb.append(MiniJson.tirnakla(t))
            }
            sb.append(']')
        }
        sb.append("}]")
        return sb.toString()
    }

    /** `sira` sıradaki sayfa, okuyucunun beklediği biçimde: `[sayfaNo, bloklar]` (OCR sayfasında `[sayfaNo, bloklar, {o, g}]`). Yoksa null. */
    fun sayfa(id: String, sira: Int): String? {
        if (sira < 0) return null
        return vt.tek("SELECT no, blocks, ocr, ocr_conf FROM page WHERE book_id=? AND idx=?", id, sira) { s ->
            // K75: OCR ile okunan sayfada üçüncü öge {"o": 1 kontrol edilmedi | 2 kontrol edildi, "g": güven}.
            val ocr = s.int(2)
            val ek = if (ocr > 0) ",{\"o\":$ocr" + (s.intVeyaBos(3)?.let { ",\"g\":$it" } ?: "") + "}" else ""
            "[" + s.int(0) + "," + (s.metin(1) ?: "[]") + ek + "]"
        }
    }

    /** Son okunan sayfa numarası; yoksa null. */
    fun konum(id: String): Int? = vt.tek("SELECT page_no FROM position WHERE book_id=?", id) { it.int(0) }

    /** Son okunan sayfayı kaydeder. Kitapta böyle bir sayfa yoksa kaydetmez, false döner. */
    fun konumKaydet(id: String, sayfaNo: Int): Boolean = vt.calistir(
        """INSERT INTO position(book_id,page_no,updated_at)
           SELECT ?1, ?2, ?3 WHERE EXISTS(SELECT 1 FROM page WHERE book_id=?1 AND no=?2)
           ON CONFLICT(book_id) DO UPDATE SET page_no=excluded.page_no, updated_at=excluded.updated_at""",
        id, sayfaNo, saat(),
    ) == 1
}
