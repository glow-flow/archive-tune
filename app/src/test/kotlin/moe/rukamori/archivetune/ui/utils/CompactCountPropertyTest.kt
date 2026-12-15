/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ui.utils

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CompactCountPropertyTest {
    private val supportedLanguages: List<String> = CompactCountRulesByLanguage.keys.sorted()

    private val countGen: Gen<Long> =
        Gen.create(
            edgeCases =
                listOf(
                    0L,
                    1L,
                    999L,
                    1_000L,
                    9_995L,
                    10_000L,
                    99_950L,
                    100_000L,
                    999_500L,
                    1_000_000L,
                    63_500_000L,
                    408_000_000L,
                    999_000_000L,
                ),
        ) { rng ->
            when (rng.nextInt(5)) {
                0 -> rng.nextLong(0L, 1_000L)
                1 -> rng.nextLong(1_000L, 10_000L)
                2 -> rng.nextLong(10_000L, 1_000_000L)
                3 -> rng.nextLong(1_000_000L, 100_000_000L)
                else -> rng.nextLong(100_000_000L, 999_000_000L)
            }
        }

    @Test
    fun formatThenParseRoundTripsWithinRoundingToleranceForAllSupportedLanguages() {
        forAll(
            genA = Gen.elementOf(supportedLanguages),
            genB = countGen,
            iterations = 500,
            name = "CompactCount format->parse round-trip accuracy",
        ) { language, value ->
            val formatted = formatCompactCountLocalized(value, language)
            assertNotNull("Expected formatted string for $language / $value", formatted)
            assertTrue(formatted!!.isNotBlank())

            val parsed = parseCompactCount(formatted, language, isBareCount = true)
            assertNotNull("Failed to parse '$formatted' for $language (orig=$value)", parsed)

            if (value < 1_000L) {
                assertEquals(value, parsed)
            } else {
                val relativeError = abs(parsed!! - value).toDouble() / value.toDouble()
                assertTrue(
                    "Round-trip error too high for $language/$value -> '$formatted' -> $parsed (rel=$relativeError)",
                    relativeError <= 0.01,
                )
            }
        }
    }

    @Test
    fun formatThenParseIsMonotonicForAllSupportedLanguages() {
        forAll(
            genA = Gen.elementOf(supportedLanguages),
            genB = countGen,
            genC = countGen,
            iterations = 400,
            name = "CompactCount format->parse monotonicity",
        ) { language, a, b ->
            val low = minOf(a, b)
            val high = maxOf(a, b)

            val parsedLow = parseCompactCount(formatCompactCountLocalized(low, language), language, isBareCount = true)
            val parsedHigh = parseCompactCount(formatCompactCountLocalized(high, language), language, isBareCount = true)

            assertNotNull(parsedLow)
            assertNotNull(parsedHigh)
            assertTrue(
                "Monotonicity violated for $language: $low -> $parsedLow > $high -> $parsedHigh",
                parsedLow!! <= parsedHigh!!,
            )
        }
    }

    @Test
    fun legacyAndRegionalTagsMatchCanonicalLanguageFormatting() {
        val aliases =
            listOf(
                "in-ID" to "id",
                "iw-IL" to "he",
                "nb-NO" to "no",
                "nn-NO" to "no",
                "zh-Hant-TW" to "zh-TW",
                "zh-Hant-HK" to "zh-TW",
                "zh-Hans-CN" to "zh",
            )
        forAll(
            genA = Gen.elementOf(aliases),
            genB = countGen,
            iterations = 300,
            name = "CompactCount legacy tag normalization equivalence",
        ) { (aliasTag, canonicalTag), value ->
            assertEquals(
                formatCompactCountLocalized(value, canonicalTag),
                formatCompactCountLocalized(value, aliasTag),
            )
        }
    }

    @Test
    fun unknownOrNullLanguageTagsAlwaysReturnNull() {
        val unknownTagGen = Gen.elementOf(null, "", "   ", "xx", "zz-ZZ", "qq")
        forAll(
            genA = unknownTagGen,
            genB = countGen,
            iterations = 200,
            name = "CompactCount unknown language returns null",
        ) { tag, value ->
            assertNull(formatCompactCountLocalized(value, tag))
            assertNull(parseCompactCount("408M monthly audience", tag))
        }
    }

    @Test
    fun artistCountStatHandlesBlankInputAndPreservesLabelContract() {
        forAll(
            genA = Gen.elementOf(supportedLanguages),
            genB = Gen.elementOf(supportedLanguages),
            genC = countGen,
            iterations = 300,
            name = "artistCountStat label and non-blank contract",
        ) { contentLang, displayLang, value ->
            assertNull(artistCountStat(null, "Listeners", contentLang, displayLang, rawTextIncludesLabel = false))
            assertNull(artistCountStat("   ", "Listeners", contentLang, displayLang, rawTextIncludesLabel = true))

            val raw = formatCompactCountLocalized(value, contentLang)!!
            val rendered =
                artistCountStat(
                    rawText = raw,
                    label = "Listeners",
                    contentLanguage = contentLang,
                    displayLanguage = displayLang,
                    rawTextIncludesLabel = false,
                )
            assertNotNull(rendered)
            assertTrue(rendered!!.endsWith(" Listeners"))
        }
    }
}
