package tr.mehaz.app.core.designsystem

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuYerlestiriciTest {
    private val ekran = IntSize(1000, 2000)
    private fun yer(y: MenuYeri, a: IntRect, boy: IntSize = IntSize(400, 600)) = MenuYerlestirici(y, bosluk = 10, kenar = 40).calculatePosition(a, ekran, LayoutDirection.Ltr, boy)

    @Test fun `altta acilir ve dokunulanin kenarina hizalanir`() {
        assertEquals(IntOffset(60, 210), yer(MenuYeri.ALTTA, IntRect(60, 100, 300, 200)))
        assertEquals(IntOffset(550, 210), yer(MenuYeri.ALTTA, IntRect(850, 100, 950, 200)))
    }

    @Test fun `altta yer yoksa uste acilir`() {
        assertEquals(IntOffset(60, 890), yer(MenuYeri.ALTTA, IntRect(60, 1500, 300, 1600)))
    }

    @Test fun `yanda once sag sonra sol denenir`() {
        val kapak = IntSize(300, 400)
        assertEquals(IntOffset(350, 550), yer(MenuYeri.YANDA, IntRect(IntOffset(40, 500), kapak)))
        assertEquals(IntOffset(250, 550), yer(MenuYeri.YANDA, IntRect(IntOffset(660, 500), kapak)))
    }

    @Test fun `iki yana da sigmayan ortadaki kapakta alta iner`() {
        assertEquals(910, yer(MenuYeri.YANDA, IntRect(350, 500, 650, 900)).y)
    }

    @Test fun `hicbir durumda ekranin disina cikmaz`() {
        for (y in MenuYeri.entries) for (x in 0..900 step 90) for (t in 0..1900 step 190) {
            val p = yer(y, IntRect(x, t, x + 100, t + 100), IntSize(400, 900))
            assertTrue("$y $x $t → $p", p.x in 40..560 && p.y in 40..1060)
        }
    }
}
