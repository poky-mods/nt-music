package bin.nt.plus.music.file

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.documentfile.provider.DocumentFile
import java.io.File

object SafAccessManager {

    private const val PREFS = "nt_saf_grants"
    private lateinit var context: Context
    private lateinit var prefs: android.content.SharedPreferences

    fun init(context: Context) {
        this.context = context.applicationContext
        prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    fun treeIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        .putExtra("android.provider.extra.INITIAL_URI", ProtectedStorage.androidRootUri())
        .addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )

    fun register(uri: Uri): String? {
        val root = rootPath(uri) ?: return null
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        prefs.edit().putString(root, uri.toString()).apply()
        return root
    }

    fun hasGrant(path: String): Boolean = grantFor(path) != null

    fun grantFor(path: String): Uri? {
        if (!::prefs.isInitialized) return null
        val normalised = path.replace('\\', '/')
        return prefs.all.values.filterIsInstance<String>()
            .mapNotNull { value -> runCatching { Uri.parse(value) }.getOrNull() }
            .mapNotNull { uri -> rootPath(uri)?.let { it to uri } }
            .filter { (root, _) -> normalised == root || normalised.startsWith("$root/") }
            .maxByOrNull { (root, _) -> root.length }
            ?.second
    }

    fun rootPath(uri: Uri): String? {
        val id = runCatching { android.provider.DocumentsContract.getTreeDocumentId(uri) }
            .getOrNull() ?: return null
        val parts = id.split(':', limit = 2)
        if (parts.size != 2 || parts[0] != "primary") return null
        val relative = parts[1].trim('/')
        if (relative.isEmpty()) return null
        return File(Environment.getExternalStorageDirectory(), relative).absolutePath.replace('\\', '/')
    }

    fun list(directory: File): List<FileEntry>? {
        val doc = documentFor(directory.absolutePath)?.takeIf { it.isDirectory } ?: return null
        val entries = ArrayList<FileEntry>()
        for (child in doc.listFiles()) {
            val name = child.name ?: continue
            entries += FileEntry(
                file = File(directory, name),
                name = name,
                isDirectory = child.isDirectory,
                size = runCatching { child.length() }.getOrDefault(0L),
                lastModified = runCatching { child.lastModified() }.getOrDefault(0L),
            )
        }
        return entries
    }

    fun read(path: String): ByteArray? = documentFor(path)?.let { doc ->
        runCatching { context.contentResolver.openInputStream(doc.uri)?.use { it.readBytes() } }.getOrNull()
    }

    fun write(path: String, bytes: ByteArray): Boolean {
        val doc = documentFor(path)
        if (doc != null && doc.isFile) {
            return runCatching {
                val stream = context.contentResolver.openOutputStream(doc.uri) ?: return false
                stream.use { it.write(bytes) }
                true
            }.getOrDefault(false)
        }
        val parent = File(path).parentFile ?: return false
        val parentDoc = documentFor(parent.absolutePath) ?: return false
        val name = File(path).name
        return runCatching {
            val created = doc ?: parentDoc.createFile("application/octet-stream", name) ?: return false
            val stream = context.contentResolver.openOutputStream(created.uri) ?: return false
            stream.use { it.write(bytes) }
            true
        }.getOrDefault(false)
    }

    fun mkdir(path: String): Boolean {
        if (documentFor(path)?.isDirectory == true) return true
        val parent = File(path).parentFile ?: return false
        val parentDoc = documentFor(parent.absolutePath) ?: return false
        return runCatching { parentDoc.createDirectory(File(path).name) != null }.getOrDefault(false)
    }

    fun delete(path: String): Boolean = documentFor(path)?.let { runCatching { it.delete() }.getOrDefault(false) } ?: false

    fun rename(from: String, to: String): Boolean =
        documentFor(from)?.let { runCatching { it.renameTo(File(to).name) }.getOrDefault(false) } ?: false

    fun exists(path: String): Boolean = documentFor(path) != null

    fun isDirectory(path: String): Boolean = documentFor(path)?.isDirectory == true

    fun length(path: String): Long = documentFor(path)?.let { runCatching { it.length() }.getOrDefault(0L) } ?: 0L

    fun lastModified(path: String): Long =
        documentFor(path)?.let { runCatching { it.lastModified() }.getOrDefault(0L) } ?: 0L

    fun canWrite(path: String): Boolean = documentFor(path)?.canWrite() == true

    private fun documentFor(path: String): DocumentFile? {
        val uri = grantFor(path) ?: return null
        val root = rootPath(uri) ?: return null
        var doc = DocumentFile.fromTreeUri(context, uri) ?: return null
        val relative = path.replace('\\', '/').removePrefix(root).trim('/')
        if (relative.isEmpty()) return doc
        for (segment in relative.split('/')) {
            doc = doc.findFile(segment) ?: return null
        }
        return doc
    }
}
