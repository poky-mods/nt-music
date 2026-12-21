package bin.nt.plus.music.file

import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.recyclerview.widget.RecyclerView
import bin.nt.plus.music.R
import bin.nt.plus.music.theme.ThemeManager
import bin.nt.plus.music.util.Format
import bin.nt.plus.music.widget.FileRowView

class FileListAdapter(
    private val onClick: (FileEntry) -> Unit,
    private val onLongClick: (FileEntry) -> Unit = {},
    private val large: Boolean = false,
) : RecyclerView.Adapter<FileListAdapter.Holder>() {

    class Holder(val row: FileRowView) : RecyclerView.ViewHolder(row)

    private companion object {
        const val ARROW = "->"
        const val STAGGER_MILLIS = 24L
        const val MAX_STAGGER_DELAY_MILLIS = 320L
        const val ENTER_DURATION = 180L
        const val ENTER_OFFSET_DP = 12f

        val PACKAGE_NAME = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    }

    private val entries = ArrayList<FileEntry>()
    private val animatedPositions = HashSet<Int>()
    private val unseenChanges = HashSet<String>()
    private var animateBatch = false
    private var recyclerView: RecyclerView? = null

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        this.recyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        if (this.recyclerView === recyclerView) this.recyclerView = null
    }

    fun markUnseenChange(key: String) {
        if (key.isEmpty() || !unseenChanges.add(key)) return
        val index = entries.indexOfFirst { it.key == key }
        if (index >= 0) notifyItemChanged(index)
    }

    fun hasUnseenChanges(key: String): Boolean = key.isNotEmpty() && key in unseenChanges

    fun clearUnseenChanges() {
        if (unseenChanges.isEmpty()) return
        unseenChanges.clear()
        notifyDataSetChanged()
    }

    fun getItem(position: Int): FileEntry = entries[position]

    fun folderCount(): Int = entries.count { it.isDirectory && !it.isParent }

    fun fileCount(): Int = entries.count { !it.isDirectory && !it.isParent }

    fun submit(newEntries: List<FileEntry>, animate: Boolean, parent: FileEntry? = null) {
        entries.clear()
        if (parent != null) entries.add(parent)
        entries.addAll(newEntries)
        animatedPositions.clear()
        animateBatch = animate
        notifyDataSetChanged()
        if (animate) scrollToTop()
    }

    fun stopEntryAnimation() {
        if (!animateBatch) return
        animateBatch = false
        val list = recyclerView ?: return
        for (index in 0 until list.childCount) {
            val row = list.getChildAt(index)
            row.animate().cancel()
            row.alpha = 1f
            row.translationY = 0f
        }
    }

    private fun scrollToTop() {
        recyclerView?.scrollToPosition(0)
    }

    fun notifyTilesChanged() {
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(FileRowView(parent.context, large))

    override fun getItemCount(): Int = entries.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val entry = entries[position]
        val row = holder.row

        row.setName(entry.name)
        row.setDate(dateFor(entry))
        row.setSize(sizeFor(entry))
        row.setGlyph(entry.style.icon)
        row.setTileTint(
            ThemeManager.tileColor(entry.style.kind),
            ThemeManager.glyphColor(entry.style.kind),
        )
        row.setBadge(badgeFor(entry))
        row.setMarker(if (entry.isSymlink) ARROW else null)
        row.setSessionModified(hasUnseenChanges(entry.key))

        row.setOnClickListener {
            val current = holder.bindingAdapterPosition
            if (current == RecyclerView.NO_POSITION) return@setOnClickListener
            onClick(entries[current])
        }
        row.setOnLongClickListener {
            val current = holder.bindingAdapterPosition
            if (current == RecyclerView.NO_POSITION) return@setOnLongClickListener false
            onLongClick(entries[current])
            true
        }

        animateIfNeeded(holder, position)
    }

    override fun onViewRecycled(holder: Holder) {
        super.onViewRecycled(holder)
        holder.row.animate().cancel()
        holder.row.alpha = 1f
        holder.row.translationY = 0f
    }

    private fun animateIfNeeded(holder: Holder, position: Int) {
        val view = holder.row

        if (!animateBatch) {
            view.animate().cancel()
            view.alpha = 1f
            view.translationY = 0f
            return
        }

        if (!animatedPositions.add(position)) return

        val density = view.resources.displayMetrics.density
        val delay = (position * STAGGER_MILLIS).coerceAtMost(MAX_STAGGER_DELAY_MILLIS)

        view.animate().cancel()
        view.alpha = 0f
        view.translationY = ENTER_OFFSET_DP * density
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(delay)
            .setDuration(ENTER_DURATION)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    private fun dateFor(entry: FileEntry): String? =
        if (entry.isParent) null else Format.date(entry.lastModified)

    private fun sizeFor(entry: FileEntry): String? =
        if (entry.isDirectory) null else Format.size(entry.size)

    private fun badgeFor(entry: FileEntry): Int = when {
        entry.isParent -> 0
        entry.style === MimeFileTypes.APKS -> R.drawable.ic_badge_split
        entry.isDirectory && PACKAGE_NAME.matches(entry.name) -> R.drawable.ic_badge_package
        else -> 0
    }
}
