/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.stream

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.WorkerThread
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import moe.rukamori.archivetune.constants.DataSyncIdKey
import moe.rukamori.archivetune.constants.VisitorDataKey
import moe.rukamori.archivetune.innertube.PlaybackAuthState
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.morideobfuscator.youtubei.YoutubeiException
import moe.rukamori.archivetune.morideobfuscator.youtubei.YoutubeiFailureKind
import moe.rukamori.archivetune.morideobfuscator.youtubei.YoutubeiNetworkConfiguration
import moe.rukamori.archivetune.utils.YTPlayerUtils
import moe.rukamori.archivetune.utils.dataStore
import moe.rukamori.archivetune.utils.potoken.BotGuardTokenGenerator
import moe.rukamori.archivetune.utils.toPlaybackAuthState
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

@Singleton
class ResolveAudioStreamUseCase
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val youtubeiRepository: YoutubeiStreamRepository,
        private val moduleAudio: moe.rukamori.archivetune.modules.ResolveModuleAudioUseCase,
        private val clientPinner: AdaptiveClientPinner,
        private val fastNativeResolver: FastNativeStreamResolver,
        private val diskCache: DiskStreamUrlCache,
    ) {
        private data class CacheKey(
            val mediaId: String,
            val quality: String,
            val networkMetered: Boolean,
            val purpose: StreamPurpose,
            val authFingerprint: String,
            val pinnedFormatId: Int?,
            val requiresSongMetadata: Boolean,
            val network: YoutubeiNetworkConfiguration,
        )

        private data class InFlightKey(
            val cacheKey: CacheKey,
            val priority: StreamResolutionPriority,
        )

        private enum class ResolutionConsumer {
            PLAYBACK,
            PRELOAD,
        }

        private class InFlightResolution(
            val deferred: Deferred<ResolvedAudioStream>,
            var playbackOwners: Int = 0,
            var preloadOwners: Int = 0,
        )

        private sealed interface ResolutionLease {
            data class Cached(val stream: ResolvedAudioStream) : ResolutionLease

            data class Active(
                val key: InFlightKey,
                val resolution: InFlightResolution,
            ) : ResolutionLease
        }

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val cache = ConcurrentHashMap<CacheKey, ResolvedAudioStream>()
        private val inFlightLock = Any()
        private val inFlight = mutableMapOf<InFlightKey, InFlightResolution>()
        private val sessionResetMutex = Mutex()
        private val sessionResetRequired = AtomicBoolean(false)
        private val loginContextMutex = Mutex()
        private val hydrated = CompletableDeferred<Unit>()
        private val persistDebounceJob = AtomicReference<Job?>(null)

        init {
            scope.launch {
                hydrateFromDisk()
            }
        }

        suspend operator fun invoke(request: AudioStreamRequest): ResolvedAudioStream =
            resolve(request, ResolutionConsumer.PLAYBACK)

        suspend fun preload(request: AudioStreamRequest) {
            resolve(request, ResolutionConsumer.PRELOAD)
        }

        private suspend fun resolve(
            request: AudioStreamRequest,
            consumer: ResolutionConsumer,
        ): ResolvedAudioStream {
            if (request.allowModules && request.pinnedFormatId == null) {
                moduleAudio.resolve(request.mediaId, request.moduleMetadata)?.let { return it.toResolvedAudioStream() }
            }
            withTimeoutOrNull(DISK_HYDRATE_TIMEOUT_MS) { hydrated.await() }
            val key = request.cacheKey()
            val priority = request.resolutionPriority(consumer)
            val lease = acquireResolution(key, request, consumer, priority)
            if (lease is ResolutionLease.Cached) return lease.stream

            val activeLease = lease as ResolutionLease.Active
            val resolution = activeLease.resolution
            return try {
                resolution.deferred.start()
                resolution.deferred.await()
            } finally {
                releaseResolution(activeLease.key, resolution, consumer)
            }
        }

        private fun acquireResolution(
            key: CacheKey,
            request: AudioStreamRequest,
            consumer: ResolutionConsumer,
            priority: StreamResolutionPriority,
        ): ResolutionLease {
            var preloadsToCancel: List<Deferred<ResolvedAudioStream>> = emptyList()
            val lease =
                synchronized(inFlightLock) {
                    lookupCached(key)?.let { cached ->
                        return@synchronized ResolutionLease.Cached(cached)
                    }

                    val requestedInFlightKey = InFlightKey(key, priority)
                    val alternateInFlightKey =
                        InFlightKey(
                            cacheKey = key,
                            priority =
                                when (priority) {
                                    StreamResolutionPriority.FOREGROUND -> StreamResolutionPriority.BACKGROUND
                                    StreamResolutionPriority.BACKGROUND -> StreamResolutionPriority.FOREGROUND
                                },
                        )
                    val reusableInFlightKey =
                        requestedInFlightKey.takeIf(inFlight::containsKey)
                            ?: alternateInFlightKey.takeIf(inFlight::containsKey)
                    if (reusableInFlightKey != null) {
                        inFlight[reusableInFlightKey]?.let { resolution ->
                            resolution.addOwner(consumer)
                            return@synchronized ResolutionLease.Active(reusableInFlightKey, resolution)
                        }
                    }

                    if (priority == StreamResolutionPriority.FOREGROUND) {
                        val obsoletePreloads =
                            inFlight.entries
                                .filter { (inFlightKey, resolution) ->
                                    inFlightKey.priority == StreamResolutionPriority.BACKGROUND &&
                                        inFlightKey.cacheKey.purpose == StreamPurpose.PLAYBACK &&
                                        resolution.hasOnlyPreloadOwners() &&
                                        !resolution.deferred.isCompleted
                                }.map { (inFlightKey, resolution) -> inFlightKey to resolution }
                        preloadsToCancel =
                            obsoletePreloads.mapNotNull { (inFlightKey, resolution) ->
                                if (inFlight.remove(inFlightKey, resolution)) {
                                    resolution.deferred
                                } else {
                                    null
                                }
                            }
                    }

                    lateinit var resolution: InFlightResolution
                    val deferred =
                        scope.async(start = CoroutineStart.LAZY) {
                            val resolved =
                                resolveUncached(
                                    request = request,
                                    priority = priority,
                                )
                            val resolutionContext = coroutineContext
                            resolutionContext.ensureActive()
                            val currentNetwork = playbackNetworkConfiguration(context)
                            synchronized(inFlightLock) {
                                resolutionContext.ensureActive()
                                if (
                                    inFlight[requestedInFlightKey] !== resolution ||
                                    !resolution.hasOwners()
                                ) {
                                    throw CancellationException(
                                        "Audio stream resolution no longer has active consumers",
                                    )
                                }
                                if (key.network != currentNetwork) {
                                    throw ConnectException("Playback network changed during stream resolution")
                                }
                                storeResolvedStream(key, resolved)
                            }
                            resolved
                        }

                    resolution = InFlightResolution(deferred)
                    resolution.addOwner(consumer)
                    deferred.invokeOnCompletion {
                        synchronized(inFlightLock) {
                            if (inFlight[requestedInFlightKey] === resolution) {
                                inFlight.remove(requestedInFlightKey)
                            }
                        }
                    }
                    inFlight[requestedInFlightKey] = resolution
                    ResolutionLease.Active(requestedInFlightKey, resolution)
                }
            preloadsToCancel.forEach { deferred -> deferred.cancel() }
            return lease
        }

        private fun releaseResolution(
            key: InFlightKey,
            resolution: InFlightResolution,
            consumer: ResolutionConsumer,
        ) {
            val deferredToCancel =
                synchronized(inFlightLock) {
                    resolution.removeOwner(consumer)
                    if (
                        resolution.playbackOwners == 0 &&
                        resolution.preloadOwners == 0 &&
                        !resolution.deferred.isCompleted &&
                        inFlight[key] === resolution
                    ) {
                        inFlight.remove(key)
                        resolution.deferred
                    } else {
                        null
                    }
                }
            deferredToCancel?.cancel()
        }

        private fun InFlightResolution.addOwner(consumer: ResolutionConsumer) {
            when (consumer) {
                ResolutionConsumer.PLAYBACK -> playbackOwners += 1
                ResolutionConsumer.PRELOAD -> preloadOwners += 1
            }
        }

        private fun InFlightResolution.hasOwners(): Boolean =
            playbackOwners > 0 || preloadOwners > 0

        private fun InFlightResolution.hasOnlyPreloadOwners(): Boolean =
            playbackOwners == 0 && preloadOwners > 0

        private fun InFlightResolution.removeOwner(consumer: ResolutionConsumer) {
            when (consumer) {
                ResolutionConsumer.PLAYBACK -> playbackOwners -= 1
                ResolutionConsumer.PRELOAD -> preloadOwners -= 1
            }
        }

        @WorkerThread
        fun resolveBlocking(request: AudioStreamRequest): ResolvedAudioStream {
            check(Looper.myLooper() != Looper.getMainLooper())
            val startedAt = SystemClock.elapsedRealtime()
            Timber.tag(TAG).d(
                "Resolving mediaId=%s purpose=%s",
                request.mediaId,
                request.purpose,
            )
            val future = scope.future { invoke(request) }
            return try {
                future.get(RESOLVE_BLOCKING_TIMEOUT_SECONDS, TimeUnit.SECONDS).also {
                    Timber.tag(TAG).d("Resolution delivered elapsedMs=%d", SystemClock.elapsedRealtime() - startedAt)
                }
            } catch (throwable: TimeoutException) {
                future.cancel(true)
                throw SocketTimeoutException("Stream resolution timed out").apply {
                    initCause(throwable)
                }
            } catch (throwable: InterruptedException) {
                future.cancel(true)
                Thread.currentThread().interrupt()
                throw InterruptedIOException("Audio stream resolution interrupted").apply {
                    initCause(throwable)
                }
            } catch (throwable: ExecutionException) {
                future.cancel(true)
                val cause = throwable.cause ?: throwable
                if (cause is TimeoutCancellationException) {
                    throw SocketTimeoutException("Stream resolution timed out").apply {
                        initCause(cause)
                    }
                }
                if (cause is CancellationException) {
                    throw InterruptedIOException("Audio stream resolution was invalidated").apply {
                        initCause(cause)
                    }
                }
                throw cause
            } catch (throwable: CancellationException) {
                future.cancel(true)
                val cause = throwable.cause
                Timber.tag(TAG).w(
                    throwable,
                    "Resolution cancelled mediaId=%s elapsedMs=%d cause=%s",
                    request.mediaId,
                    SystemClock.elapsedRealtime() - startedAt,
                    cause?.javaClass?.simpleName,
                )
                if (cause is TimeoutCancellationException) {
                    throw SocketTimeoutException("Stream resolution timed out").apply {
                        initCause(cause)
                    }
                }
                throw InterruptedIOException("Audio stream resolution was cancelled").apply {
                    initCause(throwable)
                }
            } catch (throwable: Throwable) {
                future.cancel(true)
                Timber.tag(TAG).w(
                    throwable,
                    "Resolution failed mediaId=%s elapsedMs=%d",
                    request.mediaId,
                    SystemClock.elapsedRealtime() - startedAt,
                )
                throw throwable
            }
        }

        fun invalidate(mediaId: String, purpose: StreamPurpose? = null) {
            val deferredsToCancel =
                synchronized(inFlightLock) {
                    cache.keys.removeIf { it.mediaId == mediaId && (purpose == null || it.purpose == purpose) }
                    inFlight.keys
                        .filter {
                            it.cacheKey.mediaId == mediaId &&
                                (purpose == null || it.cacheKey.purpose == purpose)
                        }
                        .mapNotNull { inFlight.remove(it)?.deferred }
                }
            deferredsToCancel.forEach { it.cancel() }
            scheduleDiskPersist()
        }

        fun invalidateUrl(url: String) {
            if (cache.entries.removeIf { it.value.url == url }) {
                scheduleDiskPersist()
            }
        }

        fun reportRejectedStream(
            url: String,
            mediaId: String? = null,
        ) {
            val rejectedUrl = url.canonicalStreamUrl()
            val rejectedEntry =
                cache.entries.firstOrNull { it.value.url.canonicalStreamUrl() == rejectedUrl }
                    ?: mediaId?.let { id ->
                        cache.entries.firstOrNull { it.key.mediaId == id }
                    }
                    ?: return
            val rejected = rejectedEntry.value
            synchronized(inFlightLock) {
                cache.entries.removeIf { entry ->
                    entry.value.url.canonicalStreamUrl() == rejectedUrl ||
                        (mediaId != null && entry.key.mediaId == mediaId)
                }
            }
            scheduleDiskPersist()
            if (rejected.source != StreamSource.YOUTUBEI) return
            if (YTPlayerUtils.isExpiredOrNearExpiredStreamUrl(url)) return
            if (rejectedEntry.key.network != playbackNetworkConfiguration(context)) return
            FastStreamLane.fromRuntimeVersion(rejected.runtimeVersion)?.let { lane ->
                clientPinner.recordFailure(lane)
                Timber.tag(TAG).w(
                    "Stream rejected native lane %s for %s; tripped circuit breaker",
                    lane.name,
                    rejectedEntry.key.mediaId,
                )
            }
            val rejectedBinding = rejected.gvsPoTokenBinding ?: return
            val rejectedGeneration = rejected.gvsPoTokenMinterGeneration ?: return
            youtubeiRepository.reportRejectedGvsPoToken(rejectedGeneration, rejectedBinding)
            synchronized(inFlightLock) {
                cache.entries.removeIf { it.value.gvsPoTokenMinterGeneration == rejectedGeneration }
            }
            scheduleDiskPersist()
        }

        fun invalidateSession() {
            sessionResetRequired.set(true)
            clear()
        }

        fun peek(request: AudioStreamRequest): ResolvedAudioStream? {
            if (request.allowModules && request.pinnedFormatId == null && moduleAudio.enabled()) {
                return moduleAudio.peek(request.mediaId, request.moduleMetadata)?.toResolvedAudioStream()
            }
            return lookupCached(request.cacheKey())
        }

        private fun lookupCached(key: CacheKey): ResolvedAudioStream? {
            cache[key]?.let { cached ->
                if (isFresh(cached)) return cached
                cache.remove(key, cached)
            }
            val pinnedFormatId = key.pinnedFormatId ?: return null
            val unpinnedKey = key.copy(pinnedFormatId = null)
            cache[unpinnedKey]?.let { cached ->
                if (!isFresh(cached)) {
                    cache.remove(unpinnedKey, cached)
                    return null
                }
                if (cached.formatId == pinnedFormatId) {
                    return cached
                }
            }
            return null
        }

        fun clear() {
            val deferredsToCancel =
                synchronized(inFlightLock) {
                    cache.clear()
                    inFlight.values.map(InFlightResolution::deferred).also { inFlight.clear() }
                }
            deferredsToCancel.forEach { it.cancel() }
            persistDebounceJob.getAndSet(null)?.cancel()
            scope.launch {
                runCatching { diskCache.clear() }
            }
        }

        private suspend fun resolveUncached(
            request: AudioStreamRequest,
            priority: StreamResolutionPriority,
        ): ResolvedAudioStream =
            withTimeout(RESOLVE_UNCACHED_TIMEOUT_MS) {
                sessionResetMutex.withLock {
                    if (sessionResetRequired.getAndSet(false)) {
                        try {
                            YTPlayerUtils.resetAnonymousFallbackSession()
                            BotGuardTokenGenerator.invalidateAll()
                            youtubeiRepository.invalidateSessions()
                            val currentAuth = YouTube.currentPlaybackAuthState()
                            if (!currentAuth.hasLoginCookie) {
                                val freshVisitor =
                                    YouTube
                                        .visitorData()
                                        .getOrNull()
                                        ?.trim()
                                        ?.takeIf(String::isNotBlank)
                                if (freshVisitor != null) {
                                    YouTube.updateAuthState { auth ->
                                        if (auth.hasLoginCookie) auth else auth.copy(visitorData = freshVisitor)
                                    }
                                    context.dataStore.edit { preferences ->
                                        preferences[VisitorDataKey] = freshVisitor
                                    }
                                }
                            }
                        } catch (failure: Throwable) {
                            sessionResetRequired.set(true)
                            throw failure
                        }
                    }
                }
                resolveWithHedgedRace(request, priority)
            }

        private suspend fun resolveWithHedgedRace(
            request: AudioStreamRequest,
            priority: StreamResolutionPriority,
        ): ResolvedAudioStream {
            val healthyLanes = clientPinner.orderedHealthyLanes()
            if (healthyLanes.isEmpty()) {
                return resolveWithAuthFallback(request, priority)
            }

            val isPinned = clientPinner.hasPinnedHealthyLane()
            val racingLanes = healthyLanes.take(2)

            return coroutineScope {
                val winner = CompletableDeferred<ResolvedAudioStream>()
                val remainingNative = AtomicInteger(racingLanes.size)
                val allNativeFailed = CompletableDeferred<Unit>()
                val jobs = mutableListOf<Job>()

                racingLanes.forEachIndexed { index, lane ->
                    val staggerMs =
                        if (index == 0 || !isPinned) {
                            0L
                        } else {
                            SECONDARY_HEDGE_DELAY_MS
                        }
                    jobs +=
                        launch {
                            if (staggerMs > 0L) {
                                delay(staggerMs)
                            }
                            if (winner.isCompleted) return@launch
                            val startedAt = SystemClock.elapsedRealtime()
                            try {
                                val resolved = fastNativeResolver.resolve(request, lane)
                                val elapsedMs = SystemClock.elapsedRealtime() - startedAt
                                clientPinner.recordSuccess(lane, elapsedMs)
                                winner.complete(resolved)
                            } catch (cancellation: CancellationException) {
                                throw cancellation
                            } catch (failure: Throwable) {
                                clientPinner.recordFailure(lane)
                                Timber.tag(TAG).d(
                                    failure,
                                    "Fast native lane %s failed for %s",
                                    lane.name,
                                    request.mediaId,
                                )
                                if (remainingNative.decrementAndGet() == 0) {
                                    allNativeFailed.complete(Unit)
                                }
                            }
                        }
                }

                val fallbackJob =
                    launch {
                        withTimeoutOrNull(FALLBACK_HEDGE_DELAY_MS) {
                            allNativeFailed.await()
                        }
                        if (winner.isCompleted) return@launch
                        try {
                            val resolved = resolveWithAuthFallback(request, priority)
                            winner.complete(resolved)
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (failure: Throwable) {
                            if (remainingNative.get() > 0) {
                                allNativeFailed.await()
                            }
                            if (!winner.isCompleted) {
                                winner.completeExceptionally(failure)
                            }
                        }
                    }

                try {
                    winner.await()
                } finally {
                    jobs.forEach { it.cancel() }
                    fallbackJob.cancel()
                }
            }
        }

        private suspend fun resolveWithAuthFallback(
            request: AudioStreamRequest,
            priority: StreamResolutionPriority,
        ): ResolvedAudioStream =
            try {
                resolveWithAuth(request, priority)
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                val rejectedLogin = failure is YTPlayerUtils.InvalidPlaybackLoginContextException ||
                    failure is YTPlayerUtils.BotDetectionPlaybackException ||
                    failure is YoutubeiException && failure.kind == YoutubeiFailureKind.HTTP &&
                    failure.httpStatus in setOf(401, 403)
                val accountWithoutDirectStream =
                    (failure is YTPlayerUtils.BadStreamPlayerResponseException &&
                        (failure.cause as? YoutubeiException)?.kind == YoutubeiFailureKind.NO_FORMAT) ||
                        (failure is YoutubeiException && failure.kind == YoutubeiFailureKind.NO_FORMAT)
                if (!request.authState.hasLoginCookie || !rejectedLogin && !accountWithoutDirectStream) throw failure
                try {
                    resolveWithAuth(request.copy(authState = PlaybackAuthState.EMPTY), priority)
                } catch (anonymousFailure: Exception) {
                    if (anonymousFailure is CancellationException) throw anonymousFailure
                    YTPlayerUtils.resetAnonymousFallbackSession()
                    if (anonymousFailure is YTPlayerUtils.LoginRequiredForPlaybackException ||
                        anonymousFailure is YTPlayerUtils.BadStreamPlayerResponseException
                    ) {
                        failure.addSuppressed(anonymousFailure)
                        throw failure
                    }
                    anonymousFailure.addSuppressed(failure)
                    throw anonymousFailure
                }
            }

        private suspend fun resolveWithAuth(
            request: AudioStreamRequest,
            priority: StreamResolutionPriority,
        ): ResolvedAudioStream {
            scope.launch {
                runCatching { youtubeiRepository.preWarm() }
            }
            val resolvedAuthState =
                YTPlayerUtils.ensureYoutubeiPoTokensForPlayback(
                    videoId = request.mediaId,
                    authState = restoreLoginContext(request),
                )
            return youtubeiRepository.resolve(
                request = request.copy(authState = resolvedAuthState),
                priority = priority,
            )
        }

        private suspend fun restoreLoginContext(request: AudioStreamRequest): PlaybackAuthState {
            val authState = request.authState
            if (!authState.hasLoginCookie || authState.hasPlaybackLoginContext) return authState
            val dataSyncId =
                loginContextMutex.withLock {
                    context.dataStore.data
                        .first()
                        .toPlaybackAuthState()
                        .takeIf { it.cookie == authState.cookie }
                        ?.dataSyncId
                        ?: fetchLoginContext(request)
                }
            Timber.tag(TAG).i("Restored the account session for %s before stream resolution", request.mediaId)
            return authState.copy(dataSyncId = dataSyncId).normalized()
        }

        private suspend fun fetchLoginContext(request: AudioStreamRequest): String {
            val authState = request.authState
            val targetUrl = "https://music.youtube.com/watch?v=${request.mediaId}"
            if (YouTube.currentPlaybackAuthState().cookie != authState.cookie) {
                throw YTPlayerUtils.InvalidPlaybackLoginContextException(
                    videoId = request.mediaId,
                    targetUrl = targetUrl,
                    cause = IllegalStateException("YouTube account session is missing"),
                )
            }
            val dataSyncId =
                YouTube.accountDataSyncId().getOrElse { failure ->
                    if (failure is CancellationException) throw failure
                    val sessionRejected =
                        failure is ClientRequestException ||
                            failure is IllegalStateException && failure !is ResponseException
                    if (!sessionRejected) throw failure
                    throw YTPlayerUtils.InvalidPlaybackLoginContextException(
                        videoId = request.mediaId,
                        targetUrl = targetUrl,
                        cause = failure,
                    )
                }
            context.dataStore.edit { preferences ->
                val persisted = preferences.toPlaybackAuthState()
                if (persisted.cookie == authState.cookie && persisted.dataSyncId == null) {
                    preferences[DataSyncIdKey] = dataSyncId
                }
            }
            return dataSyncId
        }

        private fun AudioStreamRequest.resolutionPriority(
            consumer: ResolutionConsumer,
        ): StreamResolutionPriority =
            if (consumer == ResolutionConsumer.PLAYBACK && purpose == StreamPurpose.PLAYBACK) {
                StreamResolutionPriority.FOREGROUND
            } else {
                StreamResolutionPriority.BACKGROUND
            }

        private fun AudioStreamRequest.cacheKey(): CacheKey =
            CacheKey(
                mediaId = mediaId,
                quality = quality.name,
                networkMetered = networkMetered,
                purpose = purpose,
                authFingerprint = authState.streamCacheFingerprint,
                pinnedFormatId = pinnedFormatId,
                requiresSongMetadata = requiresSongMetadata,
                network = playbackNetworkConfiguration(context),
            )

        private fun storeResolvedStream(
            key: CacheKey,
            resolved: ResolvedAudioStream,
        ) {
            putResolvedStream(key, resolved)
            if (resolved.source == StreamSource.YOUTUBEI) {
                val alternatePurpose =
                    when (key.purpose) {
                        StreamPurpose.PLAYBACK -> StreamPurpose.DOWNLOAD
                        StreamPurpose.DOWNLOAD -> StreamPurpose.PLAYBACK
                    }
                putResolvedStream(
                    key.copy(
                        purpose = alternatePurpose,
                        requiresSongMetadata = false,
                    ),
                    resolved,
                )
            }
            Timber.tag(TAG).d(
                "Resolved %s via %s (%s)",
                key.mediaId,
                resolved.source,
                resolved.runtimeVersion ?: "native",
            )
            if (cache.size > MAX_CACHE_ENTRIES) {
                cache.entries.removeIf { !isFresh(it.value) }
                val excess = cache.size - MAX_CACHE_ENTRIES
                if (excess > 0) {
                    cache.entries
                        .sortedBy { it.value.expiresAtMs }
                        .take(excess)
                        .forEach { entry -> cache.remove(entry.key, entry.value) }
                }
            }
            scheduleDiskPersist()
        }

        private fun putResolvedStream(
            key: CacheKey,
            resolved: ResolvedAudioStream,
        ) {
            cache[key] = resolved
            cache[
                key.copy(
                    authFingerprint = resolved.authFingerprint,
                ),
            ] = resolved
        }

        private suspend fun hydrateFromDisk() {
            try {
                val persisted = diskCache.loadAllValid()
                if (persisted.isEmpty()) return
                val currentNetwork = runCatching { playbackNetworkConfiguration(context) }.getOrNull() ?: return
                var restoredCount = 0
                persisted.forEach { entry ->
                    if (entry.key.networkIdentity != currentNetwork.networkIdentity) return@forEach
                    val purpose =
                        StreamPurpose.entries.firstOrNull { it.name == entry.key.purpose }
                            ?: return@forEach
                    val source =
                        StreamSource.entries.firstOrNull { it.name == entry.stream.source }
                            ?: return@forEach
                    if (source != StreamSource.YOUTUBEI) return@forEach
                    val runtimeVersion = entry.stream.runtimeVersion
                    if (runtimeVersion != null &&
                        runtimeVersion.startsWith(FastStreamLane.NATIVE_RUNTIME_PREFIX) &&
                        FastStreamLane.fromRuntimeVersion(runtimeVersion) == null
                    ) {
                        return@forEach
                    }
                    val key =
                        CacheKey(
                            mediaId = entry.key.mediaId,
                            quality = entry.key.quality,
                            networkMetered = entry.key.networkMetered,
                            purpose = purpose,
                            authFingerprint = entry.key.authFingerprint,
                            pinnedFormatId = entry.key.pinnedFormatId,
                            requiresSongMetadata = entry.key.requiresSongMetadata,
                            network = currentNetwork,
                        )
                    val stream =
                        ResolvedAudioStream(
                            url = entry.stream.url,
                            requestHeaders = entry.stream.requestHeaders,
                            formatId = entry.stream.formatId,
                            mimeType = entry.stream.mimeType,
                            codecs = entry.stream.codecs,
                            bitrate = entry.stream.bitrate,
                            sampleRate = entry.stream.sampleRate,
                            contentLength = entry.stream.contentLength,
                            expiresAtMs = entry.stream.expiresAtMs,
                            authFingerprint = entry.stream.authFingerprint,
                            source = source,
                            runtimeVersion = entry.stream.runtimeVersion,
                            title = entry.stream.title,
                            durationSeconds = entry.stream.durationSeconds,
                            thumbnailUrl = entry.stream.thumbnailUrl,
                            loudnessDb = entry.stream.loudnessDb,
                            perceptualLoudnessDb = entry.stream.perceptualLoudnessDb,
                            playbackTrackingUrl = entry.stream.playbackTrackingUrl,
                            gvsPoTokenBinding =
                                entry.stream.gvsPoTokenBinding?.let { name ->
                                    GvsPoTokenBinding.entries.firstOrNull { it.name == name }
                                },
                            gvsPoTokenMinterGeneration = entry.stream.gvsPoTokenMinterGeneration,
                            moduleSelection = null,
                        )
                    if (isFresh(stream) && cache.putIfAbsent(key, stream) == null) {
                        restoredCount += 1
                    }
                }
                if (restoredCount > 0) {
                    Timber.tag(TAG).d("Hydrated %d stream URLs from disk cache", restoredCount)
                }
            } catch (failure: Throwable) {
                Timber.tag(TAG).w(failure, "Failed to hydrate stream cache from disk")
            } finally {
                hydrated.complete(Unit)
            }
        }

        private fun scheduleDiskPersist() {
            val job =
                scope.launch {
                    delay(DISK_PERSIST_DEBOUNCE_MS)
                    runCatching {
                        diskCache.saveSnapshot(snapshotCacheForDisk())
                    }
                }
            persistDebounceJob.getAndSet(job)?.cancel()
        }

        private fun snapshotCacheForDisk(): List<PersistedStreamEntry> =
            cache.entries.mapNotNull { (key, stream) ->
                if (stream.source != StreamSource.YOUTUBEI || !isFresh(stream)) return@mapNotNull null
                PersistedStreamEntry(
                    key =
                        PersistedStreamKey(
                            mediaId = key.mediaId,
                            quality = key.quality,
                            networkMetered = key.networkMetered,
                            purpose = key.purpose.name,
                            authFingerprint = key.authFingerprint,
                            pinnedFormatId = key.pinnedFormatId,
                            requiresSongMetadata = key.requiresSongMetadata,
                            networkIdentity = key.network.networkIdentity,
                        ),
                    stream =
                        PersistedStreamValue(
                            url = stream.url,
                            requestHeaders = stream.requestHeaders,
                            formatId = stream.formatId,
                            mimeType = stream.mimeType,
                            codecs = stream.codecs,
                            bitrate = stream.bitrate,
                            sampleRate = stream.sampleRate,
                            contentLength = stream.contentLength,
                            expiresAtMs = stream.expiresAtMs,
                            authFingerprint = stream.authFingerprint,
                            source = stream.source.name,
                            runtimeVersion = stream.runtimeVersion,
                            title = stream.title,
                            durationSeconds = stream.durationSeconds,
                            thumbnailUrl = stream.thumbnailUrl,
                            loudnessDb = stream.loudnessDb,
                            perceptualLoudnessDb = stream.perceptualLoudnessDb,
                            playbackTrackingUrl = stream.playbackTrackingUrl,
                            gvsPoTokenBinding = stream.gvsPoTokenBinding?.name,
                            gvsPoTokenMinterGeneration = stream.gvsPoTokenMinterGeneration,
                        ),
                )
            }

        private fun isFresh(stream: ResolvedAudioStream): Boolean =
            stream.expiresAtMs > System.currentTimeMillis() + STREAM_EXPIRY_SAFETY_MS

        private fun String.canonicalStreamUrl(): String = toHttpUrlOrNull()?.toString() ?: this

        private companion object {
            const val TAG = "AudioStreamResolver"
            const val STREAM_EXPIRY_SAFETY_MS = 60_000L
            const val MAX_CACHE_ENTRIES = 256
            const val RESOLVE_BLOCKING_TIMEOUT_SECONDS = 50L
            const val RESOLVE_UNCACHED_TIMEOUT_MS = 45_000L
            const val DISK_HYDRATE_TIMEOUT_MS = 150L
            const val DISK_PERSIST_DEBOUNCE_MS = 250L
            const val SECONDARY_HEDGE_DELAY_MS = 150L
            const val FALLBACK_HEDGE_DELAY_MS = 450L
        }
    }
