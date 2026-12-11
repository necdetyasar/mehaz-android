package tr.mehaz.app.domain.hifz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MushafSecimiTest {
    private val S = MushafSecimi.Tur.SURE
    private val C = MushafSecimi.Tur.CUZ
    private val P = MushafSecimi.Tur.SAYFA

    @Test fun basliklar() {
        assertEquals("2. Bakara", MushafSecimi(S, 2).baslik)
        assertEquals("286 ayet · Medenî", MushafSecimi(S, 2).altBilgi)
        assertEquals("7 ayet · Mekkî", MushafSecimi(S, 1).altBilgi)
        assertEquals("2. Cüz", MushafSecimi(C, 2).baslik)
        assertEquals("2:142 – 2:252", MushafSecimi(C, 2).altBilgi)
        assertEquals("Sayfa 1", MushafSecimi(P, 1).baslik)
        assertEquals("1:1 – 1:7", MushafSecimi(P, 1).altBilgi)
    }

    @Test fun oncekiSonraki() {
        assertNull(MushafSecimi(S, 1).onceki)
        assertEquals(MushafSecimi(S, 2), MushafSecimi(S, 1).sonraki)
        assertNull(MushafSecimi(S, 114).sonraki)
        assertNull(MushafSecimi(C, 30).sonraki)
        assertNull(MushafSecimi(P, 604).sonraki)
        assertEquals(MushafSecimi(P, 603), MushafSecimi(P, 604).onceki)
    }

    @Test fun turDegisince() {
        assertEquals(MushafSecimi(C, 1), MushafSecimi(S, 2).turDegistir(C))
        assertEquals(MushafSecimi(P, 2), MushafSecimi(S, 2).turDegistir(P))
        assertEquals(MushafSecimi(S, 2), MushafSecimi(C, 2).turDegistir(S))
        assertEquals(MushafSecimi(P, 582), MushafSecimi(C, 30).turDegistir(P))
        assertEquals(MushafSecimi(S, 78), MushafSecimi(C, 30).turDegistir(S))
    }

    @Test fun yazOku() {
        for (s in listOf(MushafSecimi(S, 114), MushafSecimi(C, 3), MushafSecimi(P, 604))) {
            assertEquals(s, MushafSecimi.oku(s.yaz()))
        }
        assertNull(MushafSecimi.oku(null))
        assertNull(MushafSecimi.oku("sure:115"))
        assertNull(MushafSecimi.oku("x:1"))
        assertNull(MushafSecimi.oku("sayfa"))
    }
}
