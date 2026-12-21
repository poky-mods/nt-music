package bin.nt.plus.music.file

import android.net.Uri
import android.os.Environment
import java.io.File

object ProtectedStorage {

    enum class Kind(val segment: String) {
        DATA("data"),
        OBB("obb"),
    }

    fun kind(path: String): Kind? {
        val normalised = path.replace('\\', '/')
        return when {
            normalised.contains("/Android/${Kind.DATA.segment}") -> Kind.DATA
            normalised.contains("/Android/${Kind.OBB.segment}") -> Kind.OBB
            else -> null
        }
    }

    fun isProtected(path: String): Boolean = kind(path) != null

    fun root(kind: Kind): File = File(Environment.getExternalStorageDirectory(), "Android/${kind.segment}")

    fun androidRootUri(): Uri =
        Uri.parse("content://com.android.externalstorage.documents/document/primary%3AAndroid")
}
