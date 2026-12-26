package tr.mehaz.app.tercume

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.kitap.BelgeMetni
import java.security.MessageDigest

/** Sayfanın bir paragrafı; [blok] okuyucudaki yeri, [metin] kitabın kendi metni. */
data class Paragraf(val blok: Int, val metin: String)

/** Tercümenin iki görünüşü; [kod] veritabanında ve okuyucuda aynıdır. */
enum class Gorunus(val kod: String) {
    AKICI("akici"), KIRIK("kirik");
    companion object { fun bul(kod: String?) = entries.firstOrNull { it.kod == kod } }
}

/** Terimlerin doğru seçilmesi için gönderilen kitap bilgisi. */
data class KitapBaglami(val kitap: String, val muellif: String?, val dal: String?, val bab: String?)

/**
 * Tercümenin metin işleri (K99): istek yazısı, modelin cevabını paragraflara dağıtma, eksik ve şüpheli yeri yakalama.
 * Ekrandaki Arapça her zaman kitaptandır; modelin yazdığı Arapça hiçbir yerde gösterilmez.
 */
object TercumeMetni {
    /** Bir istekte en çok Arapça harf; uzun sayfa bölünür. */
    private const val AKICI_HARF = 6_000
    private const val KIRIK_HARF = 2_600
    private const val ONCEKI_HARF = 350

    private const val AKICI = """Sen klasik Arapça İslamî eserleri Türkçeye çeviren, medrese usulünü bilen bir mütercimsin.
- Metni eksiksiz çevir; hiçbir cümleyi atlama, özetleme, yorum ekleme.
- Olumsuzluk, istisna ve şartları dikkatle aktar; hükmü tersine çevirme.
- Terimleri kitabın ilim dalına göre, Türkçe dinî literatürdeki yerleşik karşılığıyla yaz.
- Metin kapalıysa anlaşılması için zorunlu kelimeyi köşeli ayraç içinde ekle.
- Harf bozuksa tahmin etme; o kelimeyi (?) ile bırak.
- Her paragrafı kendi numarasıyla, aynı sırada yaz: [1] ... [2] ... Başka hiçbir şey yazma."""

    private const val KIRIK = """Sen medrese usulüyle kırık mana veren bir hocasın. Metni sırasını bozmadan anlamlı ibarelere ayır (çoğunlukla 2-4 kelime; harf-i cer ile ismini, muzaf ile muzafun ileyhi, sıfat ile mevsufu ayırma) ve her ibarenin Türkçe manasını yaz.
- Her paragrafın numarasını tek başına bir satıra yaz: [1]. Altına satır satır: ibare | mana
- İbareyi metinden aynen kopyala; hiçbir kelimeyi atlama, ekleme, tekrarlama.
- Mana ibarenin cümledeki görevini ve kitabın ilim dalındaki terim anlamını yansıtsın; olumsuzluk ve istisna manada görünsün.
- Başka hiçbir şey yazma."""

    fun sistem(g: Gorunus): String = if (g == Gorunus.AKICI) AKICI else KIRIK

    /** Tercüme edilecek paragraflar: içinde Arapça harf olanlar. */
    fun cevrilecek(l: List<Paragraf>): List<Paragraf> = l.filter { p -> p.metin.count(BelgeMetni::arapcaHarf) >= 2 }

