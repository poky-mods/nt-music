package bin.nt.plus.music.player

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import bin.nt.plus.music.MainActivity
import bin.nt.plus.music.R
import bin.nt.plus.music.file.MimeFileTypes
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

@OptIn(UnstableApi::class)
class MusicPlaybackService : MediaSessionService() {

    companion object {
        const val REPEAT_OFF = 0
        const val REPEAT_ALL = 1
        const val REPEAT_ONE = 2

        const val ACTION_ATTACH = "bin.nt.plus.music.ACTION_ATTACH"

        private const val COMMAND_REPEAT_OFF = "bin.nt.plus.music.command.REPEAT_OFF"
        private const val COMMAND_REPEAT_ALL = "bin.nt.plus.music.command.REPEAT_ALL"
        private const val COMMAND_REPEAT_ONE = "bin.nt.plus.music.command.REPEAT_ONE"
        private const val COMMAND_CLOSE = "bin.nt.plus.music.command.CLOSE"

        private const val CHANNEL_ID = "MusicPlayerService"
        private const val NOTIFICATION_ID = 1006
        private const val PREFS = "bin.nt.plus.music.prefs"
        private const val KEY_SPEED = "speed"
        private const val KEY_REPEAT = "repeat"
        private const val KEY_SHUFFLE = "shuffle"
        private const val KEY_BACKGROUND = "background"
        private const val TICK_MS = 500L

        fun loopIcon(mode: Int): Int = when (mode) {
            REPEAT_ONE -> R.drawable.ic_music_repeat_one
            REPEAT_ALL -> R.drawable.ic_music_repeat
            else -> R.drawable.ic_music_repeat_off
        }

        fun loopLabel(mode: Int): Int = when (mode) {
            REPEAT_ONE -> R.string.music_repeat_one
            REPEAT_ALL -> R.string.music_repeat_all
            else -> R.string.music_repeat
        }
    }

    private val binder = MusicBinder()
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = HashSet<(MusicState) -> Unit>()
    private val tracks = ArrayList<MusicTrack>()
    private val artworkCache = ConcurrentHashMap<String, ByteArray>()
    private val repeatOffCommand = SessionCommand(COMMAND_REPEAT_OFF, Bundle.EMPTY)
    private val repeatAllCommand = SessionCommand(COMMAND_REPEAT_ALL, Bundle.EMPTY)
    private val repeatOneCommand = SessionCommand(COMMAND_REPEAT_ONE, Bundle.EMPTY)
    private val closeCommand = SessionCommand(COMMAND_CLOSE, Bundle.EMPTY)

    private var index = -1
    private var repeatMode = REPEAT_OFF
    private var shuffle = false
    private var speed = 1f
    private var background = false
    private var sleepDeadline = 0L
    private var wakeLock: PowerManager.WakeLock? = null
    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var prefs: SharedPreferences? = null
    private var playerDialog: MusicPlayerDialog? = null
    private var releasing = false
    private var pendingPath: String? = null
    private var loadingPath: String? = null
    private var errorMessage: String? = null

    private val progress = object : Runnable {
        override fun run() {
            if (sleepDeadline != 0L && SystemClock.elapsedRealtime() >= sleepDeadline) {
                sleepDeadline = 0L
                pause()
            }
            notifyState()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            index = player?.currentMediaItemIndex ?: index
            if (isPlaying) acquireWakeLock() else releaseWakeLock()
            notifyState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) errorMessage = null
            notifyState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            index = player?.currentMediaItemIndex ?: index
            notifyState()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            index = player?.currentMediaItemIndex ?: index
            notifyState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            this@MusicPlaybackService.repeatMode = appRepeatMode(repeatMode)
            prefs?.edit()?.putInt(KEY_REPEAT, this@MusicPlaybackService.repeatMode)?.apply()
            mediaSession?.setMediaButtonPreferences(customButtons())
            notifyState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            shuffle = shuffleModeEnabled
            prefs?.edit()?.putBoolean(KEY_SHUFFLE, shuffle)?.apply()
            notifyState()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            speed = MusicSpeeds.clamp(this@MusicPlaybackService, playbackParameters.speed)
            notifyState()
        }

