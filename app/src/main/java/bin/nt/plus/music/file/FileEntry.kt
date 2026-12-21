package bin.nt.plus.music.file

import java.io.File

data class FileEntry(
    val file: File?,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val isParent: Boolean = false,
    val isSymlink: Boolean = false,
    val linkTarget: String? = null,
) {
    val style: MimeFileTypes.Style = when {
        isSymlink -> MimeFileTypes.LINK
        isDirectory -> MimeFileTypes.FOLDER
        else -> MimeFileTypes.of(name)
    }

    val key: String get() = path

    val path: String get() = file?.absolutePath.orEmpty()
}
