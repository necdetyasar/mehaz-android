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
    external fun sonraki(): ByteArray?
    external fun bitisNedeni(): Int
    external fun iptaliSifirla()
    external fun iptal()
    external fun bosalt()
    external fun kapat()
}
