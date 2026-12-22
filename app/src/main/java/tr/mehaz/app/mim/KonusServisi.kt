package tr.mehaz.app.mim

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.MiniJson
import tr.mehaz.app.core.database.sohbet.Hafiza
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Mesaj
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi.Rol
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.motor.DilModeli
import tr.mehaz.app.motor.ModelHatasi
import java.util.concurrent.Executors

/**
 * Konuş (3.3.0, K84). Sıra değişmez: önce ağır söz, sonra dinî soru (ikisi de modele gitmez), sonra model. Cevap
 * yazılırken [KonusKurallari.sizinti] bakar. Konuşma ve hafıza yalnız telefonda durur. Ekran kapansa da iş sürer.
 */
object KonusServisi {
    /** Karttaki etiketler (`chat_message.label`). */
    const val SOR = KonusGecmisi.SOR
    const val AGIR = KonusGecmisi.AGIR
    const val ONERI = "oneri"

    data class Durum(
        val sohbet: SohbetGecmisi.Sohbet? = null,
        val mesajlar: List<Mesaj> = emptyList(),
        /** Yazılmakta olan cevap; boş: düşünüyor, null: yazmıyor. */
        val yazilan: String? = null,
        val hata: String? = null,
        val modelGerek: Boolean = false,
    )

    var durum by mutableStateOf(Durum())
        private set
    var gecmis by mutableStateOf<List<SohbetGecmisi.Sohbet>>(emptyList())
        private set
    var hatiralar by mutableStateOf<List<Hafiza.Kayit>>(emptyList())
        private set
    var ton by mutableStateOf(KonusTonu.DENGELI)
        private set

    private val ana = Handler(Looper.getMainLooper())
    private val isci = Executors.newSingleThreadExecutor { Thread(it, "mim-konus").apply { isDaemon = true } }
    private val kilit = Any()
    private var yazan: DilModeli? = null

    /** Süren işin numarası; [durdur], başka konuşma ya da silme artırır. [kilit] altında değişir. */
    private var nesil = 0

    private fun vt(c: Context) = KutuphaneDeposu.okuma(c)
    private fun gecmisi(c: Context) = SohbetGecmisi(vt(c))
    private fun ayar(c: Context) = c.getSharedPreferences("mim", Context.MODE_PRIVATE)

    /** Veritabanı işi [KutuphaneDeposu.yazici]'da; sonucu ana iş parçacığında. */
    private fun <T> vtIsi(is_: () -> T, sonra: (T) -> Unit = {}) {
        KutuphaneDeposu.yazici.execute {
            try {
                val r = is_()
                ana.post { sonra(r) }
            } catch (t: Throwable) {
                Log.e(ETIKET, "Konuş kaydı yapılamadı", t)
                ana.post { durum = durum.copy(yazilan = null, hata = "Şimdi kaydedilemedi. Biraz sonra yeniden dene.") }
            }
        }
    }

    /** Ekran açılınca: ton, hafıza ve geçmiş okunur; model varsa sistem metni önceden işlenir (ilk cevap beklemesin). */
    fun ac(c: Context) {
        val app = c.applicationContext
        ton = KonusTonu.of(ayar(app).getString("konus_ton", null))
        vtIsi({ Hafiza(vt(app)).liste() to gecmisi(app).liste().filter { it.kip == KIP } }) { (h, g) ->
            hatiralar = h
            gecmis = g
            isit(app)
        }
    }

    private fun gecmisiOku(app: Context) = vtIsi({ gecmisi(app).liste().filter { it.kip == KIP } }) { gecmis = it }
    private fun hafizayiOku(app: Context) = vtIsi({ Hafiza(vt(app)).liste() }) { hatiralar = it }

    fun tonSec(c: Context, t: KonusTonu) {
        ton = t
        ayar(c).edit().putString("konus_ton", t.anahtar).apply()
    }

    fun yeni() {
        durdur()
        durum = Durum()
    }

    fun sec(c: Context, s: SohbetGecmisi.Sohbet) {
        val app = c.applicationContext
        durdur()
        durum = Durum(sohbet = s)
        vtIsi({ gecmisi(app).mesajlar(s.id) }) { if (durum.sohbet?.id == s.id) durum = durum.copy(mesajlar = it) }
    }

    fun sohbetSil(c: Context, id: String) {
        val app = c.applicationContext
        if (durum.sohbet?.id == id) yeni()
        vtIsi({ gecmisi(app).sil(id) }) { gecmisiOku(app) }
    }

