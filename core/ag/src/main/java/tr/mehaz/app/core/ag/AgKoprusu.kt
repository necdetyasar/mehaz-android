package tr.mehaz.app.core.ag

import java.net.URI

/**
 * Me'haz ile yardımcı uygulama arasındaki dil (K99). Me'haz'ın ağ izni yoktur; yardımcı yalnız üç iş yapar:
 * [KITAP] Şamile arşivinden bir dosya indirir, [MODELLER] ve [TERCUME] kullanıcının girdiği yapay zekâ adresine
 * gider. Yardımcı hiçbir şey saklamaz: anahtar her istekte gelir, cevap boruya akar.
 */
object AgKoprusu {
    const val PAKET = "tr.mehaz.yardimci"
    const val MEHAZ = "tr.mehaz.app"
    const val HIZMET = "$PAKET.AgHizmeti"
    const val UYANDIRMA = "$PAKET.UyanmaEkrani"
    const val TANIM = "tr.mehaz.ag.1"

    /** Binder iş kodu: [KITAP]/[MODELLER]/[TERCUME] isteği. */
    const val ISTEK = 1

    const val KITAP = 1
    const val MODELLER = 2
    const val TERCUME = 3

    /** HTTP durumu yerine dönen sonuçlar. */
    const val AG_YOK = -1
    const val ZAMAN_ASIMI = -2
    const val IZINSIZ = -3

    /** İndirilebilen tek yer: Şamile veri kümesi. */
    const val KITAP_KOKU = "https://huggingface.co/datasets/AuthenticIlm/Shamela4_Full_DB/resolve/"

    /** Binder iletisi 1 MB'ı geçemez; bir sayfanın metni bunun çok altındadır. */
    const val EN_BUYUK_GOVDE = 400_000
    const val EN_BUYUK_CEVAP = 4 * 1024 * 1024

    fun izinli(is_: Int, adres: String): Boolean {
        val u = runCatching { URI(adres) }.getOrNull() ?: return false
        if (u.scheme != "https" || u.host.isNullOrEmpty() || u.userInfo != null) return false
        return when (is_) {
            KITAP -> adres.startsWith(KITAP_KOKU) && u.normalize() == u
            MODELLER -> u.path.orEmpty().endsWith("/models")
            TERCUME -> u.path.orEmpty().endsWith("/chat/completions")
            else -> false
        }
    }
}
