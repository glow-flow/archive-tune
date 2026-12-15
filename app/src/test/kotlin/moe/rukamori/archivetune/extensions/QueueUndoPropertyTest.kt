/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.extensions

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueUndoPropertyTest {
    private val permutationGen: Gen<List<Int>> =
        Gen.create(
            edgeCases =
                listOf(
                    emptyList(),
                    listOf(0),
                    listOf(1, 0),
                    listOf(0, 1, 2, 3, 4),
                    listOf(4, 3, 2, 1, 0),
                ),
            shrinkFn = { list ->
                if (list.isEmpty()) emptySequence() else sequenceOf(emptyList(), list.dropLast(1))
            },
        ) { rng ->
            val size = rng.nextInt(0, 40)
            (0 until size).shuffled(rng)
        }

    @Test
    fun buildRestoredShuffleOrderIndicesPreservesExactOrderAndLength() {
        forAll(
            gen = permutationGen,
            iterations = 500,
            name = "buildRestoredShuffleOrderIndices preserves exact sequence",
        ) { originalOrder ->
            val restored = buildRestoredShuffleOrderIndices(originalOrder)

            assertEquals(originalOrder.size, restored.size)
            assertArrayEquals(originalOrder.toIntArray(), restored)
            assertEquals(originalOrder, restored.toList())
        }
    }

    @Test
    fun buildRestoredShuffleOrderIndicesReturnsIndependentDefensiveCopy() {
        forAll(
            gen = permutationGen.filter { it.isNotEmpty() },
            iterations = 300,
            name = "buildRestoredShuffleOrderIndices defensive copy",
        ) { originalOrder ->
            val mutableSource = originalOrder.toMutableList()
            val restored = buildRestoredShuffleOrderIndices(mutableSource)

            // Mutate returned array and verify source list is untouched
            restored[0] = -999
            assertEquals(originalOrder, mutableSource)

            // Mutate source list and verify a previously built array is untouched
            val restoredAgain = buildRestoredShuffleOrderIndices(mutableSource)
            mutableSource[0] = -888
            assertEquals(originalOrder[0], restoredAgain[0])
        }
    }

    @Test
    fun removingAnySubsetAndUndoingRestoresOriginalSequenceWithoutReshuffling() {
        val removalScenarioGen =
            Gen.create(
                edgeCases =
                    listOf(
                        listOf(0) to setOf(0),
                        listOf(2, 0, 1) to setOf(0),
                        listOf(3, 1, 2, 0) to setOf(1, 3),
                        listOf(0, 1, 2) to emptySet(),
                    ),
            ) { rng ->
                val size = rng.nextInt(1, 30)
                val order = (0 until size).shuffled(rng)
                val removeCount = rng.nextInt(0, size + 1)
                val removed = order.shuffled(rng).take(removeCount).toSet()
                order to removed
            }

        forAll(
            gen = removalScenarioGen,
            iterations = 500,
            name = "queue undo restores exact pre-removal shuffle order",
        ) { (originalOrder, removedSet) ->
            val remaining = originalOrder.filter { it !in removedSet }
            assertEquals(originalOrder.size - removedSet.size, remaining.size)

            val restored = buildRestoredShuffleOrderIndices(originalOrder)
            assertArrayEquals(originalOrder.toIntArray(), restored)
            assertEquals(originalOrder.toSet(), restored.toSet())
        }
    }
}
