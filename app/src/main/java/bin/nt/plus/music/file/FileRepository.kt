package bin.nt.plus.music.file

import android.os.Build
import android.os.StatFs
import android.system.Os
import android.system.OsConstants
import java.io.File

object FileRepository {

    enum class Sort { NAME, SIZE, DATE, TYPE }

    fun list(
        directory: File,
        sort: Sort,
        ascending: Boolean,
        showHidden: Boolean,
    ): List<FileEntry>? {
        val protected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            ProtectedStorage.isProtected(directory.absolutePath)
        val entries = if (protected) {
            ProtectedFiles.list(directory)
        } else {
            val children = try {
                directory.listFiles()
            } catch (e: SecurityException) {
                null
            } ?: return null
            children.map(::entryOf)
        } ?: return null

        val visible = entries.filter { showHidden || !it.name.startsWith(".") }
        val comparator = comparator(sort, ascending)
        val folders = visible.filter { it.isDirectory }.sortedWith(comparator)
        val files = visible.filterNot { it.isDirectory }.sortedWith(comparator)
        return folders + files
    }

    private fun entryOf(child: File): FileEntry {
        val isDirectory = try {
            child.isDirectory
        } catch (e: SecurityException) {
            false
        }
        val linkTarget = linkTargetOf(child.absolutePath)
        return FileEntry(
            file = child,
            name = child.name,
            isDirectory = isDirectory,
            size = if (isDirectory) 0L else runCatching { child.length() }.getOrDefault(0L),
            lastModified = runCatching { child.lastModified() }.getOrDefault(0L),
            isSymlink = linkTarget != null,
            linkTarget = linkTarget,
        )
    }

    private fun linkTargetOf(path: String): String? = try {
        val mode = Os.lstat(path).st_mode
        if ((mode and OsConstants.S_IFMT) == OsConstants.S_IFLNK) {
            Os.readlink(path)
        } else {
            null
        }
    } catch (e: Throwable) {
        null
    }

    private fun comparator(sort: Sort, ascending: Boolean): Comparator<FileEntry> {
        val base: Comparator<FileEntry> = when (sort) {
            Sort.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            Sort.SIZE -> compareBy { it.size }
            Sort.DATE -> compareBy { it.lastModified }
            Sort.TYPE -> compareBy<FileEntry> { it.style.icon }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        return if (ascending) base else base.reversed()
    }

    fun freeSpace(directory: File): Long = try {
        StatFs(directory.absolutePath).availableBytes
    } catch (e: Exception) {
        -1L
    }

    fun totalSpace(directory: File): Long = try {
        StatFs(directory.absolutePath).totalBytes
    } catch (e: Exception) {
        -1L
    }
}
