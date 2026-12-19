package tr.mehaz.app.mim

import tr.mehaz.app.core.database.arama.AramaNormu

/**
 * Türkçe→Arapça arama sözlüğü (1.24.1, K67). Sorudaki Türkçe terimleri bulur, Arapça karşılıklarını verir; Arapça
 * kitaplarda bu kelimelerle aranır. **Kaynak değildir**: kart yine kitaptaki özgün pasajdır (kanıt kapısı aynı), sözlük
 * yalnız aramaya yön verir ve kullandığı terimler "Aranan" satırında görünür. Android'den bağımsız (saf mantık).
 *
 * Dosya: `assets/sozluk/tr_ar.tsv` (kaynağı `docs/arastirma/sozluk/sozluk_birlesik.tsv`; biçim `BICIM.md`):
 * kategori, bab, tr (";" ile), ar (harekesiz, ";" ile), not. Notunda "?" olan satır temkinlidir: yalnız başka satır
 * eşleşmezse kullanılır. "soru" kategorisi (ör. "ne kadar" → مدة) öteki satırlardan sonra gelir.
 */
class Sozluk private constructor(private val satirlar: List<Satir>) {
    private class Satir(val sira: Int, val tr: List<List<String>>, val trYazi: List<String>, val ar: List<String>, val temkinli: Boolean, val soru: Boolean)

    /**
     * Sorudaki bir eşleşme: [turkce] sorudaki terim (sözlükteki yazılış), [arapca] normalize Arapça karşılıklar
     * (sözlük sırasıyla), [bas]/[son] soru kelimelerindeki yeri. [soru]: "soru" kategorisi ("ne kadar", "hükmü
     * nedir"): aranmaz, yalnız sıralamada ipucu olur.
     */
    data class Eslesme(val turkce: String, val arapca: List<String>, val temkinli: Boolean, val bas: Int, val son: Int, val soru: Boolean = false)

    val boyut: Int get() = satirlar.size

    /**
     * Sorudaki terimler: uzun ifade önce (ör. "mesh müddeti" "mesh"ten önce); başka bir eşleşmenin içinde kalan atılır; temkinli satırlar
     * yalnız başka eşleşme yoksa; en çok [enCok]. Kelime eşleşmesi kaba kökle (Tahkik.kok): "farzları" ↔ "farz".
     */
    fun eslestir(soru: String, enCok: Int = EN_COK_ESLESME): List<Eslesme> {
        val q = AramaNormu.normallestir(soru).split(' ').filter { it.isNotEmpty() }
        if (q.isEmpty()) return emptyList()
        val qKok = q.map { Tahkik.kok(it) }
        data class Aday(val s: Satir, val v: Int, val bas: Int, val boy: Int)
        val adaylar = ArrayList<Aday>()
        for (s in satirlar) {
            for ((vi, p) in s.tr.withIndex()) {
                if (p.isEmpty() || p.size > q.size) continue
                for (b in 0..q.size - p.size) {
                    if (p.indices.all { j -> uyar(q[b + j], qKok[b + j], p[j]) }) adaylar += Aday(s, vi, b, p.size)
                }
            }
        }
        val sirali = adaylar.sortedWith(
            compareByDescending<Aday> { it.boy }.thenBy { it.s.temkinli }.thenBy { it.s.soru }.thenBy { it.s.sira },
        )
        val dolu = BooleanArray(q.size)
        val secilen = ArrayList<Aday>()
        val satirGorulen = HashSet<Int>()
        for (a in sirali) {
            // Kısmen örtüşen ifade alınır ("mest üzerine mesh" + "mesh müddeti"); tamamen kapsanan alınmaz.
            if ((a.bas until a.bas + a.boy).all { dolu[it] } || !satirGorulen.add(a.s.sira)) continue
            secilen += a
            for (i in a.bas until a.bas + a.boy) dolu[i] = true
        }
        val kesin = secilen.filterNot { it.s.temkinli }
        return (kesin.ifEmpty { secilen })
            .take(enCok)
            .sortedBy { it.bas }
            .map { Eslesme(it.s.trYazi[it.v], it.s.ar, it.s.temkinli, it.bas, it.bas + it.boy, it.s.soru) }
    }

    private fun uyar(qKelime: String, qKok: String, p: String): Boolean {
        val pk = Tahkik.kok(p)
        return qKok == pk || qKelime == p || (pk.length >= EN_KISA_ON_EK && qKelime.startsWith(pk))
    }

    companion object {
        const val VARLIK = "sozluk/tr_ar.tsv"
        /** Bir sorudan en çok bu kadar sözlük satırı (aramada çok terim isabeti düşürür). */
        const val EN_COK_ESLESME = 4
        /** Kökü bu kadar harften uzunsa soru kelimesinin başıyla eşleşir ("abdest" ↔ "abdestsiz" değil kök eşitliği ister). */
        private const val EN_KISA_ON_EK = 5
        private val PARANTEZ = Regex("\\([^)]*\\)")

        /** TSV metninden sözlük. Bozuk satır (5 sütun değil, Türkçe ya da Arapça boş) atlanır. */
        fun oku(tsv: String): Sozluk {
            val l = ArrayList<Satir>()
            for ((i, satir) in tsv.lineSequence().withIndex()) {
                if (satir.isBlank()) continue
                val c = satir.split('\t')
                if (c.size < 4) continue
                val trYazi = c[2].split(';').map { PARANTEZ.replace(it, " ").trim() }.filter { it.isNotEmpty() }
                val tr = trYazi.map { y -> AramaNormu.normallestir(y).split(' ').filter { it.isNotEmpty() } }
                // Yalnız kısa kelimelerden oluşan yazılış ("su", "ay") her soruda alakasız eşleşir: en az bir kelimesi 3+ harf.
                val gecerli = tr.indices.filter { tr[it].isNotEmpty() && tr[it].any { w -> w.length >= 3 } }
                val ar = c[3].split(';').map { AramaNormu.normallestir(it).trim() }.filter { it.isNotEmpty() }.distinct()
                if (gecerli.isEmpty() || ar.isEmpty()) continue
                val not = c.getOrNull(4).orEmpty()
                l += Satir(i, gecerli.map { tr[it] }, gecerli.map { trYazi[it] }, ar, not.contains('?'), c[0].trim() == "soru")
            }
            return Sozluk(l)
        }
    }
}
