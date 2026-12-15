/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.canvas

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

object CanvasNetworkAccess {
    private val mutablePolicy = MutableStateFlow(CanvasPolicy())
    val policy = mutablePolicy.asStateFlow()

    fun check(source: CanvasSource? = null) {
        throw IOException("Canvas disabled")
    }

    fun checkTransfer(source: CanvasSource) {
        throw IOException("Canvas disabled")
    }

    fun intercept(chain: Interceptor.Chain, source: CanvasSource): Response {
        throw IOException("Canvas disabled")
    }
}
