/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.together

import kotlinx.coroutines.CoroutineScope

sealed interface TogetherServerEvent {
    data class JoinRequested(
        val participant: TogetherParticipant,
    ) : TogetherServerEvent

    data class ParticipantJoined(
        val participant: TogetherParticipant,
    ) : TogetherServerEvent

    data class ParticipantLeft(
        val participantId: String,
        val reason: String?,
    ) : TogetherServerEvent

    data class ControlRequested(
        val request: ControlRequest,
    ) : TogetherServerEvent

    data class AddTrackRequested(
        val request: AddTrackRequest,
    ) : TogetherServerEvent

    data class RoomStateReceived(
        val state: TogetherRoomState,
    ) : TogetherServerEvent

    data class HostTransferred(
        val participantId: String,
    ) : TogetherServerEvent

    data class Error(
        val message: String,
        val throwable: Throwable? = null,
    ) : TogetherServerEvent
}

class TogetherServer(
    private val scope: CoroutineScope,
    val sessionId: String,
    private val sessionKey: String,
    private val hostDisplayName: String,
    initialSettings: TogetherRoomSettings,
    private val hostParticipantId: String = "host",
) {
    private var settings: TogetherRoomSettings = initialSettings

    var onEvent: ((TogetherServerEvent) -> Unit)? = null

    fun currentParticipants(): List<TogetherParticipant> = emptyList()

    suspend fun currentSettings(): TogetherRoomSettings = settings

    suspend fun start(port: Int) = Unit

    suspend fun stop() = Unit

    suspend fun updateSettings(newSettings: TogetherRoomSettings) {
        settings = newSettings
    }

    suspend fun transferHostOwnership(participantId: String) = Unit

    suspend fun approveParticipant(
        participantId: String,
        approved: Boolean,
    ) = Unit

    suspend fun broadcastRoomState(state: TogetherRoomState) = Unit
}
