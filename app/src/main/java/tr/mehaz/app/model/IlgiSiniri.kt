package tr.mehaz.app.model

import android.content.Context
import android.util.Log
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.anlam.AnlamDizini
import tr.mehaz.app.core.database.anlam.Ilgililik
import tr.mehaz.app.core.database.anlam.Ilgililik.Bicim
import tr.mehaz.app.core.database.anlam.Ilgililik.Sinir
import tr.mehaz.app.core.database.anlam.Vektor
import java.io.File

/**
 * Sor'un ilgisizlik sınırı (3.2.0, K82): her Anlam modeli için, o modelin kullanıcının kitaplarındaki dizininden bir
 * kez ölçülür ve saklanır; taranan sayfa belirgin artınca yenilenir. Türetilmiş veridir, silinse yeniden ölçülür.
 */
class IlgiSiniri private constructor(private val sinirlar: Map<String, Sinir>) {
    fun al(bicim: Bicim, dil: String): Sinir? = sinirlar["${bicim.name}|$dil"]

    companion object {
        private val hafiza = HashMap<String, Pair<Int, IlgiSiniri>>()

        /** Ölçüm sürerken hazır sınırı okuyan beklemez. */
        private val olcum = Any()

        private fun klasor(c: Context) = File(c.filesDir, "model/sinir").apply { mkdirs() }

        /** Hazır sınır; yoksa ya da [taze] istenip dizin %20'den çok büyüdüyse şimdi ölçülür. Ölçülemezse null (eleme yapılmaz). */
        fun al(c: Context, model: ModelKaydi, dizin: AnlamDizini, taze: Boolean = false): IlgiSiniri? {
            hazir(c, model, dizin, taze)?.let { return it }
            return synchronized(olcum) {
                hazir(c, model, dizin, taze) ?: try {
                    val sayfa = dizin.durum(model.id).hazirSayfa
                    olc(c, model, dizin)?.also { s ->
                        synchronized(hafiza) { hafiza[model.id] = sayfa to s; yaz(c, model, sayfa, s) }
                    }
                } catch (t: tr.mehaz.app.motor.ModelHatasi) {
                    Log.w("IlgiSiniri", "Ölçülemedi", t)
                    hazir(c, model, dizin, false)
                }
            }
        }

        private fun hazir(c: Context, model: ModelKaydi, dizin: AnlamDizini, taze: Boolean): IlgiSiniri? {
            val eski = synchronized(hafiza) { hafiza[model.id] ?: oku(c, model)?.also { hafiza[model.id] = it } } ?: return null
            if (!taze) return eski.second
            val sayfa = dizin.durum(model.id).hazirSayfa
            return eski.second.takeIf { sayfa in eski.first * 8 / 10..eski.first * 12 / 10 }
        }

        /** Kaldırılan modellerin kaydı durmasın; [sifirla] tarifi değişen model. */
        fun temizle(c: Context, kurulu: Collection<String>) = synchronized(hafiza) {
            klasor(c).listFiles().orEmpty().filter { it.name.removeSuffix(".json") !in kurulu }.forEach { it.delete() }
            hafiza.keys.retainAll(kurulu.toSet())
        }

        fun sifirla(c: Context, id: String) = synchronized(hafiza) {
            hafiza.remove(id)
            File(klasor(c), "$id.json").delete()
            Unit
        }

        private fun sondalar(c: Context): List<Pair<String, String>> {
            val m = MiniJson.oku(c.assets.open("model/sondalar.json").use { it.readBytes().toString(Charsets.UTF_8) }) as Map<*, *>
            return (m["sondalar"] as List<*>).map { val l = it as List<*>; l[0] as String to l[1] as String }
        }

        private fun olc(c: Context, model: ModelKaydi, dizin: AnlamDizini): IlgiSiniri? {
            val s = sondalar(c)
            val tr = s.map { Motorlar.soruVektoru(c, model, it.first) }
            val ar = s.map { Motorlar.soruVektoru(c, model, it.second) }
            val v = mapOf(Bicim.TR to tr, Bicim.AR to ar, Bicim.IKISI to tr.zip(ar) { a, b -> Vektor.topla(listOf(a, b)) })
            val r = LinkedHashMap<String, Sinir>()
            for (b in Bicim.entries) for (dil in listOf("tr", "ar")) {
                val kisa = s.map { Ilgililik.kisaMi(if (b == Bicim.AR) it.second else it.first) }
                dizin.enYakinlar(model.id, v.getValue(b), dil)?.let { u -> Ilgililik.sinir(u, kisa) }?.let { r["${b.name}|$dil"] = it }
            }
            return if (r.isEmpty()) null else IlgiSiniri(r)
        }

        private const val SURUM = 1.0

        private fun yaz(c: Context, model: ModelKaydi, sayfa: Int, s: IlgiSiniri) {
            val m = linkedMapOf<String, Any?>("surum" to 1, "sayfa" to sayfa)
            m["sinirlar"] = s.sinirlar.mapValues { listOf(it.value.sikiKisa, it.value.sikiUzun, it.value.gevsek) }
            runCatching { File(klasor(c), "${model.id}.json").writeText(MiniJson.yaz(m)) }.onFailure { Log.w("IlgiSiniri", "Yazılamadı", it) }
        }

        private fun oku(c: Context, model: ModelKaydi): Pair<Int, IlgiSiniri>? = runCatching {
            val f = File(klasor(c), "${model.id}.json")
            if (!f.exists()) return null
            val m = MiniJson.oku(f.readText()) as Map<*, *>
            if (m["surum"] != SURUM) return null
            (m["sayfa"] as Double).toInt() to IlgiSiniri(
                (m["sinirlar"] as Map<*, *>).entries.associate { (k, v) -> val l = (v as List<*>).map { it as Double }; k as String to Sinir(l[0], l[1], l[2]) },
            )
        }.getOrNull()
    }
}

/** Sonuçlardan ilgisizlerin ayrılması; Sor ve karşılaştırma ortak kullanır. */
internal object IlgiSuzgeci {
    data class Sonuc(val kalan: List<AnlamDizini.Yer>, val elenen: Int)

    /** [arapca]: sorunun aramada kullanılan Arapçası. [sinir] null ise eleme yapılmaz. */
    fun suz(yerler: List<AnlamDizini.Yer>, soru: String, arapca: String?, sinir: Sinir?): Sonuc {
        if (sinir == null) return Sonuc(yerler, 0)
        val k = (Ilgililik.kelimeler(soru) + arapca?.let { Ilgililik.kelimeler(it) }.orEmpty()).distinct()
        val kisa = Ilgililik.kisaMi(soru)
        val l = yerler.filter { y -> Ilgililik.uygun(y.uzaklik, Ilgililik.geciyor(k, y.metin + " " + y.bulgu.bolum.orEmpty()), kisa, sinir) }
        return Sonuc(l, yerler.size - l.size)
    }
}
