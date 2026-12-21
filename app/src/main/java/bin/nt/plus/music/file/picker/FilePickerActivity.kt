package bin.nt.plus.music.file.picker

import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.text.InputType
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import bin.nt.plus.music.R
import bin.nt.plus.music.databinding.ActivityFilePickerBinding
import bin.nt.plus.music.file.FilePane
import bin.nt.plus.music.file.ProtectedFiles
import bin.nt.plus.music.file.SafAccessManager
import bin.nt.plus.music.permissions.FileAccessGate
import bin.nt.plus.music.ui.BaseActivity
import java.io.File

class FilePickerActivity : BaseActivity(), FilePane.Listener {

    companion object {
        const val EXTRA_START_PATH = "bin.nt.plus.file.picker.START_PATH"
        const val EXTRA_PATH = "bin.nt.plus.file.picker.PATH"
    }

    private lateinit var binding: ActivityFilePickerBinding
    private lateinit var pane: FilePane
    private lateinit var fileAccessGate: FileAccessGate

    private var hasResumed = false
    private var pendingProtectedAccess: Pair<String, (Boolean) -> Unit>? = null

    private val safLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val pending = pendingProtectedAccess
        pendingProtectedAccess = null
        val uri = result.data?.data
        if (result.resultCode == RESULT_OK && uri != null) {
            SafAccessManager.register(uri)
            pending?.second?.invoke(true)
        } else {
            pending?.second?.invoke(false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SafAccessManager.init(this)

        binding = ActivityFilePickerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val toolbar = findViewById<Toolbar>(R.id.file_picker_toolbar)
        setMainToolbar(toolbar)
        toolbar.setNavigationIcon(R.drawable.ic_close)
        toolbar.setNavigationOnClickListener { finish() }
        supportActionBar?.title = getString(R.string.file_picker_pick_title)

        pane = FilePane(this, largeRows = true, pickMode = true, onPick = ::onFilePicked)
        pane.listener = this
        binding.filePickerPane.addView(
            pane,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        binding.filePickerBottomBar.setOnItemSelectedListener { item -> handleBottomAction(item.itemId) }
        for (index in 0 until binding.filePickerBottomBar.menu.size()) {
            val item = binding.filePickerBottomBar.menu.getItem(index)
            item.isCheckable = false
            item.isVisible = item.itemId != R.id.nav_swap
        }
        binding.filePickerBottomBar.setBackgroundColor(
            ContextCompat.getColor(this, R.color.surface),
        )

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (pane.canGoUp) pane.up() else finish()
            }
        })

        val start = intent?.getStringExtra(EXTRA_START_PATH)?.let(::File)?.takeIf { it.isDirectory }
            ?: defaultStartDirectory()
        if (savedInstanceState != null) {
            savedInstanceState.getBundle("pickerPane")?.let(pane::restoreState)
        } else {
            pane.openRoot(start)
        }
        renderChrome()

        fileAccessGate = FileAccessGate(this)
        fileAccessGate.onAccessChanged = FileAccessGate.OnAccessChanged { granted ->
            pane.setStorageAccess(granted)
        }
        fileAccessGate.requestIfRequired()
    }

    private fun defaultStartDirectory(): File {
        val shared = @Suppress("DEPRECATION") Environment.getExternalStorageDirectory()
        return if (shared != null && shared.absolutePath.isNotEmpty()) {
            shared
        } else {
            File("/storage/emulated/0")
        }
    }

    private fun onFilePicked(file: File) {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_PATH, file.absolutePath))
        finish()
    }

    private fun handleBottomAction(itemId: Int): Boolean {
        when (itemId) {
            R.id.nav_back -> pane.back()
            R.id.nav_forward -> pane.forward()
            R.id.nav_new -> createFolder()
            R.id.nav_up -> pane.up()
            else -> return false
        }
        return true
    }

    private fun createFolder() {
        val directory = pane.currentDirectory ?: return
        val input = EditText(this).apply {
            hint = getString(R.string.file_picker_new_folder)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.file_picker_new_folder)
            .setView(input)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
            .apply {
                show()
                getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val name = input.text?.toString()?.trim().orEmpty()
                    if (name.isEmpty() || name.contains('/')) {
                        input.error = getString(R.string.file_picker_name_invalid)
                        return@setOnClickListener
                    }
                    val target = File(directory, name)
                    val created = ProtectedFiles.mkdir(target.absolutePath) || target.mkdirs()
                    dismiss()
                    Toast.makeText(
                        this@FilePickerActivity,
                        if (created) R.string.file_picker_folder_created
                        else R.string.file_picker_folder_failed,
                        Toast.LENGTH_SHORT,
                    ).show()
                    if (created) pane.refresh()
                }
            }
    }

    private fun renderChrome() {
        supportActionBar?.subtitle = getString(R.string.file_picker_summary, pane.folderCount, pane.fileCount)
        val menu = binding.filePickerBottomBar.menu
        menu.findItem(R.id.nav_back)?.isEnabled = pane.canGoBack
        menu.findItem(R.id.nav_forward)?.isEnabled = pane.canGoForward
        menu.findItem(R.id.nav_new)?.isEnabled = pane.currentDirectory != null && pane.isStorageAvailable
        menu.findItem(R.id.nav_up)?.isEnabled = pane.canGoUp
    }

    override fun onDirectoryChanged(pane: FilePane) {
        if (pane == this.pane) renderChrome()
    }

    override fun requestProtectedAccess(pane: FilePane, path: String, onGranted: (Boolean) -> Unit) {
        if (SafAccessManager.hasGrant(path)) {
            onGranted(true)
            return
        }
        pendingProtectedAccess = path to onGranted
        safLauncher.launch(SafAccessManager.treeIntent())
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        if (fileAccessGate.onRequestPermissionsResult(requestCode)) return
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    override fun onResume() {
        super.onResume()
        fileAccessGate.onResume()
        if (!this::pane.isInitialized) return
        if (hasResumed) pane.refreshOnResume()
        hasResumed = true
    }

    override fun refreshAccentContent() {
        if (::pane.isInitialized) pane.refreshTileColors()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle("pickerPane", pane.saveState())
    }

    override fun onDestroy() {
        pendingProtectedAccess = null
        if (::fileAccessGate.isInitialized) fileAccessGate.detach()
        super.onDestroy()
    }
}
