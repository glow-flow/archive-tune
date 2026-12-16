/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.preload

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.ContentMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import moe.rukamori.archivetune.constants.AudioQuality
import moe.rukamori.archivetune.di.DownloadCache
import moe.rukamori.archivetune.di.PlayerCache
import moe.rukamori.archivetune.innertube.PlaybackAuthState
import moe.rukamori.archivetune.playback.stream.AudioStreamRequest
import moe.rukamori.archivetune.playback.stream.ResolveAudioStreamUseCase
import moe.rukamori.archivetune.playback.stream.StreamPurpose
import moe.rukamori.archivetune.utils.isLocalMediaId
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class StreamPrefetchController
    @Inject
    constructor(
        private val resolveAudioStream: ResolveAudioStreamUseCase,
        @PlayerCache private val playerCache: Cache,
        @DownloadCache private val downloadCache: Cache,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val viewportLock = Any()
        private var viewportJob: Job? = null
        private val viewportSemaphore = Semaphore(permits = MAX_CONCURRENT_VIEWPORT_PREFETCHES)
        private val touchDownJobs = ConcurrentHashMap<String, Job>()

        fun prefetchViewport(
            mediaIds: List<String>,
            quality: AudioQuality,
            lowDataMode: Boolean,
            authState: PlaybackAuthState,
            maxCount: Int = 5,
        ) {
            if (lowDataMode || maxCount <= 0) {
                cancelViewport()
                return
            }

            val candidates =
                mediaIds
                    .asSequence()
                    .filter { it.isNotBlank() && !it.isLocalMediaId() }
                    .distinct()
                    .take(maxCount)
                    .toList()

            if (candidates.isEmpty()) {
                cancelViewport()
                return
            }

            val previousJob: Job?
            val nextJob =
                scope.launch(start = CoroutineStart.LAZY) {
                    delay(VIEWPORT_DEBOUNCE_MS)
                    coroutineScope {
                        for (mediaId in candidates) {
                            val request =
                                buildPlaybackRequest(
                                    mediaId = mediaId,
                                    quality = quality,
                                    lowDataMode = false,
                                    authState = authState,
                                )
                            if (shouldSkip(mediaId, request)) continue
                            launch {
                                viewportSemaphore.withPermit {
                                    if (shouldSkip(mediaId, request)) return@withPermit
                                    try {
                                        resolveAudioStream.preload(request)
                                    } catch (cancellation: CancellationException) {
                                        throw cancellation
                                    } catch (throwable: Throwable) {
                                        Timber.tag(LOG_TAG).w(
                                            throwable,
                                            "Viewport stream prefetch failed for %s",
                                            mediaId,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

            synchronized(viewportLock) {
                previousJob = viewportJob
                viewportJob = nextJob
            }
            previousJob?.cancel()
            nextJob.start()
        }

        fun prefetchTouchDown(
            mediaId: String,
            quality: AudioQuality,
            lowDataMode: Boolean,
            authState: PlaybackAuthState,
        ) {
            if (mediaId.isBlank() || mediaId.isLocalMediaId()) return

            val request =
                buildPlaybackRequest(
                    mediaId = mediaId,
                    quality = if (lowDataMode) AudioQuality.LOW else quality,
                    lowDataMode = lowDataMode,
                    authState = authState,
                )
            if (shouldSkip(mediaId, request)) return

            val existing = touchDownJobs[mediaId]
            if (existing != null && existing.isActive) return

            val job =
                scope.launch(start = CoroutineStart.LAZY) {
                    try {
                        viewportSemaphore.withPermit {
                            resolveAudioStream.preload(request)
                        }
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (throwable: Throwable) {
                        Timber.tag(LOG_TAG).w(
                            throwable,
                            "Touch-down stream prefetch failed for %s",
                            mediaId,
                        )
                    }
                }

            val inserted =
                touchDownJobs.compute(mediaId) { _, current ->
                    if (current != null && current.isActive) current else job
                }
            if (inserted !== job) {
                job.cancel()
                return
            }

            job.invokeOnCompletion {
                touchDownJobs.remove(mediaId, job)
            }
            job.start()
        }

        fun cancelViewport() {
            val jobToCancel =
                synchronized(viewportLock) {
                    viewportJob.also { viewportJob = null }
                }
            jobToCancel?.cancel()
        }

        private fun buildPlaybackRequest(
            mediaId: String,
            quality: AudioQuality,
            lowDataMode: Boolean,
            authState: PlaybackAuthState,
        ): AudioStreamRequest =
            AudioStreamRequest(
                mediaId = mediaId,
                playlistId = null,
                quality = quality,
                networkMetered = lowDataMode,
                purpose = StreamPurpose.PLAYBACK,
                authState = authState,
                pinnedFormatId = null,
            )

        private fun shouldSkip(
            mediaId: String,
            request: AudioStreamRequest,
        ): Boolean =
            downloadCache.isFullyCached(mediaId) ||
                playerCache.isFullyCached(mediaId) ||
                resolveAudioStream.peek(request) != null

        private fun Cache.isFullyCached(key: String): Boolean {
            val metadata = getContentMetadata(key)
            val contentLength =
                ContentMetadata.getContentLength(metadata).takeIf { it > 0L }
                    ?: metadata.get(DOWNLOAD_CONTENT_LENGTH_METADATA_KEY, -1L)
            return contentLength > 0L && isCached(key, 0L, contentLength)
        }

        private companion object {
            const val LOG_TAG = "StreamPrefetchController"
            const val VIEWPORT_DEBOUNCE_MS = 180L
            const val MAX_CONCURRENT_VIEWPORT_PREFETCHES = 2
            const val DOWNLOAD_CONTENT_LENGTH_METADATA_KEY = "archivetune_download_content_length"
        }
    }
