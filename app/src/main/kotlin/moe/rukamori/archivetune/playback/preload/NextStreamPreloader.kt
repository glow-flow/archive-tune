/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.preload

import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import moe.rukamori.archivetune.di.DownloadCache
import moe.rukamori.archivetune.di.PlayerCache
import moe.rukamori.archivetune.playback.stream.AudioStreamRequest
import moe.rukamori.archivetune.playback.stream.ResolveAudioStreamUseCase
import timber.log.Timber
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

typealias PreloadTarget = NextStreamPreloader.Target

@OptIn(UnstableApi::class)
@Singleton
class NextStreamPreloader
    @Inject
    constructor(
        private val resolveAudioStream: ResolveAudioStreamUseCase,
        @PlayerCache private val playerCache: Cache,
        @DownloadCache private val downloadCache: Cache,
        private val moduleAudio: moe.rukamori.archivetune.modules.ResolveModuleAudioUseCase,
    ) {
        data class Target(val request: AudioStreamRequest)

        private data class PreloadPlan(
            val targets: List<Target>,
            val bytePrewarmEnabled: Boolean,
        )

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val lock = Any()

        private var activePlan: PreloadPlan? = null
        private var job: Job? = null

        fun updateTarget(request: AudioStreamRequest) {
            startPlan(
                nextPlan =
                    PreloadPlan(
                        targets = listOf(Target(request)),
                        bytePrewarmEnabled = false,
                    ),
                cacheDataSourceFactory = null,
            )
        }

        fun updateTargets(
            targets: List<Target>,
            bytePrewarmEnabled: Boolean,
            cacheDataSourceFactory: () -> CacheDataSource,
        ) {
            val boundedTargets = targets.take(MAX_TARGETS)
            if (boundedTargets.isEmpty()) {
                cancel()
                return
            }
            startPlan(
                nextPlan =
                    PreloadPlan(
                        targets = boundedTargets,
                        bytePrewarmEnabled = bytePrewarmEnabled,
                    ),
                cacheDataSourceFactory = cacheDataSourceFactory,
            )
        }

        fun clear() {
            cancel()
        }

        fun cancel() {
            val jobToCancel =
                synchronized(lock) {
                    activePlan = null
                    job.also { job = null }
                }
            jobToCancel?.cancel()
        }

        private fun startPlan(
            nextPlan: PreloadPlan,
            cacheDataSourceFactory: (() -> CacheDataSource)?,
        ) {
            lateinit var preloadFailure: AtomicReference<Throwable?>
            val jobToStart =
                synchronized(lock) {
                    if (isEquivalentPlan(activePlan, nextPlan)) return

                    val previousJob = job
                    preloadFailure = AtomicReference()
                    val nextJob =
                        scope.launch(start = CoroutineStart.LAZY) {
                            for (preloadTarget in nextPlan.targets) {
                                coroutineContext.ensureActive()
                                try {
                                    preloadSingle(
                                        target = preloadTarget,
                                        bytePrewarmEnabled = nextPlan.bytePrewarmEnabled,
                                        cacheDataSourceFactory = cacheDataSourceFactory,
                                    )
                                } catch (cancellation: CancellationException) {
                                    throw cancellation
                                } catch (throwable: Throwable) {
                                    Timber.tag(LOG_TAG).w(
                                        throwable,
                                        "Failed to preload resolved stream for %s",
                                        preloadTarget.request.mediaId,
                                    )
                                    preloadFailure.set(throwable)
                                }
                            }
                        }

                    activePlan = nextPlan
                    job = nextJob
                    previousJob?.cancel()
                    nextJob
                }

            jobToStart.invokeOnCompletion { cause ->
                complete(nextPlan, jobToStart, preloadFailure.get() ?: cause)
            }
            jobToStart.start()
        }

        private fun isEquivalentPlan(
            current: PreloadPlan?,
            next: PreloadPlan,
        ): Boolean {
            if (current == null) return false
            if (current == next) return true
            if (current.bytePrewarmEnabled != next.bytePrewarmEnabled) return false
            if (!moduleAudio.enabled() || current.targets.size != next.targets.size) return false
            return current.targets.indices.all { index ->
                val currentRequest = current.targets[index].request
                val nextRequest = next.targets[index].request
                currentRequest == nextRequest ||
                    (
                        currentRequest.mediaId == nextRequest.mediaId &&
                            currentRequest.moduleMetadata == nextRequest.moduleMetadata &&
                            currentRequest.purpose == nextRequest.purpose
                    )
            }
        }

        private suspend fun preloadSingle(
            target: Target,
            bytePrewarmEnabled: Boolean,
            cacheDataSourceFactory: (() -> CacheDataSource)?,
        ) {
            val cacheKey = target.request.mediaId
            if (downloadCache.isFullyCached(cacheKey)) return

            if (resolveAudioStream.peek(target.request) == null) {
                if (moduleAudio.enabled() && target.request.allowModules) {
                    resolveAudioStream.preload(target.request)
                } else if (!playerCache.isFullyCached(cacheKey)) {
                    resolveAudioStream.preload(target.request)
                }
            }

            if (!bytePrewarmEnabled || cacheDataSourceFactory == null) return
            if (playerCache.isFullyCached(cacheKey)) return
            if (playerCache.getCachedBytes(cacheKey, 0L, PREWARM_BYTES) >= PREWARM_BYTES) return

            val resolved = resolveAudioStream.peek(target.request) ?: return
            prewarmInitialBytes(
                cacheKey = cacheKey,
                resolvedUrl = resolved.url,
                requestHeaders = resolved.requestHeaders,
                contentLength = resolved.contentLength,
                cacheDataSourceFactory = cacheDataSourceFactory,
            )
        }

        private suspend fun prewarmInitialBytes(
            cacheKey: String,
            resolvedUrl: String,
            requestHeaders: Map<String, String>,
            contentLength: Long,
            cacheDataSourceFactory: () -> CacheDataSource,
        ) {
            val targetLength =
                contentLength
                    .takeIf { it > 0L }
                    ?.let { minOf(PREWARM_BYTES, it) }
                    ?: PREWARM_BYTES
            val dataSpecBuilder =
                DataSpec
                    .Builder()
                    .setUri(resolvedUrl.toUri())
                    .setKey(cacheKey)
                    .setPosition(0L)
                    .setLength(targetLength)
            if (requestHeaders.isNotEmpty()) {
                dataSpecBuilder.setHttpRequestHeaders(requestHeaders)
            }
            val dataSpec = dataSpecBuilder.build()

            val writer =
                CacheWriter(
                    cacheDataSourceFactory(),
                    dataSpec,
                    ByteArray(PREWARM_BUFFER_BYTES),
                    null,
                )
            val cancellationHandle =
                coroutineContext[Job]?.invokeOnCompletion { cause ->
                    if (cause != null) {
                        writer.cancel()
                    }
                }
            try {
                runInterruptible(Dispatchers.IO) {
                    writer.cache()
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                coroutineContext.ensureActive()
                throw throwable
            } finally {
                cancellationHandle?.dispose()
            }
        }

        private fun complete(
            completedPlan: PreloadPlan,
            completedJob: Job,
            cause: Throwable?,
        ) {
            synchronized(lock) {
                if (activePlan != completedPlan || job !== completedJob) return

                job = null
                if (cause != null && cause !is CancellationException) {
                    activePlan = null
                }
            }
        }

        private fun Cache.isFullyCached(key: String): Boolean {
            val metadata = getContentMetadata(key)
            val contentLength =
                ContentMetadata.getContentLength(metadata).takeIf { it > 0L }
                    ?: metadata.get(DOWNLOAD_CONTENT_LENGTH_METADATA_KEY, -1L)
            return contentLength > 0L && isCached(key, 0L, contentLength)
        }

        private companion object {
            const val LOG_TAG = "AudioStreamResolver"
            const val MAX_TARGETS = 2
            const val PREWARM_BYTES = 128L * 1024L
            const val PREWARM_BUFFER_BYTES = 32 * 1024
            const val DOWNLOAD_CONTENT_LENGTH_METADATA_KEY = "archivetune_download_content_length"
        }
    }
