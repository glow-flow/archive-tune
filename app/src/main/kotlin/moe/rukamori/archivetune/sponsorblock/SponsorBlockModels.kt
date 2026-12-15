/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.sponsorblock

const val DEFAULT_SPONSOR_BLOCK_API_URL = "https://sponsor.ajay.app"

enum class SponsorBlockCategory(val apiValue: String) {
    MUSIC_OFF_TOPIC("music_offtopic"),
    SPONSOR("sponsor"),
    INTRO("intro"),
    OUTRO("outro"),
    SELF_PROMOTION("selfpromo"),
    PREVIEW("preview"),
    FILLER("filler"),
    INTERACTION("interaction"),
    HOOK("hook"),
    ;

    companion object {
        fun fromApiValue(value: String): SponsorBlockCategory? = entries.firstOrNull { it.apiValue == value }
    }
}

data class SponsorBlockSettings(
    val enabled: Boolean,
    val categories: Set<SponsorBlockCategory>,
    val apiUrl: String,
) {
    companion object {
        val Default = SponsorBlockSettings(
            enabled = false,
            categories = SponsorBlockCategory.entries.toSet(),
            apiUrl = DEFAULT_SPONSOR_BLOCK_API_URL,
        )
    }
}
