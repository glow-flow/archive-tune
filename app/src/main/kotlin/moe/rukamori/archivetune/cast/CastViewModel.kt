/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.cast

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CastViewModel(
    application: Application,
) : AndroidViewModel(application) {
    val screenState: StateFlow<CastScreenState> = MutableStateFlow<CastScreenState>(CastScreenState.Empty).asStateFlow()
    val isRoutePickerVisible: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()

    fun disconnect() = Unit
    fun setVolume(volume: Float) = Unit
    fun showRoutePicker() = Unit
    fun hideRoutePicker() = Unit
}
