/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

@file:OptIn(ExperimentalMaterial3Api::class)

package moe.rukamori.archivetune.ui.screens.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.google.common.collect.ImmutableList
import moe.rukamori.archivetune.LocalPlayerAwareWindowInsets
import moe.rukamori.archivetune.LocalPlayerConnection
import moe.rukamori.archivetune.R
import moe.rukamori.archivetune.constants.ListThumbnailSize
import moe.rukamori.archivetune.constants.ThumbnailCornerRadius
import moe.rukamori.archivetune.spotify.SpotifyImportUiState
import moe.rukamori.archivetune.spotify.SpotifyLikedSongUiModel
import moe.rukamori.archivetune.spotify.SpotifyLikedSongsEvent
import moe.rukamori.archivetune.spotify.SpotifyLikedSongsScreenState
import moe.rukamori.archivetune.spotify.SpotifyLikedSongsViewModel
import moe.rukamori.archivetune.ui.component.EmptyPlaceholder
import moe.rukamori.archivetune.ui.component.ExpressivePullToRefreshBox
import moe.rukamori.archivetune.ui.component.IconButton
import moe.rukamori.archivetune.ui.component.ImmersiveMediaHeader
import moe.rukamori.archivetune.ui.component.ItemThumbnail
import moe.rukamori.archivetune.ui.component.ListItem
import moe.rukamori.archivetune.ui.component.MediaDetailIconAction
import moe.rukamori.archivetune.ui.component.immersiveTopAppBarColors
import moe.rukamori.archivetune.ui.component.rememberImmersiveDetailColors
import moe.rukamori.archivetune.ui.utils.backToMain
import moe.rukamori.archivetune.utils.joinByBullet
import moe.rukamori.archivetune.utils.makeTimeString

