package tr.mehaz.app.model.merkez

/**
 * Canlı bellek planlaması (Görev 6.2b; MODELLER.md "Güvenli bellek planlaması"). Sabit bellek bütçesi yoktur:
 * her yüklemeden hemen önce telefonun o anki boş belleği ölçülür ve profil adayları içinde sığan ilk profil seçilir.
 * Sığan profil yoksa sebep ve rakamlarla birlikte "yükleme yok" döner. Saf işlev; bütün aritmetik 64 bit ve taşma
 * denetimlidir (taşma = sığmaz). mmap sıfır RAM demek değildir: ağırlıkların tamamı sayılır.
 */
object BellekPlanlayici {
    const val MB = 1024L * 1024L

    /** llama.cpp toplu işleme boyu (mehaz_llm.cpp BATCH). */
    const val TOPLU = 512L

    /** Yerel motorun çalışma payı (iş parçacıkları, örnekleyici, şablon, tamponlar). */
    const val CALISMA_PAYI = 256 * MB

    /** Ara bellek alt sınırı (hesaplama grafiği). */
    const val ARA_BELLEK_EN_AZ = 256 * MB

    /** Telefonun kendine ayırdığı en az boş bellek; işletim sistemi eşiği daha büyükse o kullanılır (K43 ile aynı). */
    const val GUVENLIK_PAYI = 768 * MB

    /** Yapı bilgisi okunamayan modelde kaba KV üst sınırı: belirteç başına 128 KB (K43, 6.1). */
    const val KABA_KV_BELIRTEC = 128L * 1024

    enum class Profil(val ad: String, val baglamlar: List<Int>, val isParcacigi: Int) {
        OTOMATIK("Otomatik", listOf(8192, 4096, 2048, 1024, 512), 6),
        HAFIF("Hafif", listOf(1024, 512), 2),
        DENGELI("Dengeli", listOf(2048, 1024, 512), 4),
        GUCLU("Güçlü", listOf(8192, 4096, 2048, 1024, 512), 6),
        ;

        companion object {
            fun adla(ad: String?): Profil = entries.firstOrNull { it.name == ad } ?: OTOMATIK
        }
    }

    /** Modelin bellek hesabına giren yapısı (GGUF başlığından). Bilinmeyen alan null. */
    data class Yapi(
        val agirlikBayti: Long,
        val katman: Int?,
        val kvBas: List<Int>?,
        val basSayisi: Int?,
        val gomme: Int?,
        val anahtarBoyu: Int?,
        val degerBoyu: Int?,
        val anahtarBoyuSwa: Int?,
        val degerBoyuSwa: Int?,
        val swaDeseni: List<Boolean>?,
        val paylasimliKvKatman: Int?,
        val sozlukBoyu: Int?,
        val baglamKapasitesi: Int?,
    ) {
        companion object {
            fun gguf(b: GgufBilgisi, agirlikBayti: Long) = Yapi(
                agirlikBayti, b.katman, b.kvBas, b.basSayisi, b.gomme, b.anahtarBoyu, b.degerBoyu,
                b.anahtarBoyuSwa, b.degerBoyuSwa, b.swaDeseni, b.paylasimliKvKatman, b.sozlukBoyu, b.baglamKapasitesi,
            )
        }
    }

    /** Yüklemeden hemen önce taze okunan cihaz durumu. */
    data class Cihaz(
        val bosBellek: Long,
        val esik: Long,
        val dusukBellek: Boolean,
        val cekirdek: Int,
        /** PowerManager ısı durumu (0 yok … 6 kapanma); bilinmiyorsa null. */
        val isilDurum: Int?,
        /** Bu yükleme için boşaltılacak, şu an bellekteki modelin payı (aynı motor; önce o boşaltılır). */
        val serbestKalacak: Long = 0,
        /** Aynı anda çalışan başka ağır işlerin payı (dizinleme, OCR). */
        val rakipIsler: Long = 0,
        /** Telefonun toplam belleği; 0 = bilinmiyor (o zaman her şey anlık boş belleğe sığmak zorunda). */
        val toplamBellek: Long = 0,
    )

    data class Hesap(val agirlik: Long, val kv: Long, val araBellek: Long, val calisma: Long, val kvKaba: Boolean) {
        val toplam: Long get() = topla(agirlik, kv, araBellek, calisma)
        /** Diskten geri okunamayan kısım (KV, ara bellek, çalışma payı): anlık boş belleğe sığmak zorunda. */
        val kalici: Long get() = topla(kv, araBellek, calisma)
    }

