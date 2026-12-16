/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.stream

import android.os.SystemClock
import moe.rukamori.archivetune.innertube.models.YouTubeClient
import javax.inject.Inject
import javax.inject.Singleton

enum class FastStreamLane(
    val client: YouTubeClient,
) {
    ANDROID_VR(YouTubeClient.ANDROID_VR_1_65_10),
    VISIONOS(YouTubeClient.VISIONOS),
    TVHTML5_SIMPLY(YouTubeClient.TVHTML5_SIMPLY),
    ;

    val runtimeVersionTag: String
        get() = "$NATIVE_RUNTIME_PREFIX$name"

    companion object {
        const val NATIVE_RUNTIME_PREFIX = "native:"

        fun fromRuntimeVersion(runtimeVersion: String?): FastStreamLane? {
            if (runtimeVersion == null || !runtimeVersion.startsWith(NATIVE_RUNTIME_PREFIX)) return null
            val laneName = runtimeVersion.removePrefix(NATIVE_RUNTIME_PREFIX)
            return entries.firstOrNull { it.name == laneName }
        }
    }
}

@Singleton
class AdaptiveClientPinner
    @Inject
    constructor() {
        private data class LaneState(
            var emaLatencyMs: Double = Double.NaN,
            var circuitOpenUntilMs: Long = 0L,
            var consecutiveFailures: Int = 0,
        )

        private val lock = Any()
        private val laneStates =
            FastStreamLane.entries.associateWith { LaneState() }

        @Volatile
        private var currentPinnedLane: FastStreamLane? = null

        val pinnedLane: FastStreamLane?
            get() = currentPinnedLane

        fun hasPinnedHealthyLane(nowMs: Long = SystemClock.elapsedRealtime()): Boolean =
            synchronized(lock) {
                val pinned = currentPinnedLane ?: return false
                val state = laneStates.getValue(pinned)
                state.circuitOpenUntilMs <= nowMs
            }

        fun orderedHealthyLanes(nowMs: Long = SystemClock.elapsedRealtime()): List<FastStreamLane> =
            synchronized(lock) {
                val healthy =
                    FastStreamLane.entries.filter { lane ->
                        laneStates.getValue(lane).circuitOpenUntilMs <= nowMs
                    }
                if (healthy.isEmpty()) return emptyList()

                val pinned = currentPinnedLane?.takeIf { it in healthy }
                val sortedOthers =
                    healthy
                        .filter { it != pinned }
                        .sortedBy { lane ->
                            val ema = laneStates.getValue(lane).emaLatencyMs
                            if (ema.isNaN()) Double.MAX_VALUE else ema
                        }

                if (pinned != null) {
                    listOf(pinned) + sortedOthers
                } else {
                    sortedOthers
                }
            }

        fun recordSuccess(
            lane: FastStreamLane,
            elapsedMs: Long,
        ) {
            val sampleMs = elapsedMs.coerceAtLeast(1L).toDouble()
            synchronized(lock) {
                val state = laneStates.getValue(lane)
                state.emaLatencyMs =
                    if (state.emaLatencyMs.isNaN()) {
                        sampleMs
                    } else {
                        EMA_ALPHA * sampleMs + (1.0 - EMA_ALPHA) * state.emaLatencyMs
                    }
                state.circuitOpenUntilMs = 0L
                state.consecutiveFailures = 0
                currentPinnedLane = lane
            }
        }

        fun recordFailure(
            lane: FastStreamLane,
            nowMs: Long = SystemClock.elapsedRealtime(),
        ) {
            synchronized(lock) {
                val state = laneStates.getValue(lane)
                state.consecutiveFailures += 1
                state.circuitOpenUntilMs = nowMs + CIRCUIT_BREAKER_BACKOFF_MS
                if (currentPinnedLane == lane) {
                    currentPinnedLane = null
                }
            }
        }

        fun reset() {
            synchronized(lock) {
                laneStates.values.forEach { state ->
                    state.emaLatencyMs = Double.NaN
                    state.circuitOpenUntilMs = 0L
                    state.consecutiveFailures = 0
                }
                currentPinnedLane = null
            }
        }

        companion object {
            const val CIRCUIT_BREAKER_BACKOFF_MS = 5L * 60L * 1000L
            private const val EMA_ALPHA = 0.3
        }
    }