    fun sohbetleriSil(c: Context) {
        val app = c.applicationContext
        yeni()
        vtIsi({ gecmisi(app).hepsiniSil() }) { gecmisiOku(app) }
    }

    fun hatiraSil(c: Context, id: String) = hafizaIsi(c) { it.sil(id) }
    fun hatiralariSil(c: Context) = hafizaIsi(c) { it.hepsiniSil() }
    fun hatiraDuzelt(c: Context, id: String, metin: String) = hafizaIsi(c) { it.duzelt(id, metin) }

    private fun hafizaIsi(c: Context, is_: (Hafiza) -> Unit) {
        val app = c.applicationContext
        vtIsi({ is_(Hafiza(vt(app))) }) { hafizayiOku(app) }
    }

    /** Vakti gelmiş, sonucu sorulmamış söz (en eskisi). */
    fun sorulacakSoz(simdi: Long = System.currentTimeMillis()): Hafiza.Kayit? =
        hatiralar.firstOrNull { it.tur == HafizaTuru.SOZ.ad && it.durum == "active" && it.vakit != null && it.vakit!! < simdi }

    /** "Yaptım" / "Yapamadım": kayıt kapanır, konuşma bunun üstünden başlar. */
    fun sozCevabi(c: Context, k: Hafiza.Kayit, yapti: Boolean) {
        val app = c.applicationContext
        hatiralar = hatiralar.map { if (it.id == k.id) it.copy(durum = if (yapti) "done" else "failed") else it }
        vtIsi({ Hafiza(vt(app)).durumYaz(k.id, if (yapti) "done" else "failed") })
        gonder(app, "“${k.metin}” demiştim, ${if (yapti) "yaptım" else "yapamadım"}.", oneriAra = false)
    }

    /** Karttaki "Hatırla" / "Gerek yok". */
    fun oneriCevabi(c: Context, m: Mesaj, hatirla: Boolean) {
        val app = c.applicationContext
        val o = kart(m) ?: return
        val yeni = kartJson(o.first, if (hatirla) KABUL else RET)
        durum = durum.copy(mesajlar = durum.mesajlar.map { if (it.id == m.id) it.copy(kaynaklar = yeni) else it })
        vtIsi({
            gecmisi(app).isaretle(m.id, ONERI, yeni)
            if (hatirla) hatirla(app, o.first, m)
        }) { hafizayiOku(app) }
    }

    private fun hatirla(app: Context, o: KonusKurallari.Oneri, m: Mesaj) {
        Hafiza(vt(app)).ekle(o.tur.ad, o.soz, m.sohbetId, if (o.tur == HafizaTuru.SOZ) KonusKurallari.sozVakti(o.soz, m.zaman) else null)
    }

    /** Mesajdaki hafıza kartı ve durumu ([BEKLIYOR], [KABUL], [RET]). */
    fun kart(m: Mesaj): Pair<KonusKurallari.Oneri, String>? {
        if (m.etiket != ONERI) return null
        val k = (runCatching { MiniJson.oku(m.kaynaklar) }.getOrNull() as? List<*>)?.firstOrNull() as? Map<*, *> ?: return null
        return KonusKurallari.Oneri(HafizaTuru.of(k["tur"] as? String), k["soz"] as? String ?: return null) to (k["durum"] as? String ?: BEKLIYOR)
    }

    private fun kartJson(o: KonusKurallari.Oneri, d: String) = MiniJson.yaz(listOf(linkedMapOf("tur" to o.tur.ad, "soz" to o.soz, "durum" to d)))

    /** Süren cevabı keser; yazılan kısım kalır. */
    fun durdur() = synchronized(kilit) {
        nesil++
        yazan?.durdur()
        Unit
    }

