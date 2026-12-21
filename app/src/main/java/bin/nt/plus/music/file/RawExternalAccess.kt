package bin.nt.plus.music.file

import android.os.Build
import android.os.Environment
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileOutputStream

object RawExternalAccess {

    private const val ZERO_WIDTH_SPACE = '\u200B'
    private const val ALIAS = "\u200BAndroid"
    private const val UNKNOWN = 0
    private const val AVAILABLE = 1
    private const val UNAVAILABLE = 2

    @Volatile
    private var probeState = UNKNOWN

    fun available(): Boolean {
        if (probeState != UNKNOWN) return probeState == AVAILABLE
        val detected = probe()
        probeState = if (detected) AVAILABLE else UNAVAILABLE
        return detected
    }

    private fun probe(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val root = runCatching { Environment.getExternalStorageDirectory() }.getOrNull() ?: return false
        val plain = runCatching { File(root, "Android").list() }.getOrNull() ?: return false
        val alias = runCatching { File(root, ALIAS).list() }.getOrNull() ?: return false
        if (!plain.contentEquals(alias)) return false
        val children = runCatching { File(root, "$ALIAS/data").listFiles() }.getOrNull() ?: return false
        return children.any { child ->
            child.isDirectory && runCatching {
                Os.access(child.path, OsConstants.X_OK)
                true
            }.getOrDefault(false)
        }
    }

    fun file(path: String): File = File(map(path))

    fun file(file: File): File = file(file.absolutePath)

    fun unmap(path: String): String = if (!available()) path else path.replace(ALIAS, "Android")

    fun map(path: String): String {
        if (!available() || path.contains(ALIAS)) return path
        val index = protectedIndex(path.replace('\\', '/')) ?: return path
        return path.substring(0, index) + ZERO_WIDTH_SPACE + path.substring(index)
    }

    private fun protectedIndex(path: String): Int? {
        for (segment in arrayOf("/Android/data", "/Android/obb")) {
            var index = path.indexOf(segment, ignoreCase = true)
            while (index >= 0) {
                val end = index + segment.length
                if (end == path.length || path[end] == '/') return index + 1
                index = path.indexOf(segment, index + 1, ignoreCase = true)
            }
        }
        return null
    }

    fun list(directory: File): List<FileEntry>? {
        val children = runCatching { file(directory).listFiles() }.getOrNull() ?: return null
        return children.map { child ->
            val link = linkTargetOf(child.path)
            FileEntry(
                file = File(directory, child.name),
                name = child.name,
                isDirectory = child.isDirectory,
                size = runCatching { child.length() }.getOrDefault(0L),
                lastModified = runCatching { child.lastModified() }.getOrDefault(0L),
                isSymlink = link != null,
                linkTarget = link,
            )
        }
    }

    fun read(path: String): ByteArray? = runCatching { file(path).readBytes() }.getOrNull()

    fun write(path: String, bytes: ByteArray): Boolean = runCatching {
        val target = file(path)
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { it.write(bytes) }
        true
    }.getOrDefault(false)

    fun mkdir(path: String): Boolean = runCatching {
        val target = file(path)
        target.mkdirs() || target.isDirectory
    }.getOrDefault(false)

    fun delete(path: String): Boolean = runCatching { file(path).deleteRecursively() }.getOrDefault(false)

    fun rename(from: String, to: String): Boolean = runCatching {
        file(from).renameTo(file(to))
    }.getOrDefault(false)

    fun exists(path: String): Boolean = runCatching { file(path).exists() }.getOrDefault(false)

    fun isDirectory(path: String): Boolean = runCatching { file(path).isDirectory }.getOrDefault(false)

    fun length(path: String): Long = runCatching { file(path).length() }.getOrDefault(0L)

    fun lastModified(path: String): Long = runCatching { file(path).lastModified() }.getOrDefault(0L)

    fun canWrite(path: String): Boolean = runCatching { file(path).canWrite() }.getOrDefault(false)

    private fun linkTargetOf(path: String): String? = try {
        val mode = Os.lstat(path).st_mode
        if ((mode and OsConstants.S_IFMT) == OsConstants.S_IFLNK) Os.readlink(path) else null
    } catch (_: Throwable) {
        null
    }
}
