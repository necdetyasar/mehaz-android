package tr.mehaz.app.ders

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.arama.SayfaMetni
import tr.mehaz.app.core.database.ders.DersDefteri
import tr.mehaz.app.kutuphane.KutuphaneDeposu
import tr.mehaz.app.kutuphane.Sistem
import tr.mehaz.app.mim.ModelRolu
import tr.mehaz.app.mim.Modeller
import tr.mehaz.app.mim.Motorlar
import tr.mehaz.app.motor.DilModeli
import java.time.LocalDate
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Arapça dersi (3.4.0, K90): on hazır ders ya da kullanıcının kendi kitabı. Kuralı ve doğru cevabı ders metni ya da kitap
 * sayfası verir ([DersKurali]); Mim yalnız kitap sayfasını Türkçe anlatır. Cevaplar kaydedilmez, yalnız dersin yeri ve
 * yanlış yapılan sorunun numarası durur.
 */
object DersServisi {
    sealed interface Oge {
        data class Anlatim(val metin: String) : Oge
        data class Ornek(val ar: String, val tr: String) : Oge
        data class Yonerge(val metin: String) : Oge
        data class Sayfa(val kitap: String, val ad: String, val no: Int, val ocr: Boolean) : Oge
        data class Mim(val metin: String) : Oge
        data class Benim(val metin: String) : Oge
        data class Sonuc(val metin: String, val kelimeler: List<Pair<String, Boolean>>, val dogru: Boolean, val sesli: Boolean) : Oge
    }

    private class Soru(val kimlik: String, val dogru: List<String>, val aciklama: String, val tam: String, val sesli: Boolean, val tekrar: Boolean)

    data class Durum(
        val baslik: String = "Arapça",
        /** false: ders seçilir. */
        val acik: Boolean = false,
        val ogeler: List<Oge> = emptyList(),
        val soruVar: Boolean = false,
        /** Ders ya da sayfa bitti: "Sonraki ders" / "Sonraki sayfa". */
        val sonraki: String? = null,
        val hazirlaniyor: String? = null,
        val hata: String? = null,
    )

    var durum by mutableStateOf(Durum())
        private set
    var yerler by mutableStateOf<Map<String, DersDefteri.Yer>>(emptyMap())
        private set

    private val ana = Handler(Looper.getMainLooper())
    private val isci = Executors.newSingleThreadExecutor { Thread(it, "mim-ders").apply { isDaemon = true } }
    private val nesil = AtomicInteger()
    private var yazan: DilModeli? = null
    private val kesilsin = Any()

    private var ders: HazirDersler.Ders? = null
    private var kitap: Pair<String, String>? = null
    private var sayfaNo = 0
    private var adim = 0
    private var sorular: List<Soru> = emptyList()
    private var deneme = 0
    private var dogruSayisi = 0
    private var yanlisSayisi = 0

    private fun bugun() = LocalDate.now().toEpochDay()

    private fun <T> vt(c: Context, is_: (DersDefteri) -> T, sonra: (T) -> Unit = {}) {
        val app = c.applicationContext
        KutuphaneDeposu.yazici.execute {
            runCatching { is_(DersDefteri(KutuphaneDeposu.okuma(app))) }.onSuccess { r -> ana.post { sonra(r) } }.onFailure {
                Log.e(ETIKET, "Ders kaydı yapılamadı", it)
                ana.post { durum = durum.copy(hazirlaniyor = null, hata = "Kaydedilemedi.") }
            }
        }
    }

    /** Ekran açılınca: ders açık değilse son bırakılan yerden sürer, hiç yapılmadıysa liste görünür. */
    fun ac(c: Context) {
        if (durum.acik) return
        vt(c, { it.yerler() }) { l ->
            yerler = l.associateBy { it.anahtar }
            val son = l.firstOrNull() ?: return@vt
            if (durum.acik || son.bitti) return@vt
            when {
                son.anahtar.startsWith(HAZIR) -> HazirDersler.hepsi.firstOrNull { "$HAZIR${it.no}" == son.anahtar }?.let { dersAc(c, it) }
                son.anahtar.startsWith(KITAP) -> kitapAc(c, son.anahtar.removePrefix(KITAP))
            }
        }
    }

    /** Ders listesine döner; yer kayıtlıdır. */
    fun liste(c: Context) {
        birak()
        durum = Durum()
        vt(c, { it.yerler() }) { yerler = it.associateBy { y -> y.anahtar } }
    }

    private fun birak() {
        nesil.incrementAndGet()
        synchronized(kesilsin) { yazan?.durdur() }
    }

