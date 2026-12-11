package tr.mehaz.app.domain.hifz

/**
 * Tilavet oynatma sırası (Görev 5.2, HIFZ.md §2): A–B aralığındaki her ayet [Ayar.tekrar] kez, ayetler arasında
 * [Ayar.duraklamaSn] saniye sessizlik. Döngü açıksa liste baştan tekrarlanır (oynatıcının "hepsini tekrarla" kipi);
 * o zaman son ayetten sonra da duraklama konur. Sesi olmayan ayet atlanır ve [Plan.eksik]'te bildirilir.
 * Saf hesap: oynatıcı bu listeyi olduğu gibi sıraya koyar.
 */
object TilavetPlani {
    val TEKRARLAR = listOf(1, 3, 5, 7, 10)
    val DURAKLAMALAR = listOf(0, 1, 2, 3, 5)
    val HIZLAR = listOf(0.75f, 1f, 1.25f, 1.5f)

    data class Ayar(val tekrar: Int = 1, val duraklamaSn: Int = 0, val dongu: Boolean = false, val hiz: Float = 1f) {
        init {
            require(tekrar in TEKRARLAR) { "Tekrar $tekrar" }
            require(duraklamaSn in DURAKLAMALAR) { "Duraklama $duraklamaSn" }
            require(hiz in HIZLAR) { "Hız $hiz" }
        }
    }

    sealed interface Oge {
        val medyaId: String

        /** [sira]. ayetin [no]. okunuşu ([toplam] içinde). */
        data class Ses(val sira: Int, val no: Int, val toplam: Int) : Oge {
            override val medyaId get() = "a:$sira:$no:$toplam"
        }

        data class Sessizlik(val saniye: Int, val sonraki: Int) : Oge {
            override val medyaId get() = "s:$saniye:$sonraki"
        }
    }

    data class Plan(val ogeler: List<Oge>, val eksik: List<Int>) {
        val bos: Boolean get() = ogeler.none { it is Oge.Ses }
    }

    fun kur(aralik: IntRange, sesVar: (Int) -> Boolean, ayar: Ayar): Plan {
        require(aralik.first in 1..MushafBilgisi.AYET_SAYISI && aralik.last in aralik.first..MushafBilgisi.AYET_SAYISI) { "Aralık $aralik" }
        val varOlan = aralik.filter(sesVar)
        val eksik = aralik.filterNot(sesVar)
        val ogeler = ArrayList<Oge>()
        varOlan.forEachIndexed { i, sira ->
            repeat(ayar.tekrar) { k -> ogeler += Oge.Ses(sira, k + 1, ayar.tekrar) }
            val son = i == varOlan.lastIndex
            if (ayar.duraklamaSn > 0 && (!son || ayar.dongu)) {
                ogeler += Oge.Sessizlik(ayar.duraklamaSn, if (son) varOlan.first() else varOlan[i + 1])
            }
        }
        return Plan(ogeler, eksik)
    }

    /** Medya kimliğinden öge; tanınmazsa null. */
    fun oge(medyaId: String?): Oge? {
        val p = medyaId?.split(':') ?: return null
        return when {
            p.size == 4 && p[0] == "a" -> {
                val (s, n, t) = Triple(p[1].toIntOrNull(), p[2].toIntOrNull(), p[3].toIntOrNull())
                if (s == null || n == null || t == null) null else Oge.Ses(s, n, t)
            }
            p.size == 3 && p[0] == "s" -> {
                val (sn, sr) = p[1].toIntOrNull() to p[2].toIntOrNull()
                if (sn == null || sr == null) null else Oge.Sessizlik(sn, sr)
            }
            else -> null
        }
    }

    /**
     * [saniye] saniyelik sessiz WAV (8 kHz, mono, 16 bit PCM). Ayetler arası duraklama oynatma listesinde gerçek
     * bir parça olsun diye: ekran kapalıyken de zamanlayıcıya gerek kalmadan sürer.
     */
    fun sessizWav(saniye: Int): ByteArray {
        require(saniye in 1..60)
        val hz = 8000
        val veri = hz * 2 * saniye
        val b = java.nio.ByteBuffer.allocate(44 + veri).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + veri).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(hz).putInt(hz * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(veri)
        return b.array()
    }
}
