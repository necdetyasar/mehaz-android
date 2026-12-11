package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.Defter
import tr.mehaz.app.core.database.kitap.KitapKaydi
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Araştır süzgeci (Görev 4.4, ARAMA.md 4): müellif, eser, dil. İlim dalı Kapsam'dadır (K32).
 * Aynı türde seçilenlerden biri yeter (veya); türler birlikte geçerlidir (ve). Boş tür süzmez.
 */
data class AramaSuzgeci(
    val muellifler: Set<String> = emptySet(),
    val eserler: Set<String> = emptySet(),
    val diller: Set<String> = emptySet(),
) {
    val bos: Boolean get() = muellifler.isEmpty() && eserler.isEmpty() && diller.isEmpty()
    val seciliSayisi: Int get() = muellifler.size + eserler.size + diller.size

    fun gecer(k: KitapKaydi): Boolean =
        (muellifler.isEmpty() || muellifAdi(k) in muellifler) &&
            (eserler.isEmpty() || k.id in eserler) &&
            (diller.isEmpty() || k.dil in diller)

    fun uygula(kitaplar: List<KitapKaydi>): List<KitapKaydi> = if (bos) kitaplar else kitaplar.filter(::gecer)

    /** Kütüphanede artık olmayan eser ve müellif seçimi bırakılır (panelde görünmez, kaldırılamaz olurdu). */
    fun temizle(kitaplar: List<KitapKaydi>): AramaSuzgeci = copy(
        muellifler = muellifler.filter { m -> kitaplar.any { muellifAdi(it) == m } }.toSet(),
        eserler = eserler.filter { id -> kitaplar.any { it.id == id } }.toSet(),
    )

    /** Hap özeti: "Arapça · İbn Âbidîn · 2 eser". Boşsa null. */
    fun ozet(kitaplar: List<KitapKaydi>): String? {
        if (bos) return null
        val parca = ArrayList<String>()
        if (diller.isNotEmpty()) parca += diller.sortedBy { DILLER.keys.indexOf(it) }.joinToString(", ") { dilAdi(it) }
        when (muellifler.size) {
            0 -> Unit
            1 -> parca += kisalt(muellifler.single())
            else -> parca += "${muellifler.size} müellif"
        }
        when (eserler.size) {
            0 -> Unit
            1 -> parca += kisalt(kitaplar.firstOrNull { it.id in eserler }?.baslik ?: "1 eser")
            else -> parca += "${eserler.size} eser"
        }
        return parca.joinToString(" · ")
    }

    companion object {
        /** Kitap dilleri (KitapKaydi.dil) ve arayüz adları. */
        val DILLER = linkedMapOf("ar" to "Arapça", "tr" to "Türkçe")

        /** Müellifi yazılmamış kitaplar bu adla süzülür. */
        const val MUELLIFSIZ = "Müellifi belirtilmemiş"

        fun dilAdi(kod: String): String = DILLER[kod] ?: kod

        fun muellifAdi(k: KitapKaydi): String = k.muellif?.trim()?.takeIf { it.isNotEmpty() } ?: MUELLIFSIZ

        private val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr")).apply {
            strength = java.text.Collator.PRIMARY
        }

        /** Seçenek: ad ve kitap sayısı; Türkçe alfabe sırasıyla, belirtilmemiş en sonda. */
        fun muellifSecenekleri(kitaplar: List<KitapKaydi>): List<Pair<String, Int>> =
            kitaplar.groupingBy { muellifAdi(it) }.eachCount().toList()
                .sortedWith(compareBy<Pair<String, Int>> { it.first == MUELLIFSIZ }.thenBy(collator) { it.first })

        fun eserSecenekleri(kitaplar: List<KitapKaydi>): List<KitapKaydi> = kitaplar.sortedWith(compareBy(collator) { it.baslik })

        /** Seçenek listesinde arama (Türkçe büyük/küçük harf duyarsız). */
        fun icerir(metin: String, sorgu: String): Boolean {
            val tr = java.util.Locale.forLanguageTag("tr")
            val q = sorgu.trim().lowercase(tr)
            return q.isEmpty() || q in metin.lowercase(tr)
        }

        private fun kisalt(s: String) = if (s.length > 24) s.take(23) + "…" else s
    }
}

/** Defterim süzgecinin tarih seçimi. Gün sınırları telefonun saat dilimine göredir. */
enum class TarihSecimi(val label: String) {
    TUMU("Tüm zamanlar"),
    BUGUN("Bugün"),
    SON_7("Son 7 gün"),
    SON_30("Son 30 gün"),
    SON_365("Son 1 yıl"),
    ARALIK("Tarih aralığı"),
}

