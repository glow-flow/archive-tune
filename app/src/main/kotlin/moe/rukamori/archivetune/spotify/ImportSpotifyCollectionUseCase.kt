/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.spotify

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import moe.rukamori.archivetune.db.MusicDatabase
import moe.rukamori.archivetune.db.entities.PlaylistEntity
import moe.rukamori.archivetune.db.entities.PlaylistSongMap
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.models.MediaMetadata
import moe.rukamori.archivetune.spotify.models.SpotifyTrack
import moe.rukamori.archivetune.utils.FuzzyMatcher
import moe.rukamori.archivetune.utils.reportException
import java.time.LocalDateTime
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class SpotifyImportProgress(
    val resolved: Int = 0,
    val total: Int = 0,
    val matched: Int = 0,
    val failed: Int = 0,
)

@Immutable
data class SpotifyImportResult(
    val matched: Int,
    val failed: Int,
    val total: Int,
    val playlistId: String? = null,
)

sealed interface SpotifyImportUiState {
    data object Idle : SpotifyImportUiState

    @Immutable
    data class Running(
        val progress: SpotifyImportProgress,
    ) : SpotifyImportUiState

    @Immutable
    data class Completed(
        val result: SpotifyImportResult,
    ) : SpotifyImportUiState

    @Immutable
    data class Failed(
        val message: String?,
    ) : SpotifyImportUiState
}

