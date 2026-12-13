package tr.mehaz.app.llm

/**
 * llama.cpp'ye ince JNI köprüsü (mehaz_llm.cpp). Doğrudan kullanılmaz: [DilModeli] tek iş parçacığından çağırır.
 * Dönüş kodları C++ dosyasındaki açıklamalarla aynıdır.
 */
internal object YerelMotor {
    external fun baslat(yerelKutuphaneKlasoru: String)
    external fun sistemBilgisi(): String
    external fun yukle(yol: String, baglam: Int, isParcacigi: Int): Int
    external fun modelOzeti(): ByteArray
    external fun hazirla(sistem: ByteArray, kullanici: ByteArray, enCok: Int): Int
    /**
     * Çok turlu: roller 0 kullanıcı · 1 model; son mesaj kullanıcının. [onek]: cevabın verilen başı (Devam et) ya da null.
     * [tohum] >= 0: örnekleyici bu tohumla yeniden kurulur. Bellekteki önceki işlemle ortak baş yeniden işlenmez.
     */
    external fun hazirlaSohbet(sistem: ByteArray, roller: IntArray, metinler: Array<ByteArray>, enCok: Int, onek: ByteArray?, tohum: Int): Int
    external fun yenidenKullanilan(): Int
    external fun atilanMesaj(): Int
    external fun sonraki(): ByteArray?
    external fun bitisNedeni(): Int
    external fun iptaliSifirla()
    external fun iptal()
    external fun bosalt()
    external fun kapat()

    // Anlam (gömme) modeli: tutamaçla, sohbet modelinden ayrı (1.13.0). Kodlar mehaz_llm.cpp'deki açıklamalarla aynı.
    /** 0: hata (kodu [hata] içinde). Tutamaç negatif olabilir (arm64 işaretçi etiketi). */
    external fun gommeAc(yol: String, isParcacigi: Int, hata: IntArray): Long
    external fun gommeBoyutu(tutamac: Long): Int
    external fun gommeSay(tutamac: Long, metin: ByteArray): Int
    external fun gommeHesapla(tutamac: Long, metinler: Array<ByteArray>, enCok: Int): FloatArray?
    external fun gommeKapat(tutamac: Long)
}
