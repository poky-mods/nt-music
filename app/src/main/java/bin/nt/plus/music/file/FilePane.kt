package bin.nt.plus.music.file

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import bin.nt.plus.music.R
import bin.nt.plus.music.databinding.ViewFilePaneBinding
import bin.nt.plus.music.permissions.FileAccessGate
import java.io.File
import kotlin.concurrent.thread

class FilePane @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    largeRows: Boolean = false,
    private val pickMode: Boolean = false,
    private val onPick: (File) -> Unit = {},
) : FrameLayout(context, attrs) {

    interface Listener {
        fun onDirectoryChanged(pane: FilePane) {}
        fun onPaneActivated(pane: FilePane) {}

        fun requestProtectedAccess(pane: FilePane, path: String, onGranted: (Boolean) -> Unit) {
            onGranted(false)
        }
    }

    var listener: Listener? = null

    private val binding: ViewFilePaneBinding
    private val adapter: FileListAdapter

    private val history = ArrayList<File>()
    private var historyIndex = -1
    private var loadToken = 0

    private var sortMode = FileRepository.Sort.NAME
    private var ascending = true
    private var showHidden = false

    private var hasStorageAccess = FileAccessGate.isGranted(context)

    val isStorageAvailable: Boolean
        get() = hasStorageAccess || currentDirectory?.let {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                ProtectedStorage.isProtected(it.absolutePath) &&
                ProtectedFiles.hasAccess(it.absolutePath)
        } == true

    var currentDirectory: File? = null
        private set

    var isActive: Boolean = false

    init {
        binding = ViewFilePaneBinding.inflate(LayoutInflater.from(context), this, true)
        adapter = FileListAdapter(
            onClick = ::onEntryClick,
            large = largeRows,
        )
        binding.fileList.adapter = adapter
        binding.fileList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dx != 0 || dy != 0) adapter.stopEntryAnimation()
            }
        })
        binding.swipe.setOnRefreshListener { refresh() }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN) activate()
        return super.dispatchTouchEvent(ev)
    }

    private fun activate() {
        if (!isActive) {
            isActive = true
            listener?.onPaneActivated(this)
        }
    }

    private fun onEntryClick(entry: FileEntry) {
        activate()
        val file = entry.file
        when {
            file == null -> Unit
            entry.isDirectory -> open(file)
            pickMode -> onPick(file)
        }
    }

    fun locateFile(path: String) {
        val parent = File(path).parentFile ?: return
        open(parent)
        adapter.markUnseenChange(path)
    }

    fun open(directory: File) {
        activate()
        if (currentDirectory?.absolutePath == directory.absolutePath) return

        adapter.clearUnseenChanges()

        while (history.size > historyIndex + 1) {
            history.removeAt(history.size - 1)
        }
        history.add(directory)
        historyIndex = history.size - 1
        load(directory, animate = true)
    }

    fun openRoot(directory: File) {
        activate()

        adapter.clearUnseenChanges()
        history.clear()
        history.add(directory)
        historyIndex = 0
        load(directory, animate = true)
    }

    fun back() {
        if (!canGoBack) return
        historyIndex--
        load(history[historyIndex], animate = true)
    }

    fun forward() {
        activate()
        if (!canGoForward) return
        historyIndex++
        load(history[historyIndex], animate = true)
    }

    fun up() {
        activate()
        currentDirectory?.parentFile?.let { open(it) }
    }

    fun refresh() {
        adapter.clearUnseenChanges()
        currentDirectory?.let { load(it, animate = true) }
    }

    fun refreshOnResume() {
        if (!isStorageAvailable) return
        currentDirectory?.let { load(it, animate = false) }
    }

    fun refreshTileColors() {
        adapter.notifyTilesChanged()
    }

    val canGoBack: Boolean get() = historyIndex > 0
    val canGoForward: Boolean get() = historyIndex >= 0 && historyIndex < history.size - 1
    val canGoUp: Boolean get() = currentDirectory?.parentFile != null

    val folderCount: Int get() = adapter.folderCount()
    val fileCount: Int get() = adapter.fileCount()

    fun setSort(sort: FileRepository.Sort, ascending: Boolean) {
        sortMode = sort
        this.ascending = ascending
        currentDirectory?.let { load(it, animate = false) }
    }

    fun setShowHidden(hidden: Boolean) {
        if (showHidden == hidden) return
        showHidden = hidden
        currentDirectory?.let { load(it, animate = false) }
    }

    private fun load(directory: File, animate: Boolean) {
        val moved = currentDirectory?.absolutePath != directory.absolutePath
        currentDirectory = directory
        if (moved) adapter.clearUnseenChanges()

        val token = ++loadToken

        val protected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            ProtectedStorage.isProtected(directory.absolutePath)
        if (protected && !ProtectedFiles.hasAccess(directory.absolutePath)) {
            listener?.requestProtectedAccess(this, directory.absolutePath) { granted ->
                post {
                    if (token != loadToken) return@post
                    if (granted) load(directory, animate) else clearListing()
                }
            }
            return
        }
        if (!hasStorageAccess && !(protected && ProtectedFiles.hasAccess(directory.absolutePath))) {
            clearListing()
            return
        }

        thread(name = "file-list") {
            val entries = FileRepository.list(directory, sortMode, ascending, showHidden)
            post {
                if (token != loadToken) return@post
                val parent = directory.parentFile?.let { parentDir ->
                    FileEntry(
                        file = parentDir,
                        name = getContext().getString(R.string.parent_entry),
                        isDirectory = true,
                        size = 0L,
                        lastModified = 0L,
                        isParent = true,
                    )
                }
                adapter.submit(entries.orEmpty(), animate = animate && entries != null, parent = parent)
                finishRefresh()
            }
        }
    }

    fun setStorageAccess(granted: Boolean) {
        if (hasStorageAccess == granted) return
        hasStorageAccess = granted
        val directory = currentDirectory ?: return
        load(directory, animate = false)
    }

    private fun clearListing() {
        adapter.submit(emptyList(), animate = false, parent = null)
        finishRefresh()
    }

    private fun finishRefresh() {
        binding.swipe.isRefreshing = false
        listener?.onDirectoryChanged(this)
    }

    fun saveState(): Bundle = Bundle().apply {
        putString("path", currentDirectory?.absolutePath)
        putSerializable("history", history.toTypedArray())
        putInt("index", historyIndex)
        putInt("sort", sortMode.ordinal)
        putBoolean("ascending", ascending)
        putBoolean("hidden", showHidden)
    }

    fun restoreState(state: Bundle) {
        @Suppress("DEPRECATION")
        val saved = (state.getSerializable("history") as? Array<*>)?.filterIsInstance<File>().orEmpty()

        sortMode = FileRepository.Sort.entries[
            state.getInt("sort", 0).coerceIn(0, FileRepository.Sort.entries.lastIndex)
        ]
        ascending = state.getBoolean("ascending", true)
        showHidden = state.getBoolean("hidden", false)

        if (saved.isEmpty()) {
            val path = state.getString("path") ?: return
            openRoot(File(path))
            return
        }

        history.clear()
        history.addAll(saved)
        historyIndex = state.getInt("index", 0).coerceIn(0, history.lastIndex)
        load(history[historyIndex], animate = false)
    }
}
