/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.lyrics

import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsUtilsPropertyTest {
    private data class LrcLineSpec(
        val minutes: Int,
        val seconds: Int,
        val centis: Int,
        val text: String,
    ) {
        val timeMs: Long
            get() = minutes * 60_000L + seconds * 1_000L + centis * 10L

        fun format(): String =
            "[%02d:%02d.%02d] %s".format(minutes, seconds, centis, text)
    }

    private val lrcDocumentGen: Gen<List<LrcLineSpec>> =
        Gen.create(
            edgeCases =
                listOf(
                    emptyList(),
                    listOf(LrcLineSpec(0, 0, 0, "First line")),
                    listOf(
                        LrcLineSpec(0, 10, 0, ""),
                        LrcLineSpec(0, 10, 0, "Preserved after empty"),
                    ),
                    listOf(
                        LrcLineSpec(1, 0, 0, "Later"),
                        LrcLineSpec(0, 5, 50, "Earlier"),
                    ),
                ),
        ) { rng ->
            val count = rng.nextInt(0, 20)
            List(count) { idx ->
                LrcLineSpec(
                    minutes = rng.nextInt(0, 10),
                    seconds = rng.nextInt(0, 60),
                    centis = rng.nextInt(0, 100),
                    text = if (rng.nextInt(5) == 0) "" else "Line $idx word",
                )
            }
        }

    @Test
    fun parseLyricsAlwaysProducesNonDecreasingTimestamps() {
        forAll(
            gen = lrcDocumentGen,
            iterations = 400,
            name = "LyricsUtils.parseLyrics produces sorted timestamps",
        ) { specs ->
            val raw = specs.joinToString("\n") { it.format() }
            val parsed = LyricsUtils.parseLyrics(raw)

            for (i in 0 until parsed.size - 1) {
                assertTrue(
                    "Parsed lyrics not sorted at $i: ${parsed[i].time} > ${parsed[i + 1].time}",
                    parsed[i].time <= parsed[i + 1].time,
                )
            }
        }
    }

    @Test
    fun parseLyricsNeverDropsNonEmptyLineWhenPairedWithEmptyLineAtSameTimestamp() {
        forAll(
            genA = Gen.int(0..599),
            genB = Gen.boolean(),
            genC = Gen.string(lengthRange = 1..20, alphabet = Gen.ASCII_LOWER),
            iterations = 300,
            name = "LyricsUtils.parseLyrics preserves non-empty line at duplicate timestamp",
        ) { totalSeconds, emptyFirst, text ->
            val mm = totalSeconds / 60
            val ss = totalSeconds % 60
            val stamp = "[%02d:%02d.00]".format(mm, ss)
            val lrc =
                if (emptyFirst) {
                    "$stamp\n$stamp $text"
                } else {
                    "$stamp $text\n$stamp"
                }

            val parsed = LyricsUtils.parseLyrics(lrc)
            assertEquals(1, parsed.size)
            assertEquals(totalSeconds * 1_000L, parsed.single().time)
            assertEquals(text, parsed.single().text)
        }
    }

    @Test
    fun normalizeLyricsTextIsIdempotentAndStripsInvisibleCharsAndBom() {
        val dirtyAlphabet = "abcXYZ 0123\n\t\uFEFF\u200B\u200C\u200D\u2060\u00AD\u00A0"
        forAll(
            gen = Gen.string(lengthRange = 0..40, alphabet = dirtyAlphabet),
            iterations = 400,
            name = "LyricsUtils.normalizeLyricsText idempotence and invisible char removal",
        ) { raw ->
            val once = LyricsUtils.normalizeLyricsText(raw)
            val twice = LyricsUtils.normalizeLyricsText(once)

            assertEquals(once, twice)
            assertFalse(once.contains('\uFEFF'))
            assertFalse(once.contains('\u200B'))
            assertFalse(once.contains('\u200C'))
            assertFalse(once.contains('\u200D'))
            assertFalse(once.contains('\u2060'))
            assertFalse(once.contains('\u00AD'))
        }
    }

    @Test
    fun findCurrentLineIndexIsInBoundsAndMonotonicInPosition() {
        val sortedTimesGen =
            Gen.list(Gen.long(0L..300_000L), sizeRange = 0..25).map { list ->
                list.sorted().mapIndexed { idx, t -> LyricsEntry(time = t, text = "Line $idx") }
            }

        forAll(
            genA = sortedTimesGen,
            genB = Gen.long(0L..320_000L),
            genC = Gen.long(0L..320_000L),
            iterations = 400,
            name = "LyricsUtils.findCurrentLineIndex bounds and monotonicity",
        ) { entries, pos1, pos2 ->
            val pLow = minOf(pos1, pos2)
            val pHigh = maxOf(pos1, pos2)

            val idxLow = LyricsUtils.findCurrentLineIndex(entries, pLow)
            val idxHigh = LyricsUtils.findCurrentLineIndex(entries, pHigh)

            if (entries.isEmpty()) {
                assertEquals(-1, idxLow)
                assertEquals(-1, idxHigh)
            } else {
                assertTrue(idxLow in entries.indices)
                assertTrue(idxHigh in entries.indices)
                assertTrue("findCurrentLineIndex regressed: $idxLow > $idxHigh for $pLow <= $pHigh", idxLow <= idxHigh)
            }
        }
    }

    @Test
    fun katakanaToRomajiHandlesNullEmptyAndBasicKatakanaSafely() {
        val katakanaAlphabet = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワヲンー"
        assertEquals("", LyricsUtils.katakanaToRomaji(null))
        assertEquals("", LyricsUtils.katakanaToRomaji(""))

        forAll(
            gen = Gen.string(lengthRange = 0..24, alphabet = katakanaAlphabet),
            iterations = 300,
            name = "LyricsUtils.katakanaToRomaji converts basic katakana to ASCII",
        ) { kana ->
            val romaji = LyricsUtils.katakanaToRomaji(kana)
            assertTrue("Expected ASCII output for '$kana', got '$romaji'", romaji.all { it.code < 128 })
        }
    }
}
