/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamChunkResolverPropertyTest {
    private data class ChunkRequest(
        val requestedLength: Long,
        val position: Long,
        val knownContentLength: Long?,
        val chunkLength: Long,
        val mimeType: String?,
    )

    private val openEndedMimeTypes =
        listOf(
            "audio/mp4",
            "video/mp4",
            "application/mp4",
            "audio/x-m4a",
            "audio/webm",
            "video/webm",
            "application/webm",
            "audio/ogg",
            "application/ogg",
            "AUDIO/MP4; codecs=\"mp4a.40.2\"",
            "  audio/webm ; codecs=\"opus\" ",
            "Audio/Ogg; codecs=vorbis",
        )

    private val chunkableMimeTypes =
        listOf(
            null,
            "",
            "audio/mpeg",
            "audio/flac",
            "audio/wav",
            "application/octet-stream",
        )

    private val allMimeTypes = openEndedMimeTypes + chunkableMimeTypes

    private val requestGen: Gen<ChunkRequest> =
        Gen.create(
            edgeCases =
                listOf(
                    ChunkRequest(-1L, 0L, 1_000L, 512L, null),
                    ChunkRequest(-1L, 1_000L, 1_000L, 512L, null),
                    ChunkRequest(-1L, 999L, 1_000L, 512L, null),
                    ChunkRequest(0L, 0L, 1_000L, 512L, "audio/mp4"),
                    ChunkRequest(128L, 0L, 1_000L, 512L, "audio/mp4"),
                    ChunkRequest(512L, -1L, 1_000L, 512L, null),
                    ChunkRequest(512L, 0L, 1_000L, 0L, null),
                    ChunkRequest(512L, 0L, null, 512L, "audio/webm"),
                ),
        ) { rng ->
            ChunkRequest(
                requestedLength =
                    when (rng.nextInt(4)) {
                        0 -> -1L
                        1 -> 0L
                        2 -> rng.nextLong(1L, 10_000L)
                        else -> rng.nextLong(-50L, 2_000_000L)
                    },
                position =
                    when (rng.nextInt(4)) {
                        0 -> -rng.nextLong(1L, 100L)
                        1 -> 0L
                        else -> rng.nextLong(0L, 5_000_000L)
                    },
                knownContentLength =
                    when (rng.nextInt(4)) {
                        0 -> null
                        1 -> 0L
                        else -> rng.nextLong(1L, 5_000_000L)
                    },
                chunkLength =
                    when (rng.nextInt(5)) {
                        0 -> 0L
                        1 -> -rng.nextLong(1L, 1024L)
                        else -> rng.nextLong(1L, 1_048_576L)
                    },
                mimeType = allMimeTypes[rng.nextInt(allMimeTypes.size)],
            )
        }

    @Test
    fun resolvedChunkLengthNeverExceedsBoundsAndIsAlwaysStrictlyPositive() {
        forAll(
            gen = requestGen,
            iterations = 500,
            name = "resolveStreamChunkLength upper and lower bounds",
        ) { req ->
            val resolved =
                resolveStreamChunkLength(
                    requestedLength = req.requestedLength,
                    position = req.position,
                    knownContentLength = req.knownContentLength,
                    chunkLength = req.chunkLength,
                    mimeType = req.mimeType,
                )

            if (req.chunkLength <= 0L || req.position < 0L) {
                assertNull(resolved)
                return@forAll
            }
            if (req.knownContentLength != null && req.position >= req.knownContentLength) {
                assertNull(resolved)
                return@forAll
            }

            if (resolved != null) {
                assertTrue("Resolved length must be > 0, got $resolved", resolved > 0L)
                assertTrue("Resolved length $resolved exceeded chunkLength ${req.chunkLength}", resolved <= req.chunkLength)
                if (req.requestedLength > 0L) {
                    assertTrue(
                        "Resolved length $resolved exceeded requestedLength ${req.requestedLength}",
                        resolved <= req.requestedLength,
                    )
                }
                if (req.knownContentLength != null) {
                    val remaining = req.knownContentLength - req.position
                    assertTrue(
                        "Resolved length $resolved exceeded remaining $remaining",
                        resolved <= remaining,
                    )
                }
            }
        }
    }

    @Test
    fun openEndedReadsOnContainerMimeTypesAlwaysReturnNull() {
        val openEndedGen =
            Gen.create(
                edgeCases = openEndedMimeTypes.map { ChunkRequest(-1L, 0L, 1_000_000L, 65_536L, it) },
            ) { rng ->
                val knownLen = if (rng.nextBoolean()) rng.nextLong(100L, 10_000_000L) else null
                val pos = if (knownLen != null) rng.nextLong(0L, knownLen) else rng.nextLong(0L, 1_000_000L)
                ChunkRequest(
                    requestedLength = if (rng.nextBoolean()) -1L else 0L,
                    position = pos,
                    knownContentLength = knownLen,
                    chunkLength = rng.nextLong(1L, 1_048_576L),
                    mimeType = openEndedMimeTypes[rng.nextInt(openEndedMimeTypes.size)],
                )
            }

        forAll(
            gen = openEndedGen,
            iterations = 300,
            name = "resolveStreamChunkLength open-ended container mime types return null",
        ) { req ->
            val resolved =
                resolveStreamChunkLength(
                    requestedLength = req.requestedLength,
                    position = req.position,
                    knownContentLength = req.knownContentLength,
                    chunkLength = req.chunkLength,
                    mimeType = req.mimeType,
                )
            assertNull(resolved)
        }
    }

    @Test
    fun explicitPositiveRequestAlwaysResolvesToExactMinimumForAnyMimeType() {
        val explicitGen =
            Gen.create { rng ->
                val knownLen = if (rng.nextBoolean()) rng.nextLong(10L, 10_000_000L) else null
                val pos = if (knownLen != null) rng.nextLong(0L, knownLen) else rng.nextLong(0L, 1_000_000L)
                ChunkRequest(
                    requestedLength = rng.nextLong(1L, 2_000_000L),
                    position = pos,
                    knownContentLength = knownLen,
                    chunkLength = rng.nextLong(1L, 1_048_576L),
                    mimeType = allMimeTypes[rng.nextInt(allMimeTypes.size)],
                )
            }

        forAll(
            gen = explicitGen,
            iterations = 400,
            name = "resolveStreamChunkLength exact min on positive explicit request",
        ) { req ->
            val resolved =
                resolveStreamChunkLength(
                    requestedLength = req.requestedLength,
                    position = req.position,
                    knownContentLength = req.knownContentLength,
                    chunkLength = req.chunkLength,
                    mimeType = req.mimeType,
                )
            val expected =
                listOfNotNull(
                    req.chunkLength,
                    req.requestedLength,
                    req.knownContentLength?.minus(req.position),
                ).minOrNull()

            assertNotNull(resolved)
            assertEquals(expected, resolved)
        }
    }
}
