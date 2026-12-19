package tr.mehaz.app

/** Menü › Görünüm › Hareket azaltma (Görev 4.5). */
enum class HareketAyari(val anahtar: String, val label: String) {
    SISTEM("sistem", "Sistem"),
    ACIK("acik", "Açık"),
    KAPALI("kapali", "Kapalı"),
    ;

    /** Geçişler kısalsın mı: Sistem ise telefonun "animasyonları kaldır" ayarı izlenir. */
    fun azalt(sistemAzaltiyor: Boolean): Boolean = when (this) {
        SISTEM -> sistemAzaltiyor
        ACIK -> true
        KAPALI -> false
    }

    companion object {
        fun anahtardan(s: String?): HareketAyari = entries.firstOrNull { it.anahtar == s } ?: SISTEM
    }
}

/**
 * Uygulama arayüzünün yazı ölçeği (Görev 4.5). Telefonun yazı boyutunun üstüne çarpılır; okuyucunun kendi yazı
 * ayarı ayrıdır ve bundan etkilenmez.
 */
object YaziOlcegi {
    /** Yüzde olarak seçenekler ve adları. */
    val SECENEKLER = listOf(90 to "Küçük", 100 to "Normal", 115 to "Büyük", 130 to "En büyük")
    const val VARSAYILAN = 100

    fun gecerli(yuzde: Int?): Int = yuzde?.takeIf { y -> SECENEKLER.any { it.first == y } } ?: VARSAYILAN

    fun ad(yuzde: Int): String = SECENEKLER.firstOrNull { it.first == yuzde }?.second ?: "Normal"
}

/** Ayarlar › Görünüm › Yazı tipi (K72): arayüz yazısı; kitap yazısı okuyucunun kendi ayarındadır. */
enum class YaziTipi(val anahtar: String, val label: String) {
    VARSAYILAN("varsayilan", "Varsayılan"),
    SISTEM("sistem", "Sistem"),
    ;

    companion object {
        fun anahtardan(s: String?): YaziTipi = entries.firstOrNull { it.anahtar == s } ?: VARSAYILAN
    }
}
