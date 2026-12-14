package tr.mehaz.app

/**
 * MİM ve Vird önizlemesinin (K42, Görev T.1) örnek verisi. Hiçbiri kaydedilmez, yedeğe girmez.
 * Uydurma kaynak yoktur: eser, müellif ve sayfa yerinde yalnız köşeli parantezli yer tutucu durur.
 * Görev 6.5a: örnek sohbetler ve örnek Geçmiş kaldırıldı; sohbet gerçektir (mim/MimSohbet).
 */
enum class MimKip(val ad: String, val harf: String, val gorunenAd: String, val menuAdi: String, val aciklama: String, val kayitAdi: String) {
    /** Bul (K59): Me'haz'ın kelime ve anlam araması; model yazmaz, sohbet açmaz, geçmiş tutmaz. */
    BUL("Bul", "B", "Bul", "Bul", "Kitaplarda kelime ve anlam araması", "bul"),
    /**
     * Sor (K59): kütüphaneden kanıtla, alıntılı ve sayfalı cevap (eski Tahkik ve Mütalaa birleşti). Kayıt adı
     * "tahkik" kalır: şema v8 `chat_thread.kip` ve `chat_message.kip` yalnız eski adları kabul eder (geçiş gerekmesin).
     */
    SOR("Sor", "S", "Mim · Sor", "Sor", "Kütüphaneden kaynaklı cevap", "tahkik"),
    SOHBET("Sohbet", "S", "Mim · Sohbet", "Sohbet", "Model bilgisi · kütüphane kaynağı değil", "sohbet"),
    VIRD("Vird", "V", "Mim · Vird", "Vird", "Sesli sohbet, motivasyon, ezber takibi", "vird"),
    ;

    /** Bu sürümde çalışıyor mu. Çalışmayan kip "Önizleme" etiketiyle görünür. */
    val calisiyor: Boolean get() = this != VIRD
    /** Çalışmayan kipin geleceği sürüm. */
    val surum: Surum get() = if (this == VIRD) Surum.V2_5 else Surum.V2_0
    /** Mim'in kipi mi (Bul Me'haz'ındır; K60). */
    val mimin: Boolean get() = this != BUL

    companion object {
        /** Eski kayıt adları (K59, K60): Tahkik ve Mütalaa Sor'a, Ayn Sohbet'e döner. */
        fun kayittan(ad: String): MimKip = when (ad) {
            "tahkik", "mutalaa", "sor" -> SOR
            "ayn" -> SOHBET
            else -> entries.firstOrNull { it.kayitAdi == ad && it != BUL } ?: SOHBET
        }
    }
}

object MimOrnek {
    data class Gorev(val ad: String, val tur: String)

    val bugunkuGorevler = listOf(
        Gorev("Bakara 5. sayfa", "Yeni ders"),
        Gorev("Bakara 1–4. sayfalar", "Yakın tekrar"),
        Gorev("Cüz 30, 1. yarı", "Eski tekrar"),
    )

    data class Ezber(val ad: String, val alt: String, val durum: String)

    val sureler = listOf(
        Ezber("Fâtiha", "7 ayet", "Ezberde"),
        Ezber("Bakara", "Sayfa 1–5", "Yeni"),
        Ezber("Mülk", "Tamamı", "Tekrarda"),
        Ezber("Nebe", "Tamamı", "Ezberde"),
        Ezber("Nâziât", "Tamamı", "Ezberde"),
    )
    val cuzler = listOf(
        Ezber("30. cüz", "20 sayfa", "Ezberde"),
        Ezber("29. cüz", "12 / 20 sayfa", "Tekrarda"),
        Ezber("1. cüz", "5 / 20 sayfa", "Yeni"),
    )

    data class Hatirlatma(val saat: String, val ad: String, val gunler: String, val acik: Boolean)

    val hatirlatmalar = listOf(
        Hatirlatma("07:30", "Sabah yeni ders", "Her gün", true),
        Hatirlatma("20:30", "Akşam tekrarı", "Hafta içi", true),
        Hatirlatma("11:00", "Haftalık değerlendirme", "Pazar", false),
    )

    data class HafizaKaydi(val id: String, val metin: String, val koken: String)

    val hafiza = listOf(
        "Tercihlerin" to listOf(
            HafizaKaydi("a", "Sabahları daha verimli çalışıyorum.", "Sen söyledin · onaylı"),
            HafizaKaydi("b", "Kısa oturumlar (15 dk) bana uyuyor.", "Gözlem · 6 kez işe yaradı"),
        ),
        "Hedeflerin ve sözlerin" to listOf(
            HafizaKaydi("c", "Bu ay Mülk suresini bitirmek.", "Söz · 12 Aralık"),
            HafizaKaydi("d", "Bakara ilk cüzü yaza kadar.", "Hedef · onaylı"),
        ),
        "İşe yarayanlar" to listOf(
            HafizaKaydi("e", "Eski tekrarla başlamak.", "Usul · 5 denemede 4 kez"),
        ),
    )

    data class Model(val ad: String, val aciklama: String, val surum: Surum)

    /** Model Merkezi'nde henüz çalışmayan roller (dil modeli 6.2'de, anlam modeli 6.3'te çalışır hâle geldi). */
    val digerModeller = listOf(
        Model("Türkçe dinleme", "Bas-konuş ile söylediğini yazıya çevirir.", Surum.V2_5),
        Model("Vird'in sesi", "Vird'in cevaplarını okuyan Türkçe ses. Birkaç sesi dinleyip seçersin. Kur'an ayeti bu sesle okunmaz.", Surum.V2_5),
    )
}
