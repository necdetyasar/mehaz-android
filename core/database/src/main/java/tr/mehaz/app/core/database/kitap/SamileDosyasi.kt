package tr.mehaz.app.core.database.kitap

import tr.mehaz.app.core.database.MiniJson
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile

/**
 * Şamile arşivinin kitap dosyası (`pages.jsonl`, 3.8.0, K95): her satır bir sayfa parçasıdır
 * (`page_id`, `book_id`, `part` cilt, `page_num` basılı sayfa, `body`, `footnotes`).
 *
 * Büyük kitap (100 MB'ı geçebilir) belleğe alınmaz: [tara] satırların yerini ve numarasını çıkarır, [icerik] bir
 * cildi okur. Her cilt ayrı kitap olur; böylece sayfa numaraları basılı ciltteki gibi kalır. Metin değiştirilmez,
 * sayfa numarası uydurulmaz: numaraları düzensiz ciltte "sayfa" yerine "sıra" kullanılır ([Cilt.sirali]).
 */
class SamileDosyasi private constructor(private val dosya: File, val kitapNo: Int, val ciltler: List<Cilt>) {

    internal class Satir(val yer: Long, val boy: Int, val sira: Long, val cilt: String?, val sayfa: Int?)

    /** [ad]: "2. cilt", "Mukaddime" ya da tek ciltte null. [sirali]: basılı sayfa numarası kullanılamadı. */
    class Cilt internal constructor(val ad: String?, val sirali: Boolean, internal val sayfalar: List<Pair<Int, List<Satir>>>) {
        val sayfaSayisi: Int get() = sayfalar.size
    }

    /** Cildin metni. Bölük pörçük satırlar aynı basılı sayfada birleşir. */
    fun icerik(cilt: Cilt, iptalMi: () -> Boolean = { false }): BelgeIcerigi {
        val icindekiler = ArrayList<IcindekilerSatiri>()
        val etiketsiz = HashSet<Int>()
        val sayfalar = ArrayList<BelgeSayfasi>(cilt.sayfalar.size)
        RandomAccessFile(dosya, "r").use { r ->
            for ((i, s) in cilt.sayfalar.withIndex()) {
                if (i % 50 == 0 && iptalMi()) throw IptalEdildi()
                val bloklar = ArrayList<List<String>>()
                val supheli = ArrayList<List<String>>()
                val dipnot = StringBuilder()
                for (satir in s.second) {
                    val b = ByteArray(satir.boy)
                    r.seek(satir.yer)
                    r.readFully(b)
                    val m = coz(String(b, Charsets.UTF_8)) ?: continue
                    bloklar += govde(m["body"] as? String ?: "", supheli)
                    (m["footnotes"] as? String)?.takeIf { it.isNotBlank() }?.let { dipnot.append(it).append('\r') }
                }
                for (b in bloklar) if (b[0].startsWith("h")) {
                    if (supheli.any { it === b }) etiketsiz += icindekiler.size
                    icindekiler += IcindekilerSatiri(b[0][1] - '0', b[1], s.first)
                }
                val aranir = bloklar.any { it[0] != "H" }
                if (dipnot.isNotEmpty()) bloklar += listOf("F", dipnotHtml(dipnot.toString()))
                if (bloklar.isEmpty()) bloklar += listOf("M", BelgeMetni.BOS_METIN_SAYFASI)
                sayfalar += BelgeSayfasi(s.first, bloklar, aranabilir = aranir)
            }
        }
        return BelgeIcerigi(sayfalar, IcindekilerDuzeni.temizle(icindekiler) { it in etiketsiz })
    }