    private fun sifirla(baslik: String) {
        birak()
        sorular = emptyList()
        deneme = 0
        dogruSayisi = 0
        yanlisSayisi = 0
        durum = Durum(baslik, acik = true)
    }

    fun dersAc(c: Context, d: HazirDersler.Ders) {
        sifirla(d.ad)
        ders = d
        kitap = null
        val no = nesil.get()
        vt(c, { it.yerler().firstOrNull { y -> y.anahtar == "$HAZIR${d.no}" } to it.tekrarlar(bugun(), TEKRAR) }) { (yer, t) ->
            if (no != nesil.get()) return@vt
            // Bitmiş ders baştan yapılır.
            adim = yer?.takeIf { !it.bitti }?.yer?.coerceIn(0, d.adimlar.lastIndex) ?: 0
            // Önce geçen derslerin yanlışları; bu dersin soruları zaten sorulacak.
            sorular = t.filter { !it.startsWith("h${d.no}.") }.mapNotNull { k -> HazirDersler.soru(k)?.let { s -> hazirSoru(k, s, tekrar = true) } }
            if (sorular.isNotEmpty()) ekle(Oge.Anlatim("Önce geçen sefer takıldığın yer:"))
            yaz(c)
            surdur(c)
        }
    }

    private fun hazirSoru(k: String, s: HazirDersler.Soru, tekrar: Boolean) = Soru(k, s.dogru, s.aciklama, s.dogru.first(), sesli = true, tekrar = tekrar).also { yonergeler[k] = s.yonerge }
    private val yonergeler = HashMap<String, String>()

    private fun ekle(vararg o: Oge) { durum = durum.copy(ogeler = durum.ogeler + o) }

    /** Sıradaki soruyu sorar; soru kalmadıysa sıradaki adımı açar. */
    private fun surdur(c: Context) {
        deneme = 0
        sorular.firstOrNull()?.let { s ->
            yonergeler[s.kimlik]?.let { ekle(Oge.Yonerge(it)) }
            durum = durum.copy(soruVar = true)
            return
        }
        val d = ders ?: return
        val a = d.adimlar.getOrNull(adim)
        if (a == null) {
            durum = durum.copy(soruVar = false, sonraki = if (d.no < HazirDersler.hepsi.size) "Sonraki ders" else "Dersler")
            ekle(Oge.Anlatim("Bu ders bitti."))
            Sistem.olay(c, "DERS_YAPILDI", mapOf("ders" to d.no.toLong(), "dogru" to dogruSayisi.toLong(), "yanlis" to yanlisSayisi.toLong()))
            return
        }
        ekle(Oge.Anlatim(a.metin), *a.ornekler.map { Oge.Ornek(it.ar, it.tr) }.toTypedArray())
        sorular = listOf(hazirSoru(HazirDersler.kimlik(d.no, adim), a.soru, tekrar = false))
        surdur(c)
    }

    private fun yaz(c: Context) {
        val d = ders
        val k = kitap
        val (anahtar, yer, bitti) = when {
            d != null -> Triple("$HAZIR${d.no}", adim.coerceAtMost(d.adimlar.lastIndex), adim > d.adimlar.lastIndex)
            k != null -> Triple("$KITAP${k.first}", sayfaNo, false)
            else -> return
        }
        vt(c, { it.yaz(anahtar, yer, bitti) })
    }

    fun cevapla(c: Context, ham: String) {
        val metin = ham.trim().take(EN_UZUN)
        val s = sorular.firstOrNull() ?: return
        if (metin.isEmpty() || !durum.soruVar) return
        ekle(Oge.Benim(metin))
        val r = DersKurali.denetle(metin, s.dogru)
        if (r.dogru) {
            dogruSayisi++
            if (deneme == 0) vt(c, { it.cevap(s.kimlik, true, bugun()) })
            ekle(Oge.Sonuc("Doğru.", listOf(s.tam to true), dogru = true, sesli = s.sesli))
            gec(c)
            return
        }
        deneme++
        if (deneme == 1) {
            yanlisSayisi++
            vt(c, { it.cevap(s.kimlik, false, bugun()) })
            // Doğru cevap hemen söylenmez: önce kural hatırlatılır, bir kez daha denenir.
            ekle(Oge.Anlatim(if (r.harfler) "Çok yaklaştın, bir hareke yanlış. ${s.aciklama} Bir daha dene." else "Olmadı. ${s.aciklama} Bir daha dene.".replace("  ", " ")))
        } else {
            ekle(Oge.Sonuc("Şöyle olacak:", if (s.dogru.size == 1 && s.tam == s.dogru[0]) r.kelimeler else listOf(s.tam to true), dogru = false, sesli = s.sesli))
            gec(c)
        }
    }

