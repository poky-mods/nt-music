package bin.nt.plus.music.file

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import bin.nt.plus.music.R
import bin.nt.plus.music.theme.TileKind

object MimeFileTypes {

    class Style(
        @DrawableRes val icon: Int,
        @ColorRes val color: Int,
        val mime: String,
        vararg val extensions: String,
    ) {

        val kind: TileKind
            get() = when (color) {
                R.color.file_folder -> TileKind.FOLDER
                R.color.type_apk -> TileKind.APK
                R.color.type_apks -> TileKind.APKS
                R.color.type_compress -> TileKind.ARCHIVE
                R.color.type_audio -> TileKind.AUDIO
                R.color.type_video -> TileKind.VIDEO
                R.color.type_image -> TileKind.IMAGE
                R.color.type_text, R.color.type_code, R.color.type_xml,
                R.color.type_script, R.color.file_txt, R.color.file_json,
                -> TileKind.TEXT
                R.color.type_dex -> TileKind.DEX
                R.color.type_arsc, R.color.file_arsc -> TileKind.ARSC
                R.color.type_database -> TileKind.DATABASE
                R.color.type_class -> TileKind.CLASS
                R.color.type_font -> TileKind.FONT
                R.color.type_key, R.color.type_xls -> TileKind.KEY
                R.color.type_html, R.color.file_html -> TileKind.HTML
                R.color.type_mtp -> TileKind.MTP
                R.color.type_ppt -> TileKind.PPT
                R.color.type_pdf, R.color.file_pdf -> TileKind.PDF
                else -> TileKind.BINARY
            }
    }

    private val styles = ArrayList<Style>()
    private val lookup = HashMap<String, Style>()

    private fun style(
        @DrawableRes icon: Int,
        @ColorRes color: Int,
        mime: String,
        vararg extensions: String,
    ): Style {
        val style = Style(icon, color, mime, *extensions)
        styles += style
        for (extension in extensions) lookup[extension.lowercase()] = style
        return style
    }

    val FOLDER = style(R.drawable.ic_type_folder, R.color.file_folder, "")

    val FILE = style(
        R.drawable.ic_type_file, R.color.type_file, "application/octet-stream",
        ".torrent",
    )

    val TEXT = style(
        R.drawable.ic_type_text, R.color.type_text, "text/plain",
        ".iml", ".mtd", ".mtl", ".mtsx", ".m3u", ".mf", ".md", ".markdown", ".sf", ".txt",
        ".log", ".css", ".cfg", ".ini", ".conf", ".prop", ".json", ".properties",
    )

    val SUBTITLE = style(
        R.drawable.ic_type_text, R.color.type_text, "text/plain",
        ".ass", ".ssa", ".srt", ".vtt", ".ttml",
    )

    val DOCUMENT = style(
        R.drawable.ic_type_text, R.color.type_text, "application/msword",
        ".doc", ".docx",
    )

    val XML = style(
        R.drawable.ic_type_xml, R.color.type_xml, "text/xml",
        ".xml", ".kml", ".plist",
    )

    val CODE = style(
        R.drawable.ic_type_code, R.color.type_code, "text/plain",
        ".c", ".h", ".js", ".cc", ".go", ".bat", ".cpp", ".hpp", ".cs", ".smali", ".yml", ".yaml",
        ".rs", ".bash_history", ".gradle", ".gradle.kts", "gradle.kts",
    )

    val SCRIPT = style(
        R.drawable.ic_type_script, R.color.type_script, "application/x-sh",
        ".sh", ".rc", ".zshrc", ".bashrc",
    )

    val PYTHON = style(R.drawable.ic_type_py, R.color.type_text, "text/plain", ".py")

    val KOTLIN = style(R.drawable.ic_type_kt, R.color.type_text, "text/plain", ".kt")

    val LUA = style(R.drawable.ic_type_lua, R.color.type_text, "text/plain", ".lua")

    val PHP = style(R.drawable.ic_type_php, R.color.type_text, "text/plain", ".php")

    val JAVA = style(R.drawable.ic_type_java, R.color.type_text, "text/plain", ".java")

    val CLASS = style(
        R.drawable.ic_type_java, R.color.type_class, "application/octet-stream", ".class",
    )

    val JAR = style(
        R.drawable.ic_type_java, R.color.type_compress, "application/java-archive", ".jar",
    )

