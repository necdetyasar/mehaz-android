package tr.mehaz.app.core.database.sistem

/**
 * Sistem kaydının kod defteri (VERI.md "Sistem kaydı ve tanılama", Görev 4.3). Kayda yalnız buradaki kodlar
 * yazılır; her kodun sade Türkçe açıklaması ve önerilebilecek güvenli işlemleri vardır. Model, OCR, alarm
 * kodları ilgili sürümde eklenir (v1.0'da üretilmezler).
 */
enum class GuvenliIslem(val ad: String) {
    DIZINI_YENIDEN_KUR("Arama dizinini yeniden kur"),
    TEMIZLIK("Temizliğe git"),
    VERITABANINI_DENETLE("Veritabanını denetle"),
    YEDEK_AL("Yedek al"),
}

enum class KayitTuru { HATA, ISLEM }

data class HataKodu(
    val kod: String,
    val tur: KayitTuru,
    val baslik: String,
    val aciklama: String,
    val islemler: List<GuvenliIslem> = emptyList(),
)

object HataKodlari {
    val hepsi: List<HataKodu> = listOf(
        // Hatalar
        HataKodu(
            "DEPOLAMA_AZ", KayitTuru.HATA, "Telefonda yer az",
            "Boş yer azaldı. Arama dizini, yedek ve not kaydı için yer gerekir; yer kalmazsa yeni not yazılamayabilir.",
            listOf(GuvenliIslem.TEMIZLIK),
        ),
        HataKodu(
            "DIZIN_BOZUK", KayitTuru.HATA, "Arama dizini bozuk",
            "Arama dizininin denetimi geçmedi. Dizin kitaplardan yeniden üretilebilir; kitaplara ve notlara dokunulmaz.",
            listOf(GuvenliIslem.DIZINI_YENIDEN_KUR),
        ),
        HataKodu(
            "DIZIN_TAMAMLANAMADI", KayitTuru.HATA, "Arama dizini tamamlanamadı",
            "Dizin hazırlanırken hata oldu; uygulama yeniden açılınca kaldığı yerden sürer.",
            listOf(GuvenliIslem.DIZINI_YENIDEN_KUR),
        ),
        HataKodu(
            "VT_BUTUNLUK_HATASI", KayitTuru.HATA, "Veritabanı denetimi geçmedi",
            "Kütüphane dosyasında bozukluk bulundu. Hemen yedek alın; onarım için tablo silinmez, veri olduğu gibi korunur.",
            listOf(GuvenliIslem.YEDEK_AL, GuvenliIslem.VERITABANINI_DENETLE),
        ),
        HataKodu(
            "YEREL_COKME", KayitTuru.HATA, "Uygulama beklenmedik şekilde kapandı",
            "Uygulama bir hatayla kapandı. Kayıtta yalnız hatanın türü ve kodun yeri var; kişisel metin yok.",
        ),
        HataKodu("ICE_AKTARMA_HATASI", KayitTuru.HATA, "Kitap eklenemedi", "Kitap ekleme bir hatayla bitti; eklenen kitaplar kaldı, yarım kalan geri alındı."),
        HataKodu("YEDEK_HATASI", KayitTuru.HATA, "Yedek alınamadı", "Yedek dosyası oluşturulamadı veya doğrulanamadı; yarım dosya bırakılmadı."),
        HataKodu("GERI_YUKLEME_HATASI", KayitTuru.HATA, "Yedek geri yüklenemedi", "Geri yükleme yapılamadı; hiçbir veri değişmedi."),
        HataKodu("KITAP_SILME_HATASI", KayitTuru.HATA, "Kitap silinemedi", "Silme yapılamadı; hiçbir şey değişmedi."),
        // İşlemler
        HataKodu("KITAP_EKLENDI", KayitTuru.ISLEM, "Kitap eklendi", "Kütüphane.html içe aktarıldı."),
        HataKodu("KITAP_SILINDI", KayitTuru.ISLEM, "Kitap silindi", "Bir kitap kütüphaneden silindi."),
        HataKodu("YEDEK_ALINDI", KayitTuru.ISLEM, "Yedek alındı", "Yedek dosyası yazıldı ve denetlendi."),
        HataKodu("GERI_YUKLENDI", KayitTuru.ISLEM, "Yedek geri yüklendi", "Öncesinde şimdiki verinin kopyası alındı."),
        HataKodu("TEMIZLIK_YAPILDI", KayitTuru.ISLEM, "Temizlik yapıldı", "Seçilen geçici dosyalar silindi."),
        HataKodu("VT_DENETLENDI", KayitTuru.ISLEM, "Veritabanı denetlendi", "Veritabanı ve arama dizini denetimi geçti."),
        HataKodu("DIZIN_YENIDEN_KURULDU", KayitTuru.ISLEM, "Arama dizini yeniden kuruldu", "Dizin silindi ve baştan hazırlanmaya başladı."),
    )

    private val harita = hepsi.associateBy { it.kod }

    fun bul(kod: String): HataKodu? = harita[kod]
}
