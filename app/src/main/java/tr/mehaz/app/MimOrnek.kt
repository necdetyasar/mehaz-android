package tr.mehaz.app

/**
 * MİM ve Nida önizlemesinin (K42, Görev T.1) örnek verisi. Hiçbiri kaydedilmez, yedeğe girmez.
 * Uydurma kaynak yoktur: eser, müellif ve sayfa yerinde yalnız köşeli parantezli yer tutucu durur.
 * Gerçek cevaplar Aşama 6'da (v2.0) kütüphaneden, alıntısı koddan getirilerek gelir.
 */
enum class MimKip(val ad: String, val harf: String, val gorunenAd: String, val menuAdi: String, val aciklama: String) {
    TAHKIK("Tahkik", "T", "MİM · Tahkik", "Kaynaklı soru", "Bütün kütüphane, alıntılı ve sayfalı cevap"),
    MUTALAA("Mütalaa", "M", "MİM · Mütalaa", "Kitap üzerine", "Seçtiğin kitap veya pasaj"),
    SOHBET("Sohbet", "S", "MİM · Sohbet", "Serbest sohbet", "Model bilgisi · kütüphane kaynağı değil"),
    NIDA("Nida", "N", "Nida", "Nida ile konuş", "Sesli sohbet, motivasyon, ezber takibi"),
}

data class MimKaynak(val no: Int, val eser: String, val kunye: String)

data class MimMesaj(
    val id: Long,
    val ben: Boolean,
    val kip: MimKip,
    val metin: String,
    /** Yazılırken görünen aşama ("Kitaplarında aranıyor…"); null ise cevap hazırdır. */
    val asama: String? = null,
    val etiket: String? = null,
    val kaynaklar: List<MimKaynak> = emptyList(),
)

object MimOrnek {
    const val YER_TUTUCU_ALINTI = "[نص الاقتباس من الكتاب]"
    const val KAYNAK_DEGIL = "Kütüphane kaynağı değil"

    val ornekSorular = listOf("Niyetin ameldeki yeri", "Kazâ namazı nasıl kılınır", "Tevekkül ile tedbir")
    val nidaOrnekleri = listOf("Bugün ne çalışayım?", "Biraz moralim bozuk", "Bu hafta nasıl gitti?")

    /** Kaynaklı kiplerde aşamalar; Sohbet ve Nida yalnız "Yazıyor…" gösterir. */
    fun asamalar(kip: MimKip): List<String> = when (kip) {
        MimKip.TAHKIK, MimKip.MUTALAA -> listOf("Kitaplarında aranıyor…", "Alıntılar doğrulanıyor…")
        MimKip.SOHBET, MimKip.NIDA -> listOf("Yazıyor…")
    }

    fun cevap(id: Long, kip: MimKip, soru: String): MimMesaj = when (kip) {
        MimKip.SOHBET -> MimMesaj(
            id, ben = false, kip = kip,
            metin = "Örnek serbest cevap. Model kendi bilgisiyle konuşur; bu cevap kütüphanendeki bir kitaba dayanmaz, " +
                "bu yüzden etiketlidir. Kaynaklı cevap için Tahkik'e geç.",
            etiket = KAYNAK_DEGIL,
        )
        MimKip.NIDA -> MimMesaj(
            id, ben = false, kip = kip,
            metin = "Örnek Nida cevabı. İlmî bir soruysa kaynaklı cevaplaması için MİM'e (Tahkik) sorarım; " +
                "cevabı ve kaynağını sana gösteririm. Bu arada bugün Bakara 5. sayfa sırada, unutmadım.",
        )
        MimKip.MUTALAA -> MimMesaj(
            id, ben = false, kip = kip,
            metin = "Örnek Mütalaa cevabı: seçtiğin kitabın ilgili bölümü açıklanır [1]. Açıklama ile kitaptaki alıntı " +
                "ayrı gösterilir; emin olunmayan yer açıkça yazılır.",
            kaynaklar = listOf(MimKaynak(1, "[Seçtiğin kitap]", "[Müellif] · s. [..]")),
        )
        MimKip.TAHKIK -> MimMesaj(
            id, ben = false, kip = kip,
            metin = "Örnek kaynaklı cevap: “$soru” için kütüphanende bulunan pasajlar karşılaştırılır. " +
                "Birinci görüşün dayanağı [1], diğer görüşün ek şartı [2]. İhtilaf varsa açıkça yazılır [3]. " +
                "Kaynak bulunamazsa uydurulmaz; “yeterli destek bulunamadı” denir.",
            kaynaklar = listOf(
                MimKaynak(1, "[Eser adı]", "[Müellif] · Cilt [..] · s. [..] · Dijital metin"),
                MimKaynak(2, "[Eser adı]", "[Müellif] · Cilt [..] · s. [..]"),
                MimKaynak(3, "[Eser adı]", "[Müellif] · s. [..] · OCR – kontrol edilmedi"),
            ),
        )
    }