    /** Sayfanın metni değişince (OCR düzeltmesi, yenilenen kitap) eski tercüme gösterilmez. */
    fun ozet(l: List<Paragraf>): String {
        val md = MessageDigest.getInstance("SHA-256")
        for (p in l) { md.update("${p.blok}\u0000".toByteArray()); md.update(p.metin.toByteArray()); md.update(0) }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Bir istekte numaralanan parça; uzun paragraf kırık manada birden çok parçadır. */
    data class Parca(val blok: Int, val metin: String)

    fun istekler(l: List<Paragraf>, g: Gorunus): List<List<Parca>> {
        val parcalar = if (g == Gorunus.AKICI) l.map { Parca(it.blok, it.metin) } else l.flatMap { p -> KirikMana.parcala(p.metin).map { Parca(p.blok, it) } }
        val sinir = if (g == Gorunus.AKICI) AKICI_HARF else KIRIK_HARF
        val r = ArrayList<List<Parca>>()
        var suren = ArrayList<Parca>()
        var boy = 0
        for (p in parcalar) {
            if (suren.isNotEmpty() && boy + p.metin.length > sinir) { r += suren; suren = ArrayList(); boy = 0 }
            suren += p
            boy += p.metin.length
        }
        if (suren.isNotEmpty()) r += suren
        return r
    }

    fun soru(b: KitapBaglami, oncekiSayfa: String?, parcalar: List<Parca>): String = buildString {
        append("Kitap: ").append(b.kitap)
        b.muellif?.let { append(" — ").append(it) }
        b.dal?.let { append("\nİlim dalı: ").append(it) }
        b.bab?.let { append("\nBab: ").append(it) }
        oncekiSayfa?.trim()?.takeIf { it.isNotEmpty() }?.let { append("\nÖnceki sayfanın sonu (yalnız bağlam, çevirme): … ").append(it.takeLast(ONCEKI_HARF).substringAfter(' ')) }
        parcalar.forEachIndexed { i, p -> append("\n\n[").append(i + 1).append("]\n").append(p.metin) }
    }

    private val NUMARA = Regex("(?m)^[ \\t]*\\**\\[(\\d{1,3})]\\**[ \\t]*")

    /** "[1] … [2] …" → sırayla metinler; bulunmayan numara null. Aynı numara ikinci kez gelirse ilki geçerlidir. */
    fun ayir(cevap: String, adet: Int): List<String?> {
        val s = cevap.substringAfterLast("</think>")
        val r = arrayOfNulls<String>(adet)
        val m = NUMARA.findAll(s).toList()
        if (m.isEmpty()) { if (adet == 1 && s.isNotBlank()) r[0] = s.trim(); return r.toList() }
        m.forEachIndexed { i, x ->
            val no = x.groupValues[1].toInt()
            val metin = s.substring(x.range.last + 1, m.getOrNull(i + 1)?.range?.first ?: s.length).trim()
            if (no in 1..adet && r[no - 1] == null && metin.isNotEmpty()) r[no - 1] = metin
        }
        return r.toList()
    }

    /** Akıcı tercüme kabul edilebilir mi: Türkçe yazılmış ve özetlenmemiş (aşırı kısa değil). */
    fun akiciUygun(asil: String, tercume: String): Boolean {
        val a = asil.count(BelgeMetni::arapcaHarf)
        val arap = tercume.count(BelgeMetni::arapcaHarf)
        val latin = tercume.count { it.isLetter() } - arap
        return latin > arap && (a < 60 || latin >= a * EN_AZ_BOY)
    }
    private const val EN_AZ_BOY = 0.45

    // ------------------------------------------------------------ saklama

    /** Paragraf başına sonuç; ikisinden biri doludur, ikisi de boşsa tercüme alınamadı. */
    data class Sonuc(val blok: Int, val metin: String?, val ibareler: List<KirikMana.Satir>?)

    fun yaz(l: List<Sonuc>): String = MiniJson.yaz(
        l.map { s -> listOf(s.blok, s.metin ?: s.ibareler?.map { listOf(it.arapca, it.mana, it.uyari) }) },
    )

    /** Saklanan metin okuyucuya olduğu gibi gider; bozuksa null. */
    fun gecerliMi(json: String): Boolean = runCatching {
        (MiniJson.oku(json) as List<*>).all { o ->
            val a = o as List<*>
            a.size == 2 && a[0] is Double && (a[1] == null || a[1] is String || (a[1] as List<*>).all { s -> (s as List<*>).size == 3 && s[0] is String })
        }
    }.getOrDefault(false)
}