    /** "Bilmiyorum": doğrusu gösterilir, sonra yeniden sorulur. */
    fun bilmiyorum(c: Context) {
        val s = sorular.firstOrNull()?.takeIf { durum.soruVar } ?: return
        if (deneme == 0) { yanlisSayisi++; vt(c, { it.cevap(s.kimlik, false, bugun()) }) }
        ekle(Oge.Sonuc("Şöyle:", listOf(s.tam to true), dogru = false, sesli = s.sesli), Oge.Anlatim(s.aciklama).takeIf { it.metin.isNotEmpty() } ?: Oge.Anlatim("Bunu sonra yine soracağım."))
        gec(c)
    }

    private fun gec(c: Context) {
        val s = sorular.first()
        sorular = sorular.drop(1)
        durum = durum.copy(soruVar = false)
        if (kitap != null) {
            if (sorular.isNotEmpty()) surdur(c) else if (s.tekrar) sayfaAc(c) else {
                durum = durum.copy(sonraki = "Sonraki sayfa")
                Sistem.olay(c, "DERS_YAPILDI", mapOf("kitap" to 1L, "dogru" to dogruSayisi.toLong(), "yanlis" to yanlisSayisi.toLong()))
            }
            return
        }
        if (!s.tekrar) { adim++; yaz(c) }
        surdur(c)
    }

    fun sonraki(c: Context) {
        val d = ders
        if (d != null) {
            HazirDersler.hepsi.firstOrNull { it.no == d.no + 1 }?.let { dersAc(c, it) } ?: liste(c)
        } else if (kitap != null) {
            val k = kitap!!
            sifirla(k.second)
            sayfaIste(c, sayfaNo, sonra = true)
        }
    }

    // ---- Kitaptan ----

    fun kitapAc(c: Context, id: String) {
        sifirla("Arapça")
        ders = null
        durum = durum.copy(hazirlaniyor = "Sayfa açılıyor")
        val app = c.applicationContext
        val no = nesil.get()
        KutuphaneDeposu.yazici.execute {
            val r = runCatching {
                val v = KutuphaneDeposu.okuma(app)
                val ad = v.tek("SELECT title FROM book WHERE id=? AND archived_at IS NULL", id) { it.metin(0) ?: "" } ?: return@runCatching null
                val yer = DersDefteri(v).yerler().firstOrNull { it.anahtar == "$KITAP$id" }?.yer
                    ?: v.tek("SELECT page_no FROM position WHERE book_id=?", id) { it.int(0) }
                ad to yer
            }.getOrNull()
            ana.post {
                if (no != nesil.get()) return@post
                if (r == null) { durum = Durum(hata = "Kitap kütüphanede yok."); return@post }
                kitap = id to r.first
                durum = durum.copy(baslik = r.first)
                sayfaNo = r.second ?: Int.MIN_VALUE
                sayfaIste(app, sayfaNo, sonra = false)
            }
        }
    }

    private class SayfaBilgisi(val no: Int, val metin: String, val ocr: Boolean, val bosluk: DersKurali.Bosluk?)
    private var bilgi: SayfaBilgisi? = null

    /** [no] sayfası ya da ondan [sonra]ki; ders yapılacak metni ve ibaresi olmayan sayfa geçilir. */
    private fun sayfaIste(c: Context, no: Int, sonra: Boolean) {
        val app = c.applicationContext
        val k = kitap ?: return
        val is_ = nesil.get()
        durum = durum.copy(hazirlaniyor = "Sayfa açılıyor")
        KutuphaneDeposu.yazici.execute {
            val r = runCatching {
                val v = KutuphaneDeposu.okuma(app)
                val bas = if (no == Int.MIN_VALUE) -1 else v.tek("SELECT idx FROM page WHERE book_id=? AND no=? ORDER BY idx LIMIT 1", k.first, no) { it.int(0) } ?: -1
                v.sorgu("SELECT no, blocks, ocr FROM page WHERE book_id=? AND idx>=? ORDER BY idx LIMIT $BAKILAN", k.first, if (sonra) bas + 1 else bas.coerceAtLeast(0)) { Triple(it.int(0), it.metin(1) ?: "[]", it.int(2)) }
                    .asSequence().map { (n, b, o) -> SayfaMetni.cikar(b).let { m -> SayfaBilgisi(n, m, o == 1, DersKurali.bosluk(m)) } }.firstOrNull { it.bosluk != null && DersKurali.yeterli(it.metin) }
            }.onFailure { Log.e(ETIKET, "Ders sayfası okunamadı", it) }.getOrNull()
            ana.post {
                if (is_ != nesil.get()) return@post
                if (r == null) { durum = durum.copy(hazirlaniyor = null, hata = "Buradan sonra Arapça ibareli sayfa bulunamadı."); return@post }
                bilgi = r
                sayfaNo = r.no
                yaz(app)
                vt(app, { it.tekrarlar(bugun(), 20) }) { t ->
                    if (is_ == nesil.get()) tekrarSor(app, k.first, t.filter { it.startsWith("k:${k.first}:") && it != kitapKimligi(k.first, r.no) }.take(TEKRAR), is_)
                }
            }
        }
    }

