package bin.nt.plus.music.theme

import android.content.Context
import android.graphics.Color
import android.os.Build
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import bin.nt.plus.music.R

enum class AccentColor(
    val key: String,
    @StringRes val label: Int,

    @ColorInt private val accent: Int,

    val dark: Boolean,

    val monet: Boolean = false,

    @ColorRes private val systemAccent: Int = 0,
) {

    DEFAULT("default", R.string.accent_default, 0xFF303030.toInt(), dark = true),

    BLACK("black", R.string.accent_black, 0xFF000000.toInt(), dark = true),

    LIGHT_GRAY("light_gray", R.string.accent_light_gray, 0xFFECECEC.toInt(), dark = false),

    BLUE("blue", R.string.accent_blue, 0xFF039BE5.toInt(), dark = true),

    DODGER_BLUE("dodger_blue", R.string.accent_dodger_blue, 0xFF1E88E5.toInt(), dark = true),

    ROYAL_BLUE("royal_blue", R.string.accent_royal_blue, 0xFF3949AB.toInt(), dark = true),

    DARK_SALMON("dark_salmon", R.string.accent_dark_salmon, 0xFFE9967A.toInt(), dark = true),

    PINK("pink", R.string.accent_pink, 0xFFED7099.toInt(), dark = true),

    PURPLE("purple", R.string.accent_purple, 0xFF6E57B0.toInt(), dark = true),

    GREEN("green", R.string.accent_green, 0xFF8EC158.toInt(), dark = true),

    DEEP_GREEN("deep_green", R.string.accent_deep_green, 0xFF43A047.toInt(), dark = true),

    TEAL("teal", R.string.accent_teal, 0xFF00897B.toInt(), dark = true),

    MONET_1("monet1", R.string.accent_monet1, 0xFF000000.toInt(), dark = true, monet = true,
        systemAccent = android.R.color.system_accent1_500),

    MONET_2("monet2", R.string.accent_monet2, 0xFF000000.toInt(), dark = true, monet = true,
        systemAccent = android.R.color.system_accent2_500),

    MONET_3("monet3", R.string.accent_monet3, 0xFF000000.toInt(), dark = true, monet = true,
        systemAccent = android.R.color.system_accent3_500),
    ;

    val styleRes: Int
        get() = when (this) {
            DEFAULT -> R.style.Theme_NtManager_Accent_Default
            BLACK -> R.style.Theme_NtManager_Accent_Black
            LIGHT_GRAY -> R.style.Theme_NtManager_Accent_LightGray
            BLUE -> R.style.Theme_NtManager_Accent_Blue
            DODGER_BLUE -> R.style.Theme_NtManager_Accent_DodgerBlue
            ROYAL_BLUE -> R.style.Theme_NtManager_Accent_RoyalBlue
            DARK_SALMON -> R.style.Theme_NtManager_Accent_DarkSalmon
            PINK -> R.style.Theme_NtManager_Accent_Pink
            PURPLE -> R.style.Theme_NtManager_Accent_Purple
            GREEN -> R.style.Theme_NtManager_Accent_Green
            DEEP_GREEN -> R.style.Theme_NtManager_Accent_DeepGreen
            TEAL -> R.style.Theme_NtManager_Accent_Teal
            MONET_1 -> R.style.Theme_NtManager_Accent_Monet1
            MONET_2 -> R.style.Theme_NtManager_Accent_Monet2
            MONET_3 -> R.style.Theme_NtManager_Accent_Monet3
        }

    @ColorInt
    fun color(context: Context): Int {
        if (systemAccent != 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { ContextCompat.getColor(context, systemAccent) }
                .getOrNull()
                ?.let { return it }
        }
        return accent
    }

    @ColorInt
    fun accentColor(context: Context): Int = color(context)

    @ColorInt
    fun swatch(context: Context): Int = color(context)

    @ColorInt
    fun onColor(context: Context): Int = onColor(color(context))

    companion object {

        val listable: List<AccentColor> = entries.filter { !it.monet }

        val monet: List<AccentColor> = entries.filter { it.monet }

        @ColorInt
        fun onColor(@ColorInt color: Int): Int =
            if (luminance(color) > 0.6) DARK_ON_ACCENT else LIGHT_ON_ACCENT

        fun isLight(@ColorInt color: Int): Boolean = luminance(color) > 0.6

        fun luminance(@ColorInt color: Int): Double {
            val r = Color.red(color) / 255.0
            val g = Color.green(color) / 255.0
            val b = Color.blue(color) / 255.0
            return 0.2126 * r + 0.7152 * g + 0.0722 * b
        }

        fun fromKey(key: String?): AccentColor =
            entries.firstOrNull { it.key == key } ?: DEFAULT

        private const val DARK_ON_ACCENT = 0xFF1B1B1B.toInt()
        private const val LIGHT_ON_ACCENT = 0xFFFFFFFF.toInt()
    }
}
