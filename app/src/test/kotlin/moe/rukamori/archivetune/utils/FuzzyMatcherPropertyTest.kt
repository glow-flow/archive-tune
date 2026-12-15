/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.utils

import moe.rukamori.archivetune.db.entities.ArtistEntity
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.db.entities.SongEntity
import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyMatcherPropertyTest {
    private val textGen: Gen<String> =
        Gen.string(lengthRange = 0..32, alphabet = Gen.UNICODE_MIXED)

    @Test
    fun normalizeIsIdempotentAndProducesCanonicalWhitespace() {
        forAll(
            gen = textGen,
            iterations = 500,
            name = "FuzzyMatcher.normalize idempotence and canonical whitespace",
        ) { raw ->
            val once = FuzzyMatcher.normalize(raw)
            val twice = FuzzyMatcher.normalize(once)

            assertEquals(once, twice)
            assertEquals(once.trim(), once)
            assertFalse("Double spaces remained in '$once'", once.contains("  "))
        }
    }

    @Test
    fun jaroWinklerIsBoundedReflexiveAndSymmetric() {
        forAll(
            genA = textGen,
            genB = textGen,
            iterations = 500,
            name = "FuzzyMatcher.jaroWinkler metric bounds, reflexivity, and symmetry",
        ) { first, second ->
            val forward = FuzzyMatcher.jaroWinkler(first, second)
            val backward = FuzzyMatcher.jaroWinkler(second, first)
            val self = FuzzyMatcher.jaroWinkler(first, first)

            assertTrue("Score out of bounds: $forward", forward.isFinite() && forward in 0.0..1.0)
            assertEquals(1.0, self, 0.0)
            assertEquals(forward, backward, 1e-12)
        }
    }

    @Test
    fun songScoreIsBoundedAndExactMatchScoresOne() {
        val titleGen = Gen.string(lengthRange = 1..20, alphabet = Gen.ASCII_ALPHA_NUM_SPACE)
        val artistGen = Gen.list(Gen.string(lengthRange = 1..15, alphabet = Gen.ASCII_ALPHA_NUM), sizeRange = 0..3)

        forAll(
            genA = titleGen,
            genB = artistGen,
            iterations = 400,
            name = "FuzzyMatcher.songScore bounds and exact match",
        ) { title, artists ->
            val candidate = song(title, *artists.toTypedArray())
            val score = FuzzyMatcher.songScore(candidate, title, artists)

            assertTrue("songScore out of range: $score", score.isFinite() && score in 0.0..1.0)
            if (FuzzyMatcher.normalize(title).isNotEmpty()) {
                assertEquals(1.0, score, 1e-12)
            } else {
                assertEquals(0.0, score, 0.0)
            }
        }
    }

    @Test
    fun rankedSongMatchesRespectsLimitMinimumScoreDescendingOrderAndAgreesWithBestMatch() {
        val poolGen =
            Gen.create { rng ->
                val count = rng.nextInt(0, 15)
                val candidates =
                    List(count) { idx ->
                        val title = listOf("Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Omega")[rng.nextInt(6)] +
                            " " + rng.nextInt(1, 5)
                        val artist = listOf("Artist A", "Artist B", "Artist C")[rng.nextInt(3)]
                        song(title, artist, id = "cand-$idx")
                    }
                val queryTitle = listOf("Alpha 1", "Beta 2", "Gamma", "Unknown")[rng.nextInt(4)]
                val queryArtists = listOf(listOf("Artist A", "Artist B", "Artist C")[rng.nextInt(3)])
                val limit = rng.nextInt(0, 8)
                val minScore = rng.nextDouble(0.0, 1.0)
                Triple(candidates, queryTitle to queryArtists, limit to minScore)
            }

        forAll(
            gen = poolGen,
            iterations = 350,
            name = "FuzzyMatcher.rankedSongMatches ordering and bestSongMatch consistency",
        ) { (candidates, query, params) ->
            val (queryTitle, queryArtists) = query
            val (limit, minScore) = params

            val ranked =
                FuzzyMatcher.rankedSongMatches(
                    candidates = candidates,
                    title = queryTitle,
                    artists = queryArtists,
                    limit = limit,
                    minimumScore = minScore,
                )

            assertTrue(ranked.size <= limit)
            val scores = ranked.map { FuzzyMatcher.songScore(it, queryTitle, queryArtists) }
            assertTrue(scores.all { it >= minScore })
            for (i in 0 until scores.size - 1) {
                assertTrue("Ranked matches not sorted descending: $scores", scores[i] >= scores[i + 1])
            }

            val best =
                FuzzyMatcher.bestSongMatch(
                    candidates = candidates,
                    title = queryTitle,
                    artists = queryArtists,
                    threshold = minScore,
                )
            if (limit > 0) {
                if (best == null) {
                    assertTrue(ranked.isEmpty())
                } else {
                    assertTrue(ranked.isNotEmpty())
                    assertEquals(
                        FuzzyMatcher.songScore(best, queryTitle, queryArtists),
                        scores.first(),
                        1e-12,
                    )
                }
            }
        }
    }

    @Test
    fun isMatchRejectsNonFiniteScoresAndRespectsThresholdBoundary() {
        forAll(
            genA = Gen.double(0.0, 1.0),
            genB = Gen.double(0.0, 1.0),
            iterations = 300,
            name = "FuzzyMatcher.isMatch boundary and non-finite rejection",
        ) { score, threshold ->
            assertEquals(score >= threshold, FuzzyMatcher.isMatch(score, threshold))
            assertFalse(FuzzyMatcher.isMatch(Double.NaN, threshold))
            assertFalse(FuzzyMatcher.isMatch(Double.POSITIVE_INFINITY, threshold))
            assertFalse(FuzzyMatcher.isMatch(Double.NEGATIVE_INFINITY, threshold))
        }
    }

    private fun song(
        title: String,
        vararg artists: String,
        id: String = "song-$title",
    ): Song =
        Song(
            song = SongEntity(id = id, title = title),
            artists =
                artists.mapIndexed { index, artist ->
                    ArtistEntity(id = "$id-artist-$index", name = artist)
                },
        )
}