    private fun kitapKimligi(id: String, no: Int) = "k:$id:$no"

    /** Bu kitabın önceki sayfalarındaki yanlışlar: soru sayfadan yeniden çıkarılır. */
    private fun tekrarSor(app: Context, id: String, t: List<String>, is_: Int) {
        if (t.isEmpty()) { sayfaAc(app); return }
        KutuphaneDeposu.yazici.execute {
            val l = t.mapNotNull { k ->
                val n = k.substringAfterLast(':').toIntOrNull() ?: return@mapNotNull null
                runCatching { KutuphaneDeposu.okuma(app).tek("SELECT blocks FROM page WHERE book_id=? AND no=?", id, n) { it.metin(0) ?: "[]" } }.getOrNull()?.let { DersKurali.bosluk(SayfaMetni.cikar(it)) }?.let { b -> Triple(k, n, b) }
            }
            ana.post {
                if (is_ != nesil.get()) return@post
                if (l.isEmpty()) { sayfaAc(app); return@post }
                sorular = l.map { (k, n, b) -> kitapSorusu(k, b, "$n. sayfadan, boşluğa hangi kelime gelir?\n${b.soru}", tekrar = true) }
                durum = durum.copy(hazirlaniyor = null)
                ekle(Oge.Anlatim("Önce geçen sefer takıldığın yer:"))
                surdur(app)
            }
        }
    }

    private fun kitapSorusu(k: String, b: DersKurali.Bosluk, yonerge: String, tekrar: Boolean) = Soru(k, listOf(b.gizli), "", b.ibare, sesli = false, tekrar = tekrar).also { yonergeler[k] = yonerge }

    private fun sayfaAc(c: Context) {
        val app = c.applicationContext
        val b = bilgi ?: return
        val k = kitap ?: return
        val is_ = nesil.get()
        ekle(Oge.Sayfa(k.first, k.second, b.no, b.ocr))
        fun sor() {
            val x = b.bosluk!!
            sorular = listOf(kitapSorusu(kitapKimligi(k.first, b.no), x, "Sayfaya bak, sonra bakmadan yaz. Boşluğa hangi kelime gelir?\n${x.soru}", tekrar = false))
            durum = durum.copy(hazirlaniyor = null)
            surdur(app)
        }
        if (Modeller.liste != null && ModelRolu.DIL !in Modeller.secili) { sor(); return }
        durum = durum.copy(hazirlaniyor = "Mim sayfayı okuyor")
        isci.execute {
            val m = runCatching { anlat(app, b.metin, is_) }.onFailure { Log.w(ETIKET, "Sayfa anlatılamadı", it) }.getOrNull()
            ana.post {
                if (is_ != nesil.get()) return@post
                m?.let { ekle(Oge.Mim(it)) }
                sor()
            }
        }
    }

    private fun anlat(app: Context, sayfa: String, is_: Int): String? {
        val k = Modeller.model(app, ModelRolu.DIL) ?: return null
        val ham = Motorlar.dil(app, k, { is_ == nesil.get() }) { m ->
            synchronized(kesilsin) {
                if (is_ != nesil.get()) return@dil ""
                m.surdur()
                yazan = m
            }
            try {
                m.yaz(DersIstemi.anlat(sayfa).map { DilModeli.Mesaj(it.first, it.second) }, 220)
            } finally {
                synchronized(kesilsin) { yazan = null }
            }
        }
        return DersIstemi.denetle(ham, sayfa)
    }

    private const val HAZIR = "hazir:"
    private const val KITAP = "kitap:"
    private const val TEKRAR = 3
    private const val EN_UZUN = 300
    /** Ders yapılacak sayfa aranırken en çok bu kadar sayfaya bakılır. */
    private const val BAKILAN = 60
    private const val ETIKET = "MehazDers"
}
