package tr.mehaz.app.ezber

import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.ezber.EzberNotu
import tr.mehaz.app.core.database.ezber.EzberTuru

/** Ezber defterinin ekrandaki kısa yazıları ve süre tahmini (3.3.2, K87). */
object EzberMetni {
    fun tur(t: EzberTuru) = when (t) { EzberTuru.YENI -> "Yeni ders"; EzberTuru.YAKIN -> "Yakın tekrar"; EzberTuru.ESKI -> "Eski tekrar" }

    fun not(n: EzberNotu) = when (n) { EzberNotu.SAGLAM -> "Sağlam"; EzberNotu.IYI -> "İyi"; EzberNotu.ZAYIF -> "Zayıf"; EzberNotu.YARIM -> "Yarım kaldı" }

    fun hal(n: EzberNotu) = when (n) { EzberNotu.SAGLAM -> "Rahat okudum"; EzberNotu.IYI -> "Birkaç yerde durdum"; EzberNotu.ZAYIF -> "Çok takıldım"; EzberNotu.YARIM -> "Sayılmaz" }

    fun gelir(gun: Int) = if (gun <= 1) "yarın yine çıkar" else "$gun gün sonra gelir"

    /** Durum hapı: Yeni, Gecikti ya da son değerlendirme; hiç değerlendirilmediyse null. */
    fun durum(b: Ezber.Bolum, bugun: Long): String? = when {
        b.ezberGunu == null -> "Yeni"
        b.gecikti(bugun) -> "Gecikti"
        else -> b.not?.let(::not)
    }

    fun once(son: Long?, bugun: Long): String = when (val g = son?.let { bugun - it }) {
        null -> "Daha tekrar edilmedi"
        0L -> "Bugün"
        1L -> "Dün"
        else -> "$g gün önce"
    }

    /**
     * Yaklaşık dakika (ölçüm değil, başlangıç tahmini): derste ayet başına 3 dakika (10–40), tekrarda dakikada 5 ayet
     * (3–60), cüz 30, bilinmeyen 10.
     */
    fun dakika(b: Ezber.Bolum, bugun: Long): Int {
        val ayet = if (b.ilk != null && b.son != null) b.son!! - b.ilk!! + 1 else null
        val yeni = b.tur(bugun) == EzberTuru.YENI
        return when {
            ayet != null -> if (yeni) (ayet * 3).coerceIn(10, 40) else ((ayet + 4) / 5).coerceIn(3, 60)
            Regex("^\\d+\\. cüz$").matches(b.baslik) -> 30
            else -> if (yeni) 20 else 10
        }
    }

    /** Toplam, beşe yuvarlanır. */
    fun toplamDakika(l: List<Ezber.Bolum>, bugun: Long): Int = l.sumOf { dakika(it, bugun) }.let { (it + 4) / 5 * 5 }

    /** "Bugün 3 işin var", "Bugünlük tamam"; altında "1 bitti · yaklaşık 35 dakika kaldı". */
    fun baslik(g: Ezber.Gun): String = when {
        g.toplam == 0 -> "Bugün iş yok"
        g.kalan.isEmpty() -> "Bugünlük tamam"
        else -> "Bugün ${g.toplam} işin var"
    }

    /** Son yedi günün özeti: "Son 7 günde 4 gün · yaklaşık 12 sayfa"; hiç çalışılmadıysa null. */
    fun hafta(gun: Int, sayfa: Int): String? = if (gun == 0) null else "Son 7 günde $gun gün" + (if (sayfa > 0) " · yaklaşık $sayfa sayfa" else "")

    fun alt(g: Ezber.Gun, bugun: Long): String? = listOfNotNull(
        g.biten.size.takeIf { it > 0 }?.let { "$it bitti" },
        g.kalan.takeIf { it.isNotEmpty() }?.let { "yaklaşık ${toplamDakika(it, bugun)} dakika kaldı" },
    ).joinToString(" · ").ifEmpty { null }
}
