package tr.mehaz.app.domain.hifz

/**
 * Testler için UYDURMA Tanzil dosyaları (CLAUDE.md: testte yalnız uydurma veri). Sayılar gerçektir
 * (114 sure, 6.236 ayet); metinler Kur'an değildir: "نص تجريبي" + ayetin sırası.
 */
object UydurmaTanzil {
    const val BESMELE = "بسم تجريبي"

    const val BILDIRIM = """#====================================================================
#
#  Tanzil Quran Text (Uthmani, Version 1.1)
#  Copyright (C) 2007-2026 Tanzil Project
#  License: Creative Commons Attribution 3.0
#
#  (UYDURMA TEST VERİSİ — gerçek metin değildir)
#
#===================================================================="""

    fun metin(sure: Int, ayet: Int): String {
        val sira = MushafBilgisi.sira(sure, ayet)
        val govde = "نص تجريبي ٱ ${AyetGosterimi.arapRakam(sira)}"
        return when {
            sure == 1 && ayet == 1 -> BESMELE
            ayet == 1 && sure != 9 -> "$BESMELE $govde"
            else -> govde
        }
    }

    fun ayetler(): List<TanzilAyet> = (1..MushafBilgisi.AYET_SAYISI).map {
        val (s, a) = MushafBilgisi.konum(it)
        TanzilAyet(s, a, metin(s, a))
    }

    fun numarali(ayetler: List<TanzilAyet> = ayetler(), bildirim: String? = BILDIRIM, satirSonu: String = "\n"): ByteArray =
        (ayetler.joinToString(satirSonu) { "${it.sure}|${it.ayet}|${it.metin}" } + satirSonu + satirSonu + (bildirim?.replace("\n", satirSonu) ?: ""))
            .toByteArray(Charsets.UTF_8)

    fun duz(): ByteArray = (ayetler().joinToString("\n") { it.metin } + "\n\n" + BILDIRIM.replace("Uthmani", "Simple") + "\n").toByteArray(Charsets.UTF_8)

    fun xml(): ByteArray {
        val b = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\" ?>\n<!--\n")
        BILDIRIM.lines().forEach { b.append(it.removePrefix("#")).append('\n') }
        b.append("-->\n<quran>\n")
        var sure = 0
        for (a in ayetler()) {
            if (a.sure != sure) {
                if (sure != 0) b.append("\t</sura>\n")
                sure = a.sure
                b.append("\t<sura index=\"$sure\" name=\"&quot;ad&quot;\">\n")
            }
            val t = if (a.ayet == 1 && a.sure != 1 && a.sure != 9) a.metin.removePrefix("$BESMELE ") else a.metin
            val besmele = if (a.ayet == 1 && a.sure != 1 && a.sure != 9) " bismillah=\"$BESMELE\"" else ""
            b.append("\t\t<aya index=\"${a.ayet}\" text=\"${t.replace("&", "&amp;")}\"$besmele />\n")
        }
        b.append("\t</sura>\n</quran>\n")
        return b.toString().toByteArray(Charsets.UTF_8)
    }
}
