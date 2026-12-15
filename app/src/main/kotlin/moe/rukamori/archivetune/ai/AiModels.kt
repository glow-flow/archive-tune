/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ai

import androidx.compose.runtime.Immutable
import moe.rukamori.archivetune.constants.AiApiValidationStatus
import moe.rukamori.archivetune.constants.AiProvider

@Immutable
data class AiModelOption(
    val id: String,
    val displayName: String,
)

@Immutable
data class AiServiceConfig(
    val provider: AiProvider,
    val apiKey: String,
    val customEndpoint: String,
    val model: String,
    val requestParameters: String = "",
) {
    val canCallApi: Boolean
        get() = false
}

data class AiIntegrationSettingsData(
    val provider: AiProvider,
    val apiKey: String,
    val customEndpoint: String,
    val validationStatus: AiApiValidationStatus,
    val selectedModel: String,
    val customModel: String,
    val customPrompt: String,
    val requestParameters: String,
) {
    fun toServiceConfig(): AiServiceConfig = AiServiceConfig(
        provider = provider,
        apiKey = apiKey,
        customEndpoint = customEndpoint,
        model = if (provider == AiProvider.CUSTOM) customModel else selectedModel,
        requestParameters = requestParameters,
    )
}
