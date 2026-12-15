/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.aicontentfilter

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import moe.rukamori.archivetune.innertube.models.YTItem
import javax.inject.Inject

class ObserveAiContentFilterUseCase @Inject constructor() {
    operator fun invoke(): Flow<Pair<AiContentFilterSettings, AiContentFilterStatus>> =
        flowOf(AiContentFilterSettings(false, false) to AiContentFilterStatus(0, 0, 0L))
}

class UpdateAiContentFilterSettingsUseCase @Inject constructor() {
    suspend fun setEnabled(enabled: Boolean) {}
    suspend fun setIncludeModerateConfidence(enabled: Boolean) {}
}

class RefreshAiContentFilterUseCase @Inject constructor() {
    suspend operator fun invoke(force: Boolean): AiContentFilterRefreshResult =
        AiContentFilterRefreshResult.Unavailable
}

class LoadAiContentFilterPolicyUseCase @Inject constructor() {
    suspend operator fun invoke(): AiContentFilterPolicy = AiContentFilterPolicy.Disabled
}

class FilterAiContentUseCase @Inject constructor() {
    operator fun <T : YTItem> invoke(items: List<T>, policy: AiContentFilterPolicy): List<T> = items
}
