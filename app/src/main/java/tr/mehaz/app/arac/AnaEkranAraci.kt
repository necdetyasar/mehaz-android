package tr.mehaz.app.arac

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import tr.mehaz.app.MainActivity
import tr.mehaz.app.R
import tr.mehaz.app.core.database.ezber.Ezber
import tr.mehaz.app.core.database.kitap.Kitaplik
import tr.mehaz.app.ezber.EzberDefteri
import tr.mehaz.app.kutuphane.KutuphaneDeposu

/**
 * Ana ekran aracı (3.6.0, K93): bugünün ezberi ve kalınan kitap; dokununca orası açılır. Kullanıcı kendisi ekler. Mim'in
 * konuşmaları ve hafızası burada hiç görünmez.
 */
class AnaEkranAraci : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val bekle = goAsync()
        ciz(context.applicationContext) { bekle.finish() }
    }

    companion object {
        private fun bilesen(c: Context) = ComponentName(c, AnaEkranAraci::class.java)

        /** Araç ana ekranda yoksa hiçbir iş yapılmaz. */
        fun guncelle(c: Context) {
            val app = c.applicationContext
            if (runCatching { AppWidgetManager.getInstance(app)?.getAppWidgetIds(bilesen(app)) }.getOrNull()?.isNotEmpty() == true) ciz(app) {}
        }

        fun eklenebilir(c: Context): Boolean = AppWidgetManager.getInstance(c)?.isRequestPinAppWidgetSupported == true

        /** Telefonun kendi "ana ekrana ekle" penceresi açılır. */
        fun ekle(c: Context): Boolean = runCatching { AppWidgetManager.getInstance(c).requestPinAppWidget(bilesen(c), null, null) }.getOrDefault(false)

        private fun ciz(app: Context, bitti: () -> Unit) = KutuphaneDeposu.yazici.execute {
            try {
                val vt = KutuphaneDeposu.okuma(app)
                val b = EzberDefteri.bugun()
                val e = Ezber(vt)
                val ezber = AracMetni.ezber(e.gun(b, EzberDefteri.ESKI_SINIR), e.liste().isEmpty(), b)
                val kitap = AracMetni.kitap(Kitaplik(vt).liste())
                val v = RemoteViews(app.packageName, R.layout.ana_ekran_araci)
                fun satir(kok: Int, baslik: Int, alt: Int, s: AracMetni.Satir?, niyet: Intent, kod: Int) {
                    v.setViewVisibility(kok, if (s == null) View.GONE else View.VISIBLE)
                    if (s == null) return
                    v.setTextViewText(baslik, s.baslik)
                    v.setTextViewText(alt, s.alt.orEmpty())
                    v.setViewVisibility(alt, if (s.alt == null) View.GONE else View.VISIBLE)
                    v.setOnClickPendingIntent(kok, PendingIntent.getActivity(app, kod, niyet, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                }
                satir(R.id.arac_ezber, R.id.arac_ezber_baslik, R.id.arac_ezber_alt, ezber, MainActivity.ezberNiyeti(app, false), KOD)
                // İkisi de boşsa araç boş kalmasın: uygulamayı açan tek satır.
                satir(
                    R.id.arac_kitap, R.id.arac_kitap_baslik, R.id.arac_kitap_alt,
                    kitap?.second ?: AracMetni.Satir("Me'haz", "Bir kitap aç").takeIf { ezber == null },
                    kitap?.let { MainActivity.kitapNiyeti(app, it.first) } ?: MainActivity.acNiyeti(app), KOD + 1,
                )
                AppWidgetManager.getInstance(app).updateAppWidget(bilesen(app), v)
            } catch (t: Throwable) {
                Log.e("MehazArac", "Ana ekran aracı yenilenemedi", t)
            } finally {
                bitti()
            }
        }

        private const val KOD = 360
    }
}
