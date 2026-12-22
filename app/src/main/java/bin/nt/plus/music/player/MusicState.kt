package bin.nt.plus.music.player

import android.app.Activity

data class MusicState(
    val tracks: List<MusicTrack> = emptyList(),
    val index: Int = -1,
    val playing: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: Int = MusicPlaybackService.REPEAT_OFF,
    val shuffle: Boolean = false,
    val speed: Float = 1f,
    val background: Boolean = false,
    val sleepRemainingMs: Long = 0L,
    val error: String? = null,
) {
    val current: MusicTrack? get() = tracks.getOrNull(index)
}

interface MusicController {
    fun state(): MusicState
    fun addListener(listener: (MusicState) -> Unit)
    fun removeListener(listener: (MusicState) -> Unit)
    fun play(path: String)
    fun toggle()
    fun playCurrent()
    fun pause()
    fun next()
    fun previous()
    fun seek(positionMs: Int)
    fun setSpeed(speed: Float)
    fun setRepeat(mode: Int)
    fun setShuffle(enabled: Boolean)
    fun cycleMode()
    fun setBackground(enabled: Boolean)
    fun setSleepTimer(minutes: Int)
    fun stop()
    fun showPlayer(
        activity: Activity,
        path: String,
        autoPlay: Boolean = true,
        onLocateFile: ((String) -> Unit)? = null,
        onDismiss: (() -> Unit)? = null,
    )
    fun dismissPlayer()
}
