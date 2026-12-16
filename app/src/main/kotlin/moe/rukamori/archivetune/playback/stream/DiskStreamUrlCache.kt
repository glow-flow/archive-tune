/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.playback.stream

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class PersistedStreamKey(
    val mediaId: String,
    val quality: String,
    val networkMetered: Boolean,
    val purpose: String,
    val authFingerprint: String,
    val pinnedFormatId: Int? = null,
    val requiresSongMetadata: Boolean = false,
    val networkIdentity: String,
)

@Serializable
data class PersistedStreamValue(
    val url: String,
    val requestHeaders: Map<String, String> = emptyMap(),
    val formatId: Int,
    val mimeType: String,
    val codecs: String,
    val bitrate: Int,
    val sampleRate: Int? = null,
    val contentLength: Long,
    val expiresAtMs: Long,
    val authFingerprint: String,
    val source: String,
    val runtimeVersion: String? = null,
    val title: String? = null,
    val durationSeconds: Int? = null,
    val thumbnailUrl: String? = null,
    val loudnessDb: Double? = null,
    val perceptualLoudnessDb: Double? = null,
    val playbackTrackingUrl: String? = null,
    val gvsPoTokenBinding: String? = null,
    val gvsPoTokenMinterGeneration: Long? = null,
)

@Serializable
data class PersistedStreamEntry(
    val key: PersistedStreamKey,
    val stream: PersistedStreamValue,
)

@Singleton
class DiskStreamUrlCache
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        @Serializable
        private data class PersistedCacheSnapshot(
            val version: Int = CACHE_SCHEMA_VERSION,
            val entries: List<PersistedStreamEntry> = emptyList(),
        )

        private val ioMutex = Mutex()
        private val json =
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }

        private val cacheFile: File
            get() = File(context.noBackupFilesDir, CACHE_FILE_NAME)

        private val tempFile: File
            get() = File(context.noBackupFilesDir, "$CACHE_FILE_NAME.tmp")

        suspend fun loadAllValid(nowMs: Long = System.currentTimeMillis()): List<PersistedStreamEntry> =
            ioMutex.withLock {
                withContext(Dispatchers.IO) {
                    val file = cacheFile
                    if (!file.isFile) return@withContext emptyList()
                    try {
                        val raw = file.readText(Charsets.UTF_8)
                        if (raw.isBlank()) return@withContext emptyList()
                        val snapshot = json.decodeFromString<PersistedCacheSnapshot>(raw)
                        if (snapshot.version != CACHE_SCHEMA_VERSION) return@withContext emptyList()
                        val minValidExpiry = nowMs + DISK_EXPIRY_SAFETY_MS
                        snapshot.entries
                            .asSequence()
                            .filter { entry ->
                                entry.stream.expiresAtMs > minValidExpiry &&
                                    entry.stream.source == StreamSource.YOUTUBEI.name &&
                                    entry.stream.url.isNotBlank()
                            }
                            .sortedByDescending { it.stream.expiresAtMs }
                            .take(MAX_ENTRIES)
                            .toList()
                    } catch (failure: Throwable) {
                        Timber.tag(TAG).w(failure, "Failed to read disk stream cache; ignoring")
                        runCatching { file.delete() }
                        emptyList()
                    }
                }
            }

        suspend fun saveSnapshot(
            entries: List<PersistedStreamEntry>,
            nowMs: Long = System.currentTimeMillis(),
        ) {
            ioMutex.withLock {
                withContext(Dispatchers.IO) {
                    val minValidExpiry = nowMs + DISK_EXPIRY_SAFETY_MS
                    val validEntries =
                        entries
                            .asSequence()
                            .filter { entry ->
                                entry.stream.expiresAtMs > minValidExpiry &&
                                    entry.stream.source == StreamSource.YOUTUBEI.name &&
                                    entry.stream.url.isNotBlank()
                            }
                            .sortedByDescending { it.stream.expiresAtMs }
                            .take(MAX_ENTRIES)
                            .toList()

                    val target = cacheFile
                    val tmp = tempFile
                    try {
                        target.parentFile?.mkdirs()
                        val payload =
                            json
                                .encodeToString(
                                    PersistedCacheSnapshot(
                                        version = CACHE_SCHEMA_VERSION,
                                        entries = validEntries,
                                    ),
                                ).toByteArray(Charsets.UTF_8)
                        FileOutputStream(tmp).use { fos ->
                            fos.write(payload)
                            fos.flush()
                            fos.fd.sync()
                        }
                        try {
                            Files.move(
                                tmp.toPath(),
                                target.toPath(),
                                StandardCopyOption.REPLACE_EXISTING,
                                StandardCopyOption.ATOMIC_MOVE,
                            )
                        } catch (_: AtomicMoveNotSupportedException) {
                            Files.move(
                                tmp.toPath(),
                                target.toPath(),
                                StandardCopyOption.REPLACE_EXISTING,
                            )
                        }
                    } catch (failure: Throwable) {
                        Timber.tag(TAG).w(failure, "Failed to persist disk stream cache")
                        runCatching { tmp.delete() }
                    }
                }
            }
        }

        suspend fun clear() {
            ioMutex.withLock {
                withContext(Dispatchers.IO) {
                    runCatching { cacheFile.delete() }
                    runCatching { tempFile.delete() }
                }
            }
        }

        companion object {
            private const val TAG = "DiskStreamUrlCache"
            private const val CACHE_FILE_NAME = "stream_url_cache_v1.json"
            private const val CACHE_SCHEMA_VERSION = 1
            const val MAX_ENTRIES = 256
            const val DISK_EXPIRY_SAFETY_MS = 10L * 60L * 1000L
        }
    }
