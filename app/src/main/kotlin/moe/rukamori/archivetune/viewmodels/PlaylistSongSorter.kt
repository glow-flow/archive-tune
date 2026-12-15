/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.viewmodels

import moe.rukamori.archivetune.constants.PlaylistSongSortType
import moe.rukamori.archivetune.db.entities.PlaylistSong
import moe.rukamori.archivetune.extensions.reversed
import java.text.Collator
import java.util.Locale

internal fun sortPlaylistSongs(
    songs: List<PlaylistSong>,
    sortType: PlaylistSongSortType,
    sortDescending: Boolean,
    hideVideo: Boolean,
    locale: Locale = Locale.getDefault(),
): List<PlaylistSong> {
    val visibleSongs =
        songs
            .filter { playlistSong -> playlistSong.song.artists.none { it.blockedAt != null } }
            .filter { playlistSong -> !hideVideo || !playlistSong.song.song.isMusicVideo }
    return when (sortType) {
        PlaylistSongSortType.CUSTOM -> {
            visibleSongs
        }

        PlaylistSongSortType.CREATE_DATE -> {
            visibleSongs.sortedBy { it.map.id }
        }

        PlaylistSongSortType.NAME -> {
            visibleSongs.sortedBy { it.song.song.title }
        }

        PlaylistSongSortType.ARTIST -> {
            val collator = Collator.getInstance(locale)
            collator.strength = Collator.PRIMARY
            visibleSongs.sortedWith(
                compareBy(collator) { song ->
                    song.song.artists.joinToString("") { artist -> artist.name }
                },
            )
        }

        PlaylistSongSortType.PLAY_TIME -> {
            visibleSongs.sortedBy { it.song.song.totalPlayTime }
        }
    }.reversed(sortDescending && sortType != PlaylistSongSortType.CUSTOM)
}
