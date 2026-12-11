package tr.mehaz.app.core.database

/**
 * Köprü mesajları ve kitap verisi için küçük, bağımlılıksız JSON okuyucu/yazıcı.
 * Android'in org.json'u birim testte çalışmadığı için kullanılmaz.
 *
 * Değerler: Map<String, Any?> (sıralı), List<Any?>, String, Double, Boolean, null.
 * Derinlik sınırı var; bozuk veya aşırı iç içe girdide [JsonHatasi] atılır.
 */
object MiniJson {
    class JsonHatasi(mesaj: String) : IllegalArgumentException(mesaj)

    private const val EN_DERIN = 64

    fun oku(metin: String): Any? {
        val o = Okuyucu(metin)
        o.bosluk()
        val deger = o.deger(0)
        o.bosluk()
        if (o.i != metin.length) throw JsonHatasi("fazla veri: ${o.i}")
        return deger
    }

    fun yaz(deger: Any?): String = StringBuilder().also { yaz(deger, it) }.toString()

    private fun yaz(deger: Any?, sb: StringBuilder) {
        when (deger) {
            null -> sb.append("null")
            is String -> tirnakla(deger, sb)
            is Boolean -> sb.append(deger)
            is Double -> sayi(deger, sb)
            is Float -> sayi(deger.toDouble(), sb)
            is Int, is Long -> sb.append(deger)
            is Map<*, *> -> {
                sb.append('{')
                var ilk = true
                for ((k, v) in deger) {
                    if (!ilk) sb.append(',')
                    ilk = false
                    tirnakla(k as String, sb)
                    sb.append(':')
                    yaz(v, sb)
                }
                sb.append('}')
            }
            is List<*> -> {
                sb.append('[')
                deger.forEachIndexed { i, v ->
                    if (i > 0) sb.append(',')
                    yaz(v, sb)
                }
                sb.append(']')
            }
            else -> throw JsonHatasi("yazılamayan tür: ${deger::class.java.simpleName}")
        }
    }

    private fun sayi(d: Double, sb: StringBuilder) {
        if (d.isNaN() || d.isInfinite()) throw JsonHatasi("sonlu olmayan sayı")
        if (d == Math.rint(d) && kotlin.math.abs(d) < 1e15) sb.append(d.toLong()) else sb.append(d)
    }

    fun tirnakla(s: String): String = StringBuilder().also { tirnakla(s, it) }.toString()

