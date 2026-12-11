package tr.mehaz.app.core.database.kitap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HtmlTemizleyiciTest {
    private fun t(s: String) = HtmlTemizleyici.temizle(s)

    @Test fun izinliIcerikAynenKalir() {
        val girdi = """<div class="kutu" dir="rtl"><p>Bir <b>kalın</b> ve <i>eğik</i> söz<sup data-n="1">1</sup>.</p>""" +
            """<ul><li>bir</li><li>iki</li></ul><a href="#d1" data-hz="12">bağ</a><br>""" +
            """<table><tbody><tr><td width="40">x</td></tr></tbody></table></div>"""
        assertEquals(girdi, t(girdi))
    }

    @Test fun scriptVeStyleIcerikleriyleSilinir() {
        assertEquals("<p>a</p><p>b</p>", t("<p>a</p><script>alert('x')</script><p>b</p>"))
        assertEquals("<p>a</p>", t("<p>a</p><STYLE>p{color:red}</STYLE>"))
        assertEquals("x", t("x<script>if(a<b){document.write('</p>')}</script>"))
        assertEquals("ab", t("a<iframe src=\"https://kotu.example\">ic</iframe>b"))
        assertEquals("ab", t("a<svg><script>x</script><circle/></svg>b"))
    }

    @Test fun olayNitelikleriVeDisBaglantiSilinir() {
        assertEquals("<p>x</p>", t("<p onclick=\"alert(1)\" ONMOUSEOVER=x>x</p>"))
        assertEquals("<a>x</a>", t("<a href=\"javascript:alert(1)\">x</a>"))
        assertEquals("<a>x</a>", t("<a href=\"&#106;avascript:alert(1)\">x</a>"))
        assertEquals("<a>x</a>", t("<a href=\"https://site.example/\">x</a>"))
        assertEquals("<a href=\"#n3\">x</a>", t("<a href='#n3'>x</a>"))
        assertEquals("<a>x</a>", t("<a href=\"#sheet\">x</a>"))
        assertEquals("<a>x</a>", t("<a href=\"#a b\">x</a>"))
    }

    @Test fun resimYalnizVeriAdresiyle() {
        val png = "data:image/png;base64,iVBORw0KGgo="
        assertEquals("<img src=\"$png\" alt=\"şekil\">", t("<img src=\"$png\" alt=\"şekil\" onerror=\"x()\">"))
        assertEquals("<img>", t("<img src=\"https://site.example/a.png\">"))
        assertEquals("<img>", t("<img src=\"data:image/svg+xml;base64,PHN2Zz4=\">"))
    }

    @Test fun stilYalnizDuzeyDegiskeni() {
        assertEquals("<div style=\"--lv:2\">a</div>", t("<div style=\"--lv: 2;\">a</div>"))
        assertEquals("<div>a</div>", t("<div style=\"background:url(https://x)\">a</div>"))
        assertEquals("<div>a</div>", t("<div style=\"--lv:2;color:red\">a</div>"))
    }

    @Test fun bilinmeyenEtiketAcilirYaziKalir() {
        assertEquals("eski <b>yazı</b> tipi", t("<font color=red>eski <b>yazı</b> tipi</font>"))
        assertEquals("<p>form</p>", t("<p><form action=\"https://x\">form</form></p>"))
    }

    @Test fun yorumVeDoctypeSilinir() {
        assertEquals("<p>a</p>", t("<!DOCTYPE html><!-- gizli --><p>a</p>"))
        assertEquals("a", t("a<![CDATA[x]]>"))
    }

    @Test fun yaziVeVarliklarKorunur() {
        assertEquals("a & b &lt; c &gt; d &nbsp; &#1575; &hellip; &amp &copy", t("a & b < c > d &nbsp; &#1575; &hellip; &amp &copy"))
        assertEquals("<img alt=\"&eacute;t&amp;x\">", t("<img alt=\"&eacute;t&amp;x\">"))
        assertEquals("<p title2>x</p>".replace(" title2", ""), t("<p title2=\"y\">x</p>"))
        assertEquals("<p class=\"a&quot;b\">x</p>", t("<p class='a\"b'>x</p>"))
        assertEquals("<p class=\"a&lt;b\">x</p>", t("<p class=\"a<b\">x</p>"))
    }

    @Test fun okuyucuKimlikleriKullanilamaz() {
        assertEquals("<div>a</div>", t("<div id=\"sheet\">a</div>"))
        assertEquals("<div id=\"dn1\">a</div>", t("<div id=\"dn1\">a</div>"))
    }

    @Test fun ayrilmisKimliklerOkuyucununTumKimlikleriniKapsar() {
        val k = File(System.getProperty("mehaz.okuyucu"))
        val html = File(k, "index.html").readText()
        val js = File(k, "reader.js").readText()
        val kimlikler = Regex("""\bid="([A-Za-z][\w-]*)"""").findAll(html + js).map { it.groupValues[1] }.toSet()
        assertTrue(kimlikler.size > 10)
        val eksik = kimlikler - HtmlTemizleyici.OKUYUCU_KIMLIKLERI
        assertTrue("Ayrılmış listede eksik: $eksik", eksik.isEmpty())
    }

    @Test fun kapanmamisEtiketlerCokmez() {
        listOf("<", "<p", "<p class=\"a", "<a href=", "<script>x", "</", "<!--", "<p>a</p", "<<p>>").forEach {
            val s = t(it)
            assertFalse(s, s.contains("<script"))
        }
        assertEquals("&lt;&lt;p&gt;&gt;".let { "&lt;" + "<p>" + "&gt;" }, t("<<p>>"))
    }
}
