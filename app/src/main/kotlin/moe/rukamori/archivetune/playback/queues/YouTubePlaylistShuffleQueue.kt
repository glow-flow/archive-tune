/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.queues

import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.extensions.toMediaItem
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.models.MediaMetadata

internal class YouTubePlaylistShuffleQueue(
    private val playlistId: String,
) : Queue {
    override val preloadItem: MediaMetadata? = null
    private var continuation: String? = null
    private var resolvedPlaylistId: String = playlistId
    private val seenContinuations = mutableSetOf<String>()

    override suspend fun getInitialStatus(): Queue.Status =
        withContext(IO) {
            val page = YouTube.playlist(playlistId).getOrThrow()
            resolvedPlaylistId = page.playlist.id
            continuation =
                page.songsContinuation?.takeIf { it.isNotBlank() }
                    ?: page.continuation?.takeIf { it.isNotBlank() }
            seenContinuations.clear()
            Queue.Status(
                title = page.playlist.title,
                items = page.songs.shuffled().map { it.toMediaItem() },
                mediaItemIndex = 0,
            )
        }

    override fun hasNextPage(): Boolean = continuation != null

    override suspend fun nextPage(): List<MediaItem> =
        withContext(IO) {
            val token = continuation ?: return@withContext emptyList()
            if (!seenContinuations.add(token)) {
                continuation = null
                return@withContext emptyList()
            }
            val next = YouTube.playlistContinuation(token, resolvedPlaylistId).getOrThrow()
            continuation = next.continuation?.takeIf { it.isNotBlank() }
            next.songs.shuffled().map { it.toMediaItem() }
        }
}
