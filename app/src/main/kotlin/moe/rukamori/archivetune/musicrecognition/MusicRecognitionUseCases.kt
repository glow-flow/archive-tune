/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.musicrecognition

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject

class DecodeRecognitionDetailsUseCase @Inject constructor() {
    suspend operator fun invoke(encodedTrack: String): Result<RecognizedTrack?> = Result.success(null)
}

class RecognizeMusicUseCase @Inject constructor() {
    suspend operator fun invoke(
        onPhaseChanged: (RecognitionPhase) -> Unit,
        onCaptureProgress: (AudioCaptureProgress) -> Unit = {},
    ): Result<RecognizedTrack> =
        Result.failure(MusicRecognitionException(MusicRecognitionFailure.RecognitionFailed))
}

class ObserveRecognitionHistoryUseCase @Inject constructor() {
    operator fun invoke(): Flow<List<RecognitionHistoryEntry>> = flowOf(emptyList())
}

class FilterRecognitionHistoryUseCase @Inject constructor() {
    operator fun invoke(
        history: List<RecognitionHistoryEntry>,
        query: String,
    ): List<RecognitionHistoryEntry> = history
}

class ObserveFloatingRecognitionSettingUseCase @Inject constructor() {
    operator fun invoke(): Flow<FloatingRecognitionSetting> =
        flowOf(FloatingRecognitionSetting(enabled = false, available = false))
}

class SetFloatingRecognitionEnabledUseCase @Inject constructor() {
    suspend operator fun invoke(enabled: Boolean) = Unit
}

class IsFloatingRecognitionEnabledUseCase @Inject constructor() {
    suspend operator fun invoke(): Boolean = false
}
