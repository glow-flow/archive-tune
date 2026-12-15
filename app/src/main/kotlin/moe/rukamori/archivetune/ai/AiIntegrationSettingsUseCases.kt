/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import moe.rukamori.archivetune.constants.AiApiValidationStatus
import moe.rukamori.archivetune.constants.AiProvider
import javax.inject.Inject

class ObserveAiIntegrationSettingsUseCase @Inject constructor() {
    operator fun invoke(): Flow<AiIntegrationSettingsData> = flowOf(
        AiIntegrationSettingsData(
            provider = AiProvider.NONE,
            apiKey = "",
            customEndpoint = "",
            validationStatus = AiApiValidationStatus.UNKNOWN,
            selectedModel = "",
            customModel = "",
            customPrompt = "",
            requestParameters = "",
        ),
    )
}

class UpdateAiIntegrationSettingsUseCase @Inject constructor() {
    suspend fun setProvider(provider: AiProvider) {}
    suspend fun setApiKey(apiKey: String) {}
    suspend fun setCustomEndpoint(endpoint: String) {}
    suspend fun setSelectedModel(model: String) {}
    suspend fun setCustomModel(model: String) {}
    suspend fun setCustomPrompt(prompt: String) {}
    suspend fun setRequestParameters(value: String) {}
}

class FetchAiModelsUseCase @Inject constructor() {
    suspend operator fun invoke(config: AiServiceConfig): List<AiModelOption> = emptyList()
}

class TestAiIntegrationUseCase @Inject constructor() {
    suspend operator fun invoke(): Boolean = false
}
