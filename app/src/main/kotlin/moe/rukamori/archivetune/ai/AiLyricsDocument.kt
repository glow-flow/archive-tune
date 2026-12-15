/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.ai

data class AiLyricsSegment(
    val id: Int,
    val text: String,
)

sealed interface AiLyricsDocument {
    val formatName: String
    val segments: List<AiLyricsSegment>
    fun rebuild(translations: Map<Int, String>): String
}

private class EmptyAiLyricsDocument(private val raw: String) : AiLyricsDocument {
    override val formatName: String = "plain text"
    override val segments: List<AiLyricsSegment> = emptyList()
    override fun rebuild(translations: Map<Int, String>): String = raw
}

object AiLyricsDocumentParser {
    fun parse(rawLyrics: String): AiLyricsDocument = EmptyAiLyricsDocument(rawLyrics)
}
