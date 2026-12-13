package tr.mehaz.app.model.merkez

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tr.mehaz.app.model.merkez.BellekPlanlayici.Cihaz
import tr.mehaz.app.model.merkez.BellekPlanlayici.MB
import tr.mehaz.app.model.merkez.BellekPlanlayici.Plan
import tr.mehaz.app.model.merkez.BellekPlanlayici.Profil
import tr.mehaz.app.model.merkez.BellekPlanlayici.Yapi

class BellekPlanlayiciTest {
    private val GB = 1024 * MB

    /** Basit yapı: 4 katman, 2 KV başı, baş boyu 128, sözlük 1000. */
    private fun yapi(agirlik: Long = 2 * GB, kapasite: Int? = 8192) =
        Yapi(agirlik, 4, listOf(2), 8, 1024, 128, 128, null, null, null, null, 1000, kapasite)

    private fun cihaz(bos: Long, isil: Int? = 0, dusuk: Boolean = false, cekirdek: Int = 8, serbest: Long = 0) =
        Cihaz(bosBellek = bos, esik = 500 * MB, dusukBellek = dusuk, cekirdek = cekirdek, isilDurum = isil, serbestKalacak = serbest)

    @Test
    fun kvHesabiKatmanKatman() {
        // 4 katman × 4096 × 2 baş × (128+128) × 2 bayt = 16 MB
        val (kv, kaba) = BellekPlanlayici.kv(yapi(), 4096)
        assertEquals(16 * MB, kv)
        assertFalse(kaba)
    }

    @Test
    fun paylasimliVeSwaKatmanlar() {
        val y = Yapi(GB, 4, listOf(1, 1, 1, 1), 8, 1024, 256, 256, 128, 128, listOf(true, false, true, false), 2, null, null)
        // Kendi KV'si olan 2 katman: 0 (SWA, 128+128) ve 1 (tam, 256+256); bağlam 1000.
        val (kv, _) = BellekPlanlayici.kv(y, 1000)
        assertEquals(1000L * 1 * 256 * 2 + 1000L * 1 * 512 * 2, kv)
    }

    @Test
    fun yapiEksikseKabaTahmin() {
        val y = Yapi(GB, null, null, null, null, null, null, null, null, null, null, null, null)
        val (kv, kaba) = BellekPlanlayici.kv(y, 4096)
        assertEquals(4096L * 128 * 1024, kv)
        assertTrue(kaba)
    }

    @Test
    fun bolBellekteEnBuyukProfil() {
        val p = BellekPlanlayici.planla(yapi(), cihaz(8 * GB), Profil.OTOMATIK) as Plan.Sigar
        assertEquals(8192, p.baglam)
        assertEquals(6, p.isParcacigi)
        assertNull(p.not)
        assertEquals(4096, p.dusukBaglam)
        assertEquals(8 * GB - 768 * MB, p.guvenliBos)
    }

    @Test
    fun azBellekteBaglamKuculur() {
        // 2 GB ağırlık + 256 ara + 256 çalışma = 2.5 GB + KV; güvenli boş tam 2.5 GB + 4 MB → yalnız 1024 sığar (KV 4 MB).
        val bos = 2 * GB + 512 * MB + 4 * MB + 768 * MB
        val p = BellekPlanlayici.planla(yapi(), cihaz(bos), Profil.OTOMATIK) as Plan.Sigar
        assertEquals(1024, p.baglam)
        assertTrue(p.not!!.contains("1024"))
        assertEquals(512, p.dusukBaglam)
    }

    @Test
    fun sigmazsaYuklemeYokSebepVeRakam() {
        val p = BellekPlanlayici.planla(yapi(agirlik = 5 * GB), cihaz(4 * GB), Profil.OTOMATIK) as Plan.Sigmaz
        assertTrue(p.enAzGereken > p.guvenliBos)
        assertTrue(p.sebep.contains("512"))
        assertTrue(p.oneri.contains("uygulamaları"))
    }

    @Test
    fun serbestKalacakModelHesabaKatilir() {
        val y = yapi(agirlik = 5 * GB)
        assertTrue(BellekPlanlayici.planla(y, cihaz(4 * GB), Profil.OTOMATIK) is Plan.Sigmaz)
        assertTrue(BellekPlanlayici.planla(y, cihaz(4 * GB, serbest = 3 * GB), Profil.OTOMATIK) is Plan.Sigar)
    }

    @Test
    fun isinincaOtomatikHafifeIner() {
        val p = BellekPlanlayici.planla(yapi(), cihaz(8 * GB, isil = 2), Profil.OTOMATIK) as Plan.Sigar
        assertEquals(1024, p.baglam)
        assertEquals(2, p.isParcacigi)
        assertTrue(p.not!!.contains("ısındı"))
        // Kullanıcı Güçlü seçtiyse kendi seçimi korunur (yine güvenlik sınırı içinde).
        val g = BellekPlanlayici.planla(yapi(), cihaz(8 * GB, isil = 2), Profil.GUCLU) as Plan.Sigar
        assertEquals(8192, g.baglam)
    }

