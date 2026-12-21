package bin.nt.plus.music.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {

    private val UNITS = arrayOf("B", "KB", "MB", "GB", "TB")

    fun size(bytes: Long): String {
        if (bytes < 0) return "—"
        if (bytes < 1024) return "$bytes B"

        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < UNITS.lastIndex) {
            value /= 1024
            unit++
        }

        return if (value >= 100) {
            String.format(Locale.US, "%.0f %s", value, UNITS[unit])
        } else {
            String.format(Locale.US, "%.1f %s", value, UNITS[unit])
        }
    }

    private val DATE = SimpleDateFormat("yy-MM-dd HH:mm", Locale.US)

    fun date(millis: Long): String = synchronized(DATE) { DATE.format(Date(millis)) }
}
