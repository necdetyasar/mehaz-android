package tr.mehaz.app.mim

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Mim'in yaptığı işler (3.8.0, K95). Açık bir istek kodla tanınır, modele gitmez; bu yüzden hemen cevaplanır ve model
 * pasifken de çalışır. Hiçbir iş kendiliğinden yapılmaz: ekrana kart gelir, kullanıcı onaylar.
 */
sealed interface MimIsi {
    enum class Tekrar { YOK, GUNLUK, HAFTALIK }

    /** [an]: ilk çalacağı an; [uyandir]: susturulana dek çalar. */
    data class Hatirlat(val ne: String, val an: Long, val tekrar: Tekrar, val uyandir: Boolean) : MimIsi

    /** Saat söylenmedi; Mim sorar. */
    data class SaatSor(val ne: String, val uyandir: Boolean) : MimIsi

    /** [ad] kütüphanede kodla aranır; null: son okunan kitap. [kesin] değilse ad kütüphanede yoksa söz sohbettir. */
    data class KitapAc(val ad: String?, val sayfa: Int?, val cilt: Int?, val kesin: Boolean) : MimIsi
    data class Ara(val soru: String) : MimIsi
    data class Ders(val ingilizce: Boolean) : MimIsi
    data object EzberAc : MimIsi
}

object MimIsKurali {
    private val TR = Locale.forLanguageTag("tr")

    /** Kelimenin aslı ve sadesi; [dolu]: vakit ya da fiil olarak kullanıldı. */
    private class Kelime(val asil: String) {
        val sade = KonusKurallari.sade(asil).trim { !it.isLetterOrDigit() }
        var dolu = false
    }

    fun coz(metin: String, simdi: Long = System.currentTimeMillis(), bolge: ZoneId = ZoneId.systemDefault()): MimIsi? {
        if (metin.length > EN_UZUN) return null
        val k = metin.trim().split(Regex("\\s+")).map(::Kelime).filter { it.sade.isNotEmpty() }
        if (k.isEmpty()) return null
        val s = k.joinToString(" ") { it.sade }
        return ders(s) ?: ezber(s) ?: hatirlat(k, s, simdi, bolge) ?: ara(k, s) ?: kitap(k, s)
    }

    /** "Saat kaçta?" sorusunun cevabı; vakit yoksa null. */
    fun saatCevabi(metin: String, soru: MimIsi.SaatSor, simdi: Long = System.currentTimeMillis(), bolge: ZoneId = ZoneId.systemDefault()): MimIsi.Hatirlat? {
        if (metin.length > 60) return null
        val k = metin.trim().split(Regex("\\s+")).map(::Kelime).filter { it.sade.isNotEmpty() }
        val (an, t) = vakit(k, soru.uyandir, simdi, bolge, cevap = true) ?: return null
        return MimIsi.Hatirlat(soru.ne, an, t, soru.uyandir)
    }

    // ---------------------------------------------------------------- ders ve ezber

    private const val BASLA = "(calisalim|calisayim|calismak istiyorum|baslayalim|baslat|basla|gecelim|devam( edelim| et)?|yapalim|ac(ar|sana|alim)?|git)"
    private fun ders(s: String): MimIsi? {
        val m = Regex("^(?:haydi |hadi |bugun |simdi |biraz |mim )*(arapca|ingilizce)(?: (?:ders\\w*|ogrenmeye|calismaya))*(?: \\w+)? $BASLA(?: m[iu]\\w*)?$").find(s) ?: return null
        return MimIsi.Ders(m.groupValues[1] == "ingilizce")
    }

    private fun ezber(s: String): MimIsi? = MimIsi.EzberAc.takeIf {
        Regex("^(?:haydi |hadi |bugun |simdi |mim |bana )*(?:bugunku )?ezber(?:im|ime|imi|e|i|ler|lerim|lerime| defteri| defterim| defterini| defterime)? (?:bak(ayim|alim)|goster|ac(ar|sana)?|yapalim|gecelim)(?: m[iu]\\w*)?$").matches(s)
    }

    // ---------------------------------------------------------------- hatırlatma

