/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.downloads

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.media3.exoplayer.offline.Download
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import moe.rukamori.archivetune.constants.AudioQuality
import moe.rukamori.archivetune.constants.AudioQualityKey
import moe.rukamori.archivetune.db.MusicDatabase
import moe.rukamori.archivetune.db.entities.FormatEntity
import moe.rukamori.archivetune.db.entities.Song
import moe.rukamori.archivetune.playback.DownloadUtil
import moe.rukamori.archivetune.utils.dataStore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

data class DownloadCompressionUiState(
    val oversizedCount: Int = 0,
    val estimatedSavedBytes: Long = 0L,
    val isRunning: Boolean = false,
    val processedCount: Int = 0,
    val totalCount: Int = 0,
)

@Singleton
class CompressDownloadsUseCase
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val downloadUtil: DownloadUtil,
        private val database: MusicDatabase,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val _state = MutableStateFlow(DownloadCompressionUiState())
        val state: StateFlow<DownloadCompressionUiState> = _state.asStateFlow()

        private val running = AtomicBoolean(false)
        private val scanLock = Any()
        private var scanJob: Job? = null
        private val attemptedMediaIds = ConcurrentHashMap.newKeySet<String>()

        fun refreshScan() {
            synchronized(scanLock) {
                scanJob?.cancel()
                scanJob =
                    scope.launch {
                        val targets = scanOversizedDownloads()
                        val estimatedSavedBytes = targets.sumOf { it.estimatedSavedBytes }
                        _state.update { current ->
                            current.copy(
                                oversizedCount = targets.size,
                                estimatedSavedBytes = estimatedSavedBytes,
                            )
                        }
                    }
            }
        }

        fun compressAll() {
            if (!running.compareAndSet(false, true)) return
            _state.update { current ->
                current.copy(
                    isRunning = true,
                    processedCount = 0,
                )
            }
            scope.launch {
                try {
                    context.dataStore.edit { preferences ->
                        preferences[AudioQualityKey] = AudioQuality.LOW.name
                    }
                    val targets = scanOversizedDownloads()
                    _state.update { current ->
                        current.copy(
                            isRunning = true,
                            totalCount = targets.size,
                            processedCount = 0,
                        )
                    }
                    targets.forEachIndexed { index, target ->
                        attemptedMediaIds.add(target.mediaId)
                        downloadUtil.recompressDownload(target.mediaId, target.title)
                        _state.update { current ->
                            current.copy(processedCount = index + 1)
                        }
                        if (index < targets.lastIndex) {
                            delay(ENQUEUE_DELAY_MS)
                        }
                    }
                } finally {
                    running.set(false)
                    _state.update { current ->
                        current.copy(
                            isRunning = false,
                            oversizedCount = 0,
                            estimatedSavedBytes = 0L,
                        )
                    }
                }
            }
        }

        private suspend fun scanOversizedDownloads(): List<CompressionTarget> {
            val completedDownloads =
                downloadUtil.downloads.value.values.filter { download ->
                    download.state == Download.STATE_COMPLETED &&
                        download.request.id !in attemptedMediaIds
                }
            if (completedDownloads.isEmpty()) return emptyList()

            val mediaIds = completedDownloads.map { it.request.id }
            val formatsById = HashMap<String, FormatEntity>(mediaIds.size)
            val songsById = HashMap<String, Song>(mediaIds.size)

            for (batch in mediaIds.chunked(DB_QUERY_BATCH_SIZE)) {
                database.getFormatsByIds(batch).forEach { format ->
                    formatsById[format.id] = format
                }
                database.getSongsByIds(batch).forEach { song ->
                    songsById[song.id] = song
                }
            }

            return buildList {
                for (download in completedDownloads) {
                    val mediaId = download.request.id
                    val song = songsById[mediaId]
                    val format = formatsById[mediaId] ?: song?.format
                    val durationSec = song?.song?.duration ?: -1
                    val bytesDownloaded = download.bytesDownloaded

                    val needsCompression =
                        DownloadCompressionPolicy.needsCompression(
                            itag = format?.itag,
                            bitrate = format?.bitrate,
                            bytesDownloaded = bytesDownloaded,
                            durationSec = durationSec,
                        )
                    if (needsCompression) {
                        val savedBytes =
                            DownloadCompressionPolicy.estimateSavedBytes(
                                bytesDownloaded = bytesDownloaded,
                                durationSec = durationSec,
                            )
                        val title = song?.song?.title?.takeIf { it.isNotBlank() } ?: mediaId
                        add(
                            CompressionTarget(
                                mediaId = mediaId,
                                title = title,
                                estimatedSavedBytes = savedBytes,
                            ),
                        )
                    }
                }
            }
        }

        private data class CompressionTarget(
            val mediaId: String,
            val title: String,
            val estimatedSavedBytes: Long,
        )

        private companion object {
            const val DB_QUERY_BATCH_SIZE = 500
            const val ENQUEUE_DELAY_MS = 150L
        }
    }