@Composable
fun SpotifyLikedSongsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    viewModel: SpotifyLikedSongsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val playerConnection = LocalPlayerConnection.current
    val likedSongsTitle = stringResource(R.string.liked_songs)
    var showImportChoiceDialog by rememberSaveable { mutableStateOf(false) }
    var downloadOffline by remember { mutableStateOf(true) }

    LaunchedEffect(viewModel, playerConnection) {
        viewModel.events.collect { event ->
            when (event) {
                is SpotifyLikedSongsEvent.PlaybackRequested -> {
                    playerConnection?.playQueue(
                        event.queue,
                    )
                }
            }
        }
    }

    SpotifyLikedSongsContent(
        state = state,
        title = likedSongsTitle,
        scrollBehavior = scrollBehavior,
        isImporting = importState is SpotifyImportUiState.Running,
        onNavigateUp = { navController.navigateUp() },
        onNavigateHome = { navController.backToMain() },
        onRefresh = viewModel::reload,
        onPlayAll = viewModel::playAll,
        onPlaySong = viewModel::playSong,
        onImport = { showImportChoiceDialog = true },
    )

    if (showImportChoiceDialog) {
        AlertDialog(
            onDismissRequest = { showImportChoiceDialog = false },
            title = { Text(stringResource(R.string.import_destination_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    showImportChoiceDialog = false
                                    viewModel.importLikedSongs(
                                        asPlaylist = false,
                                        downloadOffline = downloadOffline,
                                    )
                                }.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.favorite),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add to Liked Songs",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.import_liked_songs_supporting),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    showImportChoiceDialog = false
                                    viewModel.importLikedSongs(
                                        asPlaylist = true,
                                        downloadOffline = downloadOffline,
                                    )
                                }.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.playlist_add),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Create 'Spotify Liked Songs' Playlist",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.playlists),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { downloadOffline = !downloadOffline }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = downloadOffline,
                            onCheckedChange = { downloadOffline = it },
                        )
                        Text(
                            text = "Sekalian download offline (~1,2 MB/lagu)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showImportChoiceDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    when (val currentImportState = importState) {
        SpotifyImportUiState.Idle -> Unit

        is SpotifyImportUiState.Running -> {
            val progress = currentImportState.progress
            AlertDialog(
                onDismissRequest = {},
                title = { Text(stringResource(R.string.import_playlist)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LinearProgressIndicator(
                            progress = {
                                if (progress.total > 0) {
                                    (progress.resolved.toFloat() / progress.total.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "${progress.resolved} / ${progress.total} (${progress.matched} matched)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = viewModel::cancelImport) {
                        Text(stringResource(android.R.string.cancel))
                    }
                },
            )
        }

        is SpotifyImportUiState.Completed -> {
            val result = currentImportState.result
            AlertDialog(
                onDismissRequest = viewModel::dismissImportState,
                title = { Text(stringResource(R.string.import_result_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Imported ${result.matched} / ${result.total} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (result.queuedDownloads > 0) {
                            Text(
                                text = "${result.queuedDownloads} lagu masuk antrean download offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (result.failed > 0) {
                            Text(
                                text = pluralStringResource(R.plurals.import_result_some_failed, result.failed, result.failed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (result.playlistId != null) {
                        TextButton(
                            onClick = {
                                val targetPlaylistId = result.playlistId
                                viewModel.dismissImportState()
                                navController.navigate("local_playlist/$targetPlaylistId")
                            },
                        ) {
                            Text(stringResource(R.string.playlists))
                        }
                    } else {
                        TextButton(onClick = viewModel::dismissImportState) {
                            Text(stringResource(android.R.string.ok))
                        }
                    }
                },
                dismissButton =
                    if (result.playlistId != null) {
                        {
                            TextButton(onClick = viewModel::dismissImportState) {
                                Text(stringResource(android.R.string.ok))
                            }
                        }
                    } else {
                        null
                    },
            )
        }

        is SpotifyImportUiState.Failed -> {
            AlertDialog(
                onDismissRequest = viewModel::dismissImportState,
                title = { Text(stringResource(R.string.import_failed)) },
                text = {
                    Text(
                        text = currentImportState.message ?: stringResource(R.string.error_unknown),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissImportState) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
            )
        }
    }
}

@Composable
private fun SpotifyLikedSongsContent(
    state: SpotifyLikedSongsScreenState,
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    isImporting: Boolean,
    onNavigateUp: () -> Unit,
    onNavigateHome: () -> Unit,
    onRefresh: () -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onPlaySong: (Int) -> Unit,
    onImport: () -> Unit,
) {
    val songs: ImmutableList<SpotifyLikedSongUiModel> =
        (state as? SpotifyLikedSongsScreenState.Success)?.songs ?: ImmutableList.of()
    val lazyListState = rememberLazyListState()
    val showTopBarTitle by remember { derivedStateOf { lazyListState.firstVisibleItemIndex > 0 } }
    val isLoading = state is SpotifyLikedSongsScreenState.Loading
    val immersiveColors = rememberImmersiveDetailColors(null)
    val canPlay = songs.isNotEmpty()
    val onShuffle: (() -> Unit)? =
        remember(canPlay, onPlayAll) {
            if (canPlay) {
                { onPlayAll(true) }
            } else {
                null
            }
        }
    val onPlay: (() -> Unit)? =
        remember(canPlay, onPlayAll) {
            if (canPlay) {
                { onPlayAll(false) }
            } else {
                null
            }
        }
    val metadata =
        if (state is SpotifyLikedSongsScreenState.Success) {
            pluralStringResource(R.plurals.n_song, songs.size, songs.size)
        } else {
            null
        }

    ExpressivePullToRefreshBox(
        isRefreshing = isLoading,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize().background(immersiveColors.backdrop),
    ) {
        LazyColumn(
            state = lazyListState,
            contentPadding =
                PaddingValues(
                    bottom =
                        LocalPlayerAwareWindowInsets.current
                            .union(WindowInsets.systemBars)
                            .asPaddingValues()
                            .calculateBottomPadding(),
                ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header", contentType = "spotify_liked_songs_header") {
                ImmersiveMediaHeader(
                    title = title,
                    thumbnailUrl = null,
                    fallbackIcon = R.drawable.favorite,
                    colors = immersiveColors,
                    metadata = metadata,
                    isAdded = false,
                    addContentDescription = R.string.add_to_library,
                    removeContentDescription = R.string.remove_from_library,
                    onShuffle = onShuffle,
                    onPlay = onPlay,
                    onToggleAdd = null,
                    additionalPrimaryActions = { contentColor ->
                        if (canPlay) {
                            MediaDetailIconAction(
                                icon = R.drawable.playlist_add,
                                contentDescription = R.string.import_playlist,
                                contentColor = contentColor,
                                enabled = !isImporting,
                                onClick = onImport,
                            )
                        }
                        MediaDetailIconAction(
                            icon = R.drawable.sync,
                            contentDescription = R.string.spotify_reload_playlist,
                            contentColor = contentColor,
                            onClick = onRefresh,
                        )
                    },
                )
            }

            when (state) {
                SpotifyLikedSongsScreenState.Loading -> {
                    item(key = "loading", contentType = "loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth().height(160.dp),
                        ) {
                            CircularWavyProgressIndicator()
                        }
                    }
                }

                SpotifyLikedSongsScreenState.Empty -> {
                    item(key = "empty", contentType = "empty") {
                        EmptyPlaceholder(
                            icon = R.drawable.music_note,
                            text = stringResource(R.string.spotify_no_tracks),
                        )
                    }
                }

                SpotifyLikedSongsScreenState.Error -> {
                    item(key = "error", contentType = "error") {
                        EmptyPlaceholder(
                            icon = R.drawable.spotify,
                            text = stringResource(R.string.error_unknown),
                        )
                    }
                }

                is SpotifyLikedSongsScreenState.Success -> {
                    itemsIndexed(
                        items = songs,
                        key = { index, song -> "${song.id}_$index" },
                        contentType = { _, _ -> "spotify_liked_song" },
                    ) { index, song ->
                        val onSongClick = remember(index, onPlaySong) { { onPlaySong(index) } }
                        SpotifyLikedSongListItem(
                            song = song,
                            onClick = onSongClick,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        TopAppBar(
            colors =
                immersiveTopAppBarColors(immersiveColors, overArtwork = !showTopBarTitle),
            title = {
                if (showTopBarTitle) {
                    Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            navigationIcon = {
                IconButton(onClick = onNavigateUp, onLongClick = onNavigateHome) {
                    Icon(
                        painter = painterResource(R.drawable.arrow_back),
                        contentDescription = null,
                    )
                }
            },
            scrollBehavior = scrollBehavior,
        )
    }
}

@Composable
private fun SpotifyLikedSongListItem(
    song: SpotifyLikedSongUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val duration =
        remember(song.durationMs) {
            song.durationMs.takeIf { it > 0 }?.toLong()?.let(::makeTimeString)
        }
    val subtitle = remember(song.artistNames, duration) { joinByBullet(song.artistNames.joinToString(), duration) }
    val isExplicit = song.isExplicit
    val badges: @Composable RowScope.() -> Unit =
        remember(isExplicit) {
            {
                if (isExplicit) {
                    Icon(
                        painter = painterResource(R.drawable.explicit),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

    ListItem(
        title = song.title,
        subtitle = subtitle,
        badges = badges,
        thumbnailContent = {
            ItemThumbnail(
                thumbnailUrl = song.thumbnailUrl,
                isActive = false,
                isPlaying = false,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(ThumbnailCornerRadius),
                placeholderIconRes = R.drawable.music_note,
                modifier = Modifier.size(ListThumbnailSize),
            )
        },
        modifier = modifier.clickable(onClick = onClick),
    )
}