    val IMAGE = style(
        R.drawable.ic_type_image, R.color.type_image, "image/png",
        ".jpeg", ".jpg", ".jfif", ".bmp", ".gif", ".ico", ".png", ".webp", ".heic", ".heif",
        ".9.png", ".tga", ".dng", ".svg",
    )

    val AUDIO = style(
        R.drawable.ic_type_audio, R.color.type_audio, "audio/mpeg",
        ".m4a", ".m4b", ".m4p", ".mp2", ".mp3", ".mpga", ".ogg", ".opus", ".wav", ".wma", ".flac",
        ".amr", ".mid", ".midi", ".oga", ".aac", ".rpm", ".weba",
    )

    val VIDEO = style(
        R.drawable.ic_type_video, R.color.type_video, "video/mp4",
        ".3gp", ".asf", ".avi", ".mp4", ".mpe", ".mpeg", ".mpg", ".mpg4", ".m4u", ".m3u8", ".m4v",
        ".mov", ".rmvb", ".wmv", ".3gpp", ".flv", ".ogv", ".mkv", ".dv", ".webm", ".ts-movie",
    )

    val ARCHIVE = style(
        R.drawable.ic_type_archive, R.color.type_compress, "application/zip",
        ".zip", ".aab", ".mtz", ".hwt", ".bds", ".7z", ".deb", ".arj", ".cab", ".chm", ".cpio",
        ".iso", ".lzh", ".lzma", ".rar", ".wim", ".xar", ".ntfs", ".udf", ".z", ".zl", ".zli",
        ".zlib", ".tar", ".gz", ".tar.gz", ".tgz", ".taz", ".xz", ".tar.xz", ".txz", ".zst",
        ".zstd", ".tar.zst", ".tar.zstd", ".bz2", ".tar.bz2", ".tbz2", ".tbz", ".lz4", ".tar.lz4",
    )

    val APK = style(
        R.drawable.ic_type_apk, R.color.type_apk, "application/vnd.android.package-archive",
        ".apk", ".apk.1", ".apex",
    )

    val APKS = style(
        R.drawable.ic_type_apk, R.color.type_apks, "application/vnd.android.package-archives",
        ".apks", ".xapk", ".apkm", ".apk+",
    )

    val DEX = style(
        R.drawable.ic_type_code, R.color.type_dex, "application/octet-stream", ".dex",
    )

    val OAT = style(
        R.drawable.ic_type_code, R.color.type_dex, "application/oat", ".odex", ".oat",
    )

    val ARSC = style(
        R.drawable.ic_type_arsc, R.color.type_arsc, "application/octet-stream", ".arsc",
    )

    val DATABASE = style(
        R.drawable.ic_type_database, R.color.type_database, "application/vnd.sqlite3",
        ".db", ".sqlite", ".sqlite3",
    )

    val FONT = style(
        R.drawable.ic_type_font, R.color.type_font, "application/x-font-ttf",
        ".ttf", ".ttc", ".otf", ".woff",
    )

    val KEY = style(
        R.drawable.ic_type_key, R.color.type_key, "application/jks",
        ".bks", ".jks", ".keystore",
    )

    val MTP = style(
        R.drawable.ic_type_mtp, R.color.type_mtp, "application/mt-plugin", ".mtp",
    )

    val HTML = style(
        R.drawable.ic_type_html, R.color.type_html, "text/html",
        ".htm", ".html", ".xhtml", ".shtml", ".mhtml", ".mht",
    )

    val PDF = style(R.drawable.ic_type_pdf, R.color.type_pdf, "application/pdf", ".pdf")

    val PPT = style(
        R.drawable.ic_type_ppt, R.color.type_ppt, "application/vnd.ms-powerpoint",
        ".ppt", ".pptx",
    )

    val XLS = style(
        R.drawable.ic_type_xls, R.color.type_xls, "application/vnd.ms-excel",
        ".xls", ".xlsx", ".csv",
    )

    val COMPARE = style(
        R.drawable.ic_type_compare, R.color.type_key, "application/octet-stream", ".mtcr",
    )

    val LINK = style(R.drawable.ic_type_link, R.color.file_link, "")

    fun of(fileName: String): Style {
        val lower = fileName.lowercase()

        lookup[lower]?.let { return it }

        var dot = lower.indexOf('.')
        while (dot >= 0) {
            lookup[lower.substring(dot)]?.let { return it }
            dot = lower.indexOf('.', dot + 1)
        }
        return FILE
    }

    fun all(): List<Style> = styles
}
