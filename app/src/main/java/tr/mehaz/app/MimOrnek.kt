package tr.mehaz.app

/**
 * MİM ve Vird önizlemesinin (K42, Görev T.1) örnek verisi. Hiçbiri kaydedilmez, yedeğe girmez.
 * Uydurma kaynak yoktur: eser, müellif ve sayfa yerinde yalnız köşeli parantezli yer tutucu durur.
 * Görev 6.5a: örnek sohbetler ve örnek Geçmiş kaldırıldı; sohbet gerçektir (mim/MimSohbet).
 */
enum class MimKip(val ad: String, val harf: String, val gorunenAd: String, val menuAdi: String, val aciklama: String, val kayitAdi: String) {
    TAHKIK("Tahkik", "T", "Mim · Tahkik", "Tahkik", "Bütün kütüphane, alıntılı ve sayfalı cevap", "tahkik"),
    MUTALAA("Mütalaa", "M", "Mim · Mütalaa", "Mütalaa", "Seçtiğin kitap veya pasaj", "mutalaa"),
    SOHBET("Sohbet", "S", "Mim · Sohbet", "Sohbet", "Model bilgisi · kütüphane kaynağı değil", "sohbet"),
    VIRD("Vird", "V", "Vird", "Vird", "Sesli sohbet, motivasyon, ezber takibi", "vird"),
    /** Ayn (1.15.0, K54): genel bilgi asistanı; kendi modeliyle çalışır, kütüphaneye bakmaz. */
    AYN("Ayn", "A", "Ayn", "Ayn", "Genel bilgi · kütüphane kaynağı değil", "ayn"),
    ;

    /** Bu sürümde çalışıyor mu (Mim Sohbet 6.5a, Ayn 1.15.0, Tahkik ve Mütalaa 6.5c). Çalışmayan kip "Önizleme" etiketiyle görünür. */
    val calisiyor: Boolean get() = this != VIRD
    /** Çalışmayan kipin geleceği sürüm. */
    val surum: Surum get() = if (this == VIRD) Surum.V2_5 else Surum.V2_0

    companion object {
        fun kayittan(ad: String): MimKip = entries.firstOrNull { it.kayitAdi == ad } ?: SOHBET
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
