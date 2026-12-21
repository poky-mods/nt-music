package bin.nt.plus.music.player

import android.media.MediaMetadataRetriever
import java.io.File

data class MusicTrack(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
) {
    val name: String get() = File(path).name

    companion object {

        fun from(path: String): MusicTrack {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(path)
                val title = value(retriever, MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?: File(path).nameWithoutExtension
                val artist = value(retriever, MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?: value(retriever, MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?: "Unknown artist"
                val album = value(retriever, MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                val duration = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION,
                )?.toLongOrNull() ?: 0L
                return MusicTrack(path, title, artist, album, duration)
            } catch (_: Exception) {
                return MusicTrack(path, File(path).nameWithoutExtension, "Unknown artist", "", 0L)
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

        private fun value(retriever: MediaMetadataRetriever, key: Int): String? =
            retriever.extractMetadata(key)?.takeIf { it.isNotBlank() }?.trim()
    }
}
