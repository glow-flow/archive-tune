/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package moe.rukamori.archivetune.utils

internal data class PlaylistSyncOrderPlan<T>(
    val shouldSkip: Boolean,
    val orderedSongs: List<T>,
)

internal fun <T> planPlaylistSyncOrder(
    remoteSongs: List<T>,
    localIds: List<String>,
    authoritative: Boolean,
    idSelector: (T) -> String,
): PlaylistSyncOrderPlan<T> {
    val remoteIds = remoteSongs.map(idSelector)
    val sameSongSet =
        !authoritative &&
            remoteIds.size == localIds.size &&
            remoteIds.groupingBy { it }.eachCount() == localIds.groupingBy { it }.eachCount()

    if (remoteIds == localIds || sameSongSet) {
        return PlaylistSyncOrderPlan(
            shouldSkip = true,
            orderedSongs = remoteSongs,
        )
    }

    val orderedSongs =
        if (!authoritative && localIds.isNotEmpty()) {
            val remoteQueueById =
                remoteSongs.groupBy(idSelector).mapValues { ArrayDeque(it.value) }
            val result = ArrayList<T>(remoteSongs.size)
            for (localId in localIds) {
                remoteQueueById[localId]?.removeFirstOrNull()?.let { result.add(it) }
            }
            for (song in remoteSongs) {
                val queue = remoteQueueById[idSelector(song)]
                val remaining = queue?.removeFirstOrNull()
                if (remaining != null) {
                    result.add(remaining)
                }
            }
            result
        } else {
            remoteSongs
        }

    return PlaylistSyncOrderPlan(
        shouldSkip = false,
        orderedSongs = orderedSongs,
    )
}
