package tr.mehaz.app.core.database.arama

import org.junit.Assert.assertEquals
import org.junit.Test

class SayfaMetniTest {
    /** KITAP_BICIMI.md: p, q, h, H aranır; M, F, R, r, x aranmaz; H'de etiket ve dipnot numarası atılır. */
    @Test fun yalnizAranirBloklar() {
        val bloklar = """[["h1","Başlık"],["M","künye"],["p","\u0001Kalın\u0002 paragraf"],["q","Soru?"],
            ["H","<div class=\"qbox\"><p>Cevap<sup class=\"fn\" data-n=\"1\">1</sup> metni</p></div><p>&amp; &#x41;&#66; &nbsp;son</p>"],
            ["F","<p>dipnot</p>"],["R","2,3"],["r",""],["x",""]]"""
        val metin = SayfaMetni.cikar(bloklar)
        assertEquals("Başlık \u0001Kalın\u0002 paragraf Soru? Cevap metni & AB son", metin)
        assertEquals("baslik kalin paragraf soru cevap metni ab son", AramaNormu.normallestir(metin))
    }

    @Test fun gecersizBloklarBosMetin() {
        assertEquals("", SayfaMetni.cikar("bozuk"))
        assertEquals("", SayfaMetni.cikar("{}"))
        assertEquals("a", SayfaMetni.cikar("""[["p","a"],["p"],[1,"x"],"p"]"""))
    }

    /** Referans `h2t` ile aynı: parseInt gibi baştaki rakamlar; nbsp ve Unicode boşluklar tek boşluk. */
    @Test fun varlikVeBoslukReferanstakiGibi() {
        assertEquals("A Ab &#; &#x; x", SayfaMetni.htmlMetni("&#65; &#65a;b &#; &#x; x"))
        assertEquals("a b c", SayfaMetni.htmlMetni("a&nbsp;\u2003b\u00a0 c"))
        assertEquals("&#1114112;", SayfaMetni.htmlMetni("&#1114112;"))
    }
}
