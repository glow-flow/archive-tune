/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ui.utils

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import moe.rukamori.archivetune.playback.PlayerConnection

fun Modifier.prefetchOnTouchDown(
    mediaId: String?,
    playerConnection: PlayerConnection?,
): Modifier {
    if (mediaId.isNullOrBlank() || playerConnection == null) return this
    return pointerInput(mediaId, playerConnection) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            playerConnection.prefetchOnTouchDown(mediaId)
        }
    }
}
