package tr.mehaz.app

import tr.mehaz.app.mim.SabitCevap
import tr.mehaz.app.model.merkez.ModelMerkezi

/**
 * Mim'in iç tanımları (1.15.0 K54; 1.19.0 K60: Ayn kalktı, Vird Mim'in kipi oldu). Her tanım model yuvasını,
 * sistem metnini, sabit cevap kimliğini ve uyarısını taşır. Arayüzde ayrı asistan yoktur; yalnız Mim ve kipleri.
 */
enum class Asistan(
    val ad: String,
    /** Sohbet ekranının boş hâlindeki çağrı ve yazma kutusunun ipucu. */
    val cagri: String,
    val kutuIpucu: String,
    /** + menüsündeki alt kipler; tek kipliyse doğrudan seçilir. */
    val kipler: List<MimKip>,
    val varsayilanKip: MimKip,
    /** Dil modeli yuvası: Mim ve Vird aynı modeli, Ayn kendi modelini kullanır. */
    val modelYuvasi: String,
    /** Sabit cevap kimliği; null ise sabit cevap yok (her soru modele gider). */
    val kimlik: SabitCevap.Kimlik?,
    /** Model cevabının sistem metni. */
    val sistemMetni: String,
    /** Cevabın altındaki uyarı. */
    val uyari: String,
) {
    MIM(
        ad = "Mim",
        cagri = "Mim'e sor",
        kutuIpucu = "Mim'e sor",
        kipler = listOf(MimKip.SOR, MimKip.SOHBET),
        varsayilanKip = MimKip.SOHBET,
        modelYuvasi = ModelMerkezi.ROL,
        kimlik = SabitCevap.MIM,
        sistemMetni = "Sen Mim'sin: Me'haz uygulamasının araştırma yardımcısı. Necdet Yaşar tarafından geliştirildin; telefonda, " +
            "internetsiz çalışıyorsun. Google, OpenAI ya da başka bir şirket tarafından geliştirildiğini asla söyleme; " +
            "kimliğin sorulursa Mim olduğunu söyle. Kullanıcıyla Türkçe, kısa ve açık konuş. Bu Sohbet kipinde " +
            "kütüphaneye bakmıyorsun; yalnız genel bilginle konuşuyorsun. Ayet, hadis, kitap alıntısı, eser adı ya da " +
            "sayfa numarası uydurma; emin olmadığın yerde bunu açıkça söyle. Dinî bir hüküm sorulursa kaynaklı cevap için " +
            "Sor kipini öner. Biçim: önemli kavramları **kalın** yaz, sıralanabilen bilgiyi madde listesiyle ver; " +
            "başlığı az kullan, tablo kullanma.",
        uyari = "Mim bir yapay zekâdır ve hata yapabilir. Alıntıyı kaynağından doğrula.",
    ),
    VIRD(
        ad = "Vird",
        cagri = "Vird ile konuş",
        kutuIpucu = "Vird'e yaz",
        kipler = listOf(MimKip.VIRD),
        varsayilanKip = MimKip.VIRD,
        modelYuvasi = ModelMerkezi.ROL,
        kimlik = null,
        sistemMetni = "",
        uyari = "Vird bir yapay zekâdır ve hata yapabilir.",
    ),
    ;

    /** Ayarlar'da ve uyarılarda model yuvasının yeri. */
    val modelYeri: String get() = "Ayarlar › Mim › Modeller › Dil modeli"

    companion object {
        /** Kipin asistanı. */
        fun kipin(k: MimKip): Asistan = when (k) {
            MimKip.VIRD -> VIRD
            else -> MIM
        }

        /** Kayıtlı sohbetin (kip adı) asistanı. */
        fun kayittan(kipAdi: String): Asistan = kipin(MimKip.kayittan(kipAdi))
    }
}
