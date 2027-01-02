package tr.mehaz.app

import android.app.ActivityManager.RunningAppProcessInfo
import android.app.ApplicationExitInfo
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.core.database.kitap.SamileListesi
import tr.mehaz.app.kutuphane.PilKisiti

/** Ekran dönünce ya da süreç yeniden başlayınca geri gelen durum (4.3.0). */
class EkranDurumuTest {
    private fun <T> don(saver: Saver<T, Any>, t: T): T = saver.restore(with(saver) { SaverScope { true }.save(t) }!!)!!

    @Test fun kutuphane() {
        val s = KutuphaneState().apply {
            dal = "cat-04"; arsivAcik = true; araAcik = true; sorgu = "nev"; sira = KutuphaneSirasi.MUELLIF; dallar = setOf("cat-04-07", "cat-08-02"); duzenle = "b"
            samileAcik = true; samile.sorgu = "مغني"; samile.dal = 3; samile.sira = SamileListesi.Sira.VEFAT; samile.kitap = 9
            depoAcik = true; depo.araAcik = true; depo.sorgu = "ilm"; depo.dil = "ku"; depo.klasor = "Fıkıh"
        }
        val y = don(KutuphaneState.SAVER, s)
        assertEquals(listOf(s.dal, null, true, true, "nev", s.sira, s.dallar, "b"), listOf(y.dal, y.eser, y.arsivAcik, y.araAcik, y.sorgu, y.sira, y.dallar, y.duzenle))
        assertEquals(listOf("مغني", 3, SamileListesi.Sira.VEFAT, 9, true), listOf(y.samile.sorgu, y.samile.dal, y.samile.sira, y.samile.kitap, y.samileAcik))
        assertEquals(listOf(true, true, "ilm", "ku", "Fıkıh"), listOf(y.depoAcik, y.depo.araAcik, y.depo.sorgu, y.depo.dil, y.depo.klasor))
        assertTrue(y.depo.geri()); assertTrue(y.depo.geri()); assertFalse(y.depo.geri())
    }

    @Test fun ayarlarVeDefterim() {
        val s = MenuState().apply {
            git(MenuSayfa.BAKIM); git(MenuSayfa.KAYITLAR)
            defterBolumu = DefterBolumu.PASAJLAR; defterSorgu = "x"; defterSira = DefterSirasi.EN_YENI
            defterSuzgec = DefterSuzgeci(setOf("k"), DefterTarihi.ARALIK, 1L, 2L, setOf(1, 3), setOf("e"))
        }
        val y = don(MenuState.SAVER, s)
        assertEquals(s.defterSuzgec, y.defterSuzgec)
        assertEquals(listOf(s.defterBolumu, "x", s.defterSira), listOf(y.defterBolumu, y.defterSorgu, y.defterSira))
        assertEquals(MenuSayfa.KAYITLAR, y.sayfa)
        y.geri()
        assertEquals(MenuSayfa.BAKIM, y.sayfa)
    }

    @Test fun pilKisitiYalnizKesilenIste() {
        val is_ = RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
        assertTrue(PilKisiti.kesilmeMi(ApplicationExitInfo.REASON_OTHER, is_, 0))
        assertTrue(PilKisiti.kesilmeMi(ApplicationExitInfo.REASON_SIGNALED, is_, 9))
        assertFalse(PilKisiti.kesilmeMi(ApplicationExitInfo.REASON_OTHER, RunningAppProcessInfo.IMPORTANCE_CACHED, 0))
        assertFalse(PilKisiti.kesilmeMi(ApplicationExitInfo.REASON_USER_REQUESTED, is_, 0))
        assertFalse(PilKisiti.kesilmeMi(ApplicationExitInfo.REASON_LOW_MEMORY, is_, 0))
    }
}
