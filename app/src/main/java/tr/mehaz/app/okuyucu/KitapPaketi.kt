package tr.mehaz.app.okuyucu

import java.util.Base64
import java.util.zip.Inflater
import tr.mehaz.app.core.database.MiniJson

/**
 * Kütüphane.html biçimindeki kitap verisi (docs/03_OKUYUCU/KITAP_BICIMI.md).
 * Görev 2.1'de yalnız APK içindeki uydurma örnek veri (`assets/okuyucu-ornek/`) okunur;
 * gerçek kitaplar Görev 2.2'de veritabanına aktarılır.
 *
 * Parça: Base64 → zlib (Java [Inflater], varsayılan başlıklı) → UTF-8 JSON `[[sayfaNo, bloklar], …]`.
 * Sayfa sırası `pi` için parça `pi / ch`, parçadaki yeri `pi % ch`. Bloklar değiştirilmeden verilir.
 */
class KitapPaketi private constructor(
    /** Okuyucuya olduğu gibi giden meta JSON'u (doğrulanmış). */
    val metaJson: String,
    val kitaplar: List<KitapBilgisi>,
    private val parcalar: Map<String, String>,
) {
    data class KitapBilgisi(
        val id: String,
        val baslik: String,
        val muellif: String,
        val arapca: Boolean,
        val parcaBoyu: Int,
        val sayfaSayisi: Int,
        val ilkSayfa: Int,
        val birim: String?,
    )

    private val kitapById = kitaplar.associateBy { it.id }

    // Açılmış parçalar; son kullanılan 8 parça tutulur.
    private val onbellek = object : LinkedHashMap<String, List<String>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?) = size > 8
    }

    fun kitap(id: String): KitapBilgisi? = kitapById[id]

    /** `pi` sıradaki sayfanın ham JSON'u (`[sayfaNo, bloklar]`); geçersiz istekte null. */
    @Synchronized
    fun sayfa(kitapId: String, pi: Int): String? {
        val k = kitapById[kitapId] ?: return null
        if (pi < 0 || pi >= k.sayfaSayisi) return null
        val ci = pi / k.parcaBoyu
        val anahtar = "$kitapId-$ci"
        val sayfalar = onbellek[anahtar] ?: run {
            val ham = parcalar[anahtar] ?: return null
            val acilmis = try {
                MiniJson.ustDuzeyOgeler(ac(ham))
            } catch (e: IllegalArgumentException) {
                return null
            }
            onbellek[anahtar] = acilmis
            acilmis
        }
        return sayfalar.getOrNull(pi - ci * k.parcaBoyu)
    }

    companion object {
        const val ORNEK_VARLIK = "okuyucu-ornek/ornek-kutuphane.html"

        private val META = Regex("""<script type="application/json" id="meta">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
        private val PARCA = Regex("""<script type="text/plain" id="d-([^"]+?)-(\d+)">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
        private val KIMLIK = Regex("[A-Za-z0-9_-]{1,64}")

        /** Kütüphane.html biçimindeki metni okur; biçim bozuksa [IllegalArgumentException]. */
        fun oku(html: String): KitapPaketi {
            val metaHam = META.find(html)?.groupValues?.get(1)?.trim()
                ?: throw IllegalArgumentException("meta yok")
            val meta = MiniJson.oku(metaHam) as? List<*> ?: throw IllegalArgumentException("meta dizi değil")
            val kitaplar = meta.map { kitapBilgisi(it) }
            require(kitaplar.map { it.id }.toSet().size == kitaplar.size) { "aynı kimlikli iki kitap" }
            val parcalar = PARCA.findAll(html).associate { m ->
                "${m.groupValues[1]}-${m.groupValues[2]}" to m.groupValues[3]
            }
            for (k in kitaplar) {
                val gereken = (k.sayfaSayisi + k.parcaBoyu - 1) / k.parcaBoyu
                for (ci in 0 until gereken) {
                    require("${k.id}-$ci" in parcalar) { "eksik parça: ${k.id}-$ci" }
                }
            }
            return KitapPaketi(metaHam, kitaplar, parcalar)
        }

        private fun kitapBilgisi(o: Any?): KitapBilgisi {
            val m = o as? Map<*, *> ?: throw IllegalArgumentException("kitap nesne değil")
            val id = m["id"] as? String ?: throw IllegalArgumentException("id yok")
            require(KIMLIK.matches(id)) { "geçersiz id: $id" }
            val ch = (m["ch"] as? Double)?.toInt() ?: throw IllegalArgumentException("ch yok: $id")
            require(ch in 1..10_000) { "geçersiz ch: $id" }
            val nums = m["nums"] as? List<*> ?: throw IllegalArgumentException("nums yok: $id")
            require(nums.isNotEmpty() && nums.all { it is Double }) { "geçersiz nums: $id" }
            val sayilar = nums.map { (it as Double).toInt() }
            require(sayilar.zipWithNext().all { (a, b) -> a < b }) { "nums artan değil: $id" }
            return KitapBilgisi(
                id = id,
                baslik = m["title"] as? String ?: id,
                muellif = m["author"] as? String ?: "",
                arapca = m["lang"] == "ar",
                parcaBoyu = ch,
                sayfaSayisi = sayilar.size,
                ilkSayfa = sayilar.first(),
                birim = m["unit"] as? String,
            )
        }

        /** Base64 → zlib → UTF-8. */
        internal fun ac(base64: String): String {
            val sikisik = Base64.getMimeDecoder().decode(base64.trim())
            val inflater = Inflater()
            try {
                inflater.setInput(sikisik)
                val cikti = java.io.ByteArrayOutputStream(sikisik.size * 4)
                val tampon = ByteArray(64 * 1024)
                while (!inflater.finished()) {
                    val n = inflater.inflate(tampon)
                    if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                        throw IllegalArgumentException("eksik sıkıştırılmış veri")
                    }
                    cikti.write(tampon, 0, n)
                    require(cikti.size() <= 64 * 1024 * 1024) { "parça çok büyük" }
                }
                return cikti.toString(Charsets.UTF_8.name())
            } catch (e: java.util.zip.DataFormatException) {
                throw IllegalArgumentException("zlib hatası", e)
            } finally {
                inflater.end()
            }
        }
    }
}
