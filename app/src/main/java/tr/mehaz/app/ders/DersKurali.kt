package tr.mehaz.app.ders

/** Arapça dersinin saf kuralları (3.4.0, K90): cevap denetimi ve kitap sayfasından soru. Model karışmaz. */
object DersKurali {
    /** [kelimeler]: doğru cevabın kelimeleri ve cevapta tutup tutmadığı. */
    data class Sonuc(val dogru: Boolean, val harfler: Boolean, val kelimeler: List<Pair<String, Boolean>>)

    private fun isaret(c: Char) = c in '\u064B'..'\u065F' || c == '\u0670' || c in '\u06D6'..'\u06ED'
    fun arapcaHarf(c: Char) = c in '\u0621'..'\u063A' || c in '\u0641'..'\u064A' || c == '\u0671'

    private fun harf(c: Char): Char = when (c) {
        'أ', 'إ', 'آ', '\u0671' -> 'ا'
        'ى' -> 'ي'
        'ة' -> 'ه'
        'ؤ' -> 'و'
        'ئ' -> 'ي'
        else -> c
    }

    /** Harekesiz, sade harfler. */
    fun harfler(s: String): String = buildString { for (c in s) if (arapcaHarf(c)) append(harf(c)) }

    private fun kelimeler(s: String) = s.split(Regex("\\s+")).filter { k -> k.any(::arapcaHarf) }

    /** Harf ve üstündeki işaretler. */
    private fun parcala(kelime: String): List<Pair<Char, Set<Char>>> {
        val l = ArrayList<Pair<Char, MutableSet<Char>>>()
        for (c in kelime) if (arapcaHarf(c)) l += harf(c) to mutableSetOf() else if (isaret(c)) l.lastOrNull()?.second?.add(c)
        return l
    }

    /** Yazılan harekeler doğru mu? Yazılmayan hareke yanlış sayılmaz; konuşarak verilen cevapta zaten hiç yoktur. */
    private fun harekeTutar(cevap: String, dogru: String): Boolean {
        val a = parcala(cevap)
        val b = parcala(dogru)
        if (a.size != b.size) return false
        return a.indices.all { i ->
            val d = b[i].second
            // Uzun okunan küçük elifin yerine üstün de yazılır.
            d.isEmpty() || a[i].second.all { it in d || it == USTUN && ELIF in d || it == ELIF && USTUN in d }
        }
    }

    /** [dogrular]: kabul edilen cevaplar; en yakını ölçü alınır. */
    fun denetle(cevap: String, dogrular: List<String>): Sonuc {
        val sonuclar = dogrular.map { d ->
            val c = kelimeler(cevap)
            val k = kelimeler(d)
            // Kelime arası boşluğu yanlış yazmak hata sayılmaz.
            val harfTutar = harfler(cevap) == harfler(d)
            val l = if (harfTutar && c.size != k.size) k.map { it to true } else {
                val ayni = harfTutar && c.size == k.size
                k.mapIndexed { i, x -> x to if (ayni) harekeTutar(c[i], x) else c.any { harfler(it) == harfler(x) && harekeTutar(it, x) } }
            }
            Sonuc(harfTutar && l.all { it.second }, harfTutar, l)
        }
        return sonuclar.firstOrNull { it.dogru } ?: sonuclar.firstOrNull { it.harfler } ?: sonuclar.maxBy { s -> s.kelimeler.count { it.second } }
    }

    // ---- Kitaptan ----

    /** Kitap sayfasından soru: sayfadaki bir ibareden bir kelime gizlenir. */
    data class Bosluk(val ibare: String, val gizli: String) {
        val soru: String get() = ibare.replaceFirst(gizli, "……")
    }

    /**
     * Sayfanın kendi ibaresi; hiçbir şey eklenmez. Harekelisi yeğlenir. Aynı sayfadan hep aynı soru çıkar: yanlış yapılan
     * sonra yeniden sorulabilsin. Uygun ibare yoksa null.
     */
    fun bosluk(sayfa: String): Bosluk? {
        val adaylar = sayfa.split(Regex("[^\\u0600-\\u06FF \\u00A0]+|[.،؛؟:!\\n]+")).map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { s -> s.none { it.isDigit() } && s.split(' ').let { k -> k.size in 3..7 && k.all { x -> x.any(::arapcaHarf) } } }
        for (s in adaylar.sortedByDescending { a -> a.count(::isaret).toFloat() / a.count(::arapcaHarf) }) {
            val k = s.split(' ')
            val gizli = k.drop(1).filter { x -> harfler(x).length >= 3 && k.count { harfler(it) == harfler(x) } == 1 && s.indexOf(x).let { i -> i >= 0 && s.indexOf(x, i + 1) < 0 } }.maxByOrNull { harfler(it).length } ?: continue
            return Bosluk(s, gizli)
        }
        return null
    }

    /** Mim'in anlatımından, sayfada olmayan Arapça içeren cümleler atılır; geriye bir şey kalmazsa null. */
    fun suz(anlatim: String, sayfa: String): String? {
        val s = harfler(sayfa)
        return anlatim.split(Regex("(?<=[.!?])\\s+|\\n+")).map { it.trim() }.filter { c ->
            c.isNotEmpty() && Regex("[\\u0600-\\u06FF][\\u0600-\\u06FF ]*").findAll(c).map { harfler(it.value) }.filter { it.isNotEmpty() }.all { it in s }
        }.joinToString(" ").takeIf { t -> t.count { it.isLetter() } > 20 }
    }

    /** Bu sayfada ders yapılacak kadar metin var mı. */
    fun yeterli(sayfa: String) = sayfa.count { it.isLetter() } >= 120

    private const val USTUN = '\u064E'
    private const val ELIF = '\u0670'
}
