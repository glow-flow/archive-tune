/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playlistimport

import moe.rukamori.archivetune.db.entities.ArtistEntity
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.db.entities.SongEntity
import moe.rukamori.archivetune.models.ImportSource
import moe.rukamori.archivetune.testing.Gen
import moe.rukamori.archivetune.testing.PropertyRunner.forAll
import moe.rukamori.archivetune.testing.PropertyRunner.forAllSuspend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class ImportSongResolverPropertyTest {
    private data class ImportScenario(
        val songs: List<Song>,
        val localLibrary: List<Song>,
        val localFirst: Boolean,
        val concurrency: Int,
        val failYoutubeForEvenIndices: Boolean,
    )

    private val scenarioGen: Gen<ImportScenario> =
        Gen.create(
            edgeCases =
                listOf(
                    ImportScenario(emptyList(), emptyList(), localFirst = true, concurrency = 1, failYoutubeForEvenIndices = false),
                    ImportScenario(
                        songs = listOf(song("Alpha Track", "Artist One", id = "in-0")),
                        localLibrary = listOf(song("Alpha Track", "Artist One", id = "loc-0")),
                        localFirst = true,
                        concurrency = 1,
                        failYoutubeForEvenIndices = false,
                    ),
                    ImportScenario(
                        songs = listOf(song("Alpha Track", "Artist One", id = "in-0")),
                        localLibrary = listOf(song("Alpha Track", "Artist One", id = "loc-0")),
                        localFirst = false,
                        concurrency = 2,
                        failYoutubeForEvenIndices = true,
                    ),
                ),
        ) { rng ->
            val distinctWords =
                listOf(
                    "Alpha",
                    "Bravo",
                    "Charlie",
                    "Delta",
                    "Echo",
                    "Foxtrot",
                    "Golf",
                    "Hotel",
                    "India",
                    "Juliet",
                    "Kilo",
                    "Lima",
                    "Mike",
                    "November",
                )
            val songCount = rng.nextInt(0, distinctWords.size + 1)
            val songs =
                List(songCount) { idx ->
                    val word = distinctWords[idx]
                    song(
                        title = word,
                        artists = arrayOf("Band$word"),
                        id = "orig-$idx",
                    )
                }
            val localLibrary =
                songs.filter { rng.nextBoolean() }.map { s ->
                    song(
                        title = s.title,
                        artists = s.artists.map { it.name }.toTypedArray(),
                        id = "local-${s.id}",
                    )
                }
            ImportScenario(
                songs = songs,
                localLibrary = localLibrary,
                localFirst = rng.nextBoolean(),
                concurrency = rng.nextInt(1, 6),
                failYoutubeForEvenIndices = rng.nextBoolean(),
            )
        }

    @Test
    fun resolvePreservesOrderSizeProgressAndLocalFirstRoutingInvariants() {
        forAllSuspend(
            gen = scenarioGen,
            iterations = 250,
            name = "ImportSongResolver.resolve ordering, progress, and source routing",
        ) { scenario ->
            val youtubeCalls = AtomicInteger(0)
            val progressEvents = Collections.synchronizedList(mutableListOf<Pair<Int, Int>>())

            val resolver =
                ImportSongResolver(
                    youtubeSearch =
                        ImportYouTubeSongSearch { query ->
                            val callNum = youtubeCalls.incrementAndGet()
                            if (scenario.failYoutubeForEvenIndices && callNum % 2 == 0) {
                                error("Simulated transient network error #$callNum")
                            }
                            val titlePart = query.substringBefore(" - ")
                            val artistPart = query.substringAfter(" - ", "")
                            listOf(
                                song(
                                    title = titlePart,
                                    artists = if (artistPart.isBlank()) emptyArray() else arrayOf(artistPart),
                                    id = "yt-$titlePart",
                                ),
                            )
                        },
                    maxConcurrentResolutions = scenario.concurrency,
                )

            val results =
                resolver.resolve(
                    songs = scenario.songs,
                    localLibrary = scenario.localLibrary,
                    localFirst = scenario.localFirst,
                    onProgress = { completed, total -> progressEvents += completed to total },
                )

            assertEquals(scenario.songs.size, results.size)
            assertEquals(scenario.songs.size, progressEvents.size)
            assertTrue(progressEvents.all { (_, total) -> total == scenario.songs.size })
            assertEquals((1..scenario.songs.size).toSet(), progressEvents.map { it.first }.toSet())

            val localTitles = scenario.localLibrary.map { it.title }.toSet()
            results.forEachIndexed { index, result ->
                assertSame(scenario.songs[index], result.originalSong)
                when (result.source) {
                    ImportSource.LOCAL -> {
                        assertTrue("LOCAL source must only occur when localFirst=true", scenario.localFirst)
                        assertEquals(result.resolvedSong?.id, result.resolvedId)
                    }
                    ImportSource.YOUTUBE -> {
                        assertEquals(result.resolvedSong?.id, result.resolvedId)
                    }
                    ImportSource.UNRESOLVED -> {
                        assertNull(result.resolvedId)
                        assertNull(result.resolvedSong)
                    }
                }
                if (scenario.localFirst && scenario.songs[index].title in localTitles) {
                    assertEquals(ImportSource.LOCAL, result.source)
                }
            }

            if (scenario.localFirst) {
                val expectedYoutubeLookups = scenario.songs.count { it.title !in localTitles }
                assertEquals(expectedYoutubeLookups, youtubeCalls.get())
            } else {
                assertEquals(scenario.songs.size, youtubeCalls.get())
            }
        }
    }

    @Test
    fun buildImportSongQueryNeverThrowsOnMalformedPercentEncodingAndFormatsCleanly() {
        val rawTitleGen = Gen.string(lengthRange = 1..20, alphabet = "abcXYZ 123%+")
        val rawArtistsGen = Gen.list(Gen.string(lengthRange = 0..16, alphabet = "abc 123%20ZZ+"), sizeRange = 0..4)

        forAll(
            genA = rawTitleGen,
            genB = rawArtistsGen,
            iterations = 400,
            name = "buildImportSongQuery handles malformed percent-encoding safely",
        ) { title, artists ->
            val query = buildImportSongQuery(song(title, *artists.toTypedArray()))
            val trimmedTitle = title.trim()

            assertTrue("Query '$query' should start with '$trimmedTitle'", query.startsWith(trimmedTitle))
            if (artists.all { it.isBlank() }) {
                assertEquals(trimmedTitle, query)
                assertFalse(query.endsWith(" - "))
            }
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
