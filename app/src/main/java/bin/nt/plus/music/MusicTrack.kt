package bin.nt.plus.music

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import java.io.File
import kotlin.math.max

data class MusicTrack(
    val path: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artwork: Bitmap?,
    val artworkBytes: ByteArray? = null,
) {
    val name: String get() = File(path).name

    companion object {

        fun from(path: String): MusicTrack {
            val retriever = MediaMetadataRetriever()
            var artwork: Bitmap? = null
            var artworkBytes: ByteArray? = null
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
                artworkBytes = retriever.embeddedPicture?.takeIf { it.isNotEmpty() }
                artwork = artworkBytes?.let(::decodeArtwork)
                return MusicTrack(path, title, artist, album, duration, artwork, artworkBytes)
            } catch (_: Exception) {
                return MusicTrack(path, File(path).nameWithoutExtension, "Unknown artist", "", 0L, null, null)
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

        private fun value(retriever: MediaMetadataRetriever, key: Int): String? =
            retriever.extractMetadata(key)?.takeIf { it.isNotBlank() }?.trim()

        private fun decodeArtwork(bytes: ByteArray): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val scale = max(1, max(bounds.outWidth, bounds.outHeight) / 512)
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = scale },
            ) ?: return null
            if (max(decoded.width, decoded.height) <= 512) return decoded
            val ratio = 512f / max(decoded.width, decoded.height)
            return Bitmap.createScaledBitmap(
                decoded,
                max(1, (decoded.width * ratio).toInt()),
                max(1, (decoded.height * ratio).toInt()),
                true,
            )
        }
    }
}
