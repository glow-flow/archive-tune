/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ui.back

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BackOwnershipPolicyPropertyTest {
    private data class BackState(
        val aodModeEnabled: Boolean,
        val queueVisible: Boolean,
        val isExpandedOrExpanding: Boolean,
        val isAppUpdateScreen: Boolean,
    )

    private val backStateGen: Gen<BackState> =
        Gen.create(
            edgeCases =
                buildList {
                    for (aod in listOf(false, true)) {
                        for (queue in listOf(false, true)) {
                            for (expanded in listOf(false, true)) {
                                for (update in listOf(false, true)) {
                                    add(BackState(aod, queue, expanded, update))
                                }
                            }
                        }
                    }
                },
        ) { rng ->
            BackState(
                aodModeEnabled = rng.nextBoolean(),
                queueVisible = rng.nextBoolean(),
                isExpandedOrExpanding = rng.nextBoolean(),
                isAppUpdateScreen = rng.nextBoolean(),
            )
        }

    @Test
    fun playerAndScreensNeverConflictOutsideAppUpdateScreenAndLeaveNoGapWhenUnobstructed() {
        forAll(
            gen = backStateGen,
            iterations = 500,
            name = "BackOwnershipPolicy mutual exclusion and handover partition",
        ) { state ->
            val playerOwns =
                BackOwnershipPolicy.playerHandlesBack(
                    aodModeEnabled = state.aodModeEnabled,
                    queueVisible = state.queueVisible,
                    isExpandedOrExpanding = state.isExpandedOrExpanding,
                )
            val screensOwn =
                BackOwnershipPolicy.screensHandleBack(
                    isAppUpdateScreen = state.isAppUpdateScreen,
                    isExpandedOrExpanding = state.isExpandedOrExpanding,
                )

            if (!state.isAppUpdateScreen) {
                assertFalse("Both player and screens owned back for $state", playerOwns && screensOwn)
                if (!state.aodModeEnabled && !state.queueVisible) {
                    assertTrue(
                        "Handover gap or overlap for unobstructed $state",
                        playerOwns != screensOwn,
                    )
                }
            } else {
                assertTrue("AppUpdateScreen must always let screens handle back", screensOwn)
            }

            if (state.aodModeEnabled || state.queueVisible || !state.isExpandedOrExpanding) {
                assertFalse("Player must not own back for $state", playerOwns)
            }
        }
    }

    private class StructuralTwin(
        @Suppress("unused") val tag: Int,
    ) {
        override fun equals(other: Any?): Boolean = other is StructuralTwin

        override fun hashCode(): Int = 1
    }

    @Test
    fun pickSheetOwnerUsesStrictReferenceIdentityRatherThanStructuralEquality() {
        forAll(
            genA = Gen.int(0..1000),
            genB = Gen.boolean(),
            iterations = 300,
            name = "BackOwnershipPolicy.pickSheetOwner reference identity invariant",
        ) { tag, sameInstance ->
            val inherited = StructuralTwin(tag)
            val resolved: StructuralTwin = if (sameInstance) inherited else StructuralTwin(tag)

            // Structural equality is always true, yet pickSheetOwner must check `===`
            assertEquals(inherited, resolved)

            val picked = BackOwnershipPolicy.pickSheetOwner(resolved = resolved, inherited = inherited)
            if (sameInstance) {
                assertNull(picked)
            } else {
                assertSame(resolved, picked)
            }
            assertNull(BackOwnershipPolicy.pickSheetOwner(resolved = null, inherited = inherited))
        }
    }
}
