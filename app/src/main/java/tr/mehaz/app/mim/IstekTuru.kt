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
        /** Tetikleyici tam kelime olmalı: ardından iki nokta (ya da tire) veya boşluk gelir ("Tahricin", "Tarifi" tetiklemez). */
        private fun onek(sozler: String, ikiNoktaSart: Boolean = false) =
            Regex("^\\s*(?:$sozler)" + (if (ikiNoktaSart) "\\s*[:：-]\\s*" else "(?:\\s*[:：-]\\s*|\\s+)"), RegexOption.IGNORE_CASE)
        private val ONEK = listOf(
            TAHRIC to onek("tahr[iıİI][cç]|kaynaklarını bul"),
            TARAMA to onek("konu taraması|konu tarama"),
            TARAMA to onek("tara|taraması", ikiNoktaSart = true),
            ISTILAH to onek("[ıiİI]st[ıiİI]lah|tar[iîıİI]f", ikiNoktaSart = true),
            ISTILAH to onek("[ıiİI]st[ıiİI]lah"),
            GORUS to onek("görüş karşılaştırma|görüşleri karşılaştır|karşılaştır"),
        )
        private val TAHRIC_SON = Regex("\\s*(hangi kitaplarda (geçiyor|var)|nerelerde geçiyor|nerede geçiyor)\\s*\\??\\s*$", RegexOption.IGNORE_CASE)
        private val GORUS_SOZ = Regex("(?<!\\p{L})(görüşleri|görüşler|görüşü|görüşlerini|karşılaştır(?:ın|ma|ması)?|ihtilaf(?:ı|ları)?|mezheplerin|mezhepler|mezheplere göre)(?!\\p{L})", RegexOption.IGNORE_CASE)
        private val ISTILAH_SON = Regex("\\s*(ne demek(tir)?|nedir|neye denir|tarifi( nedir)?|tanımı( nedir)?|ıstılahta ne(dir)?)\\s*\\??\\s*$", RegexOption.IGNORE_CASE)
        /** Soru türü sözleri, iyelik ekiyle ("meshin müddeti", "misvakın hükmü"): bunlar geçen "… nedir" ıstılah sayılmaz. "Farz-ı kifaye", "hükmî temizlik" terimdir. */
        private val TUR_SOZ = Regex("(?<!\\p{L})(müddeti|süresi|hükmü|şartı|şartları|miktarı|vakti|sayısı|farzları|sünnetleri|mekruhları|kaç)(?!\\p{L})", RegexOption.IGNORE_CASE)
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
                // 1.24.1: "meshin müddeti nedir", "misvakın hükmü nedir" terim tarifi değil, olağan sorudur ("Sünnet nedir?" ıstılah kalır).
                val n = kalan.split(Regex("\\s+")).size
                if (kalan.isNotEmpty() && n <= 4 && !(n >= 2 && TUR_SOZ.containsMatchIn(kalan))) return Cozum(ISTILAH, kalan)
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
