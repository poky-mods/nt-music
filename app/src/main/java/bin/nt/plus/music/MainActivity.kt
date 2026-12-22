package bin.nt.plus.music

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import bin.nt.plus.music.databinding.ActivityMainBinding
import bin.nt.plus.music.file.MimeFileTypes
import bin.nt.plus.music.file.picker.FilePickerActivity
import bin.nt.plus.music.player.MusicController
import bin.nt.plus.music.player.MusicDiscView
import bin.nt.plus.music.player.MusicPlaybackService
import bin.nt.plus.music.player.MusicState
import bin.nt.plus.music.player.MusicTrack
import bin.nt.plus.music.ui.BaseActivity
import java.io.File

class MainActivity : BaseActivity() {

    companion object {
        const val EXTRA_OPEN_PLAYER = "open_player"
    }

    private lateinit var binding: ActivityMainBinding
    private val recentPaths = ArrayList<String>()
    private var controller: MusicController? = null
    private var connection: ServiceConnection? = null
    private var boundState: MusicState? = null
    private var pendingPlayer: Pair<String, Boolean>? = null
    private var pendingPlay: String? = null
    private var openPlayerOnConnect = false

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val songAdapter = SongAdapter(
        onClick = { path -> openPlayer(path) },
        onMoreClick = { path -> openPlayer(path, autoPlay = false) },
    )

    private val pickLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val path = result.data?.getStringExtra(FilePickerActivity.EXTRA_PATH).orEmpty()
        val file = File(path)
        if (!file.isFile || MimeFileTypes.of(file.name) !== MimeFileTypes.AUDIO) return@registerForActivityResult
        recentPaths.remove(path)
        recentPaths.add(0, path)
        saveRecent()
        renderSongs()
        controller?.play(path) ?: run { pendingPlay = path }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setMainToolbar(findViewById<Toolbar>(R.id.main_toolbar))
        supportActionBar?.title = getString(R.string.app_name)

        recentPaths.addAll(loadRecent())
        binding.homeList.layoutManager = LinearLayoutManager(this)
        binding.homeList.adapter = songAdapter
        binding.homeEmptyPick.setOnClickListener { openPicker() }
        binding.nowPlaying.setOnClickListener {
            val path = boundState?.current?.path ?: return@setOnClickListener
            openPlayer(path, autoPlay = false)
        }
        binding.nowPlayingToggle.setOnClickListener { controller?.toggle() }

        renderSongs()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.action_pick_song) {
            openPicker()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun openPicker() {
        pickLauncher.launch(Intent(this, FilePickerActivity::class.java))
    }

    private fun openPlayer(path: String, autoPlay: Boolean = true) {
        val bound = controller
        if (bound != null) {
            bound.showPlayer(this, path, autoPlay = autoPlay)
            return
        }
        pendingPlayer = path to autoPlay
        val intent = Intent(this, MusicPlaybackService::class.java)
        intent.action = MusicPlaybackService.ACTION_ATTACH
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        connection = serviceConnection
    }

    private fun loadRecent(): List<String> {
        val prefs = getSharedPreferences("nt_music", Context.MODE_PRIVATE)
        return prefs.getStringSet("recent", emptySet()).orEmpty().toList().sorted()
    }

    private fun saveRecent() {
        getSharedPreferences("nt_music", Context.MODE_PRIVATE)
            .edit()
            .putStringSet("recent", recentPaths.toSet())
            .apply()
    }

    private fun renderSongs() {
        val tracks = recentPaths.map(MusicTrack::from)
        songAdapter.submit(tracks)
        binding.homeEmpty.visibility = if (tracks.isEmpty()) View.VISIBLE else View.GONE
        binding.homeContent.visibility = if (tracks.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun renderNowPlaying(state: MusicState) {
        boundState = state
        val track = state.current
        if (track == null) {
            binding.nowPlaying.visibility = View.GONE
            return
        }
        binding.nowPlaying.visibility = View.VISIBLE
        binding.nowPlayingTitle.text = track.title
        binding.nowPlayingArtist.text = track.artist
        binding.nowPlayingToggle.setImageResource(
            if (state.playing) R.drawable.ic_music_pause else R.drawable.ic_music_play,
        )
    }

    private val listener: (MusicState) -> Unit = { state -> runOnUiThread { renderNowPlaying(state) } }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val bound = service as? MusicController ?: return
            controller = bound
            bound.addListener(listener)
            val path = bound.state().current?.path
            if (path != null && path !in recentPaths) {
                recentPaths.add(0, path)
                saveRecent()
                renderSongs()
            }
            pendingPlay?.let { path ->
                pendingPlay = null
                bound.play(path)
            }
            pendingPlayer?.let { (requested, autoPlay) ->
                pendingPlayer = null
                bound.showPlayer(this@MainActivity, requested, autoPlay = autoPlay)
            }
            if (openPlayerOnConnect) {
                openPlayerOnConnect = false
                val current = bound.state().current?.path ?: return
                bound.showPlayer(this@MainActivity, current, autoPlay = false)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            controller = null
        }
    }

    private fun handleOpenPlayerIntent() {
        if (!intent.getBooleanExtra(EXTRA_OPEN_PLAYER, false)) return
        intent.removeExtra(EXTRA_OPEN_PLAYER)
        val bound = controller
        val path = bound?.state()?.current?.path
        if (bound != null && path != null) {
            bound.showPlayer(this, path, autoPlay = false)
        } else {
            openPlayerOnConnect = true
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenPlayerIntent()
    }

    override fun onStart() {
        super.onStart()
        handleOpenPlayerIntent()
        val intent = Intent(this, MusicPlaybackService::class.java)
        intent.action = MusicPlaybackService.ACTION_ATTACH
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        connection = serviceConnection
    }

    override fun onStop() {
        connection?.let { runCatching { unbindService(it) } }
        connection = null
        controller?.removeListener(listener)
        controller = null
        super.onStop()
    }

    private class SongAdapter(
        private val onClick: (String) -> Unit,
        private val onMoreClick: (String) -> Unit,
    ) : RecyclerView.Adapter<SongAdapter.Holder>() {

        private val tracks = ArrayList<MusicTrack>()

        class Holder(val view: View) : RecyclerView.ViewHolder(view) {
            val art: MusicDiscView = view.findViewById(R.id.songArt)
            val title: TextView = view.findViewById(R.id.songTitle)
            val meta: TextView = view.findViewById(R.id.songMeta)
            val more: ImageButton = view.findViewById(R.id.songMore)
        }

        fun submit(items: List<MusicTrack>) {
            tracks.clear()
            tracks.addAll(items)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_song, parent, false))

        override fun getItemCount(): Int = tracks.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val track = tracks[position]
            holder.title.text = track.title
            holder.meta.text = if (track.artist.isBlank()) track.name else track.artist
            holder.art.setTrack(track.path)
            holder.view.setOnClickListener { onClick(track.path) }
            holder.more.setOnClickListener { onMoreClick(track.path) }
        }
    }
}
