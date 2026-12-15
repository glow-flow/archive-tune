/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.testing

import kotlin.random.Random

/**
 * Zero-dependency deterministic generator for property-based testing.
 * Carries a deterministic [edgeCases] bank, a seeded [sample] function, and a [shrink] strategy.
 */
interface Gen<T> {
    val edgeCases: List<T>
        get() = emptyList()

    fun sample(random: Random): T

    fun shrink(value: T): Sequence<T> = emptySequence()

    fun <R> map(transform: (T) -> R): Gen<R> {
        val source = this
        return object : Gen<R> {
            override val edgeCases: List<R> = source.edgeCases.map(transform)

            override fun sample(random: Random): R = transform(source.sample(random))
        }
    }

    fun filter(
        maxAttempts: Int = 64,
        predicate: (T) -> Boolean,
    ): Gen<T> {
        val source = this
        return object : Gen<T> {
            override val edgeCases: List<T> = source.edgeCases.filter(predicate)

            override fun sample(random: Random): T {
                repeat(maxAttempts) {
                    val candidate = source.sample(random)
                    if (predicate(candidate)) return candidate
                }
                error("Gen.filter exhausted $maxAttempts attempts without finding a matching sample")
            }

            override fun shrink(value: T): Sequence<T> = source.shrink(value).filter(predicate)
        }
    }

