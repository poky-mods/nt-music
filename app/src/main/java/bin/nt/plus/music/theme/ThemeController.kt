package bin.nt.plus.music.theme

import android.app.Activity
import androidx.appcompat.app.AppCompatDelegate

object ThemeController {

    fun boot() {
        val desired = ThemeManager.nightMode()
        if (AppCompatDelegate.getDefaultNightMode() != desired) {
            AppCompatDelegate.setDefaultNightMode(desired)
        }
    }

    fun apply(activity: Activity) {
        activity.setTheme(ThemeManager.selected().styleRes)
    }

    fun select(accent: AccentColor) {
        ThemeManager.setAccent(accent)
    }

    fun setFollowsSystem(follow: Boolean) {
        if (ThemeManager.followsSystem() == follow) return
        ThemeManager.setFollowsSystem(follow)
        boot()
    }
}
