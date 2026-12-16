/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback

internal class PlaybackStreamRecoveryTracker(
    private val maxAttempts: Int = 1,
) {
    private var attemptedMediaId: String? = null
    private var attempts: Int = 0

    fun currentAttemptCount(mediaId: String): Int = if (attemptedMediaId == mediaId) attempts else 0

    fun registerRetryAttempt(mediaId: String): Boolean {
        if (attemptedMediaId != mediaId) {
            attemptedMediaId = mediaId
            attempts = 0
        }
        if (attempts >= maxAttempts) return false
        attempts += 1
        return true
    }

    fun onPlaybackRecovered(mediaId: String?) {
        if (mediaId == null) return
        if (attemptedMediaId == mediaId) {
            attemptedMediaId = null
            attempts = 0
        }
    }

    fun onMediaItemChanged(currentMediaId: String?) {
        if (attemptedMediaId != currentMediaId) {
            attemptedMediaId = null
            attempts = 0
        }
    }

    fun reset(mediaId: String? = null) {
        if (mediaId == null || attemptedMediaId == mediaId) {
            attemptedMediaId = null
            attempts = 0
        }
    }
}