    private fun tirnakla(s: String, sb: StringBuilder) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                // U+2028/2029 ve denetim karakterleri her yerde güvenle taşınsın.
                else -> if (c < ' ' || c == '\u2028' || c == '\u2029') {
                    sb.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(c)
                }
            }
        }
        sb.append('"')
    }

    private class Okuyucu(val s: String) {
        var i = 0

        fun bosluk() {
            while (i < s.length && (s[i] == ' ' || s[i] == '\n' || s[i] == '\r' || s[i] == '\t')) i++
        }

        fun deger(derinlik: Int): Any? {
            if (derinlik > EN_DERIN) throw JsonHatasi("çok derin")
            if (i >= s.length) throw JsonHatasi("beklenmeyen son")
            return when (s[i]) {
                '{' -> nesne(derinlik)
                '[' -> dizi(derinlik)
                '"' -> metin()
                't' -> sabit("true", true)
                'f' -> sabit("false", false)
                'n' -> sabit("null", null)
                else -> sayi()
            }
        }

        private fun sabit(yazi: String, deger: Any?): Any? {
            if (!s.startsWith(yazi, i)) throw JsonHatasi("geçersiz değer: $i")
            i += yazi.length
            return deger
        }

        private fun nesne(derinlik: Int): Map<String, Any?> {
            val m = LinkedHashMap<String, Any?>()
            i++
            bosluk()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                bosluk()
                if (i >= s.length || s[i] != '"') throw JsonHatasi("anahtar bekleniyor: $i")
                val k = metin()
                bosluk()
                if (i >= s.length || s[i] != ':') throw JsonHatasi("':' bekleniyor: $i")
                i++
                bosluk()
                m[k] = deger(derinlik + 1)
                bosluk()
                if (i >= s.length) throw JsonHatasi("beklenmeyen son")
                when (s[i]) {
                    ',' -> i++
                    '}' -> { i++; return m }
                    else -> throw JsonHatasi("',' veya '}' bekleniyor: $i")
                }
            }
        }

        private fun dizi(derinlik: Int): List<Any?> {
            val l = ArrayList<Any?>()
            i++
            bosluk()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                bosluk()
                l.add(deger(derinlik + 1))
                bosluk()
                if (i >= s.length) throw JsonHatasi("beklenmeyen son")
                when (s[i]) {
                    ',' -> i++
                    ']' -> { i++; return l }
                    else -> throw JsonHatasi("',' veya ']' bekleniyor: $i")
                }
            }
        }

        private fun metin(): String {
            i++ // açılış tırnağı
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw JsonHatasi("kapanmamış metin")
                val c = s[i++]
                when {
                    c == '"' -> return sb.toString()
                    c == '\\' -> {
                        if (i >= s.length) throw JsonHatasi("kapanmamış kaçış")
                        when (val e = s[i++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > s.length) throw JsonHatasi("eksik \\u")
                                val kod = s.substring(i, i + 4).toIntOrNull(16) ?: throw JsonHatasi("geçersiz \\u")
                                sb.append(kod.toChar())
                                i += 4
                            }
                            else -> throw JsonHatasi("geçersiz kaçış: \\$e")
                        }
                    }
                    c < ' ' -> throw JsonHatasi("metinde denetim karakteri")
                    else -> sb.append(c)
                }
            }
        }

        private fun sayi(): Double {
            val bas = i
            if (i < s.length && s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == 'e' || s[i] == 'E' || s[i] == '+' || s[i] == '-')) i++
            val parca = s.substring(bas, i)
            if (parca.isEmpty() || parca == "-") throw JsonHatasi("geçersiz değer: $bas")
            val d = parca.toDoubleOrNull() ?: throw JsonHatasi("geçersiz sayı: $parca")
            if (d.isInfinite()) throw JsonHatasi("sayı çok büyük")
            return d
        }
    }

    /**
     * Bir JSON dizisinin üst düzey öğelerini ham metin olarak ayırır (öğeleri çözmeden).
     * Kitap parçası `[[sayfaNo, bloklar], …]` buna göre sayfalara bölünür; bloklar değiştirilmez.
     */
    fun ustDuzeyOgeler(dizi: String): List<String> {
        var i = 0
        fun bosluk() { while (i < dizi.length && dizi[i].isWhitespace()) i++ }
        bosluk()
        if (i >= dizi.length || dizi[i] != '[') throw JsonHatasi("dizi bekleniyor")
        i++
        val ogeler = ArrayList<String>()
        bosluk()
        if (i < dizi.length && dizi[i] == ']') {
            i++
            bosluk()
            if (i != dizi.length) throw JsonHatasi("fazla veri")
            return ogeler
        }
        while (true) {
            bosluk()
            val bas = i
            var derinlik = 0
            var metinde = false
            while (i < dizi.length) {
                val c = dizi[i]
                if (metinde) {
                    if (c == '\\') i++ else if (c == '"') metinde = false
                } else {
                    when (c) {
                        '"' -> metinde = true
                        '[', '{' -> derinlik++
                        ']', '}' -> { if (derinlik == 0) break; derinlik-- }
                        ',' -> if (derinlik == 0) break
                    }
                }
                i++
            }
            if (i >= dizi.length) throw JsonHatasi("kapanmamış dizi")
            val oge = dizi.substring(bas, i).trimEnd()
            if (oge.isEmpty()) throw JsonHatasi("boş öğe")
            ogeler.add(oge)
            when (dizi[i]) {
                ']' -> {
                    i++
                    bosluk()
                    if (i != dizi.length) throw JsonHatasi("fazla veri")
                    return ogeler
                }
                ',' -> i++
                else -> throw JsonHatasi("beklenmeyen '${dizi[i]}': $i")
            }
        }
    }
}
