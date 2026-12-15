/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.extensions

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListMovePropertyTest {
    private data class MoveCase(
        val items: List<Int>,
        val fromIndex: Int,
        val toIndex: Int,
    )

    private val moveCaseGen: Gen<MoveCase> =
        Gen.create(
            edgeCases =
                listOf(
                    MoveCase(listOf(42), 0, 0),
                    MoveCase(listOf(1, 2), 0, 1),
                    MoveCase(listOf(1, 2), 1, 0),
                    MoveCase(listOf(1, 2, 3, 4, 5), 0, 4),
                    MoveCase(listOf(1, 2, 3, 4, 5), 4, 0),
                ),
            shrinkFn = { case ->
                sequence {
                    if (case.items.size > 2) {
                        val trimmed = case.items.dropLast(1)
                        val maxIdx = trimmed.lastIndex
                        yield(
                            MoveCase(
                                items = trimmed,
                                fromIndex = case.fromIndex.coerceAtMost(maxIdx),
                                toIndex = case.toIndex.coerceAtMost(maxIdx),
                            ),
                        )
                    }
                }
            },
        ) { rng ->
            val size = rng.nextInt(1, 30)
            val items = List(size) { rng.nextInt(-50, 50) }
            val fromIndex = rng.nextInt(0, size)
            val toIndex = rng.nextInt(0, size)
            MoveCase(items, fromIndex, toIndex)
        }

    @Test
    fun movePreservesSizeMultisetAndPlacesElementAtTargetIndex() {
        forAll(
            gen = moveCaseGen,
            iterations = 500,
            name = "MutableList.move preserves permutation and destination",
        ) { case ->
            val expectedElement = case.items[case.fromIndex]
            val mutable = case.items.toMutableList()

            val returned = mutable.move(case.fromIndex, case.toIndex)

            assertTrue(returned === mutable)
            assertEquals(case.items.size, mutable.size)
            assertEquals(case.items.sorted(), mutable.sorted())
            assertEquals(expectedElement, mutable[case.toIndex])
        }
    }

    @Test
    fun moveFollowedByReverseMoveRestoresExactOriginalList() {
        forAll(
            gen = moveCaseGen,
            iterations = 500,
            name = "MutableList.move round-trip inverse",
        ) { case ->
            val mutable = case.items.toMutableList()
            mutable.move(case.fromIndex, case.toIndex).move(case.toIndex, case.fromIndex)
            assertEquals(case.items, mutable)
        }
    }

    @Test
    fun moveToSameIndexIsIdentity() {
        forAll(
            gen = Gen.list(Gen.int(-100..100), sizeRange = 1..25),
            iterations = 300,
            name = "MutableList.move(i, i) is identity",
        ) { items ->
            for (index in items.indices) {
                val mutable = items.toMutableList()
                mutable.move(index, index)
                assertEquals(items, mutable)
            }
        }
    }

    @Test
    fun mergeNearbyElementsEliminatesAdjacentDuplicateKeysAndPreservesOrder() {
        forAll(
            gen = Gen.list(Gen.int(0..5), sizeRange = 0..30),
            iterations = 500,
            name = "List.mergeNearbyElements collapses adjacent runs",
        ) { items ->
            val merged = items.mergeNearbyElements()

            assertTrue(merged.size <= items.size)
            assertEquals(items.isEmpty(), merged.isEmpty())
            for (i in 0 until merged.size - 1) {
                assertNotEquals(merged[i], merged[i + 1])
            }
            // Idempotence
            assertEquals(merged, merged.mergeNearbyElements())
        }
    }

    @Test
    fun reversedBooleanFlagRoundTripsAndPreservesContents() {
        forAll(
            genA = Gen.list(Gen.int(-50..50), sizeRange = 0..25),
            genB = Gen.boolean(),
            iterations = 300,
            name = "List.reversed(Boolean) involution",
        ) { items, flag ->
            val once = items.reversed(flag)
            assertEquals(items.size, once.size)
            assertEquals(items, once.reversed(flag))
            if (!flag) {
                assertEquals(items, once)
            } else {
                assertEquals(items.asReversed(), once)
            }
        }
    }
}
