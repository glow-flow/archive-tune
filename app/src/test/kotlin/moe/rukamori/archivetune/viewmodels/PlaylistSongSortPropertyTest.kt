/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.viewmodels

import moe.rukamori.archivetune.constants.PlaylistSongSortType
import moe.rukamori.archivetune.db.entities.AlbumEntity
import moe.rukamori.archivetune.db.entities.ArtistEntity
import moe.rukamori.archivetune.db.entities.PlaylistSong
import moe.rukamori.archivetune.db.entities.PlaylistSongMap
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.db.entities.SongEntity
import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

class PlaylistSongSortPropertyTest {
    private data class SortCase(
        val songs: List<PlaylistSong>,
        val sortType: PlaylistSongSortType,
        val descending: Boolean,
        val hideVideo: Boolean,
    )

    private val sortCaseGen =
        object : Gen<SortCase> {
            private val names = listOf("Alice", "Bob", "Zoe", "Charlie", "Delta", "Echo")

            override fun sample(random: Random): SortCase {
                val count = random.nextInt(0, 20)
                val songs =
                    List(count) { idx ->
                        val artistCount = random.nextInt(0, 3)
                        val artists =
                            List(artistCount) { aIdx ->
                                ArtistEntity(
                                    id = "a_${idx}_$aIdx",
                                    name = names[random.nextInt(names.size)],
                                    blockedAt = if (random.nextInt(10) == 0) LocalDateTime.of(2026, 1, 1, 0, 0) else null,
                                )
                            }
                        PlaylistSong(
                            map = PlaylistSongMap(id = idx + 1, playlistId = "p1", songId = "s$idx", position = idx),
                            song =
                                Song(
                                    song =
                                        SongEntity(
                                            id = "s$idx",
                                            title = "Track ${names[random.nextInt(names.size)]} $idx",
                                            totalPlayTime = random.nextLong(0L, 10_000L),
                                            isMusicVideo = random.nextInt(4) == 0,
                                        ),
                                    artists = artists,
                                    album = AlbumEntity(id = "alb$idx", title = "Album ${random.nextInt(100)}", songCount = 1, duration = 180),
                                ),
                        )
                    }
                val types = PlaylistSongSortType.entries
                return SortCase(
                    songs = songs,
                    sortType = types[random.nextInt(types.size)],
                    descending = random.nextBoolean(),
                    hideVideo = random.nextBoolean(),
                )
            }
        }

    @Test
    fun sortPlaylistSongsRespectsFiltersCustomNonReversalAndAlbumIndependence() {
        PropertyRunner.forAll(sortCaseGen, iterations = 400, name = "sortPlaylistSongs") { case ->
            val result =
                sortPlaylistSongs(
                    songs = case.songs,
                    sortType = case.sortType,
                    sortDescending = case.descending,
                    hideVideo = case.hideVideo,
                    locale = Locale.US,
                )

            // P1: No blocked artist ever survives
            assertTrue(result.all { ps -> ps.song.artists.none { it.blockedAt != null } })

            // P2: hideVideo excludes all music videos
            if (case.hideVideo) {
                assertTrue(result.none { it.song.song.isMusicVideo })
            }

            // P3: CUSTOM sort is never reversed by sortDescending
            if (case.sortType == PlaylistSongSortType.CUSTOM) {
                val flipped =
                    sortPlaylistSongs(
                        songs = case.songs,
                        sortType = PlaylistSongSortType.CUSTOM,
                        sortDescending = !case.descending,
                        hideVideo = case.hideVideo,
                        locale = Locale.US,
                    )
                assertEquals(result.map { it.song.id }, flipped.map { it.song.id })
            }

            // P4: ARTIST sort is completely independent of album titles
            if (case.sortType == PlaylistSongSortType.ARTIST) {
                val mutatedAlbums =
                    case.songs.mapIndexed { idx, ps ->
                        ps.copy(
                            song = ps.song.copy(album = AlbumEntity(id = "mut$idx", title = "ZZZ_${case.songs.size - idx}", songCount = 1, duration = 180)),
                        )
                    }
                val mutatedResult =
                    sortPlaylistSongs(
                        songs = mutatedAlbums,
                        sortType = PlaylistSongSortType.ARTIST,
                        sortDescending = case.descending,
                        hideVideo = case.hideVideo,
                        locale = Locale.US,
                    )
                assertEquals(result.map { it.song.id }, mutatedResult.map { it.song.id })
            }
        }
    }
}
