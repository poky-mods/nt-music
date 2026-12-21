package bin.nt.plus.music.permissions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import bin.nt.plus.music.R

class FileAccessGate(private val activity: AppCompatActivity) {

    companion object {

        private const val TAG = "FileAccessGate"

        const val REQUEST_STORAGE = 4101

        private val LEGACY_PERMISSIONS = arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )

        @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.R)
        private fun needsAllFilesAccess(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

        @JvmStatic
        fun isGranted(context: Context): Boolean = if (needsAllFilesAccess()) {
            Environment.isExternalStorageManager()
        } else {
            LEGACY_PERMISSIONS.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        }
    }

    fun interface OnAccessChanged {
        fun onAccessChanged(granted: Boolean)
    }

    var onAccessChanged: OnAccessChanged? = null

    private var lastGranted: Boolean? = null

    private var dialog: AlertDialog? = null

    private var awaitingSettings = false

    private fun publish() {
        val granted = isGranted(activity)
        if (lastGranted == granted) return
        lastGranted = granted
        onAccessChanged?.onAccessChanged(granted)
    }

    fun onResume() {
        publish()
        if (!awaitingSettings) return
        awaitingSettings = false
        if (!isGranted(activity)) showRequestDialog()
    }

    fun onRequestPermissionsResult(requestCode: Int): Boolean {
        if (requestCode != REQUEST_STORAGE) return false
        publish()
        return true
    }

    fun requestIfRequired() {
        if (isGranted(activity)) return
        showRequestDialog()
    }

    fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }

    fun detach() {
        onAccessChanged = null
        dismiss()
    }

    private fun showRequestDialog() {
        dismiss()

        val message = activity.getString(
            if (needsAllFilesAccess()) {
                R.string.permission_message_all_files
            } else {
                R.string.permission_message_legacy
            },
            activity.getString(R.string.app_name),
        )

        dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.permission_title)
            .setMessage(message)
            .setPositiveButton(R.string.permission_ok) { _, _ -> grant() }
            .setNegativeButton(R.string.permission_cancel, null)
            .create()
        dialog?.show()
    }

    private fun grant() {
        if (!needsAllFilesAccess()) {
            ActivityCompat.requestPermissions(activity, LEGACY_PERMISSIONS, REQUEST_STORAGE)
            return
        }

        awaitingSettings = openAllFilesSettings()
        if (!awaitingSettings) {
            Toast.makeText(activity, R.string.permission_settings_missing, Toast.LENGTH_LONG).show()
        }
    }

    private fun openAllFilesSettings(): Boolean {
        val packageUri = Uri.fromParts("package", activity.packageName, null)
        val targets = listOf(

            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),

            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
        )

        for (target in targets) {
            try {
                activity.startActivity(target)
                return true
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No activity handles " + target.action, e)
            } catch (e: SecurityException) {
                Log.w(TAG, "Not allowed to open " + target.action, e)
            }
        }
        return false
    }
}
