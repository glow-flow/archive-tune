/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.scrobbling

import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import moe.rukamori.archivetune.BuildConfig
import moe.rukamori.archivetune.constants.LastFmProvider
import javax.inject.Inject
import javax.inject.Singleton

data class LastFmSettingsData(
    val serviceConfig: LastFmServiceConfig,
    val username: String,
    val sessionKey: String,
    val scrobblingEnabled: Boolean,
    val nowPlayingEnabled: Boolean,
    val minTrackDurationSeconds: Int,
    val scrobbleDelayPercent: Float,
    val scrobbleDelaySeconds: Int,
) {
    val isLoggedIn: Boolean
        get() = sessionKey.isNotBlank()
}

data class LastFmServiceConfig(
    val provider: LastFmProvider,
    val customEndpoint: String,
    val apiKeyOverride: String,
    val secretOverride: String,
    val endpoint: String,
    val apiKey: String,
    val secret: String,
    val endpointValid: Boolean,
) {
    val initialized: Boolean
        get() = false

    fun apply(sessionKey: String?) = Unit

    companion object {
        private const val DEFAULT_ENDPOINT = "https://ws.audioscrobbler.com/2.0/"
        private const val LIBREFM_ENDPOINT = "https://libre.fm/2.0/"

        fun fromPreferences(
            preferences: Preferences,
            defaultApiKey: String = BuildConfig.LASTFM_API_KEY,
            defaultSecret: String = BuildConfig.LASTFM_SECRET,
        ): LastFmServiceConfig =
            fromValues(
                provider = LastFmProvider.LASTFM,
                customEndpoint = "",
                apiKeyOverride = "",
                secretOverride = "",
                defaultApiKey = defaultApiKey,
                defaultSecret = defaultSecret,
            )

        fun fromValues(
            provider: LastFmProvider,
            customEndpoint: String,
            apiKeyOverride: String,
            secretOverride: String,
            defaultApiKey: String = BuildConfig.LASTFM_API_KEY,
            defaultSecret: String = BuildConfig.LASTFM_SECRET,
        ): LastFmServiceConfig {
            val normalized = normalizeEndpointOrNull(customEndpoint)
            val endpoint =
                when (provider) {
                    LastFmProvider.LASTFM -> DEFAULT_ENDPOINT
                    LastFmProvider.LIBREFM -> LIBREFM_ENDPOINT
                    LastFmProvider.CUSTOM -> normalized ?: DEFAULT_ENDPOINT
                }
            return LastFmServiceConfig(
                provider = provider,
                customEndpoint = customEndpoint,
                apiKeyOverride = apiKeyOverride,
                secretOverride = secretOverride,
                endpoint = endpoint,
                apiKey = apiKeyOverride.ifBlank { defaultApiKey },
                secret = secretOverride.ifBlank { defaultSecret },
                endpointValid = provider != LastFmProvider.CUSTOM || normalized != null,
            )
        }

        fun normalizeEndpointOrNull(endpoint: String): String? =
            endpoint.trim().takeIf { it.startsWith("https://") || it.startsWith("http://") }
    }
}

@Singleton
class LastFmSettingsRepository @Inject constructor() {
    private val defaultSettings =
        LastFmSettingsData(
            serviceConfig = LastFmServiceConfig.fromValues(LastFmProvider.LASTFM, "", "", ""),
            username = "",
            sessionKey = "",
            scrobblingEnabled = false,
            nowPlayingEnabled = false,
            minTrackDurationSeconds = 30,
            scrobbleDelayPercent = 0.5f,
            scrobbleDelaySeconds = 180,
        )

    fun observeSettings(): Flow<LastFmSettingsData> = flowOf(defaultSettings)

    suspend fun login(
        username: String,
        password: String,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Scrobbling disabled"))

    suspend fun logout() = Unit

    suspend fun saveServiceConfig(
        provider: LastFmProvider,
        customEndpoint: String,
        apiKeyOverride: String,
        secretOverride: String,
    ): LastFmServiceConfig? = null

    suspend fun setScrobblingEnabled(enabled: Boolean) = Unit

    suspend fun setNowPlayingEnabled(enabled: Boolean) = Unit

    suspend fun setMinTrackDurationSeconds(value: Int) = Unit

    suspend fun setScrobbleDelayPercent(value: Float) = Unit

    suspend fun setScrobbleDelaySeconds(value: Int) = Unit
}
