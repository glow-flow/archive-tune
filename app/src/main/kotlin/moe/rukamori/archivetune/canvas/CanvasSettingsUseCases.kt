/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.canvas

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StartCanvasPolicyUseCase @Inject constructor() {
    fun start(scope: CoroutineScope) = Unit
}

class CanvasSettingsUseCases @Inject constructor() {
    val policy = CanvasNetworkAccess.policy
    val spotifyConnected = MutableStateFlow(false).asStateFlow()

    suspend fun setEnabled(enabled: Boolean) = Unit
    suspend fun setSource(source: CanvasSource) = Unit
    suspend fun setWifiOnly(wifiOnly: Boolean) = Unit
    suspend fun setCacheLimit(limitMb: Int) = Unit
    suspend fun cacheBytes(): Long = 0L
    suspend fun clearCache() = Unit

    fun pendingHealth(policy: CanvasPolicy, spotifyConnected: Boolean): CanvasHealthStatus =
        CanvasHealthStatus()

    suspend fun checkHealth(policy: CanvasPolicy, spotifyConnected: Boolean): CanvasHealthStatus =
        CanvasHealthStatus()

    companion object {
        val CACHE_LIMITS: List<Int> = listOf(0, 64, 128, 256, 512, 1024, 2048, 4096, 8192, -1)
    }
}
