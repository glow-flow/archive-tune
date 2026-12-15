/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.sponsorblock

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class ObserveSponsorBlockSettingsUseCase @Inject constructor() {
    operator fun invoke(): Flow<SponsorBlockSettings> = flowOf(SponsorBlockSettings.Default)
}

class SetSponsorBlockEnabledUseCase @Inject constructor() {
    suspend operator fun invoke(enabled: Boolean) {}
}

class SetSponsorBlockCategoriesUseCase @Inject constructor() {
    suspend operator fun invoke(categories: Set<SponsorBlockCategory>) {}
}

class SetSponsorBlockApiUrlUseCase @Inject constructor() {
    suspend operator fun invoke(apiUrl: String) {}
}

class ValidateSponsorBlockApiUrlUseCase @Inject constructor() {
    operator fun invoke(apiUrl: String): Boolean = true
}