        override fun onPlayerError(error: PlaybackException) {
            errorMessage = getString(R.string.music_unavailable)
            releaseWakeLock()
            notifyState()
        }
    }

    private val callReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                    when (intent.getStringExtra(TelephonyManager.EXTRA_STATE)) {
                        TelephonyManager.EXTRA_STATE_RINGING,
                        TelephonyManager.EXTRA_STATE_OFFHOOK -> pause()
                    }
                }
                Intent.ACTION_HEADSET_PLUG -> {
                    if (intent.getIntExtra("state", 1) == 0) pause()
                }
            }
        }
    }

    inner class MusicBinder : Binder(), MusicController {
        override fun state(): MusicState = this@MusicPlaybackService.state()

        override fun addListener(listener: (MusicState) -> Unit) {
            listeners.add(listener)
            listener(state())
        }

        override fun removeListener(listener: (MusicState) -> Unit) {
            listeners.remove(listener)
            stopIfDetached()
        }

        override fun play(path: String) = this@MusicPlaybackService.play(path)
        override fun toggle() = this@MusicPlaybackService.toggle()
        override fun playCurrent() = this@MusicPlaybackService.playCurrent()
        override fun pause() = this@MusicPlaybackService.pause()
        override fun next() = this@MusicPlaybackService.next()
        override fun previous() = this@MusicPlaybackService.previous()
        override fun seek(positionMs: Int) = this@MusicPlaybackService.seek(positionMs)
        override fun setSpeed(speed: Float) = this@MusicPlaybackService.setSpeed(speed)
        override fun setRepeat(mode: Int) = this@MusicPlaybackService.setRepeat(mode)
        override fun setShuffle(enabled: Boolean) = this@MusicPlaybackService.setShuffle(enabled)
        override fun cycleMode() = this@MusicPlaybackService.cycleMode()
        override fun setBackground(enabled: Boolean) = this@MusicPlaybackService.setBackground(enabled)
        override fun setSleepTimer(minutes: Int) = this@MusicPlaybackService.setSleepTimer(minutes)
        override fun stop() = this@MusicPlaybackService.stop()
        override fun showPlayer(
            activity: Activity,
            path: String,
            autoPlay: Boolean,
            onLocateFile: ((String) -> Unit)?,
            onDismiss: (() -> Unit)?,
        ) = this@MusicPlaybackService.showPlayer(activity, path, autoPlay, onLocateFile, onDismiss)

        override fun dismissPlayer() = this@MusicPlaybackService.dismissPlayer()
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(repeatOffCommand)
                .add(repeatAllCommand)
                .add(repeatOneCommand)
                .add(closeCommand)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                .setMediaButtonPreferences(customButtons())
                .build()
        }

        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int,
        ): Int {
            if (playerCommand == Player.COMMAND_STOP) {
                dismissNotification()
                return SessionResult.RESULT_SUCCESS
            }
            return super.onPlayerCommandRequest(session, controller, playerCommand)
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                COMMAND_REPEAT_OFF -> setRepeat(REPEAT_OFF)
                COMMAND_REPEAT_ALL -> setRepeat(REPEAT_ALL)
                COMMAND_REPEAT_ONE -> setRepeat(REPEAT_ONE)
                COMMAND_CLOSE -> dismissNotification()
                else -> return super.onCustomCommand(session, controller, customCommand, args)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        speed = prefs?.getFloat(KEY_SPEED, 1f)?.let { MusicSpeeds.clamp(this, it) } ?: 1f
        repeatMode = prefs?.getInt(KEY_REPEAT, REPEAT_OFF) ?: REPEAT_OFF
        shuffle = prefs?.getBoolean(KEY_SHUFFLE, false) ?: false
        background = prefs?.getBoolean(KEY_BACKGROUND, false) ?: false
        ensureNotificationChannel()
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setNotificationId(NOTIFICATION_ID)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.music_notification_channel)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_stat_music)
        setMediaNotificationProvider(notificationProvider)

        val currentPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        currentPlayer.repeatMode = mediaRepeatMode(repeatMode)
        currentPlayer.shuffleModeEnabled = shuffle
        currentPlayer.playbackParameters = PlaybackParameters(speed)
        currentPlayer.addListener(playerListener)
        player = currentPlayer

        val session = MediaSession.Builder(this, currentPlayer)
            .setId("bin.nt.plus.music.session")
            .setSessionActivity(openIntent())
            .setCallback(SessionCallback())
            .setMediaButtonPreferences(customButtons())
            .setPeriodicPositionUpdateEnabled(true)
            .build()
        mediaSession = session
        addSession(session)

        val filter = IntentFilter().apply {
            addAction(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
            addAction(Intent.ACTION_HEADSET_PLUG)
        }
        ContextCompat.registerReceiver(this, callReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onBind(intent: Intent?): IBinder? {
        val sessionBinder = super.onBind(intent)
        if (sessionBinder != null) return sessionBinder
        if (Binder.getCallingUid() != Process.myUid()) return null
        return if (intent?.action == null || intent.action == ACTION_ATTACH) binder else null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int =
        super.onStartCommand(intent, flags, startId)

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        releasing = true
        playerDialog?.dismiss()
        playerDialog = null
        loadingPath = null
        handler.removeCallbacks(progress)
        try {
            unregisterReceiver(callReceiver)
        } catch (_: Exception) {
        }
        releaseWakeLock()
        player?.removeListener(playerListener)
        val session = mediaSession
        mediaSession = null
        if (session != null) {
            if (isSessionAdded(session)) removeSession(session)
            session.release()
        }
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.music_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.music_notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun openIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun repeatAction(mode: Int): String = when (mode) {
        REPEAT_ONE -> COMMAND_REPEAT_ONE
        REPEAT_ALL -> COMMAND_REPEAT_ALL
        else -> COMMAND_REPEAT_OFF
    }

    private fun repeatButton(mode: Int): CommandButton {
        val command = SessionCommand(repeatAction(mode), Bundle.EMPTY)
        val icon: Int
        val iconRes: Int
        val label: Int
        when (mode) {
            REPEAT_ONE -> {
                icon = CommandButton.ICON_REPEAT_ONE
                iconRes = R.drawable.ic_music_repeat_one
                label = R.string.music_repeat_one
            }
            REPEAT_ALL -> {
                icon = CommandButton.ICON_REPEAT_ALL
                iconRes = R.drawable.ic_music_repeat
                label = R.string.music_repeat_all
            }
            else -> {
                icon = CommandButton.ICON_REPEAT_OFF
                iconRes = R.drawable.ic_music_repeat_off
                label = R.string.music_repeat
            }
        }
        return CommandButton.Builder(icon)
            .setCustomIconResId(iconRes)
            .setSessionCommand(command)
            .setDisplayName(getString(label))
            .setSlots(CommandButton.SLOT_BACK_SECONDARY)
            .build()
    }

    private fun closeButton(): CommandButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
        .setCustomIconResId(R.drawable.ic_close)
        .setSessionCommand(closeCommand)
        .setDisplayName(getString(R.string.music_exit))
        .setSlots(CommandButton.SLOT_FORWARD_SECONDARY)
        .build()

    private fun customButtons(): List<CommandButton> = listOf(repeatButton(repeatMode), closeButton())

    private fun mediaRepeatMode(mode: Int): Int = when (mode) {
        REPEAT_ONE -> Player.REPEAT_MODE_ONE
        REPEAT_ALL -> Player.REPEAT_MODE_ALL
        else -> Player.REPEAT_MODE_OFF
    }

    private fun appRepeatMode(mode: Int): Int = when (mode) {
        Player.REPEAT_MODE_ONE -> REPEAT_ONE
        Player.REPEAT_MODE_ALL -> REPEAT_ALL
        else -> REPEAT_OFF
    }

    private fun mediaItem(track: MusicTrack): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album.takeIf { it.isNotBlank() })
            .setDurationMs(track.durationMs.takeIf { it > 0L })
            .setIsPlayable(true)
            .apply {
                discArtwork(track)?.let {
                    setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
            .build()
        return MediaItem.Builder()
            .setUri(Uri.fromFile(File(track.path)))
            .setMediaId(track.path)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun discArtwork(track: MusicTrack): ByteArray? {
        val cacheKey = (if (MusicDiscRenderer.isNight(this)) "n|" else "d|") + track.path
        artworkCache[cacheKey]?.let { return it }
        val bitmap = MusicDiscRenderer.render(this, track.path, 256)
        val bytes = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)) return null
        val result = bytes.toByteArray()
        artworkCache[cacheKey] = result
        return result
    }

    private fun state(): MusicState {
        val currentPlayer = player
        val playerIndex = currentPlayer?.currentMediaItemIndex ?: -1
        val resolvedIndex = if (playerIndex in tracks.indices) playerIndex else index
        val track = tracks.getOrNull(resolvedIndex)
        val duration = currentPlayer?.duration?.takeIf { it > 0L && it != C.TIME_UNSET }
            ?: track?.durationMs ?: 0L
        val position = currentPlayer?.currentPosition
            ?.coerceAtLeast(0L)
            ?.coerceAtMost(duration.takeIf { it > 0L } ?: Long.MAX_VALUE) ?: 0L
        return MusicState(
            tracks = tracks.toList(),
            index = resolvedIndex,
            playing = currentPlayer?.isPlaying == true,
            positionMs = position,
            durationMs = duration,
            repeatMode = repeatMode,
            shuffle = shuffle,
            speed = currentPlayer?.playbackParameters?.speed ?: speed,
            background = background,
            sleepRemainingMs = if (sleepDeadline == 0L) {
                0L
            } else {
                (sleepDeadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            },
            error = errorMessage,
        )
    }

    private fun notifyState() {
        val snapshot = state()
        listeners.toList().forEach { listener ->
            try {
                listener(snapshot)
            } catch (_: Exception) {
            }
        }
        handler.removeCallbacks(progress)
        if (snapshot.playing || sleepDeadline != 0L) {
            handler.postDelayed(progress, TICK_MS)
        }
    }

    private fun stopIfDetached() {
        if (releasing) return
        if (listeners.isEmpty() && !background) stop()
    }

    private fun showPlayer(
        activity: Activity,
        path: String,
        autoPlay: Boolean,
        onLocateFile: ((String) -> Unit)?,
        onDismiss: (() -> Unit)?,
    ) {
        pendingPath = path
        playerDialog?.dismiss()
        val created = MusicPlayerDialog(
            activity,
            binder,
            path,
            autoPlay,
            onLocateFile,
            onDismiss = {
                playerDialog = null
                onDismiss?.invoke()
            },
        )
        playerDialog = created
        created.show()
    }

    private fun dismissPlayer() {
        playerDialog?.dismiss()
    }

    private fun play(path: String) {
        pendingPath = path
        errorMessage = null
        val existing = tracks.indexOfFirst { it.path == path }
        if (existing >= 0) {
            index = existing
            selectTrack(existing, autoplay = true)
            return
        }
        if (loadingPath == path) return
        loadingPath = path
        thread(name = "music-scan") {
            val ordered = try {
                val parent = File(path).parentFile
                val paths = parent?.listFiles { file ->
                    file.isFile && MimeFileTypes.of(file.name) === MimeFileTypes.AUDIO
                }?.map { it.absolutePath }?.sortedBy { it.lowercase() } ?: emptyList()
                if (path in paths) paths else listOf(path) + paths
            } catch (_: Exception) {
                listOf(path)
            }
            val loaded = ordered.map(MusicTrack::from)
            loaded.forEach { track -> runCatching { discArtwork(track) } }
            handler.post {
                if (loadingPath == path) loadingPath = null
                val target = loaded.indexOfFirst { it.path == path }
                if (target < 0) {
                    errorMessage = getString(R.string.music_unavailable)
                    notifyState()
                } else {
                    loadPlaylist(loaded, target)
                }
            }
        }
    }

    private fun loadPlaylist(loaded: List<MusicTrack>, target: Int, autoplay: Boolean = true) {
        val currentPlayer = player ?: return
        if (loaded.isEmpty()) return
        loadingPath = null
        errorMessage = null
        tracks.clear()
        tracks.addAll(loaded)
        index = target.coerceIn(0, tracks.lastIndex)
        pendingPath = tracks[index].path
        currentPlayer.setMediaItems(tracks.map(::mediaItem), index, 0L)
        currentPlayer.repeatMode = mediaRepeatMode(repeatMode)
        currentPlayer.shuffleModeEnabled = shuffle
        currentPlayer.playbackParameters = PlaybackParameters(speed)
        currentPlayer.prepare()
        currentPlayer.playWhenReady = autoplay
        if (autoplay) acquireWakeLock() else releaseWakeLock()
        notifyState()
    }

    private fun selectTrack(target: Int, autoplay: Boolean) {
        val currentPlayer = player ?: return
        if (tracks.isEmpty()) return
        errorMessage = null
        index = target.coerceIn(0, tracks.lastIndex)
        pendingPath = tracks[index].path
        if (currentPlayer.mediaItemCount == tracks.size) {
            currentPlayer.seekTo(index, 0L)
        } else {
            currentPlayer.setMediaItems(tracks.map(::mediaItem), index, 0L)
            currentPlayer.prepare()
        }
        currentPlayer.playWhenReady = autoplay
        if (autoplay) acquireWakeLock() else releaseWakeLock()
        notifyState()
    }

    private fun toggle() {
        val currentPlayer = player ?: return
        if (currentPlayer.isPlaying) {
            pause()
            return
        }
        if (tracks.isEmpty() || currentPlayer.mediaItemCount == 0) {
            pendingPath?.let(::play)
            return
        }
        playCurrent()
    }

    private fun playCurrent() {
        val currentPlayer = player ?: return
        if (tracks.isEmpty()) {
            pendingPath?.let(::play)
            return
        }
        errorMessage = null
        val target = index.coerceAtLeast(0)
        if (currentPlayer.mediaItemCount == 0) {
            loadPlaylist(tracks.toList(), target)
            return
        }
        if (currentPlayer.currentMediaItemIndex != target && target in tracks.indices) {
            currentPlayer.seekTo(target, 0L)
        }
        currentPlayer.playWhenReady = true
        acquireWakeLock()
        notifyState()
    }

    private fun pause() {
        player?.playWhenReady = false
        releaseWakeLock()
        notifyState()
    }

    private fun next() {
        val currentPlayer = player ?: return
        if (tracks.isEmpty()) return
        errorMessage = null
        if (!shuffle && repeatMode == REPEAT_OFF && index >= tracks.lastIndex) {
            currentPlayer.seekTo(0L)
            currentPlayer.playWhenReady = false
            releaseWakeLock()
            notifyState()
            return
        }
        currentPlayer.seekToNextMediaItem()
        currentPlayer.playWhenReady = true
        acquireWakeLock()
        notifyState()
    }

    private fun previous() {
        val currentPlayer = player ?: return
        if (tracks.isEmpty()) return
        errorMessage = null
        if (currentPlayer.currentPosition > 3000L) {
            currentPlayer.seekTo(0L)
            notifyState()
            return
        }
        if (!shuffle && repeatMode == REPEAT_OFF && index == 0) {
            currentPlayer.seekTo(0L)
            notifyState()
            return
        }
        currentPlayer.seekToPreviousMediaItem()
        currentPlayer.playWhenReady = true
        acquireWakeLock()
        notifyState()
    }

    private fun seek(positionMs: Int) {
        player?.seekTo(positionMs.coerceAtLeast(0).toLong())
        notifyState()
    }

    private fun setSpeed(value: Float) {
        val clamped = MusicSpeeds.clamp(this, value)
        speed = clamped
        prefs?.edit()?.putFloat(KEY_SPEED, clamped)?.apply()
        player?.playbackParameters = PlaybackParameters(clamped)
        notifyState()
    }

    private fun setRepeat(mode: Int) {
        shuffle = false
        repeatMode = when (mode) {
            REPEAT_ALL -> REPEAT_ALL
            REPEAT_ONE -> REPEAT_ONE
            else -> REPEAT_OFF
        }
        prefs?.edit()
            ?.putInt(KEY_REPEAT, repeatMode)
            ?.putBoolean(KEY_SHUFFLE, false)
            ?.apply()
        player?.repeatMode = mediaRepeatMode(repeatMode)
        player?.shuffleModeEnabled = false
        mediaSession?.setMediaButtonPreferences(customButtons())
        notifyState()
    }

    private fun setShuffle(enabled: Boolean) {
        shuffle = enabled
        if (enabled) repeatMode = REPEAT_OFF
        prefs?.edit()
            ?.putBoolean(KEY_SHUFFLE, shuffle)
            ?.putInt(KEY_REPEAT, repeatMode)
            ?.apply()
        player?.shuffleModeEnabled = shuffle
        if (shuffle) player?.repeatMode = Player.REPEAT_MODE_OFF
        mediaSession?.setMediaButtonPreferences(customButtons())
        notifyState()
    }

    private fun cycleMode() {
        val next = when (repeatMode) {
            REPEAT_OFF -> REPEAT_ALL
            REPEAT_ALL -> REPEAT_ONE
            else -> REPEAT_OFF
        }
        setRepeat(next)
    }

    private fun setBackground(enabled: Boolean) {
        background = enabled
        prefs?.edit()?.putBoolean(KEY_BACKGROUND, enabled)?.apply()
        if (!enabled) stopIfDetached()
        notifyState()
    }

    private fun setSleepTimer(minutes: Int) {
        sleepDeadline = if (minutes > 0) {
            SystemClock.elapsedRealtime() + minutes * 60_000L
        } else {
            0L
        }
        notifyState()
    }

    private fun dismissNotification() {
        player?.stop()
        player?.clearMediaItems()
        tracks.clear()
        index = -1
        pendingPath = null
        loadingPath = null
        errorMessage = null
        releaseWakeLock()
        notifyState()
        if (listeners.isEmpty() && !background) stopSelf()
    }

    private fun stop() {
        sleepDeadline = 0L
        pendingPath = null
        loadingPath = null
        errorMessage = null
        handler.removeCallbacks(progress)
        player?.stop()
        player?.clearMediaItems()
        tracks.clear()
        index = -1
        releaseWakeLock()
        notifyState()
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock == null) {
            val manager = getSystemService(POWER_SERVICE) as PowerManager
            wakeLock = manager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bin.nt.plus:music")
        }
        if (wakeLock?.isHeld == false) wakeLock?.acquire()
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
    }
}