    fun gonder(c: Context, ham: String, oneriAra: Boolean = true) {
        val metin = ham.trim().take(EN_UZUN_YAZI)
        if (metin.isEmpty() || durum.yazilan != null) return
        val app = c.applicationContext
        KonusKurallari.ton(metin)?.let { tonSec(app, it) }
        val agir = KonusKurallari.agir(metin)
        val dini = agir == null && oneriAra && KonusKurallari.diniSoru(metin)
        val bilinen = hatiralar.map { it.soz } + durum.mesajlar.mapNotNull { kart(it)?.first?.soz }
        val oneri = if (oneriAra && agir == null && !dini) KonusKurallari.oneri(metin, bilinen) else null
        val no = synchronized(kilit) { ++nesil }
        val once = durum
        durum = once.copy(yazilan = "", hata = null, modelGerek = false)
        vtIsi({
            val g = gecmisi(app)
            val s = once.sohbet ?: g.yeni(KIP, metin)
            val m = g.ekle(
                s.id, Rol.BEN, KIP, metin, etiket = if (oneri != null) ONERI else "",
                kaynaklar = if (oneri != null) kartJson(oneri, if (oneri.acik) KABUL else BEKLIYOR) else "[]",
            )
            if (oneri?.acik == true) hatirla(app, oneri, m)
            val hazir = when {
                agir != null -> g.ekle(s.id, Rol.MODEL, KIP, KonusKurallari.agirMetin(agir), etiket = AGIR + agir.name)
                dini -> g.ekle(s.id, Rol.MODEL, KIP, SOR_METNI, etiket = SOR)
                else -> null
            }
            Triple(s, listOfNotNull(m, hazir), hazir == null)
        }) { (s, yeni, modele) ->
            if (oneri?.acik == true) hafizayiOku(app)
            gecmisiOku(app)
            // Bu arada başka konuşmaya geçildiyse ekrana dokunulmaz; mesaj kayıtlıdır.
            if (durum.sohbet?.id != once.sohbet?.id || durum.yazilan == null) return@vtIsi
            durum = durum.copy(sohbet = s, mesajlar = durum.mesajlar + yeni, yazilan = if (modele) "" else null)
            if (modele) yazdir(app, no)
        }
    }

    /** Hatadan sonra: son mesaja yeniden cevap yazılır. */
    fun yeniden(c: Context) {
        if (durum.yazilan != null || durum.mesajlar.lastOrNull()?.rol != Rol.BEN) return
        durum = durum.copy(yazilan = "", hata = null, modelGerek = false)
        yazdir(c.applicationContext, synchronized(kilit) { ++nesil })
    }

    private fun sistem(d: Durum, kitap: String?, agirGecti: Boolean): String {
        // Bu konuşmada söylenen zaten geçmiştedir; kart onaylanınca sistem metni değişip baştan işlenmesin.
        val h = hatiralar.filter { it.sohbetId == null || it.sohbetId != d.sohbet?.id }
        val soz = h.filter { it.tur == HafizaTuru.SOZ.ad }.takeLast(4)
        val hedef = h.filter { it.tur == HafizaTuru.HEDEF.ad }.takeLast(4)
        val diger = h.filter { it !in soz && it.tur != HafizaTuru.SOZ.ad && it.tur != HafizaTuru.HEDEF.ad }.takeLast(6)
        return KonusIstemi.sistem(
            ton, (hedef + soz + diger).map { KonusIstemi.Hatira(HafizaTuru.of(it.tur), it.metin, it.olusturma, it.durum) },
            kitap, d.sohbet?.olusturma ?: System.currentTimeMillis(), agirGecti,
        )
    }

    private fun kitap(app: Context): String? = runCatching {
        vt(app).tek("SELECT b.title, p.page_no FROM position p JOIN book b ON b.id=p.book_id WHERE b.archived_at IS NULL ORDER BY p.updated_at DESC LIMIT 1") { "${it.metin(0)} (s. ${it.int(1)})" }
    }.getOrNull()

    /** Yeni konuşmanın sistem metni önceden işlenir; hiçbir şey yazılmaz. */
    private fun isit(app: Context) {
        if (durum.mesajlar.isNotEmpty() || durum.yazilan != null) return
        val d = durum
        val h = sistemHazir(app, d)
        val no = synchronized(kilit) { nesil }
        isci.execute {
            if (synchronized(kilit) { nesil } != no) return@execute
            runCatching {
                val k = Modeller.model(app, ModelRolu.DIL) ?: return@runCatching
                Motorlar.dil(app, k) { m -> m.surdur(); m.yaz(listOf(DilModeli.Mesaj(DilModeli.Rol.SISTEM, h()), DilModeli.Mesaj(DilModeli.Rol.KULLANICI, "Merhaba")), 0) }
            }
        }
    }

    /** Ana iş parçacığındaki durumla kurulur, kitap adı arka planda okunur. */
    private fun sistemHazir(app: Context, d: Durum): () -> String {
        val agirGecti = d.mesajlar.takeLast(12).any { it.etiket.startsWith(AGIR) }
        val kalip = sistem(d, KITAP_YERI, agirGecti)
        return { kitap(app)?.let { kalip.replace(KITAP_YERI, it) } ?: kalip.replace("\nYarım kalan kitabı: $KITAP_YERI.", "") }
    }

