package tr.mehaz.app.domain.hifz

/** Ayet görünümünde ne gösterildiği: bir sure, bir cüz veya bir sayfa (Görev 5.1). */
data class MushafSecimi(val tur: Tur, val no: Int) {

    enum class Tur(val ad: String, val adet: Int) {
        SURE("Sure", MushafBilgisi.SURE_SAYISI),
        CUZ("Cüz", MushafBilgisi.CUZ_SAYISI),
        SAYFA("Sayfa", MushafBilgisi.SAYFA_SAYISI),
    }

    init {
        require(no in 1..tur.adet) { "${tur.ad} $no yok" }
    }

    val aralik: IntRange
        get() = when (tur) {
            Tur.SURE -> MushafBilgisi.sureAraligi(no)
            Tur.CUZ -> MushafBilgisi.cuzAraligi(no)
            Tur.SAYFA -> MushafBilgisi.sayfaAraligi(no)
        }

    /** "2. Bakara", "3. Cüz", "Sayfa 42". */
    val baslik: String
        get() = when (tur) {
            Tur.SURE -> "$no. ${MushafBilgisi.sure(no).turkceAd}"
            Tur.CUZ -> "$no. Cüz"
            Tur.SAYFA -> "Sayfa $no"
        }

    /** Başlığın altındaki kısa bilgi: "286 ayet · Medenî", "2:142 – 2:252". */
    val altBilgi: String
        get() {
            val a = aralik
            val (s1, a1) = MushafBilgisi.konum(a.first)
            val (s2, a2) = MushafBilgisi.konum(a.last)
            return when (tur) {
                Tur.SURE -> MushafBilgisi.sure(no).let { "${it.ayetSayisi} ayet · ${if (it.medeni) "Medenî" else "Mekkî"}" }
                else -> "$s1:$a1 – $s2:$a2"
            }
        }

    val onceki: MushafSecimi? get() = if (no > 1) copy(no = no - 1) else null
    val sonraki: MushafSecimi? get() = if (no < tur.adet) copy(no = no + 1) else null

    /** Tür değişince, şu an gösterilen ilk ayeti içeren bölüme geçilir (Bakara'dan Cüz'e → 1. cüz). */
    fun turDegistir(yeni: Tur): MushafSecimi {
        if (yeni == tur) return this
        val ilk = aralik.first
        return MushafSecimi(
            yeni,
            when (yeni) {
                Tur.SURE -> MushafBilgisi.konum(ilk).first
                Tur.CUZ -> MushafBilgisi.cuzu(ilk)
                Tur.SAYFA -> MushafBilgisi.sayfasi(ilk)
            },
        )
    }

    /** Kaydetmek için "sure:2" biçimi; okunamazsa null. */
    fun yaz(): String = "${tur.name.lowercase()}:$no"

    companion object {
        val BASLANGIC = MushafSecimi(Tur.SURE, 1)

        fun oku(s: String?): MushafSecimi? {
            val p = s?.split(':') ?: return null
            if (p.size != 2) return null
            val tur = Tur.entries.firstOrNull { it.name.lowercase() == p[0] } ?: return null
            val no = p[1].toIntOrNull() ?: return null
            return if (no in 1..tur.adet) MushafSecimi(tur, no) else null
        }
    }
}
