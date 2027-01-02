package tr.mehaz.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.Log

/** Uygulamaya dışarıdan gelen istek (4.3.0, K106): simgenin kısayolları ve başka uygulamada seçilen yazı. */
data class DisIstek(val tur: Tur, val metin: String = "") {
    enum class Tur(val ad: String, val simge: Int) {
        BUL("Bul", R.mipmap.kisayol_bul),
        SOR("Sor", R.mipmap.kisayol_sor),
        KITAP("Son kitap", R.mipmap.kisayol_kitap),
    }

    companion object {
        private val BOSLUK = Regex("\\s+")
        private const val EN_UZUN = 200

        /** Yazı yalnız Bul'a gelir: başka uygulama kullanıcı adına yapay zekâya soru soramaz. */
        fun coz(tur: String?, metin: String?): DisIstek? {
            val t = Tur.entries.firstOrNull { it.name == tur } ?: return null
            return DisIstek(t, if (t == Tur.BUL) metin.orEmpty().replace(BOSLUK, " ").trim().take(EN_UZUN).trim() else "")
        }

        /** Simgeye uzun basınca çıkan kısayollar. Son kitabın adı ana ekranda görünmez. */
        fun kisayollariKur(c: Context) {
            try {
                c.getSystemService(ShortcutManager::class.java)?.dynamicShortcuts = Tur.entries.mapIndexed { i, t ->
                    ShortcutInfo.Builder(c, t.name.lowercase(java.util.Locale.ROOT)).setShortLabel(t.ad).setRank(i)
                        .setIcon(Icon.createWithResource(c, t.simge))
                        .setIntent(MainActivity.istekNiyeti(c, t).setAction(Intent.ACTION_MAIN)).build()
                }
            } catch (e: RuntimeException) {
                // Kısayol olmasa da uygulama açılır.
                Log.w("Kisayol", "Kısayollar kurulamadı", e)
            }
        }
    }
}

/** Başka uygulamada yazı seçilince çıkan "Me'haz'da ara": seçilen yazı Bul'da aranır. Ekranı yoktur. */
class AramaGirisi : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(MainActivity.istekNiyeti(this, DisIstek.Tur.BUL, intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()))
        finish()
    }
}
