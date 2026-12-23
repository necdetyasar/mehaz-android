package tr.mehaz.app

import tr.mehaz.app.core.database.kitap.Defter

/**
 * Defterim'i dışa aktarma (EKRANLAR.md "Defterim": metin / Markdown). Kayıtlar esere göre gruplanır; her kaydın
 * altında sayfa, bölüm, tarih ve gerekiyorsa "konum belirsiz" yazar. Metin veritabanındaki alıntıdır; uydurulmaz.
 */
object DefterAktarimi {
    enum class Bicim(val label: String, val uzanti: String, val mime: String) {
        METIN("Metin", "txt", "text/plain"),
        MARKDOWN("Markdown", "md", "text/markdown"),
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
        val gun = java.text.SimpleDateFormat("d MMMM yyyy", tr).apply { timeZone = zamanDilimi }
        val toplam = bolumler.sumOf { it.kayitlar.size }
        if (md) append("# Defterim\n\n") else append("DEFTERİM\n\n")
        append("Me'haz · ${gun.format(java.util.Date(zaman))} · $toplam kayıt\n")
        for (b in bolumler) {
            if (b.kayitlar.isEmpty()) continue
            append('\n')
            if (md) append("## ${b.baslik}\n") else append("${b.baslik.uppercase(tr)}\n${"=".repeat(b.baslik.length)}\n")
            for ((_, liste) in DefterListesi.esereGore(b.kayitlar)) {
                val ilk = liste.first()
                val eser = listOfNotNull(DefterListesi.kitapAdi(ilk), ilk.muellif?.takeIf { it.isNotBlank() }).joinToString(" — ")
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
        val alt = listOfNotNull(
            "s. ${k.sayfa}",
            k.bolum?.takeIf { it.isNotBlank() && k.tur != Defter.Tur.YER_IMI },
            renkAdi(k.renk).takeIf { k.tur == Defter.Tur.VURGU && it.isNotEmpty() }?.let { "$it vurgu" },
            java.text.SimpleDateFormat("d MMM yyyy", tr).apply { timeZone = zamanDilimi }.format(java.util.Date(k.zaman)),
            k.etiketler.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#" + it.replace(' ', '_') },
            if (k.konumBelirsiz) "konum belirsiz" else null,
            if (k.ocrKontrolsuz) "OCR – kontrol edilmedi" else null,
        ).joinToString(" · ")
        if (md) {
            if (k.tur != Defter.Tur.YER_IMI) append('\n')
            append(if (k.tur == Defter.Tur.YER_IMI) "  " else "").append("*${satir(alt)}*\n")
        } else {
            append("  ($alt)\n")
        }
    }

    /** Markdown başlık/satır içinde satır sonu ve yıldız bozmasın. */
    private fun satir(s: String): String = s.replace('\n', ' ').replace("*", "\\*")
}