    /** Sohbet açılırken gösterilen örnek konuşma (yalnız bellekte). */
    fun baslangic(kip: MimKip): List<MimMesaj> = when (kip) {
        MimKip.NIDA -> listOf(
            MimMesaj(1, ben = false, kip = kip, metin = "Selamün aleyküm. Bugün sırada Bakara 5. sayfa var. İstersen yalnızca iki dakikayla başlayalım."),
            MimMesaj(2, ben = true, kip = kip, metin = "Bugün biraz yorgunum."),
            MimMesaj(3, ben = false, kip = kip, metin = "Anlıyorum. O zaman bugün yalnız yakın tekrarı yapalım, on dakika yeter. Yeni derse yarın dinç başlarsın. Akşam 20:30'da hatırlatayım mı?"),
        )
        MimKip.TAHKIK -> {
            val soru = "Teyemmümün şartları nelerdir? Hanefî ve Şâfiî görüşlerini karşılaştır."
            listOf(MimMesaj(1, ben = true, kip = kip, metin = soru), cevap(2, kip, "Teyemmümün şartları"))
        }
        MimKip.MUTALAA -> listOf(MimMesaj(1, ben = true, kip = kip, metin = "[Kitap adı] 3. bölümü özetler misin?"), cevap(2, kip, ""))
        MimKip.SOHBET -> listOf(MimMesaj(1, ben = true, kip = kip, metin = "Usûl kavramlarını kısaca anlatır mısın?"), cevap(2, kip, ""))
    }

    data class GecmisOgesi(val grup: String, val ad: String, val kip: MimKip, val isaret: String)

    val gecmis = listOf(
        GecmisOgesi("Sabitlenen", "Hafızlık hedeflerim", MimKip.NIDA, "Sabit"),
        GecmisOgesi("Bugün", "Teyemmümün şartları", MimKip.TAHKIK, "3 kaynak"),
        GecmisOgesi("Bugün", "Sabah tekrarı", MimKip.NIDA, ""),
        GecmisOgesi("Dün", "Akşam tekrarı nasıl geçti", MimKip.NIDA, ""),
        GecmisOgesi("Dün", "[Kitap adı] 3. bölüm üzerine", MimKip.MUTALAA, ""),
        GecmisOgesi("Bu hafta", "Niyet ve amel ilişkisi", MimKip.TAHKIK, "5 kaynak"),
        GecmisOgesi("Bu hafta", "Moralim bozuktu", MimKip.NIDA, ""),
        GecmisOgesi("Bu hafta", "Usûl kavramları", MimKip.SOHBET, "kaynak değil"),
    )

    /** "Tümü", "MİM" veya "Nida" süzgeci. */
    fun gecmisSuz(suzgec: String): List<GecmisOgesi> = gecmis.filter {
        when (suzgec) {
            "Nida" -> it.kip == MimKip.NIDA
            "MİM" -> it.kip != MimKip.NIDA
            else -> true
        }
    }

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

    /** Hiçbir model yüklü değildir; MİM ayarları bunları "Yüklü değil" diye gösterir. */
    val modeller = listOf(
        Model("Dil modeli (MİM ve Nida)", "Soruları anlayan ve cevap yazan model. Adaylar telefonunda ölçülerek seçilecek.", Surum.V2_0),
        Model("Anlamla arama modeli", "Aynı kelime geçmese de aynı konudaki pasajları bulur. Nida'nın hafızası da bunu kullanır.", Surum.V2_0),
        Model("Türkçe dinleme", "Bas-konuş ile söylediğini yazıya çevirir.", Surum.V2_5),
        Model("Nida'nın sesi", "Nida'nın cevaplarını okuyan Türkçe ses. Birkaç sesi dinleyip seçersin. Kur'an ayeti bu sesle okunmaz.", Surum.V2_5),
    )
}
