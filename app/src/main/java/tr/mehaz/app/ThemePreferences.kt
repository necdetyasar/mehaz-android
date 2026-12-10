package tr.mehaz.app

import android.content.Context
import tr.mehaz.app.core.designsystem.AppTheme

/** Tema seçimini cihazda saklar. (Ayarlar veritabanı gelince oraya taşınacak.) */
class ThemePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("gorunum", Context.MODE_PRIVATE)

    fun load(): AppTheme = AppTheme.fromStorageKey(prefs.getString(KEY, null))

    fun save(theme: AppTheme) {
        prefs.edit().putString(KEY, theme.storageKey).apply()
    }

    private companion object {
        const val KEY = "tema"
    }
}
