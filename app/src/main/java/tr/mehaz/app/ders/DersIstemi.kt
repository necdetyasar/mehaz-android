package tr.mehaz.app.ders

import tr.mehaz.app.mim.KonusKurallari
import tr.mehaz.app.motor.DilModeli

/** Kitap sayfasının Türkçe anlatımı (3.4.0, K90). Model metni kaynak değildir; sayfa hep yanında açılabilir. */
internal object DersIstemi {
    private const val EN_COK = 2500

    fun anlat(sayfa: String): List<Pair<DilModeli.Rol, String>> = listOf(
        DilModeli.Rol.SISTEM to "Sen sabırlı bir Arapça hocasısın. Verilen kitap sayfasında anlatılanı başlayan birine Türkçe açıklarsın. Kurallar:\n" +
            "- En çok 4 kısa cümle yaz. Başlık, liste, selam yazma.\n- Yalnız sayfada yazanı anlat, kendinden kural ekleme.\n" +
            "- Arapça örnek vereceksen yalnız sayfadaki kelimeyi aynen kullan, yeni örnek uydurma.\n- Sayfa künye, içindekiler ya da önsözse yalnız YOK yaz.",
        DilModeli.Rol.KULLANICI to "Sayfa:\n${sayfa.take(EN_COK)}\n\nBu sayfada ne anlatılıyor?",
    )

    fun denetle(ham: String, sayfa: String): String? {
        val t = KonusKurallari.temizle(ham)
        // Yarıda kesilen son cümle atılır.
        val tam = t.substring(0, t.indexOfLast { it in ".!?" } + 1)
        if (Regex("^\\W*YOK\\b").containsMatchIn(t)) return null
        return DersKurali.suz(tam, sayfa)
    }
}
