/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.androidauto

import android.content.Context
import android.net.Uri

internal object CarArtwork {
    fun requiresLocalUri(context: Context, uri: Uri): Boolean = false
    fun contentUri(context: Context, source: Uri): Uri = source
}
