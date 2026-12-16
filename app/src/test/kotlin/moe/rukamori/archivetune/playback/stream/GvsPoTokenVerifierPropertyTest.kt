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
            name = "GvsPoTokenVerifier probes last byte for long streams or 0 for unknown length",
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
            val expectedByte = if (contentLength > 0L) contentLength - 1L else 0L
            assertEquals(expectedByte, range.first)
            if (contentLength > UNCHECKED_PREFIX_BYTES) {
                assertTrue(range.first >= UNCHECKED_PREFIX_BYTES)
            } else {
                assertEquals(0L, range.first)
            }
            assertEquals("vid-1", verified.url.queryParameter("pot"))
            assertEquals(GvsPoTokenBinding.VIDEO, verified.binding)
        }
    }

    @Test
    fun shortStreamsWithinPrefixNeverProbeAndNeverCacheMinterAcceptance() {
        forAllSuspend(
            gen = Gen.long(1L..UNCHECKED_PREFIX_BYTES),
            iterations = 300,
            name = "GvsPoTokenVerifier short stream probes last byte and does not vouch for minter",
        ) { shortLength ->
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

            val shortVerified =
                verifier.verify(
                    streamUrl = streamUrl,
                    contentLength = shortLength,
                    mint = { MintedGvsPoTokens(videoToken = "vid-1", sessionToken = "ses-1", minterGeneration = 1L) },
                )
            assertEquals(1, probedRanges.size)
            assertEquals((shortLength - 1L)..(shortLength - 1L), probedRanges.single())
            assertEquals(GvsPoTokenBinding.VIDEO, shortVerified.binding)

            // Subsequent long stream with same generation must still probe
            verifier.verify(
                streamUrl = streamUrl,
                contentLength = UNCHECKED_PREFIX_BYTES + 1L,
                mint = { MintedGvsPoTokens(videoToken = "vid-1", sessionToken = "ses-1", minterGeneration = 1L) },
            )
            assertEquals(2, probedRanges.size)
            assertEquals(UNCHECKED_PREFIX_BYTES..UNCHECKED_PREFIX_BYTES, probedRanges.last())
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

    @Test
    fun optimisticModeNeverProbesAndReplacesMinterOnlyWhenAllBindingsRejected() {
        forAllSuspend(
            genA = Gen.long(1L..100L),
            genB = Gen.boolean(),
            iterations = 300,
            name = "GvsPoTokenVerifier optimistic mode skips probes and reacts to rejections",
        ) { startGen, hasSessionToken ->
            var generation = startGen
            var probes = 0
            val replaced = mutableListOf<Long>()
            val verifier =
                GvsPoTokenVerifier(
                    maxMinterAttempts = 3,
                    replaceMinter = { rejectedGen ->
                        replaced += rejectedGen
                        generation += 1L
                    },
                    probeStatus = { _, _, _ ->
                        probes++
                        403
                    },
                )
            val mint = {
                MintedGvsPoTokens(
                    videoToken = "vid-$generation",
                    sessionToken = if (hasSessionToken) "ses-$generation" else null,
                    minterGeneration = generation,
                )
            }

            val first = verifier.verify(streamUrl, 4_000_000L, mint, optimistic = true)
            assertEquals(GvsPoTokenBinding.VIDEO, first.binding)
            assertEquals("vid-$startGen", first.url.queryParameter("pot"))
            assertEquals(0, probes)
            assertEquals(emptyList<Long>(), replaced)

            verifier.reportRejected(first.minterGeneration, first.binding)
            val second = verifier.verify(streamUrl, 4_000_000L, mint, optimistic = true)
            if (hasSessionToken) {
                assertEquals(GvsPoTokenBinding.SESSION, second.binding)
                assertEquals("ses-$startGen", second.url.queryParameter("pot"))
                assertEquals(emptyList<Long>(), replaced)

                verifier.reportRejected(second.minterGeneration, second.binding)
                val third = verifier.verify(streamUrl, 4_000_000L, mint, optimistic = true)
                assertEquals(GvsPoTokenBinding.VIDEO, third.binding)
                assertEquals("vid-${startGen + 1L}", third.url.queryParameter("pot"))
                assertEquals(listOf(startGen), replaced)
            } else {
                assertEquals(GvsPoTokenBinding.VIDEO, second.binding)
                assertEquals("vid-${startGen + 1L}", second.url.queryParameter("pot"))
                assertEquals(listOf(startGen), replaced)
            }
            assertEquals(0, probes)
        }
    }

    private companion object {
        const val UNCHECKED_PREFIX_BYTES = 1_000_000L
    }
}
