package bin.nt.plus.music.ui

import android.graphics.drawable.Drawable
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Menu
import androidx.annotation.ColorInt
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.WindowCompat
import bin.nt.plus.music.theme.AccentColor
import bin.nt.plus.music.theme.ThemeController
import bin.nt.plus.music.theme.ThemeManager

abstract class BaseActivity : AppCompatActivity() {

    enum class ToolbarRole {

        MAIN,

        SECONDARY,
    }

    private class Chrome {
        var role: ToolbarRole = ToolbarRole.SECONDARY
        var navigationIcon: Drawable? = null
        var overflowIcon: Drawable? = null
        val menuIcons = LinkedHashMap<Int, Drawable>()
    }

    private val toolbars = LinkedHashMap<Toolbar, Chrome>()

    protected val mainToolbar: Toolbar?
        get() = toolbars.entries.firstOrNull { it.value.role == ToolbarRole.MAIN }?.key

    protected val accentColor: Int
        get() = ThemeManager.accentColor()

    protected val onAccentColor: Int
        get() = AccentColor.onColor(accentColor)

    private val accentWatcher: (AccentColor) -> Unit = { repaintChrome() }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeController.apply(this)
        super.onCreate(savedInstanceState)
    }

    override fun onStart() {
        super.onStart()
        ThemeManager.addListener(accentWatcher)

        repaintChrome()
    }

    override fun onResume() {
        super.onResume()
        refreshAccentContent()
    }

    override fun onStop() {
        ThemeManager.removeListener(accentWatcher)
        super.onStop()
    }

    protected open fun refreshAccentContent() {
    }

    protected fun setMainToolbar(toolbar: Toolbar) {
        setSupportActionBar(toolbar)
        track(toolbar, ToolbarRole.MAIN)
    }

    protected fun registerToolbar(toolbar: Toolbar) {
        track(toolbar, ToolbarRole.SECONDARY)
    }

    fun applyAccent(accent: AccentColor) {
        if (ThemeManager.selected() == accent) return
        ThemeController.select(accent)
        if (!isFinishing) recreate()
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        repaintToolbars()
        return super.onPrepareOptionsMenu(menu)
    }

    private fun track(toolbar: Toolbar, role: ToolbarRole) {
        val chrome = toolbars.getOrPut(toolbar) { Chrome() }

        if (role == ToolbarRole.MAIN || chrome.role != ToolbarRole.MAIN) chrome.role = role
        paint(toolbar, chrome)
    }

    private fun repaintChrome() {
        repaintToolbars()
        tintSystemBars()
    }

    private fun repaintToolbars() {
        for ((toolbar, chrome) in toolbars) paint(toolbar, chrome)
    }

    private fun paint(toolbar: Toolbar, chrome: Chrome) {
        val accent = ThemeManager.accentColor()
        val onAccent = AccentColor.onColor(accent)

        toolbar.setBackgroundColor(accent)
        toolbar.setTitleTextColor(onAccent)
        toolbar.setSubtitleTextColor(onAccent)

        val navigation = chrome.navigationIcon ?: toolbar.navigationIcon
        if (navigation != null) {
            chrome.navigationIcon = navigation
            toolbar.navigationIcon = painted(navigation, ColorStateList.valueOf(onAccent))
        }

        val overflow = chrome.overflowIcon ?: toolbar.overflowIcon
        if (overflow != null) {
            chrome.overflowIcon = overflow
            toolbar.overflowIcon = painted(overflow, ColorStateList.valueOf(onAccent))
        }

        val menu = toolbar.menu
        for (index in 0 until menu.size()) {
            val item = menu.getItem(index)
            val icon = chrome.menuIcons[item.itemId]
                ?: item.icon?.also { chrome.menuIcons[item.itemId] = it }
                ?: continue
            item.icon = painted(icon, ColorStateList.valueOf(onAccent))
        }

        val present = (0 until menu.size()).mapTo(HashSet()) { menu.getItem(it).itemId }
        chrome.menuIcons.keys.retainAll(present)
    }

    private fun tintSystemBars() {
        val accent = ThemeManager.accentColor()
        @Suppress("DEPRECATION")
        window.statusBarColor = accent
        WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightStatusBars = AccentColor.isLight(accent)
    }

    private fun painted(source: Drawable?, tint: ColorStateList?): Drawable? {
        val drawable = source?.mutate() ?: return null
        DrawableCompat.setTintList(drawable, tint)
        return drawable
    }
}