@Singleton
class ImportSpotifyCollectionUseCase
    @Inject
    constructor(
        private val database: MusicDatabase,
    ) {
        private sealed interface ResolvedTrack {
            val songId: String

            data class Local(
                val song: Song,
            ) : ResolvedTrack {
                override val songId: String get() = song.id
            }

            data class Remote(
                val metadata: MediaMetadata,
            ) : ResolvedTrack {
                override val songId: String get() = metadata.id
            }
        }

        suspend fun importPlaylist(
            playlistName: String,
            spotifyPlaylistId: String,
            tracks: List<SpotifyTrack>,
            onProgress: (SpotifyImportProgress) -> Unit = {},
        ): SpotifyImportResult =
            withContext(Dispatchers.IO) {
                val total = tracks.size
                onProgress(SpotifyImportProgress(resolved = 0, total = total, matched = 0, failed = 0))
                if (tracks.isEmpty()) {
                    return@withContext SpotifyImportResult(matched = 0, failed = 0, total = 0)
                }

                val resolvedTracks = resolveTracks(tracks, onProgress)
                val matchedCount = resolvedTracks.size
                val failedCount = (total - matchedCount).coerceAtLeast(0)

                val playlistId =
                    database.withTransaction {
                        val now = LocalDateTime.now()
                        val browseId = "spotify:$spotifyPlaylistId"

                        resolvedTracks.forEach { resolved ->
                            if (resolved is ResolvedTrack.Remote) {
                                database.insert(resolved.metadata)
                            }
                        }

                        val existingPlaylist = database.playlistEntityByBrowseId(browseId)
                        val targetPlaylist =
                            if (existingPlaylist != null) {
                                val updated =
                                    existingPlaylist.copy(
                                        name = playlistName,
                                        isEditable = true,
                                        bookmarkedAt = existingPlaylist.bookmarkedAt ?: now,
                                        lastUpdateTime = now,
                                    )
                                database.update(updated)
                                updated
                            } else {
                                PlaylistEntity(
                                    name = playlistName,
                                    browseId = browseId,
                                    createdAt = now,
                                    lastUpdateTime = now,
                                    isEditable = true,
                                    bookmarkedAt = now,
                                ).also { database.insert(it) }
                            }

                        val existingMaps = database.getPlaylistSongs(targetPlaylist.id)
                        val existingSongIds = existingMaps.mapTo(HashSet(existingMaps.size)) { it.map.songId }
                        var nextPosition = (existingMaps.maxOfOrNull { it.map.position } ?: -1) + 1

                        resolvedTracks.forEach { resolved ->
                            val songId = resolved.songId
                            if (existingSongIds.add(songId)) {
                                database.insert(
                                    PlaylistSongMap(
                                        playlistId = targetPlaylist.id,
                                        songId = songId,
                                        position = nextPosition++,
                                    ),
                                )
                            }
                        }

                        targetPlaylist.id
                    }

                SpotifyImportResult(
                    matched = matchedCount,
                    failed = failedCount,
                    total = total,
                    playlistId = playlistId,
                )
            }

        suspend fun importLikedSongs(
            tracks: List<SpotifyTrack>,
            asPlaylist: Boolean,
            onProgress: (SpotifyImportProgress) -> Unit = {},
        ): SpotifyImportResult {
            if (asPlaylist) {
                return importPlaylist(
                    playlistName = SPOTIFY_LIKED_SONGS_PLAYLIST_NAME,
                    spotifyPlaylistId = SPOTIFY_LIKED_SONGS_BROWSE_SUFFIX,
                    tracks = tracks,
                    onProgress = onProgress,
                )
            }

            return withContext(Dispatchers.IO) {
                val total = tracks.size
                onProgress(SpotifyImportProgress(resolved = 0, total = total, matched = 0, failed = 0))
                if (tracks.isEmpty()) {
                    return@withContext SpotifyImportResult(matched = 0, failed = 0, total = 0)
                }

                val resolvedTracks = resolveTracks(tracks, onProgress)
                val matchedCount = resolvedTracks.size
                val failedCount = (total - matchedCount).coerceAtLeast(0)

                database.withTransaction {
                    val now = LocalDateTime.now()
                    resolvedTracks.forEach { resolved ->
                        when (resolved) {
                            is ResolvedTrack.Local -> {
                                val entity = resolved.song.song
                                if (!entity.liked) {
                                    database.update(
                                        entity.copy(
                                            liked = true,
                                            likedDate = entity.likedDate ?: now,
                                            inLibrary =
                                                if (entity.isLocal) {
                                                    entity.inLibrary
                                                } else {
                                                    entity.inLibrary ?: now
                                                },
                                        ),
                                    )
                                }
                            }

                            is ResolvedTrack.Remote -> {
                                database.insert(resolved.metadata) { entity ->
                                    entity.copy(
                                        liked = true,
                                        likedDate = entity.likedDate ?: now,
                                        inLibrary = entity.inLibrary ?: now,
                                    )
                                }
                                val stored = database.getSongByIdBlocking(resolved.metadata.id)?.song
                                if (stored != null && !stored.liked) {
                                    database.update(
                                        stored.copy(
                                            liked = true,
                                            likedDate = stored.likedDate ?: now,
                                            inLibrary =
                                                if (stored.isLocal) {
                                                    stored.inLibrary
                                                } else {
                                                    stored.inLibrary ?: now
                                                },
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                SpotifyImportResult(
                    matched = matchedCount,
                    failed = failedCount,
                    total = total,
                )
            }
        }

        private suspend fun resolveTracks(
            tracks: List<SpotifyTrack>,
            onProgress: (SpotifyImportProgress) -> Unit,
        ): List<ResolvedTrack> {
            val localSongs = database.allSongs().first()
            val semaphore = Semaphore(MAX_CONCURRENT_RESOLUTIONS)
            val resolvedCount = AtomicInteger(0)
            val matchedCount = AtomicInteger(0)
            val failedCount = AtomicInteger(0)
            val total = tracks.size

            return coroutineScope {
                tracks
                    .map { track ->
                        async {
                            val resolved =
                                semaphore.withPermit {
                                    resolveSingleTrack(track, localSongs)
                                }
                            if (resolved != null) {
                                matchedCount.incrementAndGet()
                            } else {
                                failedCount.incrementAndGet()
                            }
                            onProgress(
                                SpotifyImportProgress(
                                    resolved = resolvedCount.incrementAndGet(),
                                    total = total,
                                    matched = matchedCount.get(),
                                    failed = failedCount.get(),
                                ),
                            )
                            resolved
                        }
                    }.awaitAll()
                    .filterNotNull()
            }
        }

        private suspend fun resolveSingleTrack(
            track: SpotifyTrack,
            localSongs: List<Song>,
        ): ResolvedTrack? {
            val artistNames = track.artists.map { it.name }.filter(String::isNotBlank)
            val localMatch =
                if (localSongs.isNotEmpty()) {
                    FuzzyMatcher.bestSongMatch(
                        candidates = localSongs,
                        title = track.name,
                        artists = artistNames,
                    )
                } else {
                    null
                }
            if (localMatch != null) {
                return ResolvedTrack.Local(localMatch)
            }

            return try {
                SpotifyPlaybackResolver
                    .resolveToMetadata(track)
                    ?.let(ResolvedTrack::Remote)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                reportException(error)
                null
            }
        }

        private companion object {
            const val MAX_CONCURRENT_RESOLUTIONS = 4
            const val SPOTIFY_LIKED_SONGS_PLAYLIST_NAME = "Spotify Liked Songs"
            const val SPOTIFY_LIKED_SONGS_BROWSE_SUFFIX = "liked_songs"
        }
    }
