/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.stream

import moe.rukamori.archivetune.constants.AudioQuality
import moe.rukamori.archivetune.innertube.YouTube
import moe.rukamori.archivetune.innertube.models.response.PlayerResponse
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FastNativeStreamResolver
    @Inject
    constructor() {
        private data class AudioCandidate(
            val format: PlayerResponse.StreamingData.Format,
            val url: String,
            val httpUrl: HttpUrl,
        )

        suspend fun resolve(
            request: AudioStreamRequest,
            lane: FastStreamLane,
        ): ResolvedAudioStream {
            val response =
                YouTube
                    .player(
                        videoId = request.mediaId,
                        playlistId = request.playlistId,
                        client = lane.client,
                        signatureTimestamp = null,
                        poToken = null,
                        setLogin = false,
                        authState = request.authState,
                    ).getOrThrow()

            val status = response.playabilityStatus.status
            if (!status.equals(PLAYABILITY_OK, ignoreCase = true)) {
                throw IllegalStateException(
                    "Fast native lane ${lane.name} playability=$status reason=${response.playabilityStatus.reason}",
                )
            }

            val adaptiveFormats = response.streamingData?.adaptiveFormats.orEmpty()
            val candidates =
                adaptiveFormats.mapNotNull { format ->
                    if (!format.isAudio || format.bitrate <= 0) return@mapNotNull null
                    val rawUrl = format.url?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                    if (rawUrl.contains("sabr=1")) return@mapNotNull null
                    val httpUrl = rawUrl.toHttpUrlOrNull() ?: return@mapNotNull null
                    if (httpUrl.queryParameter("sabr") == "1") return@mapNotNull null
                    val nParam = httpUrl.queryParameter("n")
                    if (nParam != null && nParam.startsWith(UNDECIPHERED_N_PREFIX)) return@mapNotNull null
                    AudioCandidate(format = format, url = rawUrl, httpUrl = httpUrl)
                }

            if (candidates.isEmpty()) {
                throw IllegalStateException("Fast native lane ${lane.name} returned no direct audio formats")
            }

            val selected =
                selectCandidate(
                    candidates = candidates,
                    quality = request.quality,
                    pinnedFormatId = request.pinnedFormatId,
                    networkMetered = request.networkMetered,
                ) ?: throw IllegalStateException(
                    "Fast native lane ${lane.name} could not match pinnedFormatId=${request.pinnedFormatId}",
                )

            val format = selected.format
            val parsedMimeType = format.mimeType.substringBefore(';').trim()
            val parsedCodecs = extractCodecs(format.mimeType)
            val contentLength =
                format.contentLength
                    ?: selected.httpUrl.queryParameter("clen")?.toLongOrNull()
                    ?: 0L
            val expiresAtMs = resolveExpiresAtMs(selected.httpUrl, response.streamingData?.expiresInSeconds)
            val requestHeaders =
                buildMap {
                    put("User-Agent", lane.client.userAgent)
                    val origin = lane.client.requestOrigin()
                    if (origin.isNotBlank()) put("Origin", origin)
                    val referer = lane.client.requestReferer()
                    if (referer.isNotBlank()) put("Referer", referer)
                }

            Timber.tag(TAG).d(
                "Fast native resolved mediaId=%s lane=%s itag=%d bitrate=%d mime=%s",
                request.mediaId,
                lane.name,
                format.itag,
                format.bitrate,
                parsedMimeType,
            )

            return ResolvedAudioStream(
                url = selected.url,
                requestHeaders = requestHeaders,
                formatId = format.itag,
                mimeType = parsedMimeType,
                codecs = parsedCodecs,
                bitrate = format.bitrate,
                sampleRate = format.audioSampleRate,
                contentLength = contentLength,
                expiresAtMs = expiresAtMs,
                authFingerprint = request.authState.streamCacheFingerprint,
                source = StreamSource.YOUTUBEI,
                runtimeVersion = lane.runtimeVersionTag,
                title = response.videoDetails?.title,
                durationSeconds = response.videoDetails?.lengthSeconds?.toIntOrNull(),
                thumbnailUrl = response.videoDetails?.thumbnail?.thumbnails?.lastOrNull()?.normalizedUrl,
                loudnessDb = response.playerConfig?.audioConfig?.loudnessDb ?: format.loudnessDb,
                perceptualLoudnessDb = response.playerConfig?.audioConfig?.perceptualLoudnessDb,
                playbackTrackingUrl = response.playbackTracking?.videostatsPlaybackUrl?.baseUrl,
                gvsPoTokenBinding = null,
                gvsPoTokenMinterGeneration = null,
                moduleSelection = null,
            )
        }

        private fun selectCandidate(
            candidates: List<AudioCandidate>,
            quality: AudioQuality,
            pinnedFormatId: Int?,
            networkMetered: Boolean,
        ): AudioCandidate? {
            if (pinnedFormatId != null) {
                return candidates.firstOrNull { it.format.itag == pinnedFormatId }
            }

            val effectiveQuality =
                when (quality) {
                    AudioQuality.AUTO -> if (networkMetered) AudioQuality.LOW else AudioQuality.HIGH
                    else -> quality
                }

            return when (effectiveQuality) {
                AudioQuality.LOW -> {
                    val lowPool = candidates.filter { it.format.bitrate <= LOW_QUALITY_MAX_BITRATE }
                    if (lowPool.isNotEmpty()) {
                        lowPool.maxWithOrNull(
                            compareBy<AudioCandidate>(
                                { it.format.itag == ITAG_OPUS_LOW },
                                { it.format.isOpus() },
                                { it.format.bitrate },
                            ),
                        )
                    } else {
                        candidates.minWithOrNull(
                            compareBy<AudioCandidate>(
                                { it.format.bitrate },
                                { !it.format.isOpus() },
                            ),
                        )
                    }
                }

                AudioQuality.HIGH -> {
                    candidates.maxWithOrNull(
                        compareBy<AudioCandidate>(
                            { it.format.isOpus() },
                            { it.format.bitrate },
                        ),
                    )
                }

                AudioQuality.HIGHEST,
                AudioQuality.AUTO,
                -> {
                    candidates.maxWithOrNull(
                        compareBy<AudioCandidate>(
                            { it.format.bitrate },
                            { it.format.isOpus() },
                        ),
                    )
                }
            }
        }

        private fun PlayerResponse.StreamingData.Format.isOpus(): Boolean =
            itag in OPUS_ITAGS ||
                mimeType.contains("opus", ignoreCase = true) ||
                mimeType.contains("audio/webm", ignoreCase = true)

        private fun extractCodecs(mimeType: String): String {
            val marker = "codecs=\""
            val start = mimeType.indexOf(marker, ignoreCase = true)
            if (start < 0) return ""
            val valueStart = start + marker.length
            val end = mimeType.indexOf('"', startIndex = valueStart)
            return if (end > valueStart) mimeType.substring(valueStart, end) else ""
        }

        private fun resolveExpiresAtMs(
            httpUrl: HttpUrl,
            expiresInSeconds: Int?,
        ): Long {
            val expireParamSec = httpUrl.queryParameter("expire")?.toLongOrNull()
            if (expireParamSec != null && expireParamSec > 0L) {
                return expireParamSec * 1000L
            }
            val ttlSeconds = expiresInSeconds?.toLong()?.takeIf { it > 0L } ?: DEFAULT_EXPIRY_SECONDS
            return System.currentTimeMillis() + ttlSeconds * 1000L
        }

        private companion object {
            const val TAG = "FastNativeStream"
            const val PLAYABILITY_OK = "OK"
            const val UNDECIPHERED_N_PREFIX = "enhanced_except_"
            const val LOW_QUALITY_MAX_BITRATE = 70_000
            const val ITAG_OPUS_LOW = 249
            val OPUS_ITAGS = setOf(249, 250, 251)
            const val DEFAULT_EXPIRY_SECONDS = 21_600L
        }
    }