    sealed interface Plan {
        val guvenliBos: Long

        data class Sigar(
            val baglam: Int,
            val isParcacigi: Int,
            val hesap: Hesap,
            override val guvenliBos: Long,
            /** Toplam bellekten modele ayrılabilecek en çok bayt; bilinmiyorsa null. */
            val butce: Long?,
            /** Planı değiştiren durum (ısı, düşük bellek, kapasite); yoksa null. */
            val not: String?,
            /** Bellek hatasında bir kez denenecek daha düşük bağlam; yoksa null. */
            val dusukBaglam: Int?,
        ) : Plan

        data class Sigmaz(val sebep: String, val enAzGereken: Long, override val guvenliBos: Long, val oneri: String) : Plan
    }

    fun guvenliBos(c: Cihaz): Long {
        val pay = maxOf(c.esik, GUVENLIK_PAYI)
        return try {
            Math.subtractExact(Math.subtractExact(Math.addExact(c.bosBellek, c.serbestKalacak), pay), c.rakipIsler)
        } catch (e: ArithmeticException) {
            Long.MIN_VALUE
        }
    }

    /**
     * KV önbelleği (f16): kendi KV'si olan her katmanda bağlam × KV başı × (anahtar + değer boyu) × 2 bayt.
     * llama.cpp varsayılanı (swa_full) kayan pencereli katmanlara da tam bağlam ayırır; bu yüzden pencere küçültülmez.
     * Yapı eksikse kaba üst sınır kullanılır ve [Hesap.kvKaba] true olur.
     */
    fun kv(y: Yapi, baglam: Int): Pair<Long, Boolean> {
        val n = y.katman
        val kvBas = y.kvBas
        val bas = y.basSayisi
        val gomme = y.gomme
        val varsayilanBoy = if (bas != null && bas > 0 && gomme != null) gomme / bas else null
        val k = y.anahtarBoyu ?: varsayilanBoy
        val v = y.degerBoyu ?: varsayilanBoy
        if (n == null || n <= 0 || n > IceAktarmaDenetimi.EN_COK_KATMAN || kvBas.isNullOrEmpty() || k == null || v == null || k <= 0 || v <= 0) {
            return carp(baglam.toLong(), KABA_KV_BELIRTEC) to true
        }
        val kendi = (n - (y.paylasimliKvKatman ?: 0)).coerceIn(1, n)
        var toplam = 0L
        for (il in 0 until kendi) {
            val h = if (kvBas.size == 1) kvBas[0] else kvBas.getOrNull(il) ?: kvBas.max()
            val swa = y.swaDeseni?.getOrNull(il) == true
            val kk = if (swa) y.anahtarBoyuSwa ?: k else k
            val vv = if (swa) y.degerBoyuSwa ?: v else v
            toplam = topla(toplam, carp(carp(baglam.toLong(), h.toLong()), carp(topla(kk.toLong(), vv.toLong()), 2)))
        }
        return toplam to false
    }

    /** Hesaplama grafiği: çıktı katmanı (sözlük × toplu × 4 bayt) ve bağlama göre dikkat ara belleği; alt sınır 256 MB. */
    fun araBellek(y: Yapi, baglam: Int): Long {
        val cikti = carp(carp((y.sozlukBoyu ?: 0).toLong(), TOPLU), 4)
        val dikkat = carp(carp(baglam.toLong(), TOPLU), carp(4, (y.basSayisi ?: 32).toLong()))
        return maxOf(ARA_BELLEK_EN_AZ, topla(cikti, dikkat))
    }

    fun hesap(y: Yapi, baglam: Int): Hesap {
        val (k, kaba) = kv(y, baglam)
        return Hesap(y.agirlikBayti, k, araBellek(y, baglam), CALISMA_PAYI, kaba)
    }

    /** Isınan telefonda Otomatik profil Hafif'e iner (Mim › Performans profili). */
    fun etkinProfil(p: Profil, c: Cihaz): Profil = if (p == Profil.OTOMATIK && (c.isilDurum ?: 0) >= ISIL_ORTA) Profil.HAFIF else p

    private const val ISIL_ORTA = 2

    /** Toplam belleğin modele ayrılabilecek payı (yüzde). Kalanı Android ve diğer uygulamalar içindir. */
    const val BUTCE_YUZDE = 65

    fun butce(c: Cihaz): Long? = if (c.toplamBellek <= 0) null else try {
        Math.subtractExact(c.toplamBellek / 100 * BUTCE_YUZDE, c.rakipIsler)
    } catch (e: ArithmeticException) {
        Long.MIN_VALUE
    }

