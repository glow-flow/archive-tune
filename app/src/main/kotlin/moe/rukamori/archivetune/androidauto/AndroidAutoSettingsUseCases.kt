/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.androidauto

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class AndroidAutoSettingsUseCases @Inject constructor() {
    val configuration: Flow<AndroidAutoConfiguration> = flowOf(AndroidAutoConfiguration())
    val networkState: Flow<AndroidAutoNetworkState> = flowOf(AndroidAutoNetworkState())

    fun observeSettings(): Flow<AndroidAutoSettingsSnapshot> = flowOf(
        AndroidAutoSettingsSnapshot(
            configuration = AndroidAutoConfiguration(),
            connectionStatus = AndroidAutoConnectionStatus.DISCONNECTED,
            hasLocalAudioPermission = false,
        ),
    )

    fun currentConfiguration(): AndroidAutoConfiguration = AndroidAutoConfiguration()
    fun hasLocalAudioPermission(): Boolean = false
    fun isOnlinePlaybackAllowed(configuration: AndroidAutoConfiguration): Boolean = false
    fun isRemoteArtworkAllowed(configuration: AndroidAutoConfiguration): Boolean = false
    fun isOnlinePlaybackAllowed(configuration: AndroidAutoConfiguration, network: AndroidAutoNetworkState): Boolean = false
    fun isRemoteArtworkAllowed(configuration: AndroidAutoConfiguration, network: AndroidAutoNetworkState): Boolean = false

    suspend fun setOnlineRecommendations(enabled: Boolean) {}
    suspend fun setOnlineVoiceSearch(enabled: Boolean) {}
    suspend fun setLocalSongs(enabled: Boolean) {}
    suspend fun setMeteredPlayback(enabled: Boolean) {}
    suspend fun setMeteredArtwork(enabled: Boolean) {}
    suspend fun setAction(slot: AndroidAutoActionSlot, action: AndroidAutoCustomAction, current: AndroidAutoConfiguration) {}
}
