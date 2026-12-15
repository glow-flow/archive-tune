/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.stream

import moe.rukamori.archivetune.morideobfuscator.youtubei.YoutubeiException
import moe.rukamori.archivetune.morideobfuscator.youtubei.YoutubeiFailureKind
import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAllSuspend
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GvsPoTokenVerifierPropertyTest {
    private val streamUrl: HttpUrl =
        "https://rr1---sn-example.googlevideo.com/videoplayback?expire=1&itag=251&n=abc".toHttpUrl()

    @Test
    fun alwaysProbesSingleByteAtOrBeyondUncheckedPrefixForLongOrUnknownStreams() {
        val lengthGen =
            Gen.create(
                edgeCases = listOf(-1L, 0L, 1_000_001L, 2_000_000L, 50_000_000L),
            ) { rng ->
                when (rng.nextInt(4)) {
                    0 -> -rng.nextLong(1L, 1_000L)
                    1 -> 0L
                    else -> rng.nextLong(1_000_001L, 100_000_000L)
                }
            }

        forAllSuspend(
            gen = lengthGen,
            iterations = 300,
            name = "GvsPoTokenVerifier probes byte >= UNCHECKED_PREFIX_BYTES",
        ) { contentLength ->
            val probedRanges = mutableListOf<LongRange>()
            val verifier =
                GvsPoTokenVerifier(
                    maxMinterAttempts = 2,
                    replaceMinter = {},
                    probeStatus = { _, range, _ ->
                        probedRanges += range
                        206
                    },
                )

            val verified =
                verifier.verify(
                    streamUrl = streamUrl,
                    contentLength = contentLength,
                    mint = { MintedGvsPoTokens(videoToken = "vid-1", sessionToken = "ses-1", minterGeneration = 1L) },
                )

            assertEquals(1, probedRanges.size)
            val range = probedRanges.single()
            assertEquals(range.first, range.last)
            val expectedByte = if (contentLength > UNCHECKED_PREFIX_BYTES) contentLength - 1L else UNCHECKED_PREFIX_BYTES
            assertEquals(expectedByte, range.first)
            assertTrue(range.first >= UNCHECKED_PREFIX_BYTES)
            assertEquals("vid-1", verified.url.queryParameter("pot"))
            assertEquals(GvsPoTokenBinding.VIDEO, verified.binding)
        }
    }

    @Test
    fun shortStreamsWithinPrefixNeverProbeAndNeverCacheMinterAcceptance() {
        forAllSuspend(
            gen = Gen.long(1L..UNCHECKED_PREFIX_BYTES),
            iterations = 300,
            name = "GvsPoTokenVerifier short stream skips probe and does not vouch for minter",
        ) { shortLength ->
            var probeCount = 0
            val verifier =
                GvsPoTokenVerifier(
                    maxMinterAttempts = 2,
                    replaceMinter = {},
                    probeStatus = { _, _, _ ->
                        probeCount++
                        206
                    },
                )

            val shortVerified =
                verifier.verify(
                    streamUrl = streamUrl,
                    contentLength = shortLength,
                    mint = { MintedGvsPoTokens(videoToken = "vid-1", sessionToken = "ses-1", minterGeneration = 1L) },
                )
            assertEquals(0, probeCount)
            assertEquals(GvsPoTokenBinding.VIDEO, shortVerified.binding)

            // Subsequent long stream with same generation must still probe
            verifier.verify(
                streamUrl = streamUrl,
                contentLength = UNCHECKED_PREFIX_BYTES + 1L,
                mint = { MintedGvsPoTokens(videoToken = "vid-1", sessionToken = "ses-1", minterGeneration = 1L) },
            )
            assertEquals(1, probeCount)
        }
    }

    @Test
    fun boundedMinterReplacementExhaustionAlwaysThrowsPoToken403() {
        forAllSuspend(
            genA = Gen.int(1..6),
            genB = Gen.boolean(),
            iterations = 250,
            name = "GvsPoTokenVerifier bounded retries throw PO_TOKEN 403",
        ) { maxAttempts, hasSessionToken ->
            var generation = 1L
            val replaced = mutableListOf<Long>()
            var probes = 0
            val verifier =
                GvsPoTokenVerifier(
                    maxMinterAttempts = maxAttempts,
                    replaceMinter = { rejectedGen ->
                        replaced += rejectedGen
                        generation += 1L
                    },
                    probeStatus = { _, _, _ ->
                        probes++
                        403
                    },
                )

            val failure =
                runCatching {
                    verifier.verify(
                        streamUrl = streamUrl,
                        contentLength = 5_000_000L,
                        mint = {
                            MintedGvsPoTokens(
                                videoToken = "v-$generation",
                                sessionToken = if (hasSessionToken) "s-$generation" else null,
                                minterGeneration = generation,
                            )
                        },
                    )
                }.exceptionOrNull()

            assertNotNull(failure)
            assertTrue(failure is YoutubeiException)
            val ytError = failure as YoutubeiException
            assertEquals(YoutubeiFailureKind.PO_TOKEN, ytError.kind)
            assertEquals(403, ytError.httpStatus)
            assertEquals((1L..maxAttempts.toLong()).toList(), replaced)
            val expectedProbes = maxAttempts * (if (hasSessionToken) 2 else 1)
            assertEquals(expectedProbes, probes)
        }
    }

    @Test
    fun sessionFallbackAndReportRejectedCacheInvalidationAreExact() {
        forAllSuspend(
            genA = Gen.long(1L..100L),
            genB = Gen.boolean(),
            iterations = 300,
            name = "GvsPoTokenVerifier session fallback and reportRejected",
        ) { genId, reportMatching ->
            var probes = 0
            var replacements = 0
            val verifier =
                GvsPoTokenVerifier(
                    maxMinterAttempts = 3,
                    replaceMinter = { replacements++ },
                    probeStatus = { url, _, _ ->
                        probes++
                        if (url.queryParameter("pot") == "ses-$genId") 200 else 403
                    },
                )

            val first =
                verifier.verify(
                    streamUrl = streamUrl,
                    contentLength = 4_000_000L,
                    mint = { MintedGvsPoTokens(videoToken = "vid-$genId", sessionToken = "ses-$genId", minterGeneration = genId) },
                )
            assertEquals(GvsPoTokenBinding.SESSION, first.binding)
            assertEquals("ses-$genId", first.url.queryParameter("pot"))
            assertEquals(0, replacements)
            assertEquals(2, probes)

            // Cached acceptance should avoid probing again
            val second =
                verifier.verify(
                    streamUrl = streamUrl,
                    contentLength = 4_000_000L,
                    mint = { MintedGvsPoTokens(videoToken = "vid-$genId", sessionToken = "ses-$genId", minterGeneration = genId) },
                )
            assertEquals(GvsPoTokenBinding.SESSION, second.binding)
            assertEquals(2, probes)

            if (reportMatching) {
                verifier.reportRejected(genId, GvsPoTokenBinding.SESSION)
            } else {
                verifier.reportRejected(genId, GvsPoTokenBinding.VIDEO)
                verifier.reportRejected(genId + 1L, GvsPoTokenBinding.SESSION)
            }

            verifier.verify(
                streamUrl = streamUrl,
                contentLength = 4_000_000L,
                mint = { MintedGvsPoTokens(videoToken = "vid-$genId", sessionToken = "ses-$genId", minterGeneration = genId) },
            )
            assertEquals(if (reportMatching) 4 else 2, probes)
        }
    }

    private companion object {
        const val UNCHECKED_PREFIX_BYTES = 1_000_000L
    }
}
