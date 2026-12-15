/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.recap

import com.google.common.collect.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import javax.inject.Inject

class ObserveRecapUseCase @Inject constructor() {
    internal operator fun invoke(year: Int, month: Int? = null): Flow<RecapResult> = flowOf(
        RecapResult(
            data = RecapData(
                year = year,
                month = month,
                throughDate = LocalDate.now(),
                milliseconds = 0L,
                plays = 0L,
                distinctTracks = 0L,
                songs = ImmutableList.of(),
                artists = ImmutableList.of(),
                albums = ImmutableList.of(),
                months = ImmutableList.of(),
                habits = RecapHabits(0, 0, null, null, null),
                chapters = ImmutableList.of(RecapChapter.INTRO, RecapChapter.END),
            ),
            years = ImmutableList.of(year),
        ),
    )
}
