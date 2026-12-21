package bin.nt.plus.music.theme

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import java.util.concurrent.CopyOnWriteArraySet

object ThemeManager {

    private const val PREFS = "nt_theme"
    private const val KEY_ACCENT = "accent_color"
    private const val KEY_FOLLOW = "theme_follows_system"
    private const val KEY_NIGHT = "theme_night"

    private lateinit var appContext: Context

    private val listeners = CopyOnWriteArraySet<(AccentColor) -> Unit>()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun prefs(): SharedPreferences =
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun selected(): AccentColor = AccentColor.fromKey(prefs().getString(KEY_ACCENT, null))

    fun accentColor(): Int = selected().color(appContext)

    fun setAccent(accent: AccentColor) {
        prefs().edit().putString(KEY_ACCENT, accent.key).apply()
        dispatch(accent)
    }

    fun followsSystem(): Boolean = prefs().getBoolean(KEY_FOLLOW, false)

    fun setFollowsSystem(follow: Boolean) {
        prefs().edit().putBoolean(KEY_FOLLOW, follow).apply()
        dispatch(selected())
    }

    fun manualNight(): Boolean = prefs().getBoolean(KEY_NIGHT, false)

    fun nightMode(): Int =
        if (followsSystem()) AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        else if (manualNight()) AppCompatDelegate.MODE_NIGHT_YES
        else AppCompatDelegate.MODE_NIGHT_NO

    fun setNightMode(night: Boolean) {
        prefs().edit()
            .putBoolean(KEY_FOLLOW, false)
            .putBoolean(KEY_NIGHT, night)
            .apply()
        dispatch(selected())
    }

    fun toggleNight(): Boolean {
        val night = !manualNight()
        setNightMode(night)
        return night
    }

    fun isNight(): Boolean {
        val mode = appContext.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    fun tileColor(kind: TileKind): Int = when {
        kind == TileKind.FOLDER -> accentColor()
        isNight() -> kind.dark
        else -> kind.light
    }

    fun glyphColor(kind: TileKind): Int = when {
        kind != TileKind.FOLDER -> 0
        AccentColor.isLight(accentColor()) -> TileKind.FOLDER_GLYPH_ON_LIGHT
        else -> 0
    }

    fun addListener(listener: (AccentColor) -> Unit) {
        listeners += listener
    }

    fun removeListener(listener: (AccentColor) -> Unit) {
        listeners -= listener
    }

    private fun dispatch(accent: AccentColor) {
        for (listener in listeners) listener(accent)
    }
}