    companion object {
        /** Bir satır için en çok boy: bozuk dosya belleği doldurmasın. */
        private const val EN_UZUN_SATIR = 32 * 1024 * 1024
        /** Ciltteki sayfaların en çok yüzde biri sırasızsa basılı numaralar güvenilir sayılır. */
        private const val SIRASIZ_PAYI = 100

        fun samileMi(ilk: String): Boolean = ILK.containsMatchIn(ilk)
        private val ILK = Regex("^\\uFEFF?\\{\\s*\"page_id\"\\s*:\\s*\\d+\\s*,\\s*\"book_id\"\\s*:")

        private fun coz(s: String): Map<*, *>? = runCatching { MiniJson.oku(s) as? Map<*, *> }.getOrNull()
        private fun sayi(o: Any?): Long? = (o as? Number)?.toLong()

        /** Dosyayı bir kez okur, ciltlere ayırır. Kesik ya da bozuk satır varsa kitap eksik eklenmez: [KitapDosyasiHatasi]. */
        fun tara(dosya: File, iptalMi: () -> Boolean = { false }): SamileDosyasi {
            val satirlar = ArrayList<Satir>()
            var kitap = -1L
            satirSatir(dosya, iptalMi) { yer, b ->
                val m = coz(String(b, Charsets.UTF_8).removePrefix("\uFEFF")) ?: throw KitapDosyasiHatasi("Dosya eksik ya da bozuk; yeniden indir.")
                val no = sayi(m["book_id"]) ?: throw KitapDosyasiHatasi("Dosya eksik ya da bozuk; yeniden indir.")
                if (kitap < 0) kitap = no else if (kitap != no) throw KitapDosyasiHatasi("Dosyada birden çok kitap var.")
                val part = when (val p = m["part"]) {
                    is Number -> p.toLong().toString()
                    is String -> p.trim().ifEmpty { null }
                    else -> null
                }
                val bom = if (yer == 0L && b.size > 2 && b[0] == 0xEF.toByte()) 3 else 0
                satirlar += Satir(yer + bom, b.size - bom, sayi(m["page_id"]) ?: satirlar.size.toLong(), part, sayi(m["page_num"])?.toInt()?.takeIf { it > 0 })
            }
            if (satirlar.isEmpty()) throw KitapDosyasiHatasi("Dosyada okunabilir metin yok.")
            // Dosyadaki satır sırası bazı kitaplarda karışıktır; doğru sıra page_id'dir.
            satirlar.sortBy { it.sira }
            return SamileDosyasi(dosya, kitap.toInt(), ciltle(satirlar))
        }

        private fun satirSatir(dosya: File, iptalMi: () -> Boolean, al: (Long, ByteArray) -> Unit) {
            BufferedInputStream(dosya.inputStream(), 1 shl 16).use { g ->
                val parca = ByteArray(1 shl 16)
                val satir = ByteArrayOutputStream()
                var bas = 0L
                var konum = 0L
                fun bitir() {
                    if (satir.size() > 0) {
                        val b = satir.toByteArray()
                        if (b.any { it > 32 || it < 0 }) al(bas, b)
                    }
                    satir.reset()
                }
                while (true) {
                    if (iptalMi()) throw IptalEdildi()
                    val n = g.read(parca)
                    if (n < 0) break
                    var i = 0
                    while (i < n) {
                        var j = i
                        while (j < n && parca[j] != '\n'.code.toByte()) j++
                        satir.write(parca, i, j - i)
                        if (satir.size() > EN_UZUN_SATIR) throw KitapDosyasiHatasi("Dosya eksik ya da bozuk; yeniden indir.")
                        if (j < n) {
                            bitir()
                            bas = konum + j + 1
                        }
                        i = j + 1
                    }
                    konum += n
                }
                bitir()
            }
        }

        // ------------------------------------------------------------ ciltler ve sayfalar

        internal fun ciltle(satirlar: List<Satir>): List<Cilt> {
            val gruplar = ArrayList<Pair<String?, List<Satir>>>()
            val adli = satirlar.any { it.cilt != null }
            if (adli) {
                // Aynı cilt adı araya başka cilt girse de tek kitaptır.
                val g = LinkedHashMap<String?, ArrayList<Satir>>()
                for (s in satirlar) g.getOrPut(s.cilt) { ArrayList() } += s
                for ((ad, l) in g) gruplar += ad to l
            } else {
                // Cilt yazılmamış ama numara baştan başlıyorsa (… 602, 10, 11 …) yeni cilttir.
                var bas = 0
                val kesim = ArrayList<Int>()
                for (i in 1 until satirlar.size) {
                    val a = satirlar[i - 1].sayfa ?: continue
                    val b = satirlar[i].sayfa ?: continue
                    if (b <= 30 && a - b >= 50 && i - bas >= 20) { kesim += i; bas = i }
                }
                if (kesim.isNotEmpty() && satirlar.size - kesim.last() < 20) kesim.removeAt(kesim.size - 1)
                val sinir = listOf(0) + kesim + satirlar.size
                for (k in 0 until sinir.size - 1) gruplar += (if (kesim.isEmpty()) null else "${k + 1}") to satirlar.subList(sinir[k], sinir[k + 1])
            }
            return gruplar.map { (ad, l) -> cilt(if (gruplar.size == 1) null else ciltAdi(ad), l) }
        }

        internal fun ciltAdi(ham: String?): String? = when {
            ham == null -> null
            ham.all { it.isDigit() } -> "${ham.toInt()}. cilt"
            "مقدم" in ham -> "Mukaddime"
            "تقديم" in ham -> "Takdim"
            ham == "الكتاب" -> "Metin"
            else -> ham.take(KitapBilgisi.EN_UZUN_CILT)
        }

        private fun cilt(ad: String?, l: List<Satir>): Cilt {
            val nolu = l.filter { it.sayfa != null }
            val duzgun = artanDizi(nolu.map { it.sayfa!! })
            // Baştaki ve sondaki ayrı numaralı kısım (takdim, fihrist) cildin düzenini bozmaz; ortadaki sapma bozar.
            val ilk = duzgun.indexOf(true)
            val sonuncu = duzgun.lastIndexOf(true)
            val orta = if (ilk < 0) 0 else (ilk..sonuncu).count { !duzgun[it] }
            val uclar = if (ilk < 0) 0 else ilk + duzgun.size - 1 - sonuncu
            if (nolu.isEmpty() || (l.size - nolu.size + orta) * SIRASIZ_PAYI > maxOf(l.size, 2 * SIRASIZ_PAYI) || uclar * 10 > l.size) {
                return Cilt(ad, true, l.mapIndexed { i, s -> i + 1 to listOf(s) })
            }
            // Numarasız ya da sırası bozuk tek tük parça, metindeki yeriyle önceki (baştaysa sonraki) sayfaya katılır.
            val sayfalar = ArrayList<Pair<Int, MutableList<Satir>>>()
            val bastaki = ArrayList<Satir>()
            var k = 0
            for (s in l) {
                val no = if (s.sayfa != null && duzgun[k++]) s.sayfa else null
                when {
                    no != null && sayfalar.lastOrNull()?.first != no -> {
                        sayfalar += no to ArrayList(bastaki).also { it += s }
                        bastaki.clear()
                    }
                    sayfalar.isEmpty() -> bastaki += s
                    else -> sayfalar.last().second += s
                }
            }
            return Cilt(ad, false, sayfalar)
        }

        /** En uzun azalmayan alt dizide olan öğeler. */
        internal fun artanDizi(d: List<Int>): BooleanArray {
            val son = IntArray(d.size)
            val once = IntArray(d.size) { -1 }
            var boy = 0
            for (i in d.indices) {
                var lo = 0
                var hi = boy
                while (lo < hi) { val o = (lo + hi) ushr 1; if (d[son[o]] <= d[i]) lo = o + 1 else hi = o }
                if (lo > 0) once[i] = son[lo - 1]
                son[lo] = i
                if (lo == boy) boy++
            }
            val r = BooleanArray(d.size)
            var i = if (boy == 0) -1 else son[boy - 1]
            while (i >= 0) { r[i] = true; i = once[i] }
            return r
        }

        // ------------------------------------------------------------ metin

        private val BASLIK = Regex("<span([^>]*data-type=[\"']title[\"'][^>]*)>(.*?)</span>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        /** Kitabın kendi içindekiler listesindeki başlık; işareti olmayan "başlık" sayfa üstü yazısı da olabilir. */
        private val LISTEDE = Regex("\\bid\\s*=\\s*[\"']?toc-", RegexOption.IGNORE_CASE)
        private val RESIM = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val CIZGI = Regex("<hr\\b[^>]*>", RegexOption.IGNORE_CASE)
        private val ETIKET = Regex("</?[a-zA-Z][^>]*>")
        private val COK_BOSLUK = Regex("[ \\u00A0\\t]{2,}")

        private val KALIN = Regex("<(/?)(?:b|strong)(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE)
        private val BOS_KALIN = Regex("\u0001(\\s*)\u0002")

        private fun duz(s: String): String = COK_BOSLUK.replace(Bicimler.varliklar(ETIKET.replace(s, "")).replace("¬", ""), " ").trim()

        /** Sayfa gövdesi → bloklar: başlıklar h1–h3, satırlar paragraf, gömülü resim temizlenmiş H. */
        internal fun govde(ham: String, etiketsiz: MutableList<List<String>>? = null): List<List<String>> {
            val r = ArrayList<List<String>>()
            var kalin = false
            /** Kalın yazı kitap biçimindeki \u0001…\u0002 olur; satır sonunda açık kalan kalın, sonraki satırda sürer. */
            fun paragraf(s: String) {
                val b = StringBuilder(if (kalin) "\u0001" else "")
                var i = 0
                for (m in KALIN.findAll(s)) {
                    b.append(s, i, m.range.first)
                    i = m.range.last + 1
                    val ac = m.groupValues[1].isEmpty()
                    if (ac != kalin) { b.append(if (ac) '\u0001' else '\u0002'); kalin = ac }
                }
                b.append(s, i, s.length)
                if (kalin) b.append('\u0002')
                val t = duz(BOS_KALIN.replace(duz(b.toString()), "$1"))
                if (t.isNotEmpty()) r += listOf("p", t)
            }
            fun metin(s: String) {
                for (satir in CIZGI.replace(s, "\r").split('\r', '\n')) {
                    var i = 0
                    for (m in RESIM.findAll(satir)) {
                        paragraf(satir.substring(i, m.range.first))
                        i = m.range.last + 1
                        val img = HtmlTemizleyici.temizle(m.value)
                        if ("src=" in img) r += listOf("H", "<div>$img</div>")
                    }
                    paragraf(satir.substring(i))
                }
            }
            val s = BelgeMetni.temizle(ham.replace('\r', '\n'))
            var i = 0
            for (m in BASLIK.findAll(s)) {
                metin(s.substring(i, m.range.first))
                i = m.range.last + 1
                val b = duz(m.groupValues[2].replace('\n', ' '))
                if (b.isEmpty()) continue
                // Uzun "başlık" aslında metindir (bazı kitaplarda hadisin tamamı işaretli).
                r += if (b.length > 300) listOf("p", b) else listOf("h${BelgeMetni.arapcaBaslikDuzeyi(b) ?: 2}", b).also { if (!LISTEDE.containsMatchIn(m.groupValues[1])) etiketsiz?.add(it) }
            }
            metin(s.substring(i))
            return r
        }

        internal fun dipnotHtml(ham: String): String = BelgeMetni.temizle(ham).split('\n').map { duz(it) }.filter { it.isNotEmpty() }
            .joinToString("", "<div class=\"fns\"><ol>", "</ol></div>") { "<li>" + it.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</li>" }
    }
}
