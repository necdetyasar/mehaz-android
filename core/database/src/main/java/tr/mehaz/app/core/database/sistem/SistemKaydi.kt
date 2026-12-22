package tr.mehaz.app.core.database.sistem

import tr.mehaz.app.core.database.MiniJson
import java.io.File

/** Kayıttaki bir olay. [sayilar] yalnız sayı taşır; [iz] yalnız çökmede, hata türü ve kodun yeri. */
data class KayitOlayi(
    val zaman: Long,
    val kod: String,
    val sayilar: Map<String, Long> = emptyMap(),
    val iz: String? = null,
) {
    val tanim: HataKodu? get() = HataKodlari.bul(kod)

    /** Sayılar okunur biçimde: "Adım: OCR", "Dosya türü: PDF", "Bellek: 512 MB". Bilinmeyen ad olduğu gibi. */
    fun ayrintilar(): List<Pair<String, String>> = sayilar.map { (k, v) -> HataKodlari.sayiYaz(k, v) }
}

/**
 * Sistem kaydı (VERI.md "Sistem kaydı ve tanılama", Görev 4.3): `kayit.jsonl`, satır başına bir olay.
 *
 * - Yalnız [HataKodlari]'ndaki kodlar, `[a-z_]` adlı sayılar ve kod yeri izi yazılır; serbest metin (kitap adı,
 *   not, arama sorusu, dosya yolu, hata mesajı) yazılamaz. Kurala uymayan olay sessizce atılır.
 * - 14 günden eski olaylar ve 10 MiB'ı aşan kısım (eskiden başlayarak) budanır.
 */
class SistemKaydi(
    private val klasor: File,
    private val saat: () -> Long = System::currentTimeMillis,
    private val enBuyuk: Long = EN_BUYUK,
) {
    private val dosya = File(klasor, "kayit.jsonl")

    @Synchronized
    fun yaz(kod: String, sayilar: Map<String, Long> = emptyMap(), iz: String? = null, zaman: Long? = null) {
        val olay = KayitOlayi(zaman ?: saat(), kod, sayilar, iz)
        if (!gecerli(olay)) return
        klasor.mkdirs()
        dosya.appendText(satir(olay) + "\n", Charsets.UTF_8)
        if (dosya.length() > enBuyuk) buda()
    }

    /** Olaylar, en yeni önce. Bozuk satır atlanır. Okurken eski olaylar da budanır. */
    @Synchronized
    fun oku(): List<KayitOlayi> {
        buda()
        // Aynı anda yazılanlarda dosyadaki sıra korunur (sonra yazılan önce).
        return okuHam().withIndex().sortedWith(compareByDescending<IndexedValue<KayitOlayi>> { it.value.zaman }.thenByDescending { it.index }).map { it.value }
    }

    @Synchronized
    fun temizle() {
        dosya.delete()
    }

    /** Dışa aktarma için düz metin (kişisel metin içermez; zaten kayda girmez). */
    fun metin(zamanYaz: (Long) -> String): String = buildString {
        append("Me'haz sistem kaydı\n")
        for (o in oku()) {
            append(zamanYaz(o.zaman)).append(" · ").append(o.kod)
            o.tanim?.let { append(" · ").append(it.baslik) }
            if (o.sayilar.isNotEmpty()) append(" · ").append(o.ayrintilar().joinToString(", ") { "${it.first}: ${it.second}" })
            append('\n')
            o.iz?.let { append("    ").append(it.replace("\n", "\n    ")).append('\n') }
        }
    }

    private fun okuHam(): List<KayitOlayi> {
        if (!dosya.exists()) return emptyList()
        return dosya.readLines(Charsets.UTF_8).mapNotNull { coz(it) }
    }

    private fun buda() {
        if (!dosya.exists()) return
        val sinir = saat() - SAKLAMA
        var olaylar = okuHam().filter { it.zaman >= sinir }.sortedBy { it.zaman }
        var satirlar = olaylar.map { satir(it) }
        // Boyut aşılırsa eskiden başlayarak at; yarıya indir ki her yazmada budama olmasın.
        var toplam = satirlar.sumOf { it.toByteArray().size + 1L }
        var i = 0
        while (toplam > enBuyuk / 2 && i < satirlar.size) {
            toplam -= satirlar[i].toByteArray().size + 1L
            i++
        }
        satirlar = satirlar.drop(i)
        val gecici = File(klasor, "kayit.jsonl.yeni")
        gecici.writeText(satirlar.joinToString("") { it + "\n" }, Charsets.UTF_8)
        if (!gecici.renameTo(dosya)) {
            dosya.delete()
            gecici.renameTo(dosya)
        }
    }

    private fun satir(o: KayitOlayi): String = MiniJson.yaz(
        linkedMapOf<String, Any?>("z" to o.zaman, "k" to o.kod, "s" to o.sayilar).also { m -> o.iz?.let { m["i"] = it } },
    )

    private fun coz(s: String): KayitOlayi? = runCatching {
        val m = MiniJson.oku(s) as Map<*, *>
        val sayilar = (m["s"] as? Map<*, *>)?.entries?.associate { (k, v) -> k as String to (v as Number).toLong() } ?: emptyMap()
        KayitOlayi((m["z"] as Number).toLong(), m["k"] as String, sayilar, m["i"] as? String)
    }.getOrNull()?.takeIf { gecerli(it) }

    companion object {
        const val EN_BUYUK = 10L * 1024 * 1024
        const val SAKLAMA = 14L * 24 * 60 * 60 * 1000
        private val SAYI_ADI = Regex("[a-z_]{1,30}")
        /** Kod yeri: sınıf ve yöntem adları, dosya adı ve satır; boşluk, iki nokta, parantez. Metin taşıyamaz. */
        private val IZ = Regex("[A-Za-z0-9_.$:()<>\\n -]{1,2000}")

        fun gecerli(o: KayitOlayi): Boolean =
            HataKodlari.bul(o.kod) != null &&
                o.sayilar.size <= 10 && o.sayilar.keys.all { SAYI_ADI.matches(it) } &&
                (o.iz == null || IZ.matches(o.iz))

        /**
         * Çökme izi: yalnız hatanın sınıf adı ve uygulamanın kendi kodundaki (tr.mehaz.) ilk satırlar.
         * Hata mesajı alınmaz (kişisel metin taşıyabilir).
         */
        fun cokmeIzi(t: Throwable, enCok: Int = 8): String {
            val satirlar = ArrayList<String>()
            var e: Throwable? = t
            var derinlik = 0
            while (e != null && derinlik < 3) {
                satirlar += (if (derinlik == 0) "" else "sebep: ") + e.javaClass.name
                e.stackTrace.filter { it.className.startsWith("tr.mehaz.") }.take(enCok).forEach {
                    satirlar += "  ${it.className}.${it.methodName}(${it.fileName ?: "?"}:${it.lineNumber})"
                }
                e = e.cause
                derinlik++
            }
            return satirlar.joinToString("\n").filter { IZ.matches(it.toString()) }.take(2000)
        }
    }
}
