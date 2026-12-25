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
        // 3.0.3 (K80): telefonun Android kaydından (getHistoricalProcessExitReasons) ve OCR'dan
        HataKodu("UYGULAMA_DONDU", KayitTuru.HATA, "Uygulama dondu", "Uygulama bir süre cevap vermediği için Android kapattı."),
        HataKodu("YEREL_KOD_COKMESI", KayitTuru.HATA, "Okuma motoru çöktü", "Uygulamanın yerel kodunda (PDF, OCR ya da Nuqta motoru) hata oldu ve uygulama kapandı."),
        HataKodu("BELLEK_BITTI", KayitTuru.HATA, "Bellek yetmediği için kapandı", "Telefonun belleği azaldı; Android uygulamayı kapattı. Yarıda kalan kitap ekleme Sürdür ile devam eder."),
        HataKodu("OCR_HATASI", KayitTuru.HATA, "OCR hatası", "Sayfa okuma motoru açılamadı ya da bir sayfada hata verdi."),
        HataKodu("OZGUN_SAKLANAMADI", KayitTuru.HATA, "Orijinal dosya saklanamadı", "Kitap eklendi ama orijinal dosyası uygulamada saklanamadı (yer az olabilir). Yer açıp aynı dosyayı yeniden seçince bağlanır.", listOf(GuvenliIslem.TEMIZLIK)),
        HataKodu("MIM_CEVAPSIZ", KayitTuru.HATA, "Mim cevap yazamadı", "Dil modeli uzun süre ilerlemedi ya da hata verdi."),
        HataKodu("SES_HATASI", KayitTuru.HATA, "Dinleme ya da ses çalışmadı", "Mikrofon ya da ses modeli açılamadı. Modeli Ayarlar'dan pasif yapıp yeniden aktif etmek çoğu kez yeter."),
        // İşlemler
        HataKodu("OZGUN_SILINDI", KayitTuru.ISLEM, "Orijinal dosya silindi", "Seçilen orijinal dosyalar silindi; kitapların metni ve notlar kaldı."),
        HataKodu("KITAP_EKLENDI", KayitTuru.ISLEM, "Kitap eklendi", "Kitap ya da kütüphane dosyası eklendi."),
        HataKodu("KITAP_SILINDI", KayitTuru.ISLEM, "Kitap silindi", "Bir kitap kütüphaneden silindi."),
        HataKodu("YEDEK_ALINDI", KayitTuru.ISLEM, "Yedek alındı", "Yedek dosyası yazıldı ve denetlendi."),
        HataKodu("GERI_YUKLENDI", KayitTuru.ISLEM, "Yedek geri yüklendi", "Öncesinde şimdiki verinin kopyası alındı."),
        HataKodu("MIM_CEVAP", KayitTuru.ISLEM, "Mim cevap yazdı", "Yalnız süreler yazılır; konuşma yazılmaz."),
        HataKodu("MIM_HATIRLAMA", KayitTuru.ISLEM, "Mim eski sözlere baktı", "Yalnız süre ve bulunan sayısı yazılır; sözler yazılmaz."),
        HataKodu("SES_DINLENDI", KayitTuru.ISLEM, "Konuşma yazıya çevrildi", "Yalnız süreler yazılır; ses saklanmaz, söz yazılmaz."),
        HataKodu("SES_OKUNDU", KayitTuru.ISLEM, "Yazı sesli okundu", "Yalnız süreler yazılır; metin yazılmaz."),
        HataKodu("DERS_YAPILDI", KayitTuru.ISLEM, "Ders yapıldı", "Yalnız ders numarası ve sayılar yazılır; cevaplar yazılmaz."),
        HataKodu("PIL_KULLANIMI", KayitTuru.ISLEM, "Pil kullanımı", "Süren işin başı ile sonu arasında pilden giden; ekran ve telefonun diğer işleri de içindedir. Şarjdayken ölçülmez."),
        HataKodu("TEMIZLIK_YAPILDI", KayitTuru.ISLEM, "Temizlik yapıldı", "Seçilen geçici dosyalar silindi."),
        HataKodu("VT_DENETLENDI", KayitTuru.ISLEM, "Veritabanı denetlendi", "Veritabanı ve arama dizini denetimi geçti."),
        HataKodu("DIZIN_YENIDEN_KURULDU", KayitTuru.ISLEM, "Arama dizini yeniden kuruldu", "Dizin silindi ve baştan hazırlanmaya başladı."),
    )

    /** Kitap ekleme adımları (kayıtta sayı olarak durur). */
    val ADIMLAR = listOf("dosya", "tur", "metin", "ocr", "arapca", "duzen", "kunye", "yaz", "dizin", "ozgun")
    private val ADIM_ADLARI = listOf("Dosya kopyalama", "Dosya türü", "Sayfaları okuma", "OCR", "Yazı tipi denetimi", "Paragraf düzeni", "Kaynak bilgileri", "Kütüphaneye yazma", "Arama dizini", "Orijinal dosya")
    val TURLER = listOf("MEHAZ", "PDF", "TXT", "MD", "EPUB", "DOCX", "OPENITI", "GORSEL", "SAMILE")
    private val TUR_ADLARI = listOf("Me'haz kütüphanesi", "PDF", "TXT", "Markdown", "EPUB", "Word", "OpenITI", "Fotoğraf", "Şamile")

    /** Adımın ya da türün kayıttaki numarası (1'den); bilinmiyorsa 0. */
    fun adimNo(anahtar: String?): Long = (ADIMLAR.indexOf(anahtar) + 1).toLong()
    fun turNo(ad: String?): Long = (TURLER.indexOf(ad) + 1).toLong()

    internal fun sayiYaz(ad: String, deger: Long): Pair<String, String> = when (ad) {
        "adim" -> "Adım" to (ADIM_ADLARI.getOrNull(deger.toInt() - 1) ?: "belirlenemedi")
        "tur" -> "Dosya türü" to (TUR_ADLARI.getOrNull(deger.toInt() - 1) ?: "belirlenemedi")
        "bellek_mb" -> "Kullanılan bellek" to "$deger MB"
        "bos_mb" -> "Boş yer" to "$deger MB"
        "kb" -> "Boyut" to if (deger >= 1024) "${deger / 1024} MB" else "$deger KB"
        "onde" -> "Uygulama açık mıydı" to if (deger == 1L) "evet" else "hayır"
        "surum" -> "Uygulama sürümü" to "$deger"
        "sinyal" -> "Hata numarası" to "$deger"
        "motor" -> "Motor" to (listOf("Tesseract / Waraqa", "Nuqta").getOrNull(deger.toInt() - 1) ?: "$deger")
        "bellek_yetersiz" -> "Bellek yetmedi" to if (deger == 1L) "evet" else "hayır"
        "acilis_sn" -> "Modelin açılması" to "$deger sn"
        "ilk_sn" -> "İlk kelimeye kadar" to "$deger sn"
        "sure_sn" -> "Toplam" to "$deger sn"
        "parca" -> "Yazılan parça" to "$deger"
        "mah" -> "Pilden giden" to "yaklaşık $deger mAh"
        "is" -> "İş" to (listOf("Kitap taraması", "Kitap ekleme").getOrNull(deger.toInt() - 1) ?: "belirlenemedi")
        "bos_ram_mb" -> "Boş bellek" to "$deger MB"
        "sayfa" -> "Sayfa sayısı" to "$deger"
        "kitap" -> "Kitap sayısı" to "$deger"
        "dosya" -> "Dosya sayısı" to "$deger"
        "tam" -> "Yedek türü" to if (deger == 1L) "Tam" else "Kişisel"
        "kisisel" -> "Notlar da silindi" to if (deger == 1L) "evet" else "hayır"
        else -> ad to "$deger"
    }

    /** Uygulamanın kapanmasıyla biten hatalar (Sistem bakımı'ndaki 7 günlük sayım). */
    val KAPANMALAR = setOf("YEREL_COKME", "UYGULAMA_DONDU", "YEREL_KOD_COKMESI")

    private val harita = hepsi.associateBy { it.kod }

    fun bul(kod: String): HataKodu? = harita[kod]
}
