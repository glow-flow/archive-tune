/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.musicrecognition

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder

internal sealed interface FloatingRecognitionUiState {
    data object Idle : FloatingRecognitionUiState

    data object Listening : FloatingRecognitionUiState

    data object Processing : FloatingRecognitionUiState

    data class Matched(val track: RecognizedTrack) : FloatingRecognitionUiState

    data class Failed(val failure: MusicRecognitionFailure) : FloatingRecognitionUiState
}

class FloatingMusicRecognitionService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        stopSelf()
        return START_NOT_STICKY
    }

    companion object {
        fun showIntent(context: Context, listen: Boolean = false): Intent =
            Intent(context, FloatingMusicRecognitionService::class.java)

        fun cancelIntent(context: Context): Intent =
            Intent(context, FloatingMusicRecognitionService::class.java)

        fun closeIntent(context: Context): Intent =
            Intent(context, FloatingMusicRecognitionService::class.java)
    }
}
