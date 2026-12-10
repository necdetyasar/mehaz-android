package tr.mehaz.app

import android.content.Context
import tr.mehaz.app.core.designsystem.AppTheme

/** Görünüm tercihleri (tema, cam). Cihazda saklanır; ayar veritabanı gelince oraya taşınacak. */
class AppearancePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("gorunum", Context.MODE_PRIVATE)

    fun loadTheme(): AppTheme = AppTheme.fromStorageKey(prefs.getString(KEY_THEME, null))

    fun saveTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.storageKey).apply()
    }

    /** Cam varsayılan olarak açık. */
    fun loadGlass(): Boolean = prefs.getBoolean(KEY_GLASS, true)

    fun saveGlass(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLASS, enabled).apply()
    }

    private companion object {
        const val KEY_THEME = "tema"
        const val KEY_GLASS = "cam"
    }
}
