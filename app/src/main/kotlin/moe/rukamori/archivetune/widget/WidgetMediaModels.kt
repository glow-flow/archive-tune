/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.widget

import androidx.compose.runtime.Immutable

@Immutable
internal data class WidgetMediaItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artPath: String?,
    val queueIndex: Int,
)

internal fun List<WidgetMediaItem>.encodeWidgetMediaItems(): String = ""

internal const val NoQueueIndex = -1