    private const val RICA = "(?:|ir|irsin|sana|abilir|iver|in|mani|maniz|ir misin)"
    private val HATIRLAT = Regex("\\bhatirlat$RICA\\b(?! ma)|\\bhatirlatma (kur|ekle|yap)|\\balarm(i)? kur")
    private val UYANDIR = Regex("\\buyandir$RICA\\b|\\bbeni (\\S+ ){0,3}kaldir$RICA\\b|\\bkaldir$RICA beni\\b|\\balarm(i)? kur")
    private val DEGIL = Regex("\\b(hatirlatma|uyandirma|kaldirma)$|\\bkurma\\b|\\b(sevmiyorum|istemiyorum)\\b|\\b(verdigim|soz|sozum\\w*|hedefim\\w*|neydi|dedigim\\w*)\\b")
    private val SUS = Regex("^(hatirlat\\w*|uyandir\\w*|kaldir\\w*|alarm\\w*|kur\\w*|ekle\\w*|yap|beni|bana|lutfen|icin|diye|mis[iu]n|miyiz|m[iu]|mim|haydi|hadi|bir|saat\\w*|gibi|tam|istiyorum|da|de|olur)$")

    private fun hatirlat(k: List<Kelime>, s: String, simdi: Long, bolge: ZoneId): MimIsi? {
        val uyandir = UYANDIR.containsMatchIn(s)
        if (!uyandir && !HATIRLAT.containsMatchIn(s) || DEGIL.containsMatchIn(s)) return null
        val v = vakit(k, uyandir, simdi, bolge, cevap = false)
        val ne = k.filter { !it.dolu && !SUS.matches(it.sade) }.joinToString(" ") { it.asil.trim(',', '.', '!', '?', ';', ':') }
            .replace(Regex("(m[ae])y[ıi]$"), "$1").trim().take(100)
            .replaceFirstChar { it.titlecase(TR) }
        return if (v == null) MimIsi.SaatSor(ne, uyandir) else MimIsi.Hatirlat(ne, v.first, v.second, uyandir)
    }

    private val BIRLER = listOf("bir", "iki", "uc", "dort", "bes", "alti", "yedi", "sekiz", "dokuz")
    private val ONLAR = listOf("on", "yirmi", "otuz", "kirk", "elli")
    private val EKLER = Regex("(?:|y?[ae]|[dt][ae]|[dt][ae]n|y?[iu]|s[iu]|s[iu]n[ae]|s[iu]nd[ae])")
    private val GUNLER = listOf("pazartesi", "sali", "carsamba", "persembe", "cuma", "cumartesi", "pazar")

    /** Kelime [ad]ın kendisi ya da ek almış hâli mi: "yedi", "yediye", "yedide". Dönüş: ek; değilse null. */
    private fun ek(w: String, ad: String): String? = if (w.startsWith(ad) && EKLER.matches(w.drop(ad.length))) w.drop(ad.length) else null

    private class Sayi(val deger: Int, val ek: String, val son: Int)

    /** [i]den başlayan sayı (rakam ya da yazı, en çok 59). */
    private fun sayi(k: List<Kelime>, i: Int): Sayi? {
        val w = k.getOrNull(i)?.sade ?: return null
        Regex("^(\\d{1,2})([a-z]*)$").find(w)?.let { m -> return if (EKLER.matches(m.groupValues[2])) Sayi(m.groupValues[1].toInt(), m.groupValues[2], i) else null }
        ONLAR.forEachIndexed { n, ad ->
            if (w == ad) BIRLER.forEachIndexed { b, bad -> k.getOrNull(i + 1)?.sade?.let { ek(it, bad) }?.let { return Sayi((n + 1) * 10 + b + 1, it, i + 1) } }
            ek(w, ad)?.let { return Sayi((n + 1) * 10, it, i) }
        }
        // "yedi": "yed" + "i" değildir; uzun ad önce denenir.
        BIRLER.forEachIndexed { b, ad -> ek(w, ad)?.let { return Sayi(b + 1, it, i) } }
        return null
    }

    private enum class Dilim { SABAH, OGLE, AKSAM, GECE }

    private fun dilim(w: String): Dilim? = when {
        Regex("sabah(a|i|in|leyin)?|sahur(a|da)?|seher(de)?").matches(w) -> Dilim.SABAH
        Regex("ogle(n|ye|yin|nde|den|nleyin)?|ikindi(de|ye)?").matches(w) -> Dilim.OGLE
        Regex("aksam(a|i|in|leyin|ustu)?").matches(w) -> Dilim.AKSAM
        Regex("gece(ye|yi|leyin)?").matches(w) -> Dilim.GECE
        else -> null
    }

