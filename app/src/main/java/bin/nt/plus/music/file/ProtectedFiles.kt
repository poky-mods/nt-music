package bin.nt.plus.music.file

import android.content.Context
import java.io.File

object ProtectedFiles {

    fun hasAccess(path: String): Boolean =
        RawExternalAccess.available() || SafAccessManager.hasGrant(path)

    fun list(directory: File): List<FileEntry>? {
        RawExternalAccess.list(directory)?.let { return it }
        if (SafAccessManager.hasGrant(directory.absolutePath)) return SafAccessManager.list(directory)
        return null
    }

    fun read(path: String): ByteArray? {
        RawExternalAccess.read(path)?.let { return it }
        if (SafAccessManager.hasGrant(path)) return SafAccessManager.read(path)
        return null
    }

    fun write(path: String, bytes: ByteArray): Boolean {
        if (RawExternalAccess.available() && RawExternalAccess.write(path, bytes)) return true
        return SafAccessManager.hasGrant(path) && SafAccessManager.write(path, bytes)
    }

    fun mkdir(path: String): Boolean {
        if (RawExternalAccess.available() && RawExternalAccess.mkdir(path)) return true
        return SafAccessManager.hasGrant(path) && SafAccessManager.mkdir(path)
    }

    fun delete(path: String): Boolean {
        if (RawExternalAccess.available() && RawExternalAccess.delete(path)) return true
        return SafAccessManager.hasGrant(path) && SafAccessManager.delete(path)
    }

    fun rename(from: String, to: String): Boolean {
        if (RawExternalAccess.available() && RawExternalAccess.rename(from, to)) return true
        return SafAccessManager.hasGrant(from) && SafAccessManager.rename(from, to)
    }

    fun exists(path: String): Boolean {
        if (RawExternalAccess.available() && RawExternalAccess.exists(path)) return true
        return SafAccessManager.hasGrant(path) && SafAccessManager.exists(path)
    }

    fun isDirectory(path: String): Boolean {
        if (RawExternalAccess.available() && RawExternalAccess.isDirectory(path)) return true
        return SafAccessManager.hasGrant(path) && SafAccessManager.isDirectory(path)
    }

    fun length(path: String): Long {
        if (RawExternalAccess.available()) return RawExternalAccess.length(path)
        if (SafAccessManager.hasGrant(path)) return SafAccessManager.length(path)
        return 0L
    }

    fun lastModified(path: String): Long {
        if (RawExternalAccess.available()) return RawExternalAccess.lastModified(path)
        if (SafAccessManager.hasGrant(path)) return SafAccessManager.lastModified(path)
        return 0L
    }

    fun canWrite(path: String): Boolean {
        if (RawExternalAccess.available() && RawExternalAccess.canWrite(path)) return true
        return SafAccessManager.hasGrant(path) && SafAccessManager.canWrite(path)
    }
}