    companion object {
        fun <T> constant(value: T): Gen<T> =
            object : Gen<T> {
                override val edgeCases: List<T> = listOf(value)

                override fun sample(random: Random): T = value
            }

        fun boolean(): Gen<Boolean> =
            object : Gen<Boolean> {
                override val edgeCases: List<Boolean> = listOf(false, true)

                override fun sample(random: Random): Boolean = random.nextBoolean()

                override fun shrink(value: Boolean): Sequence<Boolean> =
                    if (value) sequenceOf(false) else emptySequence()
            }

        fun int(range: IntRange): Gen<Int> {
            require(!range.isEmpty()) { "IntRange must not be empty" }
            val edges =
                buildList {
                    add(range.first)
                    if (0 in range) add(0)
                    if (1 in range) add(1)
                    if (-1 in range) add(-1)
                    add(range.last)
                }.distinct()
            return object : Gen<Int> {
                override val edgeCases: List<Int> = edges

                override fun sample(random: Random): Int = random.nextInt(range.first, range.last + 1)

                override fun shrink(value: Int): Sequence<Int> =
                    sequence {
                        val target = if (0 in range) 0 else range.first
                        if (value == target) return@sequence
                        yield(target)
                        var current = value
                        while (current != target) {
                            val next = target + (current - target) / 2
                            if (next == current) break
                            if (next in range) yield(next)
                            current = next
                        }
                    }.distinct()
            }
        }

        fun long(range: LongRange): Gen<Long> {
            require(!range.isEmpty()) { "LongRange must not be empty" }
            val edges =
                buildList {
                    add(range.first)
                    if (0L in range) add(0L)
                    if (1L in range) add(1L)
                    if (-1L in range) add(-1L)
                    add(range.last)
                }.distinct()
            return object : Gen<Long> {
                override val edgeCases: List<Long> = edges

                override fun sample(random: Random): Long =
                    if (range.last == Long.MAX_VALUE) {
                        if (range.first == Long.MIN_VALUE) {
                            random.nextLong()
                        } else {
                            range.first + random.nextLong(Long.MAX_VALUE - range.first)
                        }
                    } else {
                        random.nextLong(range.first, range.last + 1L)
                    }

                override fun shrink(value: Long): Sequence<Long> =
                    sequence {
                        val target = if (0L in range) 0L else range.first
                        if (value == target) return@sequence
                        yield(target)
                        var current = value
                        while (current != target) {
                            val next = target + (current - target) / 2L
                            if (next == current) break
                            if (next in range) yield(next)
                            current = next
                        }
                    }.distinct()
            }
        }

        fun double(
            min: Double = 0.0,
            max: Double = 1.0,
        ): Gen<Double> {
            require(min <= max) { "min ($min) must be <= max ($max)" }
            val edges = listOf(min, (min + max) / 2.0, max).distinct()
            return object : Gen<Double> {
                override val edgeCases: List<Double> = edges

                override fun sample(random: Random): Double =
                    if (min == max) min else min + random.nextDouble() * (max - min)
            }
        }

        fun <T> elementOf(values: List<T>): Gen<T> {
            require(values.isNotEmpty()) { "elementOf requires at least one value" }
            return object : Gen<T> {
                override val edgeCases: List<T> = listOf(values.first(), values.last()).distinct()

                override fun sample(random: Random): T = values[random.nextInt(values.size)]
            }
        }

        fun <T> elementOf(vararg values: T): Gen<T> = elementOf(values.toList())

        fun <T> nullable(
            inner: Gen<T>,
            nullProbability: Double = 0.25,
        ): Gen<T?> =
            object : Gen<T?> {
                override val edgeCases: List<T?> = listOf(null) + inner.edgeCases

                override fun sample(random: Random): T? =
                    if (random.nextDouble() < nullProbability) null else inner.sample(random)

                override fun shrink(value: T?): Sequence<T?> =
                    if (value == null) {
                        emptySequence()
                    } else {
                        sequenceOf(null) + inner.shrink(value)
                    }
            }

        fun string(
            lengthRange: IntRange = 0..24,
            alphabet: String = ASCII_ALPHA_NUM_SPACE,
        ): Gen<String> {
            require(!lengthRange.isEmpty() && lengthRange.first >= 0) { "Invalid lengthRange: $lengthRange" }
            require(alphabet.isNotEmpty()) { "Alphabet must not be empty" }
            val edges =
                buildList {
                    if (0 in lengthRange) add("")
                    if (1 in lengthRange) add(alphabet.first().toString())
                    if (lengthRange.first > 1) add(alphabet.first().toString().repeat(lengthRange.first))
                }.distinct()
            return object : Gen<String> {
                override val edgeCases: List<String> = edges

                override fun sample(random: Random): String {
                    val len = random.nextInt(lengthRange.first, lengthRange.last + 1)
                    return buildString(len) {
                        repeat(len) {
                            append(alphabet[random.nextInt(alphabet.length)])
                        }
                    }
                }

                override fun shrink(value: String): Sequence<String> =
                    sequence {
                        if (value.length <= lengthRange.first) return@sequence
                        if (lengthRange.first == 0 && value.isNotEmpty()) yield("")
                        val half = (value.length / 2).coerceAtLeast(lengthRange.first)
                        if (half < value.length) {
                            yield(value.substring(0, half))
                            yield(value.substring(value.length - half))
                        }
                        if (value.length - 1 >= lengthRange.first) {
                            yield(value.dropLast(1))
                            yield(value.drop(1))
                        }
                    }.distinct()
            }
        }

        fun <T> list(
            elementGen: Gen<T>,
            sizeRange: IntRange = 0..16,
        ): Gen<List<T>> {
            require(!sizeRange.isEmpty() && sizeRange.first >= 0) { "Invalid sizeRange: $sizeRange" }
            val edges =
                buildList {
                    if (0 in sizeRange) add(emptyList())
                    if (1 in sizeRange && elementGen.edgeCases.isNotEmpty()) {
                        add(listOf(elementGen.edgeCases.first()))
                    }
                }
            return object : Gen<List<T>> {
                override val edgeCases: List<List<T>> = edges

                override fun sample(random: Random): List<T> {
                    val size = random.nextInt(sizeRange.first, sizeRange.last + 1)
                    return List(size) { elementGen.sample(random) }
                }

                override fun shrink(value: List<T>): Sequence<List<T>> =
                    sequence {
                        if (value.size > sizeRange.first) {
                            if (sizeRange.first == 0 && value.isNotEmpty()) yield(emptyList())
                            val half = (value.size / 2).coerceAtLeast(sizeRange.first)
                            if (half < value.size) {
                                yield(value.subList(0, half).toList())
                                yield(value.subList(value.size - half, value.size).toList())
                            }
                            if (value.size - 1 >= sizeRange.first) {
                                yield(value.dropLast(1))
                                yield(value.drop(1))
                            }
                        }
                        for (index in value.indices) {
                            for (shrunkElement in elementGen.shrink(value[index]).take(2)) {
                                val copy = value.toMutableList()
                                copy[index] = shrunkElement
                                yield(copy)
                            }
                        }
                    }.distinct()
            }
        }

        fun <A, B> pair(
            first: Gen<A>,
            second: Gen<B>,
        ): Gen<Pair<A, B>> =
            object : Gen<Pair<A, B>> {
                override val edgeCases: List<Pair<A, B>> =
                    if (first.edgeCases.isNotEmpty() && second.edgeCases.isNotEmpty()) {
                        listOf(
                            first.edgeCases.first() to second.edgeCases.first(),
                            first.edgeCases.last() to second.edgeCases.last(),
                        ).distinct()
                    } else {
                        emptyList()
                    }

                override fun sample(random: Random): Pair<A, B> = first.sample(random) to second.sample(random)

                override fun shrink(value: Pair<A, B>): Sequence<Pair<A, B>> =
                    sequence {
                        for (a in first.shrink(value.first)) yield(a to value.second)
                        for (b in second.shrink(value.second)) yield(value.first to b)
                    }
            }

        fun <A, B, C> triple(
            first: Gen<A>,
            second: Gen<B>,
            third: Gen<C>,
        ): Gen<Triple<A, B, C>> =
            object : Gen<Triple<A, B, C>> {
                override val edgeCases: List<Triple<A, B, C>> =
                    if (first.edgeCases.isNotEmpty() && second.edgeCases.isNotEmpty() && third.edgeCases.isNotEmpty()) {
                        listOf(
                            Triple(first.edgeCases.first(), second.edgeCases.first(), third.edgeCases.first()),
                            Triple(first.edgeCases.last(), second.edgeCases.last(), third.edgeCases.last()),
                        ).distinct()
                    } else {
                        emptyList()
                    }

                override fun sample(random: Random): Triple<A, B, C> =
                    Triple(first.sample(random), second.sample(random), third.sample(random))

                override fun shrink(value: Triple<A, B, C>): Sequence<Triple<A, B, C>> =
                    sequence {
                        for (a in first.shrink(value.first)) yield(Triple(a, value.second, value.third))
                        for (b in second.shrink(value.second)) yield(Triple(value.first, b, value.third))
                        for (c in third.shrink(value.third)) yield(Triple(value.first, value.second, c))
                    }
            }

        fun <T> create(
            edgeCases: List<T> = emptyList(),
            shrinkFn: (T) -> Sequence<T> = { emptySequence() },
            sampleFn: (Random) -> T,
        ): Gen<T> =
            object : Gen<T> {
                override val edgeCases: List<T> = edgeCases

                override fun sample(random: Random): T = sampleFn(random)

                override fun shrink(value: T): Sequence<T> = shrinkFn(value)
            }

        const val ASCII_LOWER: String = "abcdefghijklmnopqrstuvwxyz"
        const val ASCII_ALPHA_NUM: String = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        const val ASCII_ALPHA_NUM_SPACE: String =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 -_."
        const val UNICODE_MIXED: String =
            "abcXYZ0123 éàüñç!@#\$%^&*()_-+=/[]{}|\\:;\"',.? 日本語한국어中文"
    }
}
