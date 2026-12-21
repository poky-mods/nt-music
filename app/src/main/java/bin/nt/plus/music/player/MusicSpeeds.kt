package bin.nt.plus.music.player

import android.content.Context
import bin.nt.plus.music.R
import java.util.Locale

object MusicSpeeds {
    fun options(context: Context): List<Pair<Float, String>> {
        val values = context.resources.getStringArray(R.array.music_playback_speed_values)
        val labels = context.resources.getStringArray(R.array.music_playback_speed_entries)
        return values.indices.mapNotNull { index ->
            values[index].toFloatOrNull()?.to(labels.getOrNull(index) ?: values[index])
        }
    }

    fun label(context: Context, speed: Float): String =
        options(context).firstOrNull { it.first == speed }?.second
            ?: String.format(Locale.getDefault(), "x%.2f", speed)

    fun clamp(context: Context, speed: Float): Float {
        val values = options(context).map { it.first }
        return if (values.isEmpty()) speed else speed.coerceIn(values.min(), values.max())
    }
}
