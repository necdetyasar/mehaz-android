package tr.mehaz.app.core.database.sistem

import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path

/**
 * Temizlik (VERI.md "Temizlik", Görev 4.3). Yalnız uygulamanın kendi klasörlerindeki, adıyla tanınan dosyalar.
 * Kişisel veri (library.db, ayarlar, okuyucunun bozuk dosya yedekleri) hiçbir kategoride yoktur.
 *
 * - Her kategori gerçek baytla; kullanıcı seçer; sonuç gerçekten silinen dosyaların toplamıdır.
 * - Bağlantı (symlink), kök dışı, başka sahipli ya da düzenli olmayan dosya alınmaz; silmeden hemen önce
 *   aynı denetim yeniden yapılır.
 */
class Temizlik(private val kok: File) {
    private val kokYolu: Path = kok.toPath().toRealPath()
    private val sahip = Files.getOwner(kokYolu, LinkOption.NOFOLLOW_LINKS)

    data class Kategori(
        val kimlik: String,
        val ad: String,
        val aciklama: String,
        val dosyalar: List<File>,
        val varsayilan: Boolean,
    ) {
        val bayt: Long get() = dosyalar.sumOf { it.length() }
    }

    data class Sonuc(val silinen: Int, val kazanilan: Long, val atlanan: Int)

    /**
     * [geciciKlasorler]: iş klasörleri (yalnız hiçbir iş sürmüyorken temizlenir). [guvenlikKlasoru]: `files/yedek`.
     * [okuyucuKlasoru]: `files/okuyucu` (taşınmış eski dosyalar).
     */
    fun tara(geciciKlasorler: List<File>, guvenlikKlasoru: File, okuyucuKlasoru: File): List<Kategori> {
        val gecici = geciciKlasorler.flatMap { dosyalar(it) } +
            dosyalar(guvenlikKlasoru, derin = false).filter { it.name.endsWith(".yaziliyor") }
        // Güvenlik kopyaları: her türün en yenisi korunur.
        val kopyalar = eskiKopyalar(guvenlikKlasoru, 1)
        val tasinmis = dosyalar(okuyucuKlasoru, derin = false).filter { it.name.startsWith("durum.json.tasindi-") }
        return listOf(
            Kategori(
                "gecici", "Geçici dosyalar",
                "Kitap ekleme, yedek ve geri yüklemeden kalan iş dosyaları.",
                gecici, varsayilan = true,
            ),
            Kategori(
                "kopyalar", "Eski güvenlik kopyaları",
                "Güncelleme ve geri yükleme öncesi alınan eski kopyalar; her türün en yenisi korunur. Şimdiki notların etkilenmez.",
                kopyalar + tasinmis, varsayilan = false,
            ),
        ).filter { it.dosyalar.isNotEmpty() }
    }

    /** Her kopya türünün en yeni [saklanan] tanesi dışında kalanlar. */
    private fun eskiKopyalar(klasor: File, saklanan: Int): List<File> =
        dosyalar(klasor, derin = false).mapNotNull { f -> KOPYA_TURLERI.firstOrNull { it.matches(f.name) }?.let { f to it.pattern } }
            .groupBy({ it.second }, { it.first })
            .flatMap { (_, l) -> l.sortedByDescending { it.lastModified() }.drop(saklanan) }

    /** Güvenlik kopyaları yığılmasın (F6, 4.3.0): her türden son [SAKLANAN] kopya kalır, eskiler kendiliğinden silinir. */
    fun eskiKopyalariSil(guvenlikKlasoru: File): Int = eskiKopyalar(guvenlikKlasoru, SAKLANAN).count { guvenli(it) && it.delete() }

    /** Seçilen kategorileri siler. [mesgul] her dosyadan önce sorulur; iş başlarsa kalanlar atlanır. */
    fun temizle(kategoriler: List<Kategori>, mesgul: () -> Boolean = { false }): Sonuc {
        var silinen = 0
        var kazanilan = 0L
        var atlanan = 0
        for (f in kategoriler.flatMap { it.dosyalar }) {
            if (mesgul() || !guvenli(f)) {
                atlanan++
                continue
            }
            val boyut = f.length()
            if (f.delete()) {
                silinen++
                kazanilan += boyut
            } else {
                atlanan++
            }
        }
        // Boşalan iş klasörlerini de kaldır (yalnız boşsa).
        kategoriler.flatMap { it.dosyalar }.mapNotNull { it.parentFile }.distinct()
            .sortedByDescending { it.path.length }
            .forEach { d -> if (d.toPath().toAbsolutePath().normalize() != kokYolu && guvenliKlasor(d) && d.list()?.isEmpty() == true) d.delete() }
        return Sonuc(silinen, kazanilan, atlanan)
    }

    private fun dosyalar(klasor: File, derin: Boolean = true): List<File> {
        if (!guvenliKlasor(klasor)) return emptyList()
        val l = ArrayList<File>()
        for (f in klasor.listFiles().orEmpty()) {
            val p = f.toPath()
            when {
                Files.isSymbolicLink(p) -> Unit
                Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) -> if (derin) l += dosyalar(f, true)
                guvenli(f) -> l += f
            }
        }
        return l
    }

    private fun icinde(p: Path): Boolean = runCatching {
        val gercek = p.toRealPath(LinkOption.NOFOLLOW_LINKS)
        gercek.startsWith(kokYolu) && gercek != kokYolu
    }.getOrDefault(false)

    private fun guvenliKlasor(d: File): Boolean {
        val p = d.toPath()
        return Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(p) &&
            runCatching { p.toRealPath().startsWith(kokYolu) }.getOrDefault(false)
    }

    /** Düzenli dosya, bağlantı değil, kökün içinde, uygulamanın sahibi olduğu dosya; üst klasörler de bağlantı değil. */
    private fun guvenli(f: File): Boolean {
        val p = f.toPath()
        if (Files.isSymbolicLink(p) || !Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) return false
        if (!icinde(p)) return false
        // Üst klasör yolunda bağlantı olmamalı (gerçek yol = yazılan yol).
        if (runCatching { p.toAbsolutePath().normalize() != p.toRealPath() }.getOrDefault(true)) return false
        return runCatching { Files.getOwner(p, LinkOption.NOFOLLOW_LINKS) == sahip }.getOrDefault(false)
    }

    companion object {
        private val KOPYA_TURLERI = listOf(
            Regex("library-v\\d+-.+\\.db"),
            Regex("geri-yukleme-oncesi-.+\\.db"),
            Regex("okuyucu-sifirlama-\\d+\\.json"),
            Regex("defterim-silme-\\d+\\.json"),
        )
        const val SAKLANAN = 3
    }
}
