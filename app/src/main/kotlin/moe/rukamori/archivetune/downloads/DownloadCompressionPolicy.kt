/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.downloads

/**
 * Policy governing whether an existing downloaded audio track should be re-downloaded
 * in compact (~50 kbps Opus, itag 249) quality, and estimating the reclaimed storage.
 */
object DownloadCompressionPolicy {
    const val COMPACT_TARGET_ITAG = 249
    const val COMPACT_MAX_BITRATE_BPS = 75_000
    const val COMPACT_TARGET_BYTES_PER_SEC = 6_250L
    const val COMPACT_MAX_BYTES_PER_SEC = 9_500L

    private const val UNKNOWN_DURATION_MAX_BYTES = 2_000_000L
    private const val UNKNOWN_DURATION_TARGET_BYTES = 1_250_000L

    fun needsCompression(
        itag: Int?,
        bitrate: Int?,
        bytesDownloaded: Long,
        durationSec: Int,
    ): Boolean {
        if (itag == COMPACT_TARGET_ITAG) return false
        if (bitrate != null && bitrate > 0) return bitrate > COMPACT_MAX_BITRATE_BPS
        if (bytesDownloaded <= 0L) return false
        return if (durationSec > 0) {
            (bytesDownloaded / durationSec) > COMPACT_MAX_BYTES_PER_SEC
        } else {
            bytesDownloaded > UNKNOWN_DURATION_MAX_BYTES
        }
    }

    fun estimateSavedBytes(
        bytesDownloaded: Long,
        durationSec: Int,
    ): Long {
        if (bytesDownloaded <= 0L) return 0L
        val targetBytes =
            if (durationSec > 0) {
                durationSec.toLong() * COMPACT_TARGET_BYTES_PER_SEC
            } else {
                UNKNOWN_DURATION_TARGET_BYTES
            }
        return (bytesDownloaded - targetBytes).coerceAtLeast(0L)
    }
}
