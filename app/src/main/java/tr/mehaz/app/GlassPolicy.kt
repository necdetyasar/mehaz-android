package tr.mehaz.app

/** Camın neden kapalı olduğu (TASARIM.md 5 "Opak yüzeye geçiş"). */
enum class GlassBlocker {
    NONE,
    USER_OFF,
    POWER_SAVE,
    THERMAL,
}

object GlassPolicy {
    /** android.os.PowerManager.THERMAL_STATUS_MODERATE: bu ve üstünde cam kapanır. */
    const val THERMAL_LIMIT = 2

    fun blocker(userEnabled: Boolean, powerSave: Boolean, thermalStatus: Int): GlassBlocker = when {
        !userEnabled -> GlassBlocker.USER_OFF
        powerSave -> GlassBlocker.POWER_SAVE
        thermalStatus >= THERMAL_LIMIT -> GlassBlocker.THERMAL
        else -> GlassBlocker.NONE
    }

    /** Ayar satırında gösterilen açıklama; kullanıcı kapattıysa açıklama yok. */
    fun explanation(blocker: GlassBlocker): String? = when (blocker) {
        GlassBlocker.POWER_SAVE -> "Pil tasarrufu açık; cam geçici olarak kapalı."
        GlassBlocker.THERMAL -> "Telefon ısındı; cam geçici olarak kapalı."
        GlassBlocker.NONE, GlassBlocker.USER_OFF -> null
    }
}
