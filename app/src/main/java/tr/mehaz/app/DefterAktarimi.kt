package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.Defter

/**
 * Defterim'i dışa aktarma (EKRANLAR.md "Defterim": metin, Markdown, Word). Kayıtlar esere göre gruplanır; her kaydın
 * altında sayfa, bölüm, tarih ve gerekiyorsa "konum belirsiz" yazar. Metin veritabanındaki alıntıdır; uydurulmaz.
 */
object DefterAktarimi {
    enum class Bicim(val label: String, val uzanti: String, val mime: String) {
        METIN("Metin", "txt", "text/plain"),
        MARKDOWN("Markdown", "md", "text/markdown"),
        /** Sonunda kaynakça da olur (4.3.0, K106). */
        WORD("Word", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    }

    /** Dışa aktarılacak bölüm: başlık ve kayıtları. */
    data class Bolum(val baslik: String, val kayitlar: List<Defter.Kayit>)

    private val tr = java.util.Locale.forLanguageTag("tr")

    fun renkAdi(c: Int): String = when (c) {
        1 -> "sarı"
        2 -> "yeşil"
        3 -> "pembe"
        else -> ""
    }

    /** Dosya adı önerisi: "Defterim-2026-12-11.md". */
    fun dosyaAdi(bicim: Bicim, zaman: Long, zamanDilimi: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd", tr).apply { timeZone = zamanDilimi }
        return "Defterim-${f.format(java.util.Date(zaman))}.${bicim.uzanti}"
    }

    fun yaz(
        bolumler: List<Bolum>,
        bicim: Bicim,
        zaman: Long,
        zamanDilimi: java.util.TimeZone = java.util.TimeZone.getDefault(),
    ): String = buildString {
        val md = bicim == Bicim.MARKDOWN
        if (md) append("# Defterim\n\n") else append("DEFTERİM\n\n")
        append(basBilgi(bolumler, zaman, zamanDilimi)).append('\n')
        for (b in bolumler) {
            if (b.kayitlar.isEmpty()) continue
            append('\n')
            if (md) append("## ${b.baslik}\n") else append("${b.baslik.uppercase(tr)}\n${"=".repeat(b.baslik.length)}\n")
            for ((_, liste) in DefterListesi.esereGore(b.kayitlar)) {
                val eser = eserAdi(liste.first())
                append('\n')
                if (md) append("### ${satir(eser)}\n") else append("$eser\n${"-".repeat(eser.length)}\n")
                for (k in liste) {
                    append('\n')
                    kayit(k, md, zamanDilimi)
                }
            }
        }
    }

    private fun StringBuilder.kayit(k: Defter.Kayit, md: Boolean, zamanDilimi: java.util.TimeZone) {
        val alinti = k.alinti.trim()
        when (k.tur) {
            Defter.Tur.YER_IMI -> {
                val ad = k.bolum?.takeIf { it.isNotBlank() } ?: "Sayfa ${k.sayfa}"
                append(if (md) "- ${satir(ad)}\n" else "• $ad\n")
            }
            Defter.Tur.VURGU, Defter.Tur.PASAJ -> {
                if (alinti.isNotEmpty()) {
                    if (md) alinti.lines().forEach { append("> ").append(it).append('\n') } else append("“$alinti”\n")
                }
                if (k.not.isNotBlank()) {
                    if (md) append('\n')
                    append(if (md) "**Not:** ${k.not.trim()}\n" else "Not: ${k.not.trim()}\n")
                }
            }
        }
        val alt = altBilgi(k, zamanDilimi)
        if (md) {
            if (k.tur != Defter.Tur.YER_IMI) append('\n')
            append(if (k.tur == Defter.Tur.YER_IMI) "  " else "").append("*${satir(alt)}*\n")
        } else {
            append("  ($alt)\n")
        }
    }

