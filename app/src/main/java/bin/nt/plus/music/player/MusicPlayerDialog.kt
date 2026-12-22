package bin.nt.plus.music.player

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import bin.nt.plus.music.R
import bin.nt.plus.music.databinding.DialogMusicPlayerBinding
import com.rajyadavnp.popupmenu.PopupMenu
import java.io.File

class MusicPlayerDialog(
    private val activity: Activity,
    private val controller: MusicController,
    private val path: String,
    private val autoPlay: Boolean,
    private val onLocateFile: ((String) -> Unit)?,
    private val onDismiss: (() -> Unit)?,
) {
    private val binding = DialogMusicPlayerBinding.inflate(LayoutInflater.from(activity))
    private val dialog = AlertDialog.Builder(activity).setView(binding.root).create()
    private val sleepMinutes = intArrayOf(0, 5, 10, 15, 30, 60)

    private var seeking = false
    private var lastArtKey: String? = null
    private var lastError: String? = null
    private var started = false
    private var dismissed = false

    private val listener: (MusicState) -> Unit = { state -> activity.runOnUiThread { render(state) } }

    fun show() {
        controller.addListener(listener)
        if (!started) {
            started = true
            if (autoPlay) controller.play(path)
        }
        bindControls()
        dialog.setOnDismissListener {
            if (dismissed) return@setOnDismissListener
            dismissed = true
            binding.musicDisc.spinning = false
            controller.removeListener(listener)
            onDismiss?.invoke()
        }
        dialog.show()
    }

    fun dismiss() {
        dialog.dismiss()
    }

    private fun bindControls() {
        binding.musicPlay.setOnClickListener { controller.toggle() }
        binding.musicPrevious.setOnClickListener { controller.previous() }
        binding.musicNext.setOnClickListener { controller.next() }
        binding.musicRepeat.setOnClickListener { controller.cycleMode() }
        binding.musicQueue.setOnClickListener {
            showPlayerMenu(controller.state(), binding.musicQueue)
        }
        binding.musicDisc.setOnLongClickListener {
            showSettings(controller.state(), binding.musicDisc)
            true
        }
        binding.musicSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) binding.musicElapsed.text = format(progress.toLong())
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                seeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (seekBar != null) controller.seek(seekBar.progress)
                seeking = false
            }
        })
    }

    private fun render(state: MusicState) {
        val track = state.current
        binding.musicTitle.text = track?.title ?: File(path).nameWithoutExtension
        binding.musicArtist.text = track?.artist.orEmpty()

        val artKey = track?.path ?: ""
        if (artKey != lastArtKey) {
            lastArtKey = artKey
            binding.musicDisc.setTrack(artKey)
        }

        binding.musicPlay.setImageResource(
            if (state.playing) R.drawable.ic_music_pause else R.drawable.ic_music_play,
        )
        val max = state.durationMs.toInt().coerceAtLeast(1)
        binding.musicSeek.max = max
        if (!seeking) {
            binding.musicSeek.progress = state.positionMs.toInt().coerceIn(0, max)
        }
        binding.musicElapsed.text = format(state.positionMs)
        binding.musicDuration.text = format(state.durationMs)
        binding.musicRepeat.setImageResource(
            MusicPlaybackService.loopIcon(state.repeatMode),
        )
        binding.musicRepeat.setColorFilter(
            if (state.repeatMode != MusicPlaybackService.REPEAT_OFF) {
                ContextCompat.getColor(activity, R.color.primary_default)
            } else {
                ContextCompat.getColor(activity, R.color.on_surface)
            },
        )

        binding.musicDisc.spinning = state.playing

        if (state.error == null) {
            lastError = null
        } else if (state.error != lastError) {
            lastError = state.error
            Toast.makeText(activity, state.error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationPermission() {
        val manager = NotificationManagerCompat.from(activity)
        if (manager.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATIONS,
            )
            return
        }
        Toast.makeText(activity, R.string.music_notifications_needed, Toast.LENGTH_LONG).show()
        try {
            activity.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName),
            )
        } catch (_: Exception) {
        }
    }

    private fun showSettings(state: MusicState, anchor: View) {
        val textColor = ContextCompat.getColor(activity, R.color.on_surface)
        val accent = ContextCompat.getColor(activity, R.color.primary_default)
        val menu = popup(activity)
        menu.addHeader(activity.getString(R.string.music_settings))

        menu.addMenu(
            PopupMenu.Option(
                R.drawable.ic_music_background,
                activity.getString(R.string.music_background),
                textColor,
            ).apply {
                setTrailingView(valueView(activity, if (state.background) activity.getString(R.string.music_on) else activity.getString(R.string.music_off), accent))
                setSelectListener {
                    val enabled = !state.background
                    if (enabled) requestNotificationPermission()
                    controller.setBackground(enabled)
                    showSettings(controller.state(), anchor)
                }
            },
        )

        menu.addMenu(
            PopupMenu.Option(
                R.drawable.ic_music_shuffle,
                activity.getString(R.string.music_shuffle),
                textColor,
            ).apply {
                setTrailingView(valueView(activity, if (state.shuffle) activity.getString(R.string.music_on) else activity.getString(R.string.music_off), accent))
                setSelectListener {
                    controller.setShuffle(!state.shuffle)
                    showSettings(controller.state(), anchor)
                }
            },
        )

        menu.addMenu(
            PopupMenu.Option(
                MusicPlaybackService.loopIcon(state.repeatMode),
                activity.getString(R.string.music_repeat),
                textColor,
            ).apply {
                setTrailingView(
                    valueView(
                        activity,
                        activity.getString(MusicPlaybackService.loopLabel(state.repeatMode)),
                        accent,
                    ),
                )
                setSelectListener {
                    controller.cycleMode()
                    showSettings(controller.state(), anchor)
                }
            },
        )

        menu.addMenu(
            PopupMenu.Option(
                0,
                activity.getString(R.string.music_speed),
                textColor,
            ).apply {
                setTrailingView(valueView(activity, MusicSpeeds.label(activity, state.speed), accent))
                setSelectListener { showSpeeds(anchor) }
            },
        )

        menu.addMenu(
            PopupMenu.Option(
                0,
                activity.getString(R.string.music_sleep_timer),
                textColor,
            ).apply {
                setTrailingView(valueView(activity, sleepLabel(activity, state.sleepRemainingMs), accent))
                setSelectListener { showSleepTimer(anchor) }
            },
        )

        menu.addDivider()
        menu.addMenu(
            PopupMenu.Option(
                R.drawable.ic_music_locate,
                activity.getString(R.string.music_locate),
                textColor,
            ).apply {
                setSelectListener {
                    val current = controller.state().current?.path
                    if (current != null) {
                        onLocateFile?.invoke(current)
                        dialog.dismiss()
                    }
                }
            },
        )

        menu.showInDialog(anchor, dialog)
    }

    private fun showSpeeds(anchor: View) {
        val textColor = ContextCompat.getColor(activity, R.color.on_surface)
        val menu = popup(activity)
        menu.addHeader(activity.getString(R.string.music_speed))
        MusicSpeeds.options(activity).forEach { (speed, label) ->
            menu.addMenu(
                PopupMenu.Option(0, label, textColor).apply {
                    setChecked(speed == controller.state().speed)
                    setSelectListener { controller.setSpeed(speed) }
                },
            )
        }
        menu.showInDialog(anchor, dialog)
    }

    private fun showSleepTimer(anchor: View) {
        val textColor = ContextCompat.getColor(activity, R.color.on_surface)
        val menu = popup(activity)
        menu.addHeader(activity.getString(R.string.music_sleep_timer))
        val remainingMinutes = ((controller.state().sleepRemainingMs + 59_999L) / 60_000L).toInt()
        sleepMinutes.forEach { minutes ->
            val label = if (minutes == 0) {
                activity.getString(R.string.music_not_set)
            } else {
                activity.getString(R.string.music_minutes, minutes)
            }
            menu.addMenu(
                PopupMenu.Option(0, label, textColor).apply {
                    setChecked(minutes == remainingMinutes)
                    setSelectListener { controller.setSleepTimer(minutes) }
                },
            )
        }
        menu.showInDialog(anchor, dialog)
    }

    private fun showPlayerMenu(state: MusicState, anchor: View) {
        val textColor = ContextCompat.getColor(activity, R.color.on_surface)
        val accent = ContextCompat.getColor(activity, R.color.primary_default)
        val menu = popup(activity)

        menu.addMenu(
            PopupMenu.Option(
                0,
                activity.getString(R.string.music_background),
                textColor,
            ).apply {
                setTrailingView(switchView(activity, state.background))
                setSelectListener {
                    val enabled = !state.background
                    if (enabled) requestNotificationPermission()
                    controller.setBackground(enabled)
                }
            },
        )

        menu.addMenu(
            PopupMenu.Option(
                0,
                activity.getString(R.string.music_speed),
                textColor,
            ).apply {
                setTrailingView(valueView(activity, MusicSpeeds.label(activity, state.speed), textColor))
                setSelectListener { showSpeeds(anchor) }
            },
        )

        menu.addMenu(
            PopupMenu.Option(
                0,
                activity.getString(R.string.music_sleep_timer),
                textColor,
            ).apply {
                setTrailingView(valueView(activity, sleepLabel(activity, state.sleepRemainingMs), textColor))
                setSelectListener { showSleepTimer(anchor) }
            },
        )

        menu.addMenu(
            PopupMenu.Option(
                R.drawable.ic_music_locate,
                activity.getString(R.string.music_locate),
                textColor,
            ).apply {
                setSelectListener {
                    val current = controller.state().current?.path
                    if (current != null) {
                        onLocateFile?.invoke(current)
                        dialog.dismiss()
                    }
                }
            },
        )

        menu.addDivider()
        val tracks = state.tracks.toList()
        tracks.forEachIndexed { position, track ->
            val current = position == state.index
            menu.addMenu(
                PopupMenu.Option(
                    if (current) {
                        if (state.playing) R.drawable.ic_music_pause else R.drawable.ic_music_play
                    } else {
                        0
                    },
                    queueLabel(track, tracks.size),
                    if (current) accent else textColor,
                ).apply {
                    setSelectListener { controller.play(track.path) }
                },
            )
        }
        menu.showInDialog(anchor, dialog)
    }

    private fun popup(activity: Activity): PopupMenu = PopupMenu(activity)
        .setWidthDp(230f)
        .setMaxHeightDp(560f)
        .setBottomMarginDp(18f)
        .setHorizontalAlignment(PopupMenu.ALIGN_END)

    private fun switchView(context: Context, checked: Boolean): SwitchCompat = SwitchCompat(context).apply {
        isChecked = checked
        isClickable = false
        isFocusable = false
    }

    private fun queueLabel(track: MusicTrack, count: Int): String {
        val name = track.name
        val stem = name.substringBeforeLast('.', name)
        val label = if (track.title.equals(stem, ignoreCase = true)) name else "${track.title}  $name"
        return if (count > 1) "$label  ·  $count tracks" else label
    }

    private fun valueView(context: Context, text: String, color: Int): TextView = TextView(context).apply {
        this.text = text
        setTextColor(color)
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun sleepLabel(context: Context, remainingMs: Long): String {
        if (remainingMs <= 0L) return context.getString(R.string.music_not_set)
        val minutes = (remainingMs + 59_999L) / 60_000L
        return context.getString(R.string.music_minutes, minutes.toInt())
    }

    private fun format(ms: Long): String {
        val total = (ms.coerceAtLeast(0L) / 1000L).toInt()
        val seconds = total % 60
        return "${total / 60}:${if (seconds < 10) "0" else ""}$seconds"
    }

    private companion object {
        const val REQUEST_NOTIFICATIONS = 4201
    }
}
