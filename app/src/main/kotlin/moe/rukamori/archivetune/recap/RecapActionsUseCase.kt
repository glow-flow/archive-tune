/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.recap

import android.graphics.Typeface
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import moe.rukamori.archivetune.db.entities.Album
import moe.rukamori.archivetune.db.entities.Artist
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.playback.PlayerConnection
import javax.inject.Inject

sealed interface RecapMenu {
    data class SongMenu(val song: Song) : RecapMenu
    data class ArtistMenu(val artist: Artist) : RecapMenu
    data class AlbumMenu(val album: Album) : RecapMenu
}

class RecapActionsUseCase @Inject constructor() {
    internal fun attach(connection: PlayerConnection) {}
    internal fun detach(connection: PlayerConnection) {}
    internal fun releaseMute() {}
    internal fun toggleMute() {}
    internal fun playback(): Flow<RecapPlayback> = flowOf(RecapPlayback())
    internal suspend fun share(data: RecapData, chapter: RecapChapter, font: Typeface): Uri = Uri.EMPTY
    internal suspend fun play(data: RecapData, songId: String?, title: String) {}
    internal suspend fun startSoundtrack(data: RecapData, title: String) {}
    internal suspend fun menu(entry: RecapEntry): RecapMenu = throw UnsupportedOperationException("Recap disabled")
}