    /** İlk çalacağı an ve tekrarı. Kullandığı kelimeleri işaretler. [cevap]: yalnız saat yazılmış olabilir ("7"). */
    private fun vakit(k: List<Kelime>, uyandir: Boolean, simdi: Long, bolge: ZoneId, cevap: Boolean): Pair<Long, MimIsi.Tekrar>? {
        val an = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDateTime()
        fun ms(t: LocalDateTime) = t.atZone(bolge).toInstant().toEpochMilli()
        fun isaretle(r: IntRange) = r.forEach { k[it].dolu = true }

        // "yarım saat sonra", "20 dakika sonra", "bir buçuk saat sonra"
        for (i in k.indices) {
            val yarim = k[i].sade == "yarim"
            val n = if (yarim) null else sayi(k, i)
            if (!yarim && n == null) continue
            var j = (n?.son ?: i) + 1
            val bucuk = k.getOrNull(j)?.sade == "bucuk"
            if (bucuk) j++
            val birim = k.getOrNull(j)?.sade ?: continue
            if (k.getOrNull(j + 1)?.sade?.let { it == "sonra" || it == "sonraya" || it == "icinde" } != true) continue
            val dk = when (birim) {
                "saat" -> if (yarim) 30 else n!!.deger * 60 + if (bucuk) 30 else 0
                "dakika", "dk" -> n?.deger ?: continue
                else -> continue
            }
            if (dk == 0) continue
            isaretle(i..j + 1)
            return ms(an.plusMinutes(dk.toLong())) to MimIsi.Tekrar.YOK
        }

        // Gün ve tekrar
        var gun: LocalDate? = null
        var tekrar = MimIsi.Tekrar.YOK
        for (i in k.indices) {
            val w = k[i].sade
            val her = k.getOrNull(i - 1)?.sade == "her"
            val g = GUNLER.indexOfFirst { w == it || w == it + "ye" || w == it + "ya" || w == it + "leri" || w == it + "lari" || w == it + "si" || (it != "pazar" && w == it + "i") }
            when {
                w == "hergun" || her && (w == "gun" || dilim(w) != null) -> { tekrar = MimIsi.Tekrar.GUNLUK; if (her) isaretle(i - 1..i - 1); if (dilim(w) == null) isaretle(i..i) }
                w == "yarin" || w == "yarina" -> { gun = an.toLocalDate().plusDays(1); isaretle(i..i) }
                w == "bugun" -> { gun = an.toLocalDate(); isaretle(i..i) }
                w == "bu" && k.getOrNull(i + 1)?.sade?.let(::dilim) != null -> { gun = an.toLocalDate(); isaretle(i..i) }
                w == "gun" && k.getOrNull(i - 1)?.sade == "obur" -> { gun = an.toLocalDate().plusDays(2); isaretle(i - 1..i) }
                g >= 0 -> {
                    gun = an.toLocalDate().plusDays(((g - (an.dayOfWeek.value - 1) + 7) % 7).toLong())
                    isaretle(i..i)
                    if (her || w.endsWith("leri") || w.endsWith("lari")) { tekrar = MimIsi.Tekrar.HAFTALIK; if (her) isaretle(i - 1..i - 1) }
                    if (k.getOrNull(i + 1)?.sade?.startsWith("gun") == true) isaretle(i + 1..i + 1)
                }
            }
        }

        // Saat
        var saat = -1
        var dk = 0
        var yer = -1
        for (i in k.indices) {
            if (k[i].dolu) continue
            Regex("^(\\d{1,2})[:.](\\d{2})([a-z]*)$").find(k[i].sade)?.let { m ->
                if (m.groupValues[1].toInt() < 24 && m.groupValues[2].toInt() < 60 && EKLER.matches(m.groupValues[3])) {
                    saat = m.groupValues[1].toInt(); dk = m.groupValues[2].toInt(); yer = i
                    isaretle(i..i)
                }
            }
            if (saat >= 0) break
            val n = sayi(k, i)?.takeIf { it.deger < 24 } ?: continue
            val sonraki = k.getOrNull(n.son + 1)?.sade
            val onceki = k.getOrNull(i - 1)?.sade
            // "3 sayfa", "iki ayet", "ona hatırlat": saat değildir.
            val belirgin = onceki?.startsWith("saat") == true || onceki?.let(::dilim) != null || k.getOrNull(i - 2)?.sade == "ogleden" ||
                sonraki?.startsWith("bucu") == true || sonraki == "gibi" || cevap ||
                n.ek.isEmpty() && sayi(k, n.son + 1)?.let { m -> m.deger in 5..59 && m.ek.isNotEmpty() } == true
            val ekli = n.ek.isNotEmpty() && !n.ek.startsWith("s") && k[i].sade !in setOf("ona", "onu", "onda", "ondan", "biri", "bire", "birde", "birden", "ikisi", "besi", "uçu")
            if (!belirgin && !ekli) continue
            if (sonraki in setOf("sayfa", "ayet", "satir", "dakika", "dk", "gun", "kere", "defa", "sayfayi")) continue
            saat = n.deger; yer = i
            isaretle(i..n.son)
            // "yediye çeyrek kala", "yediyi on geçe", "yedi buçukta", "yedi kırk beşte"
            var j = n.son + 1
            if (sonraki?.startsWith("bucu") == true) { dk = 30; isaretle(j..j) }
            else {
                val c = k.getOrNull(j)?.sade
                val m = if (c == "ceyrek") Sayi(15, "", j) else sayi(k, j)
                val yon = m?.let { k.getOrNull(it.son + 1)?.sade }
                if (m != null && n.ek.isNotEmpty() && (yon == "kala" || yon == "var")) { dk = -m.deger; isaretle(j..m.son + 1) }
                else if (m != null && n.ek.isNotEmpty() && (yon == "gece" || yon == "geciyor")) { dk = m.deger; isaretle(j..m.son + 1) }
                else if (m != null && n.ek.isEmpty() && m.deger in 5..59 && (m.ek.isNotEmpty() || cevap)) { dk = m.deger; isaretle(j..m.son) }
            }
            break
        }
        if (saat < 0) return null

        var d: Dilim? = null
        for (i in k.indices) if (!k[i].dolu) dilim(k[i].sade)?.let {
            // "Sabah namazı", "akşam yemeği" işin adıdır; saate bitişik olan ya da başta duran dilim sayılır.
            val adin = k.getOrNull(i + 1)?.sade?.let { w -> w.startsWith("namaz") || w.startsWith("yemeg") || w.startsWith("ders") || w.startsWith("ezber") || w.startsWith("evrad") || w.startsWith("zikr") } == true
            if (d == null) d = it
            if (!adin) k[i].dolu = true
            if (it == Dilim.OGLE && k[i].sade == "ogleden" && k.getOrNull(i + 1)?.sade == "sonra") k[i + 1].dolu = true
        }
        val yarinki = gun != null && gun != an.toLocalDate() || tekrar != MimIsi.Tekrar.YOK
        val ertesi = saat == 12 && (d == Dilim.AKSAM || d == Dilim.GECE)
        val h = when {
            saat > 12 || saat == 0 || k[yer].asil.startsWith("0") -> saat
            d == Dilim.SABAH -> saat
            d == Dilim.OGLE -> if (saat < 6) saat + 12 else saat
            d == Dilim.AKSAM -> if (saat == 12) 0 else if (saat >= 4) saat + 12 else saat
            d == Dilim.GECE -> if (saat == 12) 0 else if (saat >= 7) saat + 12 else saat
            uyandir -> saat
            saat == 12 -> 12
            yarinki -> if (saat < 7) saat + 12 else saat
            // Söylenmemişse sıradaki ilk saat.
            else -> listOf(saat, saat + 12).firstOrNull { an.toLocalDate().atTime(it, 0).plusMinutes(dk.toLong()).isAfter(an) } ?: saat
        }
        var t = (gun ?: an.toLocalDate()).atTime(LocalTime.of(h % 24, 0)).plusMinutes(dk.toLong())
        if (ertesi && gun != null) t = t.plusDays(1)
        if (!t.isAfter(an)) t = t.plusDays(if (tekrar == MimIsi.Tekrar.HAFTALIK || gun != null && gun != an.toLocalDate()) 7 else 1)
        return ms(t) to tekrar
    }

