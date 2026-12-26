package tr.mehaz.app.tercume

import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.kitap.BelgeMetni
import java.security.MessageDigest

/** Sayfanın bir paragrafı; [blok] okuyucudaki yeri, [metin] kitabın kendi metni. */
data class Paragraf(val blok: Int, val metin: String)

/** Terimlerin doğru seçilmesi için gönderilen kitap bilgisi. */
data class KitapBaglami(val kitap: String, val muellif: String?, val dal: String?, val bab: String?)

/**
 * Tercümenin metin işleri (K99): istek yazısı, modelin cevabını paragraflara dağıtma, eksik ve şüpheli yeri yakalama.
 * Ekrandaki Arapça her zaman kitaptandır; modelin yazdığı Arapça hiçbir yerde gösterilmez.
 */
object TercumeMetni {
    /** Bir istekte en çok Arapça harf; uzun sayfa bölünür. */
    private const val ISTEK_HARF = 2_600
    private const val ONCEKI_HARF = 350

    /** Kırık mana (3.2.0, K82; 4.1.0, K101). "Mana:" satırı ekrana gelmez: ibareler ona bakarak yazılınca zayıflamıyor. */
    const val SISTEM = """Sen medrese usulüyle kırık mana veren bir hocasın. Her numaralı paragraf için:
- Numarayı tek başına bir satıra yaz: [1]
- Altına "Mana:" ile başlayan bir satırda paragrafın tamamını doğru Türkçeyle çevir.
- Sonra metni sarf, nahiv, cümle yapısı ve anlam bütünlüğüne göre, sırasını bozmadan anlamlı ibarelere ayır; her satıra: ibare | mana
Kurallar:
- İbareyi metinden aynen kopyala; hiçbir kelimeyi atlama, ekleme, tekrarlama.
- Kelimeleri mekanik şekilde parçalama: harf-i cer ile ismini, muzaf ile muzafun ileyhi, sıfat ile mevsufu, fiil ile failini ayırma. İbare çoğunlukla 2-4 kelimedir.
- Mana kısa olsun; ibarenin cümledeki görevine ve "Mana:" satırındaki çeviriye uysun. Terimleri kitabın ilim dalına göre yaz. Olumsuzluğu, şartı ve istisnayı aynen koru.
- Metne dayanmayan yorum veya bilgi ekleme; başka hiçbir şey yazma.
Örnek:
[1]
Mana: Güneş doğarken namaz kılmak caiz değildir; güneş batarken de yalnız o günün ikindisi kılınabilir.
ولا تجوز الصلاة | Namaz kılmak caiz olmaz
عند طلوع الشمس | Güneş doğarken
إلا عصر يومه | Ancak o günün ikindisi müstesna
عند غروبها | Güneş batarken"""

    /** Tercüme edilecek paragraflar: içinde Arapça kelime olanlar (yalnız çizgi, sayı ya da işaret değil). */
    fun cevrilecek(l: List<Paragraf>): List<Paragraf> = l.filter { p -> p.metin.count { it.isLetter() && BelgeMetni.arapcaHarf(it) } >= 2 }

    /** Sayfanın metni değişince (OCR düzeltmesi, yenilenen kitap) eski tercüme gösterilmez. */
    fun ozet(l: List<Paragraf>): String {
        val md = MessageDigest.getInstance("SHA-256")
        for (p in l) { md.update("${p.blok}\u0000".toByteArray()); md.update(p.metin.toByteArray()); md.update(0) }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Bir istekte numaralanan parça; uzun paragraf birden çok parçadır. */
    data class Parca(val blok: Int, val metin: String)

    fun istekler(l: List<Paragraf>): List<List<Parca>> {
        val parcalar = l.flatMap { p -> KirikMana.parcala(p.metin).map { Parca(p.blok, it) } }
        val r = ArrayList<List<Parca>>()
        var suren = ArrayList<Parca>()
        var boy = 0
        for (p in parcalar) {
            if (suren.isNotEmpty() && boy + p.metin.length > ISTEK_HARF) { r += suren; suren = ArrayList(); boy = 0 }
            suren += p
            boy += p.metin.length
        }
        if (suren.isNotEmpty()) r += suren
        return r
    }

    /** [cevre]: çevrilen yer seçilmiş bir ibareyse geçtiği paragraf. */
    fun soru(b: KitapBaglami, oncekiSayfa: String?, parcalar: List<Parca>, cevre: String? = null): String = buildString {
        append("Kitap: ").append(b.kitap)
        b.muellif?.let { append(" — ").append(it) }
        b.dal?.let { append("\nİlim dalı: ").append(it) }
        b.bab?.let { append("\nBab: ").append(it) }
        oncekiSayfa?.trim()?.takeIf { it.isNotEmpty() }?.let { append("\nÖnceki sayfanın sonu (yalnız bağlam, çevirme): … ").append(it.takeLast(ONCEKI_HARF).substringAfter(' ')) }
        cevre?.let { append("\nMetnin geçtiği yer (yalnız bağlam, çevirme): ").append(it) }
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

    // ------------------------------------------------------------ saklama

    /** Paragraf başına ibareler; null: tercüme alınamadı. */
    data class Sonuc(val blok: Int, val ibareler: List<KirikMana.Satir>?)

    /** Telefondaki modelin toplu manası: paragraf → Türkçesi. */
    fun topluYaz(l: Map<Int, String>): String = MiniJson.yaz(l.map { (b, t) -> listOf(b, t) })
    fun topluOku(json: String): Map<Int, String> = (MiniJson.oku(json) as List<*>).associate { o -> (o as List<*>).let { (it[0] as Double).toInt() to it[1] as String } }

    fun yaz(l: List<Sonuc>): String = MiniJson.yaz(l.map { s -> listOf(s.blok, s.ibareler?.map { listOf(it.arapca, it.mana, it.uyari) }) })

    /** Saklanan metin okuyucuya olduğu gibi gider; bozuksa null. */
    fun gecerliMi(json: String): Boolean = runCatching {
        (MiniJson.oku(json) as List<*>).all { o ->
            val a = o as List<*>
            a.size == 2 && a[0] is Double && (a[1] == null || (a[1] as List<*>).all { s -> (s as List<*>).size == 3 && s[0] is String })
        }
    }.getOrDefault(false)
}