    /** Kaydın yeri: sayfa, bölüm, renk, tarih, etiketler, uyarılar. */
    private fun altBilgi(k: Defter.Kayit, zamanDilimi: java.util.TimeZone): String = listOfNotNull(
        "s. ${k.sayfa}",
        k.bolum?.takeIf { it.isNotBlank() && k.tur != Defter.Tur.YER_IMI },
        renkAdi(k.renk).takeIf { k.tur == Defter.Tur.VURGU && it.isNotEmpty() }?.let { "$it vurgu" },
        java.text.SimpleDateFormat("d MMM yyyy", tr).apply { timeZone = zamanDilimi }.format(java.util.Date(k.zaman)),
        k.etiketler.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#" + it.replace(' ', '_') },
        if (k.konumBelirsiz) "konum belirsiz" else null,
        if (k.ocrKontrolsuz) "OCR – kontrol edilmedi" else null,
    ).joinToString(" · ")

    /** Seçilen biçimde dosyanın içi. [kunye]: kaydın kitabının kaynakçadaki yazılışı. */
    fun dosya(bolumler: List<Bolum>, bicim: Bicim, zaman: Long, kunye: (Defter.Kayit) -> String): ByteArray =
        if (bicim == Bicim.WORD) word(bolumler, zaman, kunye) else yaz(bolumler, bicim, zaman).toByteArray(Charsets.UTF_8)

    internal fun word(
        bolumler: List<Bolum>,
        zaman: Long,
        kunye: (Defter.Kayit) -> String,
        zamanDilimi: java.util.TimeZone = java.util.TimeZone.getDefault(),
    ): ByteArray {
        val w = WordYazici()
        w.paragraf(WordYazici.Bicem.AD, "Defterim")
        w.paragraf(WordYazici.Bicem.BILGI, basBilgi(bolumler, zaman, zamanDilimi))
        for (b in bolumler) {
            if (b.kayitlar.isEmpty()) continue
            w.paragraf(WordYazici.Bicem.BASLIK, b.baslik)
            for ((_, liste) in DefterListesi.esereGore(b.kayitlar)) {
                w.paragraf(WordYazici.Bicem.ESER, eserAdi(liste.first()))
                for (k in liste) {
                    val alinti = k.alinti.trim()
                    if (k.tur == Defter.Tur.YER_IMI) w.paragraf(WordYazici.Bicem.ALINTI, k.bolum?.takeIf { it.isNotBlank() } ?: "Sayfa ${k.sayfa}")
                    else if (alinti.isNotEmpty()) w.paragraf(WordYazici.Bicem.ALINTI, "“$alinti”")
                    if (k.not.isNotBlank()) w.paragraf(WordYazici.Bicem.ALINTI, k.not.trim(), onek = "Not: ")
                    w.paragraf(WordYazici.Bicem.KAYNAK, altBilgi(k, zamanDilimi))
                }
            }
        }
        val kaynaklar = bolumler.flatMap { it.kayitlar }.distinctBy { it.kitapId }.map(kunye).filter { it.isNotBlank() }.distinct()
        if (kaynaklar.isNotEmpty()) {
            w.paragraf(WordYazici.Bicem.BASLIK, "Kaynakça")
            kaynaklar.sortedWith(java.text.Collator.getInstance(tr)).forEach { w.paragraf(WordYazici.Bicem.KUNYE, it) }
        }
        return w.dosya()
    }

    private fun basBilgi(bolumler: List<Bolum>, zaman: Long, zamanDilimi: java.util.TimeZone): String {
        val gun = java.text.SimpleDateFormat("d MMMM yyyy", tr).apply { timeZone = zamanDilimi }
        return "Me'haz · ${gun.format(java.util.Date(zaman))} · ${bolumler.sumOf { it.kayitlar.size }} kayıt"
    }

    private fun eserAdi(k: Defter.Kayit): String = listOfNotNull(DefterListesi.kitapAdi(k), k.muellif?.takeIf { it.isNotBlank() }).joinToString(" — ")

    /** Markdown başlık/satır içinde satır sonu ve yıldız bozmasın. */
    private fun satir(s: String): String = s.replace('\n', ' ').replace("*", "\\*")
}
