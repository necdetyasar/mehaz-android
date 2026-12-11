package tr.mehaz.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.kitap.Defter
import java.util.TimeZone

class DefterAktarimiTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val gun = 1796947200000L // 11 Aralık 2026 00:00 UTC

    private fun vurgu(id: String, sayfa: Int, alinti: String, not: String = "", renk: Int = 1, belirsiz: Boolean = false) =
        Defter.Kayit(Defter.Tur.VURGU, id, "k1", "Fetvalar", "Müellif", null, sayfa, null, renk, alinti, not, gun, konumBelirsiz = belirsiz)

    private val yerImi = Defter.Kayit(Defter.Tur.YER_IMI, "y", "k2", "Minhâc", null, null, 7, "Namaz Bahsi", 0, "", "", gun)
    private val pasaj = Defter.Kayit(
        Defter.Tur.PASAJ, "p", "k1", "Fetvalar", "Müellif", null, 3, "Taharet", 0, "… abdest *alınır* …", "", gun,
        isaretler = listOf(2..7), terimler = listOf("abdest"),
    )

    private val bolumler = listOf(
        DefterAktarimi.Bolum("Vurgular ve notlar", listOf(vurgu("a", 12, "İlim ehli", not = "Delillere bak", renk = 2), vurgu("b", 2, "İkinci", belirsiz = true))),
        DefterAktarimi.Bolum("Yer İmleri", listOf(yerImi)),
        DefterAktarimi.Bolum("Pasajlar", listOf(pasaj)),
        DefterAktarimi.Bolum("Boş", emptyList()),
    )

    @Test fun markdown() {
        val md = DefterAktarimi.yaz(bolumler, DefterAktarimi.Bicim.MARKDOWN, gun, utc)
        assertEquals(
            """# Defterim

Me'haz · 11 Aralık 2026 · 4 kayıt

## Vurgular ve notlar

### Fetvalar — Müellif

> İkinci

*s. 2 · sarı vurgu · 11 Ara 2026 · konum belirsiz*

> İlim ehli

**Not:** Delillere bak

*s. 12 · yeşil vurgu · 11 Ara 2026*

## Yer İmleri

### Minhâc

- Namaz Bahsi
  *s. 7 · 11 Ara 2026*

## Pasajlar

### Fetvalar — Müellif

> … abdest *alınır* …

*s. 3 · Taharet · 11 Ara 2026*
""",
            md,
        )
    }

    @Test fun metin() {
        val t = DefterAktarimi.yaz(bolumler, DefterAktarimi.Bicim.METIN, gun, utc)
        assertTrue(t.startsWith("DEFTERİM\n\nMe'haz · 11 Aralık 2026 · 4 kayıt\n\nVURGULAR VE NOTLAR\n"))
        assertTrue("“İlim ehli”\nNot: Delillere bak\n  (s. 12 · yeşil vurgu · 11 Ara 2026)\n" in t)
        assertTrue("• Namaz Bahsi\n  (s. 7 · 11 Ara 2026)\n" in t)
        assertTrue("(s. 2 · sarı vurgu · 11 Ara 2026 · konum belirsiz)" in t)
        assertTrue("Boş" !in t && "BOŞ" !in t)
    }

    @Test fun dosyaAdi() {
        assertEquals("Defterim-2026-12-11.md", DefterAktarimi.dosyaAdi(DefterAktarimi.Bicim.MARKDOWN, gun, utc))
        assertEquals("Defterim-2026-12-11.txt", DefterAktarimi.dosyaAdi(DefterAktarimi.Bicim.METIN, gun, utc))
    }
}