    private fun yazdir(app: Context, no: Int) {
        val d = durum
        val sohbet = d.sohbet ?: return
        val sistem = sistemHazir(app, d)
        isci.execute {
            var ham = ""
            var kesildi = false
            var hata: Throwable? = null
            var model: ModelKaydi? = null
            fun gecerli() = synchronized(kilit) { no == nesil }
            try {
                val k = Modeller.model(app, ModelRolu.DIL) ?: throw ModelYok()
                model = k
                var sinir = ((k.tarif.baglam - AYRILAN) * HARF_BELIRTEC).toInt().coerceAtLeast(1200)
                var deneme = 0
                while (true) {
                    ham = ""
                    try {
                        val istem = listOf(DilModeli.Mesaj(DilModeli.Rol.SISTEM, sistem())) + KonusGecmisi.modele(d.mesajlar, sinir)
                        var son = 0L
                        Motorlar.dil(app, k) { m ->
                            synchronized(kilit) {
                                if (no != nesil) throw ModelHatasi("Durduruldu.", durduruldu = true)
                                m.surdur()
                                yazan = m
                            }
                            try {
                                m.yaz(istem, CEVAP_BELIRTEC, SICAKLIK, akis = { b ->
                                    ham += String(b, Charsets.UTF_8)
                                    val s = KonusKurallari.sizinti(ham)
                                    if (s >= 0) kesildi = true
                                    val simdi = System.nanoTime()
                                    if (!kesildi && simdi - son > 60_000_000L) {
                                        son = simdi
                                        val g = KonusGecmisi.gosterilecek(ham)
                                        ana.post { if (gecerli() && durum.sohbet?.id == sohbet.id && durum.yazilan != null) durum = durum.copy(yazilan = g) }
                                    }
                                    !kesildi && gecerli()
                                })
                            } finally {
                                synchronized(kilit) { yazan = null }
                            }
                        }
                        break
                    } catch (t: ModelHatasi) {
                        if (kesildi || !gecerli()) break
                        // Aynı modeli kullanan başka bir iş kesilince bu da kesilmiş olabilir; uzun geçmiş yarıya iner.
                        if (++deneme >= 3) throw t
                        if (!t.durduruldu) sinir /= 2
                    }
                }
            } catch (t: Throwable) {
                hata = t
                if (t !is ModelYok) Log.e(ETIKET, "Cevap yazılamadı", t)
            }
            val s = KonusKurallari.sizinti(ham)
            val metin = KonusKurallari.temizle(if (s >= 0) ham.substring(0, s) else ham)
            val durduruldu = !gecerli()
            vtIsi({
                val g = gecmisi(app)
                when {
                    hata != null -> null
                    // Konuşma bu arada silinmiş olabilir.
                    g.sohbet(sohbet.id) == null -> null
                    metin.isNotEmpty() -> g.ekle(sohbet.id, Rol.MODEL, KIP, metin, if (durduruldu) SohbetGecmisi.Durum.DURDURULDU else SohbetGecmisi.Durum.BITTI, model = model?.ad.orEmpty())
                    s >= 0 -> g.ekle(sohbet.id, Rol.MODEL, KIP, SOR_METNI, etiket = SOR)
                    else -> null
                }
            }) { m ->
                if (durum.sohbet?.id != sohbet.id) return@vtIsi
                durum = durum.copy(
                    mesajlar = if (m == null) durum.mesajlar else durum.mesajlar + m, yazilan = null,
                    modelGerek = hata is ModelYok,
                    hata = when {
                        hata is ModelYok -> "Konuşmak için bir Dil modeli gerekli. Ayarlar › Mim'den ekleyebilirsin; model telefonda çalışır, internete çıkmaz."
                        hata != null -> (hata as? ModelHatasi)?.message ?: "Mim şimdi cevap yazamadı."
                        m == null && !durduruldu -> "Mim boş cevap verdi."
                        else -> null
                    },
                )
            }
        }
    }

    private class ModelYok : Exception()

    const val BEKLIYOR = "bekliyor"
    const val KABUL = "kabul"
    const val RET = "ret"
    const val EN_UZUN_YAZI = 2000
    private const val KIP = "sohbet"
    private const val SOR_METNI = "Bunu ben cevaplamam, kitaplarına bakalım."
    private const val KITAP_YERI = "\u0001"
    private const val CEVAP_BELIRTEC = 350
    private const val SICAKLIK = 0.7f
    /** Sistem metni ve cevap için ayrılan belirteç; geri kalanı geçmişindir. */
    private const val AYRILAN = 1900
    private const val HARF_BELIRTEC = 2.4f
    private const val ETIKET = "MehazKonus"
}
