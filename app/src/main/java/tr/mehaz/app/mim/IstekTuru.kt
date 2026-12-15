package tr.mehaz.app.mim

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Sor içinde istek türleri (Görev 6.9, 1.24.0, K66): ayrı menü yok, yazarak. Tür sorunun yazılışından kodla anlaşılır;
 * model kullanılmaz (Sor model yazdırmaz). Her türde kartlar yalnız kütüphanedeki özgün pasajlardır.
 *
 * - **Tahric:** "tahric: <ayet/hadis>" — ifade kitaplarda tam olarak aranır; yalnız bulunan yerler, sayfasıyla.
 * - **Görüş karşılaştırma:** "… görüşleri", "… karşılaştır", "mezhepler …", "ihtilaf" — eser başına bir pasaj.
 * - **Konu taraması:** "konu taraması: …", "tara: …" — kitap kitap, eser başına en çok iki pasaj.
 * - **Istılah:** "ıstılah: …", "… nedir", "… ne demek", "… tarifi/tanımı" — önce tarif pasajları.
 */
enum class IstekTuru(val ad: String) {
    SORU("Sor"),
    TAHRIC("Tahric"),
    GORUS("Görüş karşılaştırma"),
    TARAMA("Konu taraması"),
    ISTILAH("Istılah");

    /** Anlaşılan tür ve aranacak metin (tetikleyici sözler atılmış). */
    data class Cozum(val tur: IstekTuru, val sorgu: String)

    companion object {
        private val ONEK = listOf(
            TAHRIC to Regex("^\\s*(tahr[iî][cç]|tahric et|kaynaklarını bul)\\s*[:：-]?\\s*", RegexOption.IGNORE_CASE),
            TARAMA to Regex("^\\s*(konu taraması|konu tarama|taraması|tara)\\s*[:：-]\\s*|^\\s*konu taraması\\s+", RegexOption.IGNORE_CASE),
            ISTILAH to Regex("^\\s*([ıi]st[ıi]lah|tar[iî]f)\\s*[:：-]?\\s*", RegexOption.IGNORE_CASE),
            GORUS to Regex("^\\s*(görüş karşılaştırma|görüşleri karşılaştır|karşılaştır)\\s*[:：-]?\\s*", RegexOption.IGNORE_CASE),
        )
        private val TAHRIC_SON = Regex("\\s*(hangi kitaplarda (geçiyor|var)|nerelerde geçiyor|nerede geçiyor)\\s*\\??\\s*$", RegexOption.IGNORE_CASE)
        private val GORUS_SOZ = Regex("\\b(görüşleri|görüşler|görüşü|görüşlerini|karşılaştır\\w*|ihtilaf\\w*|mezheplerin|mezhepler|mezheplere göre)\\b", RegexOption.IGNORE_CASE)
        private val ISTILAH_SON = Regex("\\s*(ne demek(tir)?|nedir|neye denir|tarifi( nedir)?|tanımı( nedir)?|ıstılahta ne(dir)?)\\s*\\??\\s*$", RegexOption.IGNORE_CASE)
        private val TIRNAK = Regex("[\"“«]([^\"”»]{2,})[\"”»]")

        fun coz(soru: String): Cozum {
            val t = soru.trim()
            for ((tur, rx) in ONEK) {
                val m = rx.find(t) ?: continue
                val kalan = t.substring(m.range.last + 1).trim()
                if (kalan.isNotEmpty()) return Cozum(tur, if (tur == TAHRIC) tirnakIci(kalan) else kalan)
            }
            TAHRIC_SON.find(t)?.let { m ->
                val kalan = t.substring(0, m.range.first).trim()
                if (kalan.isNotEmpty()) return Cozum(TAHRIC, tirnakIci(kalan))
            }
            ISTILAH_SON.find(t)?.let { m ->
                val kalan = t.substring(0, m.range.first).trim()
                // Kısa terim sorusu ("Teyemmüm nedir?"); uzun cümle olağan soru sayılır.
                if (kalan.isNotEmpty() && kalan.split(Regex("\\s+")).size <= 4) return Cozum(ISTILAH, kalan)
            }
            if (GORUS_SOZ.containsMatchIn(t)) {
                val kalan = GORUS_SOZ.replace(t, " ").replace(Regex("\\s+"), " ").trim().trimEnd('?', '.').trim()
                if (kalan.isNotEmpty()) return Cozum(GORUS, kalan)
            }
            return Cozum(SORU, t)
        }

        /** Tahricte tırnak içi varsa yalnız o aranır; dış tırnaklar ve sondaki noktalama atılır. */
        private fun tirnakIci(t: String): String =
            (TIRNAK.find(t)?.groupValues?.get(1) ?: t).trim().trim('"', '“', '”', '«', '»', '?', '.', ' ')

        private val TARIF_SOZLERI: List<String> = listOf(
            "denir", "denilir", "demektir", "ıstılahta", "istılahta", "ıstılahî", "lügatte", "lugatte", "sözlükte",
            "şer'an", "şeran", "şer'î manası", "lügat manası", "tarifi", "tarif edilir", "ibarettir",
            "لغة", "اصطلاحا", "شرعا", "عبارة عن", "في اللغة", "في الشرع", "في الاصطلاح", "وشرعا", "واصطلاحا",
        ).map { AramaNormu.normallestir(it).trim() }.filter { it.isNotEmpty() }.distinct()

        /** Pasaj bir tarif mi (ıstılah, 6.9): "… denir", "ıstılahta …", "لغة … شرعا" gibi kalıplar; normalize metinde kelime sınırıyla. */
        fun tarifMi(metin: String): Boolean {
            val n = " " + AramaNormu.normallestir(metin) + " "
            return TARIF_SOZLERI.any { n.contains(" $it ") }
        }
    }
}
