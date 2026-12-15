/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playlistexport

import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

@Immutable
data class ExportablePlaylist(
    val id: String,
    val name: String,
    val songCount: Int,
    val suggestedFileName: String,
)

class ObserveExportablePlaylistsUseCase @Inject constructor() {
    operator fun invoke(): Flow<List<ExportablePlaylist>> = flowOf(emptyList())
}

class ExportPlaylistAsCsvUseCase @Inject constructor() {
    suspend operator fun invoke(
        playlistId: String,
        destination: Uri,
    ) = Unit
}
