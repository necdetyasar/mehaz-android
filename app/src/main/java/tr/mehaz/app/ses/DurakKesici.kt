package tr.mehaz.app.ses

/**
 * Süren okuyuşu duraklarından böler (3.5.0, K92). Sesin eşiği son 15 saniyenin sessizi ile yükseği arasındadır; oda
 * gürültüsüne göre kendini ayarlar. Uzun süre durulmazsa en sessiz yerinden kesilir. Tek iş parçacığından kullanılır.
 */
class DurakKesici(private val hiz: Int) {
    private val kare = hiz * 30 / 1000
    private var artan = FloatArray(0)
    private val kareler = ArrayList<FloatArray>()
    private val gucler = ArrayList<Float>()
    private val son = ArrayDeque<Float>()
    private var esik = EN_AZ_ESIK
    private var sayac = 0
    private var konusuyor = false
    private var sessiz = 0
    private var sesli = 0

    /** Dönen: bu sesle tamamlanan parçalar. */
    fun ver(ses: FloatArray): List<FloatArray> {
        val t = if (artan.isEmpty()) ses else artan + ses
        val cikan = ArrayList<FloatArray>()
        var i = 0
        while (i + kare <= t.size) { ekle(t.copyOfRange(i, i + kare), cikan); i += kare }
        artan = t.copyOfRange(i, t.size)
        return cikan
    }

    /** Okuyuş bitti: elde kalan parça; yoksa null. */
    fun bitir(): FloatArray? = if (konusuyor && sesli >= EN_AZ_SESLI) birlestir(kareler.size) else null

    private fun ekle(k: FloatArray, cikan: MutableList<FloatArray>) {
        var g = 0.0
        for (x in k) g += x * x
        val guc = Math.sqrt(g / k.size).toFloat()
        son.addLast(guc)
        if (son.size > SON_KARE) son.removeFirst()
        if (++sayac % 10 == 0 && son.size >= 33) {
            val s = son.sorted()
            val az = s[s.size / 10]
            esik = maxOf(EN_AZ_ESIK, az + 0.15f * (s[s.size * 7 / 10] - az))
        }
        kareler += k
        gucler += guc
        if (guc > esik) { konusuyor = true; sessiz = 0; sesli++ } else if (konusuyor) sessiz++
        if (!konusuyor) { if (kareler.size > PAY) at(kareler.size - PAY); return }
        if (sessiz >= DURAK) {
            if (sesli >= EN_AZ_SESLI) cikan += birlestir(kareler.size - sessiz + PAY)
            at(kareler.size - PAY)
            konusuyor = false; sessiz = 0; sesli = 0
        } else if (kareler.size >= EN_COK) {
            var c = EN_COK / 2
            for (j in c until EN_COK) if (gucler[j] < gucler[c]) c = j
            cikan += birlestir(c)
            at(c)
            sesli = gucler.count { it > esik }
        }
    }

    private fun at(n: Int) { kareler.subList(0, n).clear(); gucler.subList(0, n).clear() }

    private fun birlestir(n: Int): FloatArray {
        val o = FloatArray(n * kare)
        for (i in 0 until n) kareler[i].copyInto(o, i * kare)
        return o
    }

    private companion object {
        // Hepsi 30 ms'lik kare sayısıdır.
        const val DURAK = 20
        const val EN_COK = 833
        const val EN_AZ_SESLI = 12
        const val PAY = 5
        const val SON_KARE = 500
        const val EN_AZ_ESIK = 0.003f
    }
}
