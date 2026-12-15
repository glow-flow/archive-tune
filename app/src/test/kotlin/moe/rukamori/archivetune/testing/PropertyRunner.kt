/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.testing

import kotlinx.coroutines.runBlocking
import kotlin.random.Random

/**
 * Deterministic, seeded JUnit 4 property-based testing runner with edge-case bank,
 * shrinking loop, and clear failure replay banner (`-Darchivetune.pbt.seed=...`).
 */
object PropertyRunner {
    const val SEED_PROPERTY = "archivetune.pbt.seed"
    private const val DEFAULT_SEED = 20261215L
    private const val MAX_SHRINK_STEPS = 100

    fun resolveSeed(explicitSeed: Long? = null): Long {
        val sysProp = System.getProperty(SEED_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() }
        if (sysProp != null) {
            return sysProp.toLongOrNull() ?: sysProp.hashCode().toLong()
        }
        return explicitSeed ?: DEFAULT_SEED
    }

    fun <T> forAll(
        gen: Gen<T>,
        iterations: Int = 500,
        seed: Long? = null,
        name: String = "property",
        property: (T) -> Unit,
    ) {
        require(iterations > 0) { "iterations must be positive" }
        val activeSeed = resolveSeed(seed)
        val random = Random(activeSeed)

        gen.edgeCases.forEachIndexed { index, edge ->
            evaluateAndShrink(
                name = name,
                seed = activeSeed,
                label = "edge-case #${index + 1}/${gen.edgeCases.size}",
                input = edge,
                gen = gen,
                property = property,
            )
        }

        for (iteration in 1..iterations) {
            val sample = gen.sample(random)
            evaluateAndShrink(
                name = name,
                seed = activeSeed,
                label = "iteration $iteration/$iterations",
                input = sample,
                gen = gen,
                property = property,
            )
        }
    }

    fun <A, B> forAll(
        genA: Gen<A>,
        genB: Gen<B>,
        iterations: Int = 500,
        seed: Long? = null,
        name: String = "property",
        property: (A, B) -> Unit,
    ) {
        forAll(
            gen = Gen.pair(genA, genB),
            iterations = iterations,
            seed = seed,
            name = name,
        ) { (a, b) -> property(a, b) }
    }

    fun <A, B, C> forAll(
        genA: Gen<A>,
        genB: Gen<B>,
        genC: Gen<C>,
        iterations: Int = 500,
        seed: Long? = null,
        name: String = "property",
        property: (A, B, C) -> Unit,
    ) {
        forAll(
            gen = Gen.triple(genA, genB, genC),
            iterations = iterations,
            seed = seed,
            name = name,
        ) { (a, b, c) -> property(a, b, c) }
    }

    fun <T> forAllSuspend(
        gen: Gen<T>,
        iterations: Int = 300,
        seed: Long? = null,
        name: String = "suspend-property",
        property: suspend (T) -> Unit,
    ) {
        forAll(
            gen = gen,
            iterations = iterations,
            seed = seed,
            name = name,
        ) { value ->
            runBlocking { property(value) }
        }
    }

    fun <A, B> forAllSuspend(
        genA: Gen<A>,
        genB: Gen<B>,
        iterations: Int = 300,
        seed: Long? = null,
        name: String = "suspend-property",
        property: suspend (A, B) -> Unit,
    ) {
        forAllSuspend(
            gen = Gen.pair(genA, genB),
            iterations = iterations,
            seed = seed,
            name = name,
        ) { (a, b) -> property(a, b) }
    }

    private fun <T> evaluateAndShrink(
        name: String,
        seed: Long,
        label: String,
        input: T,
        gen: Gen<T>,
        property: (T) -> Unit,
    ) {
        val initialFailure = runCase(input, property) ?: return

        var smallestInput = input
        var smallestFailure = initialFailure
        var shrinkCount = 0

        while (shrinkCount < MAX_SHRINK_STEPS) {
            var improved = false
            for (candidate in gen.shrink(smallestInput)) {
                val failure = runCase(candidate, property)
                if (failure != null) {
                    smallestInput = candidate
                    smallestFailure = failure
                    shrinkCount++
                    improved = true
                    break
                }
            }
            if (!improved) break
        }

        val banner =
            buildString {
                appendLine("============================================================")
                appendLine("PROPERTY FAILED: $name")
                appendLine("Replay with: -D$SEED_PROPERTY=$seed")
                appendLine("Failed at: $label")
                appendLine("Original input: $input")
                if (shrinkCount > 0) {
                    appendLine("Shrunk input ($shrinkCount step(s)): $smallestInput")
                }
                appendLine("Cause: ${smallestFailure::class.simpleName}: ${smallestFailure.message}")
                append("============================================================")
            }
        throw AssertionError(banner, smallestFailure)
    }

    private fun <T> runCase(
        input: T,
        property: (T) -> Unit,
    ): Throwable? =
        try {
            property(input)
            null
        } catch (t: Throwable) {
            t
        }
}