    /** "Yarın 07.00", "Her gün 21.30", "Her cuma 10.00", "5 Ocak 07.00". */
    fun vakitYazisi(an: Long, tekrar: MimIsi.Tekrar, simdi: Long = System.currentTimeMillis(), bolge: ZoneId = ZoneId.systemDefault()): String {
        val t = Instant.ofEpochMilli(an).atZone(bolge)
        val b = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        val gunAdi = DateTimeFormatter.ofPattern("EEEE", TR).format(t)
        val gun = when {
            tekrar == MimIsi.Tekrar.GUNLUK -> "Her gün"
            tekrar == MimIsi.Tekrar.HAFTALIK -> "Her " + gunAdi.lowercase(TR)
            t.toLocalDate() == b -> "Bugün"
            t.toLocalDate() == b.plusDays(1) -> "Yarın"
            t.toLocalDate() < b.plusDays(7) -> gunAdi
            else -> DateTimeFormatter.ofPattern("d MMMM", TR).format(t)
        }
        return "$gun %02d.%02d".format(TR, t.hour, t.minute)
    }

    /** Tekrarlayan hatırlatmanın [simdi]den sonraki ilk anı; yaz saati değişse de aynı saatte kalır. */
    fun sonraki(an: Long, tekrar: MimIsi.Tekrar, simdi: Long, bolge: ZoneId = ZoneId.systemDefault()): Long? {
        if (an > simdi) return an
        if (tekrar == MimIsi.Tekrar.YOK) return null
        val t = Instant.ofEpochMilli(an).atZone(bolge).toLocalDateTime()
        val adim = if (tekrar == MimIsi.Tekrar.GUNLUK) 1L else 7L
        val b = Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()
        var g = t.toLocalDate().plusDays(java.time.temporal.ChronoUnit.DAYS.between(t.toLocalDate(), b) / adim * adim)
        while (true) {
            val x = g.atTime(t.toLocalTime()).atZone(bolge).toInstant().toEpochMilli()
            if (x > simdi) return x
            g = g.plusDays(adim)
        }
    }