    /**
     * İki sınır (1.8.1, telefonda ölçümden sonra):
     * 1) Kalıcı kısım (KV + ara bellek + çalışma payı) anlık güvenli boş belleğe sığar. Bu bellek geri alınamaz.
     * 2) Ağırlık + kalıcı kısım, toplam belleğin %[BUTCE_YUZDE]'ini geçmez. Ağırlık dosyadan eşlenir (mmap):
     *    Android gerekince arka plandaki uygulamaları kapatıp ve dosya önbelleğini boşaltıp yer açar; bu yüzden
     *    "şu an boş" bellekle değil, telefonun toplam belleğiyle sınırlanır. Sıfır RAM sayılmaz: tamamı bütçeye girer.
     * Toplam bellek bilinmiyorsa eski katı kural: hepsi anlık boş belleğe sığar.
     * [enCokBaglam]: bu modelde daha önce uygulama kapandıysa o bağlam ve üstü denenmez.
     */
    fun planla(y: Yapi, c: Cihaz, secilen: Profil, enCokBaglam: Int? = null): Plan {
        val p = etkinProfil(secilen, c)
        val guvenli = guvenliBos(c)
        val butce = butce(c)
        val kapasite = y.baglamKapasitesi
        val adaylar = p.baglamlar.filter { (kapasite == null || it <= kapasite) && (enCokBaglam == null || it < enCokBaglam) }
        if (adaylar.isEmpty()) {
            return Plan.Sigmaz(
                sebep = "Bu modelle önceki yüklemede uygulama kapandı ve denenecek daha küçük bağlam kalmadı.",
                enAzGereken = hesap(y, p.baglamlar.last()).toplam,
                guvenliBos = guvenli,
                oneri = "Daha küçük bir model seç ya da modeli silip yeniden ekle.",
            )
        }
        val notlar = buildList {
            if (p != secilen) add("Telefon ısındı: ${p.ad} profil")
            if (c.dusukBellek) add("Telefon bellek sıkıntısında")
            if (enCokBaglam != null) add("Önceki yüklemede uygulama kapandı; bağlam $enCokBaglam'ün altında")
        }
        fun sigar(h: Hesap): Boolean =
            if (butce == null) h.toplam <= guvenli else h.kalici <= guvenli && h.toplam <= butce
        // Düşük bellek bildirimi varken en büyük adayla yüklenmez: bir alttan başlanır.
        val ilk = if (c.dusukBellek && adaylar.size > 1) 1 else 0
        for (i in ilk until adaylar.size) {
            val b = adaylar[i]
            val h = hesap(y, b)
            if (sigar(h)) {
                val n = notlar.toMutableList()
                if (b < p.baglamlar.first() && enCokBaglam == null) n += "Bellek için bağlam $b"
                if (h.toplam > guvenli) n += "Android gerekirse arka plandaki uygulamaları kapatıp yer açar"
                return Plan.Sigar(b, isParcacigi(p, c), h, guvenli, butce, n.joinToString(" · ").ifEmpty { null }, adaylar.getOrNull(i + 1))
            }
        }
        val h = hesap(y, adaylar.last())
        val butceAsildi = butce != null && h.toplam > butce
        return Plan.Sigmaz(
            sebep = if (butceAsildi) {
                "Model bu telefonun belleği için büyük: en küçük bağlamla (${adaylar.last()}) bile telefonun modele ayırabileceği belleği aşıyor."
            } else {
                "Şu an boş bellek yetmiyor (en küçük bağlam ${adaylar.last()} belirteç)."
            },
            enAzGereken = if (butce == null || butceAsildi) h.toplam else h.kalici,
            guvenliBos = if (butceAsildi) butce!! else guvenli,
            oneri = if (butceAsildi) {
                "Daha küçük bir model ya da daha düşük niceleme seç."
            } else {
                "Açık uygulamaları kapatıp yeniden dene."
            },
        )
    }

    fun isParcacigi(p: Profil, c: Cihaz): Int = p.isParcacigi.coerceAtMost(c.cekirdek.coerceAtLeast(1)).coerceAtLeast(1)

    private fun topla(vararg a: Long): Long = try {
        a.fold(0L) { s, x -> Math.addExact(s, x) }
    } catch (e: ArithmeticException) {
        Long.MAX_VALUE
    }

    private fun carp(a: Long, b: Long): Long = try {
        Math.multiplyExact(a, b)
    } catch (e: ArithmeticException) {
        Long.MAX_VALUE
    }
}
