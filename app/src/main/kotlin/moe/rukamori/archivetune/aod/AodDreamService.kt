/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.aod

import android.service.dreams.DreamService

class AodDreamService : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        finish()
    }
}