    // ---------------------------------------------------------------- kitap ve arama

    private val BUL = Regex("^(bul|ara|goster|cikar|tara|bak)(ur|ar|ir|sana|abilir|alim|iver|in|ayim)?$")

    private fun ara(k: List<Kelime>, s: String): MimIsi? {
        val fiil = k.indexOfLast { BUL.matches(it.sade) }
        if (fiil < 1 || fiil < k.size - 3) return null
        val kitapta = Regex("\\bkitap(lar|larim|larimda|larda|lardan|larimdan|ta|tan)\\b").containsMatchIn(s)
        val bag = k.indexOfFirst { it.sade == "ilgili" || it.sade == "hakkinda" || it.sade == "dair" || it.sade == "konusunda" || it.sade == "gecen" }
        if (bag < 1 && !kitapta) return null
        val govde = (if (bag > 0) k.take(bag) else k.take(fiil)).filter { !Regex("kitap\\w*|bana|benim|bu|su|lutfen|mim|haydi|hadi|bir|ile|yer(i|ler|leri)?|gecen|icinde").matches(it.sade) }
        val soru = govde.joinToString(" ") { it.asil.trim(',', '.', '!', '?', ';', ':') }
            .let { if (bag > 0 && k[bag].sade == "ilgili") it.replace(Regex("(?i)(?<=\\p{L}{3})['’]?y?l[ae]$"), "") else it }.trim()
        return if (soru.length >= 2) MimIsi.Ara(soru.replaceFirstChar { it.titlecase(TR) }) else null
    }

    private val AC = Regex("^(ac|acar|acsana|acabilir|aciver|acalim|acin|gotur|gidelim|git)$")
    private val OKU = Regex("^(okuyalim|okuyayim|devam)$")
    private val BOS = Regex("^(kitab\\w*|kitap\\w*|sayfa\\w*|cil(t|d)\\w*|bana|benim|lutfen|m[iu]s[iu]n|m[iu]|m[iu]y[iu]z|hemen|simdi|haydi|hadi|mim|ve|de|da|bir|edelim|et|ederim|okumaya|kaldigim\\w*|kaldigimiz\\w*|yer\\w*|son|okudugum|\\d+\\w*)$")

    private fun kitap(k: List<Kelime>, s: String): MimIsi? {
        val ac = k.indexOfLast { AC.matches(it.sade) }
        val oku = k.indexOfLast { OKU.matches(it.sade) }
        val f = maxOf(ac, oku)
        if (f < 1 || f < k.size - 3) return null
        val sayfa = (Regex("(\\d{1,5})\\w*\\.? sayfa").find(s) ?: Regex("\\bsayfa (\\d{1,5})").find(s))?.groupValues?.get(1)?.toInt()
        val cilt = (Regex("(\\d{1,3})\\w*\\.? cil[td]").find(s) ?: Regex("\\bcilt (\\d{1,3})").find(s))?.groupValues?.get(1)?.toInt()
        val ad = k.filterIndexed { i, w -> i != ac && i != oku && !BOS.matches(w.sade) }.joinToString(" ") { it.asil.trim(',', '.', '!', '?', ';', ':') }.trim()
        val kitapSozu = Regex("\\b(kitab|kitap)\\w*").containsMatchIn(s)
        if (ad.isEmpty()) return if (sayfa != null || kitapSozu || "kaldigim" in s) MimIsi.KitapAc(null, sayfa, null, true) else null
        if (ad.count { it == ' ' } > 5) return null
        return MimIsi.KitapAc(ad, sayfa, cilt, kesin = sayfa != null || kitapSozu && ac >= 0)
    }

    private const val EN_UZUN = 200
}
