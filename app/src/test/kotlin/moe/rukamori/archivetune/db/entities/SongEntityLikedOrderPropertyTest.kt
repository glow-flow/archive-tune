/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.db.entities

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SongEntityLikedOrderPropertyTest {
    private val baseDateTime: LocalDateTime = LocalDateTime.of(2026, 6, 15, 12, 0, 0)

    private val songEntityGen: Gen<SongEntity> =
        Gen.create(
            edgeCases =
                listOf(
                    SongEntity(id = "e1", title = "Liked With Order", liked = true, likedDate = baseDateTime, likedOrder = 0, inLibrary = baseDateTime, isLocal = false),
                    SongEntity(id = "e2", title = "Liked Local", liked = true, likedDate = baseDateTime, likedOrder = 42, inLibrary = null, isLocal = true),
                    SongEntity(id = "e3", title = "Unliked With Stale Order", liked = false, likedDate = null, likedOrder = 7, inLibrary = null, isLocal = false),
                    SongEntity(id = "e4", title = "InLibrary Unliked", liked = false, likedDate = null, likedOrder = null, inLibrary = baseDateTime, isLocal = false),
                ),
        ) { rng ->
            val liked = rng.nextBoolean()
            val hasLikedDate = rng.nextBoolean()
            val hasLikedOrder = rng.nextBoolean()
            val hasInLibrary = rng.nextBoolean()
            val isLocal = rng.nextBoolean()
            SongEntity(
                id = "song-${rng.nextInt(1, 100_000)}",
                title = "Track ${rng.nextInt(1, 1000)}",
                liked = liked,
                likedDate = if (hasLikedDate) baseDateTime.minusMinutes(rng.nextLong(1, 10_000)) else null,
                likedOrder = if (hasLikedOrder) rng.nextInt(-5, 500) else null,
                inLibrary = if (hasInLibrary) baseDateTime.minusDays(rng.nextLong(1, 365)) else null,
                isLocal = isLocal,
            )
        }

    @Test
    fun unlikingAlwaysClearsLikedDateAndLikedOrder() {
        forAll(
            gen = songEntityGen,
            iterations = 500,
            name = "SongEntity.toggleLike/localToggleLike clears likedOrder on unlike",
        ) { song ->
            val likedSong = song.copy(liked = true)
            val afterToggle = likedSong.toggleLike()
            val afterLocalToggle = likedSong.localToggleLike()

            assertFalse(afterToggle.liked)
            assertNull(afterToggle.likedDate)
            assertNull(afterToggle.likedOrder)
            assertEquals(likedSong.inLibrary, afterToggle.inLibrary)

            assertFalse(afterLocalToggle.liked)
            assertNull(afterLocalToggle.likedDate)
            assertNull(afterLocalToggle.likedOrder)
            assertEquals(likedSong.inLibrary, afterLocalToggle.inLibrary)
        }
    }

    @Test
    fun likingSetsLikedDatePreservesLikedOrderAndUpdatesLibraryOnlyForRemoteSongs() {
        forAll(
            gen = songEntityGen,
            iterations = 500,
            name = "SongEntity.toggleLike sets likedDate and library invariants",
        ) { song ->
            val unlikedSong = song.copy(liked = false)
            val afterToggle = unlikedSong.toggleLike()

            assertTrue(afterToggle.liked)
            assertNotNull(afterToggle.likedDate)
            assertEquals(unlikedSong.likedOrder, afterToggle.likedOrder)

            if (unlikedSong.isLocal) {
                assertEquals(unlikedSong.inLibrary, afterToggle.inLibrary)
            } else {
                assertNotNull(afterToggle.inLibrary)
                if (unlikedSong.inLibrary != null) {
                    assertEquals(unlikedSong.inLibrary, afterToggle.inLibrary)
                }
            }
        }
    }

    @Test
    fun removingFromLibraryAlwaysClearsLikedStateAndLikedOrder() {
        forAll(
            gen = songEntityGen,
            iterations = 500,
            name = "SongEntity.toggleLibrary clears liked, likedDate, likedOrder on removal",
        ) { song ->
            val toggled = song.toggleLibrary()
            if (song.inLibrary != null) {
                assertNull(toggled.inLibrary)
                assertFalse(toggled.liked)
                assertNull(toggled.likedDate)
                assertNull(toggled.likedOrder)
            } else {
                assertNotNull(toggled.inLibrary)
                assertEquals(song.liked, toggled.liked)
                assertEquals(song.likedDate, toggled.likedDate)
                assertEquals(song.likedOrder, toggled.likedOrder)
            }
        }
    }

    @Test
    fun doubleToggleLikeRestoresLikedFlagAndClearsOrderWhenEndingUnliked() {
        forAll(
            gen = songEntityGen,
            iterations = 500,
            name = "SongEntity.toggleLike involution on liked flag",
        ) { song ->
            val twice = song.toggleLike().toggleLike()
            assertEquals(song.liked, twice.liked)
            if (!twice.liked) {
                assertNull(twice.likedDate)
                assertNull(twice.likedOrder)
            } else {
                assertNotNull(twice.likedDate)
                assertNull(twice.likedOrder)
            }
        }
    }
}
