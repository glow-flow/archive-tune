/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.utils

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlaylistSyncOrderPropertyTest {
    private data class RemoteTrack(
        val songId: String,
        val setVideoId: String,
    )

    private data class SyncCase(
        val remote: List<RemoteTrack>,
        val localIds: List<String>,
        val authoritative: Boolean,
    )

    private val syncCaseGen =
        object : Gen<SyncCase> {
            override val edgeCases: List<SyncCase> =
                listOf(
                    // Counterexample 1: same set {A, B} and same size 3, different multiplicities
                    SyncCase(
                        remote = listOf(RemoteTrack("A", "sv1"), RemoteTrack("A", "sv2"), RemoteTrack("B", "sv3")),
                        localIds = listOf("A", "B", "B"),
                        authoritative = false,
                    ),
                    // Counterexample 2: duplicate songId with distinct setVideoIds + extra remote track
                    SyncCase(
                        remote = listOf(RemoteTrack("A", "sv1"), RemoteTrack("A", "sv2"), RemoteTrack("C", "sv3")),
                        localIds = listOf("A"),
                        authoritative = false,
                    ),
                    SyncCase(remote = emptyList(), localIds = emptyList(), authoritative = false),
                    SyncCase(remote = listOf(RemoteTrack("X", "sv1")), localIds = listOf("X"), authoritative = true),
                )

            override fun sample(random: Random): SyncCase {
                val poolSize = random.nextInt(1, 8)
                val pool = List(poolSize) { "s$it" }
                val remoteSize = random.nextInt(0, 25)
                val remote = List(remoteSize) { idx -> RemoteTrack(pool[random.nextInt(poolSize)], "sv$idx") }
                val localSize = random.nextInt(0, 25)
                val localIds = List(localSize) { pool[random.nextInt(poolSize)] }
                return SyncCase(remote, localIds, random.nextBoolean())
            }
        }

    @Test
    fun multisetConservedAndDuplicateSetVideoIdsNeverClobbered() {
        PropertyRunner.forAll(syncCaseGen, iterations = 500, name = "planPlaylistSyncOrder.multiset") { case ->
            val plan = planPlaylistSyncOrder(case.remote, case.localIds, case.authoritative) { it.songId }

            // P1: Exact multiset conservation of (songId, setVideoId) pairs
            assertEquals(
                case.remote.groupingBy { it }.eachCount(),
                plan.orderedSongs.groupingBy { it }.eachCount(),
            )

            // P2: Authoritative mode always returns remote verbatim
            if (case.authoritative) {
                assertEquals(case.remote, plan.orderedSongs)
            }

            // P3: Exact multiset skip condition when !authoritative
            val expectedSameMultiset =
                !case.authoritative &&
                    case.remote.map { it.songId }.groupingBy { it }.eachCount() ==
                    case.localIds.groupingBy { it }.eachCount()
            val expectedSkip = (case.remote.map { it.songId } == case.localIds) || expectedSameMultiset
            assertEquals(expectedSkip, plan.shouldSkip)

            // P4: Idempotence — re-running with resulting localIds always skips
            val rerun =
                planPlaylistSyncOrder(
                    remoteSongs = case.remote,
                    localIds = plan.orderedSongs.map { it.songId },
                    authoritative = case.authoritative,
                ) { it.songId }
            assertTrue(rerun.shouldSkip)
        }
    }

    @Test
    fun counterexampleDifferentMultiplicitiesDoesNotSkip() {
        val remote = listOf(RemoteTrack("A", "sv1"), RemoteTrack("A", "sv2"), RemoteTrack("B", "sv3"))
        val local = listOf("A", "B", "B")
        val plan = planPlaylistSyncOrder(remote, local, authoritative = false) { it.songId }
        assertFalse(plan.shouldSkip)
        assertEquals(setOf("sv1", "sv2", "sv3"), plan.orderedSongs.map { it.setVideoId }.toSet())
    }
}
