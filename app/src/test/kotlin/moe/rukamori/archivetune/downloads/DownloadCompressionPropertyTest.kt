/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.downloads

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadCompressionPropertyTest {
    private val bytesGen: Gen<Long> = Gen.long(0L..100_000_000L)
    private val durationGen: Gen<Int> = Gen.int(-10..7_200)

    @Test
    fun p1_compactItag249NeverNeedsCompression() {
        val bitrateGen = Gen.nullable(Gen.int(-1..512_000))
        forAll(
            genA = bitrateGen,
            genB = bytesGen,
            genC = durationGen,
            iterations = 400,
            name = "P1a: itag 249 never needs compression",
        ) { bitrate, bytes, duration ->
            assertFalse(
                "Expected itag 249 to be already compact (bitrate=$bitrate, bytes=$bytes, dur=$duration)",
                DownloadCompressionPolicy.needsCompression(
                    itag = DownloadCompressionPolicy.COMPACT_TARGET_ITAG,
                    bitrate = bitrate,
                    bytesDownloaded = bytes,
                    durationSec = duration,
                ),
            )
        }
    }

    @Test
    fun p1_lowBitrateNeverNeedsCompression() {
        val itagGen = Gen.nullable(Gen.elementOf(140, 249, 250, 251, 141, 774, 0))
        val compactBitrateGen = Gen.int(1..DownloadCompressionPolicy.COMPACT_MAX_BITRATE_BPS)
        forAll(
            genA = Gen.pair(itagGen, compactBitrateGen),
            genB = bytesGen,
            genC = durationGen,
            iterations = 400,
            name = "P1b: bitrate in 1..75000 never needs compression",
        ) { (itag, bitrate), bytes, duration ->
            assertFalse(
                "Expected bitrate=$bitrate (itag=$itag) to be already compact",
                DownloadCompressionPolicy.needsCompression(
                    itag = itag,
                    bitrate = bitrate,
                    bytesDownloaded = bytes,
                    durationSec = duration,
                ),
            )
        }
    }

    @Test
    fun p2_highBitrateNonCompactItagsAlwaysNeedCompression() {
        val highItagGen = Gen.elementOf(251, 140, 250)
        val highBitrateGen = Gen.int((DownloadCompressionPolicy.COMPACT_MAX_BITRATE_BPS + 1)..512_000)
        forAll(
            genA = Gen.pair(highItagGen, highBitrateGen),
            genB = bytesGen,
            genC = durationGen,
            iterations = 400,
            name = "P2: high-bitrate itags (251/140/250) always need compression",
        ) { (itag, bitrate), bytes, duration ->
            assertTrue(
                "Expected itag=$itag with bitrate=$bitrate to need compression",
                DownloadCompressionPolicy.needsCompression(
                    itag = itag,
                    bitrate = bitrate,
                    bytesDownloaded = bytes,
                    durationSec = duration,
                ),
            )
        }
    }

    @Test
    fun p3_estimatedSavedBytesAlwaysWithinZeroAndDownloadedBytes() {
        forAll(
            genA = bytesGen,
            genB = durationGen,
            iterations = 400,
            name = "P3: 0 <= estimateSavedBytes(bytes, dur) <= bytes",
        ) { bytes, duration ->
            val saved = DownloadCompressionPolicy.estimateSavedBytes(bytes, duration)
            assertTrue(
                "Expected saved ($saved) >= 0 for bytes=$bytes, dur=$duration",
                saved >= 0L,
            )
            assertTrue(
                "Expected saved ($saved) <= bytes ($bytes) for dur=$duration",
                saved <= bytes,
            )
        }
    }

    @Test
    fun p4_estimatedSavedBytesIsMonotonicInBytesDownloaded() {
        val baseBytesGen = Gen.long(0L..50_000_000L)
        val deltaGen = Gen.long(0L..50_000_000L)
        forAll(
            genA = baseBytesGen,
            genB = deltaGen,
            genC = durationGen,
            iterations = 400,
            name = "P4: estimateSavedBytes is monotonic in bytesDownloaded",
        ) { baseBytes, delta, duration ->
            val largerBytes = baseBytes + delta
            val savedBase = DownloadCompressionPolicy.estimateSavedBytes(baseBytes, duration)
            val savedLarger = DownloadCompressionPolicy.estimateSavedBytes(largerBytes, duration)
            assertTrue(
                "Expected estimateSavedBytes($largerBytes, $duration)=$savedLarger >= estimateSavedBytes($baseBytes, $duration)=$savedBase",
                savedLarger >= savedBase,
            )
        }
    }
}