/**
 * Defterim süzgeci (Görev 4.4): eser, tarih aralığı, vurgu rengi. Arama ve sıralamayla birlikte çalışır.
 * Renk yalnız Notlar ve Vurgular'da geçerlidir (yer imi ve pasajın rengi yok); [uygula] `renkli` ile söylenir.
 * [aralikBas] ve [aralikSon] kayıtların gün olarak alt ve üst sınırıdır (ikisi dahil); yalnız [TarihSecimi.ARALIK]'ta.
 */
data class DefterSuzgeci(
    val eserler: Set<String> = emptySet(),
    val tarih: TarihSecimi = TarihSecimi.TUMU,
    val aralikBas: LocalDate? = null,
    val aralikSon: LocalDate? = null,
    val renkler: Set<Int> = emptySet(),
) {
    /** Bu bölümde bir şey süzülüyor mu. */
    fun etkin(renkli: Boolean): Boolean = eserler.isNotEmpty() || tarihEtkin || (renkli && renkler.isNotEmpty())

    private val tarihEtkin: Boolean
        get() = tarih != TarihSecimi.TUMU && !(tarih == TarihSecimi.ARALIK && aralikBas == null && aralikSon == null)

    /** Kaydın gün aralığı içinde olup olmadığı; [bugun] ve [bolge] testte verilir. */
    private fun tarihtenGecer(zaman: Long, bugun: LocalDate, bolge: ZoneId): Boolean {
        val gun = Instant.ofEpochMilli(zaman).atZone(bolge).toLocalDate()
        val (bas, son) = when (tarih) {
            TarihSecimi.TUMU -> return true
            TarihSecimi.BUGUN -> bugun to bugun
            TarihSecimi.SON_7 -> bugun.minusDays(6) to bugun
            TarihSecimi.SON_30 -> bugun.minusDays(29) to bugun
            TarihSecimi.SON_365 -> bugun.minusDays(364) to bugun
            TarihSecimi.ARALIK -> aralikBas to aralikSon
        }
        return (bas == null || !gun.isBefore(bas)) && (son == null || !gun.isAfter(son))
    }

    fun uygula(
        kayitlar: List<Defter.Kayit>,
        renkli: Boolean,
        simdi: Long = System.currentTimeMillis(),
        bolge: ZoneId = ZoneId.systemDefault(),
    ): List<Defter.Kayit> {
        if (!etkin(renkli)) return kayitlar
        val bugun = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        return kayitlar.filter { k ->
            (eserler.isEmpty() || k.kitapId in eserler) &&
                (!renkli || renkler.isEmpty() || k.renk in renkler) &&
                tarihtenGecer(k.zaman, bugun, bolge)
        }
    }

    /** Etkin süzgecin kısa özeti: "Kitab · Yeşil · Son 30 gün". */
    fun ozet(renkli: Boolean, eserAdi: (String) -> String): String = buildList {
        when (eserler.size) {
            0 -> Unit
            1 -> add(eserAdi(eserler.single()))
            else -> add("${eserler.size} eser")
        }
        if (renkli && renkler.isNotEmpty()) add(renkler.sorted().joinToString(", ") { RENKLER[it] ?: "$it" })
        if (tarihEtkin) add(tarihOzeti())
    }.joinToString(" · ")

    fun tarihOzeti(): String {
        if (tarih != TarihSecimi.ARALIK) return tarih.label
        val f = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.forLanguageTag("tr"))
        return when {
            aralikBas != null && aralikSon != null && aralikBas == aralikSon -> f.format(aralikBas)
            aralikBas != null && aralikSon != null -> "${f.format(aralikBas)} – ${f.format(aralikSon)}"
            aralikBas != null -> "${f.format(aralikBas)} ve sonrası"
            aralikSon != null -> "${f.format(aralikSon)} ve öncesi"
            else -> tarih.label
        }
    }

    companion object {
        /** Vurgu renkleri (okuyucu: 1 sarı, 2 yeşil, 3 pembe). */
        val RENKLER = linkedMapOf(1 to "Sarı", 2 to "Yeşil", 3 to "Pembe")

        /** Süzgeçte seçilebilecek eserler: bu bölümdeki kayıtların kitapları, kayıt sayısıyla, ada göre. */
        fun eserSecenekleri(kayitlar: List<Defter.Kayit>): List<Triple<String, String, Int>> {
            val collator = java.text.Collator.getInstance(java.util.Locale.forLanguageTag("tr")).apply { strength = java.text.Collator.PRIMARY }
            return kayitlar.groupBy { it.kitapId }
                .map { (id, l) -> Triple(id, DefterListesi.kitapAdi(l.first()), l.size) }
                .sortedWith(compareBy(collator) { it.second })
        }
    }
}
