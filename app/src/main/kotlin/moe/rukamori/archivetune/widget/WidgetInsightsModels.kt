/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.widget

import androidx.compose.runtime.Immutable

@Immutable
internal data class WidgetInsightsSnapshot(
    val listeningTime: String,
    val totalPlays: String,
    val recentSongs: List<String>,
    val genres: List<String>,
    val recommendations: List<String>,
    val topSongSummary: String?,
) {
    companion object {
        val Empty = WidgetInsightsSnapshot("", "", emptyList(), emptyList(), emptyList(), null)
    }
}

internal fun List<String>.toWidgetPreferenceValue(): String = ""