    @Test
    fun dusukBellekteBirAlttanBaslar() {
        val p = BellekPlanlayici.planla(yapi(), cihaz(8 * GB, dusuk = true), Profil.OTOMATIK) as Plan.Sigar
        assertEquals(4096, p.baglam)
        assertTrue(p.not!!.contains("bellek"))
    }

    @Test
    fun profilVeCekirdekSiniri() {
        val d = BellekPlanlayici.planla(yapi(), cihaz(8 * GB), Profil.DENGELI) as Plan.Sigar
        assertEquals(2048, d.baglam)
        assertEquals(4, d.isParcacigi)
        val az = BellekPlanlayici.planla(yapi(), cihaz(8 * GB, cekirdek = 3), Profil.GUCLU) as Plan.Sigar
        assertEquals(3, az.isParcacigi)
    }

    @Test
    fun modelKapasitesiAsilmaz() {
        val p = BellekPlanlayici.planla(yapi(kapasite = 2048), cihaz(8 * GB), Profil.OTOMATIK) as Plan.Sigar
        assertEquals(2048, p.baglam)
    }

    @Test
    fun tasmaSigmazSayilir() {
        val y = Yapi(Long.MAX_VALUE - 10, 4, listOf(Int.MAX_VALUE), 8, 1024, Int.MAX_VALUE, Int.MAX_VALUE, null, null, null, null, Int.MAX_VALUE, null)
        assertTrue(BellekPlanlayici.planla(y, cihaz(Long.MAX_VALUE / 2), Profil.OTOMATIK) is Plan.Sigmaz)
        assertEquals(Long.MIN_VALUE, BellekPlanlayici.guvenliBos(Cihaz(Long.MIN_VALUE + 1, 0, false, 8, 0)))
    }

    @Test
    fun profilAdla() {
        assertEquals(Profil.HAFIF, Profil.adla("HAFIF"))
        assertEquals(Profil.OTOMATIK, Profil.adla(null))
        assertEquals(Profil.OTOMATIK, Profil.adla("bozuk"))
    }

    /** Telefonda görülen durum (Xiaomi 14, 12.12.2026): 11.05 GB toplam, 5.33 GB boş, Gemma 4 E4B 5.03 GB. */
    private fun gemmaYapisi() = Yapi((5.03 * GB).toLong(), 42, listOf(2), 8, 2560, 256, 256, null, null, null, 18, 262144, 131072)

    @Test
    fun agirlikToplamBellekBütcesineSayilir() {
        val c = Cihaz(bosBellek = (5.33 * GB).toLong(), esik = 500 * MB, dusukBellek = false, cekirdek = 8, isilDurum = 0, toplamBellek = (11.05 * GB).toLong())
        val p = BellekPlanlayici.planla(gemmaYapisi(), c, Profil.OTOMATIK) as Plan.Sigar
        // 1.14.2: sohbet geçmişi için 8192 (Gemma 4 E4B'de KV küçük, telefonun bütçesine sığar).
        assertEquals(8192, p.baglam)
        assertEquals(6, p.isParcacigi)
        assertTrue(p.hesap.toplam <= p.butce!!)
        assertTrue(p.not!!.contains("Android"))
        // Toplam bellek bilinmezse eski katı kural: sığmaz.
        assertTrue(BellekPlanlayici.planla(gemmaYapisi(), c.copy(toplamBellek = 0), Profil.OTOMATIK) is Plan.Sigmaz)
    }

    @Test
    fun calismaBellegiAnlikBosaSigmazsaYuklemeYok() {
        val c = Cihaz(bosBellek = GB, esik = 500 * MB, dusukBellek = false, cekirdek = 8, isilDurum = 0, toplamBellek = 12 * GB)
        val p = BellekPlanlayici.planla(gemmaYapisi(), c, Profil.OTOMATIK) as Plan.Sigmaz
        assertTrue(p.sebep.contains("Şu an"))
        assertTrue(p.oneri.contains("uygulamaları"))
    }

    @Test
    fun kucukTelefondaBütceAsilir() {
        val c = Cihaz(bosBellek = 6 * GB, esik = 500 * MB, dusukBellek = false, cekirdek = 8, isilDurum = 0, toplamBellek = 8 * GB)
        val p = BellekPlanlayici.planla(gemmaYapisi(), c, Profil.OTOMATIK) as Plan.Sigmaz
        assertTrue(p.sebep.contains("büyük"))
        assertEquals(8 * GB / 100 * 65, p.guvenliBos)
    }

    @Test
    fun kapanmaKaydiBaglamiSinirlar() {
        val c = Cihaz(bosBellek = 6 * GB, esik = 500 * MB, dusukBellek = false, cekirdek = 8, isilDurum = 0, toplamBellek = 12 * GB)
        val p = BellekPlanlayici.planla(gemmaYapisi(), c, Profil.OTOMATIK, enCokBaglam = 4096) as Plan.Sigar
        assertEquals(2048, p.baglam)
        assertTrue(p.not!!.contains("kapandı"))
        assertTrue(BellekPlanlayici.planla(gemmaYapisi(), c, Profil.OTOMATIK, enCokBaglam = 512) is Plan.Sigmaz)
    }
}
