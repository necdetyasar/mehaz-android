package tr.mehaz.app.ses

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import tr.mehaz.app.core.database.sohbet.SohbetGecmisi
import tr.mehaz.app.mim.KonusServisi
import tr.mehaz.app.mim.ModelRolu

/**
 * Sesli konuşma (3.4.0, K90): kullanıcı susunca sözü Mim'e gider, cevap yazıldıkça cümle cümle okunur. Mikrofon ve
 * hoparlör aynı anda açık olmaz; Mim bitirince mikrofon kendiliğinden açılmaz, kullanıcı dokunur (GUVENLIK.md).
 */
object SesliKonusma {
    enum class Hal(val ad: String) { BEKLIYOR("Dokun, konuş"), DINLIYOR("Dinliyor"), YAZIYOR("Yazıyor"), DUSUNUYOR("Düşünüyor"), OKUYOR("Susturmak için dokun") }

    var acik by mutableStateOf(false)
        private set
    private var bekliyor by mutableStateOf(false)
    private var okuma: Seslendirici.Okuma? = null
    /** Son söylenen söz; ekranda görünür. */
    var soz by mutableStateOf("")
        private set
    var hata by mutableStateOf<String?>(null)
        private set
    /** Cevap düğmeli kart (112, Sor): yazı ekranına dönülür. */
    var yaziyaDon by mutableStateOf(false)
        private set

    val hal: Hal
        get() = when {
            Dinleyici.sahip == this && Dinleyici.hal == Dinleyici.Hal.DINLIYOR -> Hal.DINLIYOR
            Dinleyici.sahip == this -> Hal.YAZIYOR
            Seslendirici.okunan == this && !Seslendirici.hazirlaniyor -> Hal.OKUYOR
            bekliyor || Seslendirici.okunan == this -> Hal.DUSUNUYOR
            else -> Hal.BEKLIYOR
        }

    fun ac() { acik = true; soz = ""; hata = null; yaziyaDon = false }

    /** Ekrandan çıkılınca: mikrofon kapanır, süren okuma [sus] ise susar. */
    fun kapat(sus: Boolean) {
        acik = false
        Dinleyici.iptal(this)
        if (sus) kes()
    }

    /** Uygulamadan çıkıldı: hepsi durur, ekran bekler. */
    fun dur() {
        if (!acik) return
        Dinleyici.iptal(this)
        kes()
    }

    private fun kes() {
        val b = bekliyor
        bekliyor = false
        okuma = null
        if (Seslendirici.okunan == this) Seslendirici.sus()
        if (b) KonusServisi.durdur()
    }

    /** Daireye dokunuldu. */
    fun dokun(c: Context) {
        when (hal) {
            Hal.DINLIYOR -> Dinleyici.bitir()
            Hal.YAZIYOR -> {}
            else -> { kes(); dinle(c) }
        }
    }

    fun dinle(c: Context) {
        val app = c.applicationContext
        // Yazılmakta olan cevap varsa önce o durur; yoksa yeni söz sıraya giremez.
        KonusServisi.durdur()
        hata = null
        soz = ""
        Dinleyici.basla(app, ModelRolu.DINLEME, this, kendiBitsin = true) { s, h ->
            if (!acik) return@basla
            hata = h
            soz = SesMetni.birlestir("", s)
            if (h != null || soz.isBlank()) return@basla
            if (SesMetni.bitirMi(soz)) { yaziyaDon = true; return@basla }
            bekliyor = true
            okuma = Seslendirici.basla(app, this) { tamam ->
                // Okuma kesildiyse (telefon çaldı, hata) kalan cevap yazıya tamamlanır, okunmaz.
                okuma = null
                if (!tamam) hata = Seslendirici.hata
            }
            KonusServisi.gonder(app, soz)
        }
    }

    /** Mim'in durumu değiştikçe ekran çağırır. */
    fun izle(d: KonusServisi.Durum) {
        if (!bekliyor) return
        val y = d.yazilan
        if (y != null) { okuma?.ver(y, false); return }
        val son = d.mesajlar.lastOrNull()
        if (son?.rol == SohbetGecmisi.Rol.MODEL) {
            bekliyor = false
            okuma?.ver(son.metin, true)
            if (son.etiket == KonusServisi.SOR || son.etiket == KonusServisi.IS || son.etiket.startsWith(KonusServisi.AGIR)) yaziyaDon = true
        } else if (d.hata != null) {
            bekliyor = false
            hata = d.hata
            okuma?.let { okuma = null; Seslendirici.sus() }
        }
    }
}
