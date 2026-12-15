/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.canvas

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@Immutable
data class CanvasPlaybackRequest(
    val mediaId: String,
    val title: String,
    val artist: String,
    val storefront: String,
    val requireVertical: Boolean,
)

class CanvasPlaybackUseCase @Inject constructor() {
    val policy = CanvasNetworkAccess.policy
    val revision = MutableStateFlow(0L).asStateFlow()
    val spotifyConnected = MutableStateFlow(false).asStateFlow()

    suspend fun load(request: CanvasPlaybackRequest, policy: CanvasPolicy): CanvasVideo? = null

    suspend fun refresh(request: CanvasPlaybackRequest): Boolean = false
}
