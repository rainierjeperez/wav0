/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import com.metrolist.shared.ui.components.CollectionDownload
import com.metrolist.android.ui.menu.rememberMediaDownloadAction
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalPlaylistAdder
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.components.CollectionCoverEditor
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.CollectionExportDialog
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.viewmodels.AutoPlaylistPresentationInput
import com.metrolist.android.viewmodels.prepareAutoPlaylistSongs
import com.metrolist.android.viewmodels.withSongSorting
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.collectionPlayCounts
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.edit_playlist_cover
import com.metrolist.shared.generated.resources.episodes_for_later
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.generated.resources.liked_songs
import com.metrolist.shared.generated.resources.more
import com.metrolist.shared.generated.resources.more_actions
import com.metrolist.shared.generated.resources.my_top_100
import com.metrolist.shared.generated.resources.podcasts
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.remove_all
import com.metrolist.shared.generated.resources.remove_selected_count
import com.metrolist.shared.generated.resources.search_no_results
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.generated.resources.stored_clear_cache_title
import com.metrolist.shared.generated.resources.stored_clear_collection
import com.metrolist.shared.generated.resources.stored_remove_all_downloads_title
import com.metrolist.shared.generated.resources.stored_remove_all_message
import com.metrolist.shared.generated.resources.stored_remove_selected_message
import com.metrolist.shared.generated.resources.stored_remove_selected_title
import com.metrolist.shared.model.BuiltinPlaylist
import com.metrolist.shared.model.CollectionSort
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.TopPlaylistPeriod
import com.metrolist.shared.model.indexOfPlaylistOccurrence
import com.metrolist.shared.model.isReordering
import com.metrolist.shared.model.playlistOccurrenceIdentity
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenLibraryItem
import com.metrolist.shared.settings.HiddenLibraryItemType
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.SavedPlaylistSongSorting
import com.metrolist.shared.ui.components.Wav0PlaylistSortControl
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.PopupContent
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.components.RefreshIndicator
import com.metrolist.shared.ui.components.SongSelectionControls
import com.metrolist.shared.ui.components.TopPlaylistOrderControls
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.components.libraryCover
import com.metrolist.shared.ui.components.rememberDownloadPlaylistFilter
import com.metrolist.shared.ui.components.topPlaylistOrderControlsText
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.screens.PlaylistContent
import com.metrolist.shared.ui.screens.playlistContentText
import com.metrolist.shared.ui.screens.playlistOrderControlsText
import com.metrolist.shared.ui.selection.rememberSelectionState
import com.valentinilk.shimmer.shimmer
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Clock

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoPlaylistScreen(
    type: String,
    onBackClick: () -> Unit = {},
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onOpenDownloadQueue: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val database: MusicDatabase = koinInject()
    val audioCacheManager: AudioCacheManager = koinInject()
    val songDownloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState()
        ?: remember { mutableStateOf(false) }

    val currentType = type
    var editingCover by remember { mutableStateOf<String?>(null) }
    editingCover?.let { CollectionCoverEditor(it, onDismiss = { editingCover = null }) }
    val collectionCovers = Settings.shared.collectionCovers

    val playlistTitles =
        mapOf(
            "liked" to stringResource(Res.string.liked_songs),
            "downloaded" to stringResource(Res.string.filter_downloaded),
            "top100" to stringResource(Res.string.my_top_100),
            "podcasts" to stringResource(Res.string.podcasts),
            "SE" to stringResource(Res.string.episodes_for_later),
        )
    val songsTitle = stringResource(Res.string.songs)

    fun autoPlaylistTitle(type: String) = playlistTitles[type] ?: songsTitle

    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var showCollectionMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var collectionEntries by remember { mutableStateOf<List<CachedAudioEntity>>(emptyList()) }
    var collectionQuery by remember { mutableStateOf("") }
    var collectionDirection by remember(currentType) {
        mutableStateOf(
            Settings.shared
                .playlistCollectionSorting(
                    "special:$currentType",
                    Settings.shared.downloadedCollectionSort,
                    Settings.shared.downloadedCollectionSortDirection,
                ).direction,
        )
    }
    var collectionSort by remember(currentType) {
        mutableStateOf(
            Settings.shared
                .playlistCollectionSorting(
                    "special:$currentType",
                    Settings.shared.downloadedCollectionSort,
                    Settings.shared.downloadedCollectionSortDirection,
                ).sort
                .let { saved ->
                    if (saved != CollectionSort.MANUAL) saved else CollectionSort.NEWEST
                },
        )
    }
    val countIds =
        remember(currentType, collectionSort, collectionEntries) {
            if (currentType == "downloaded" && collectionSort == CollectionSort.MOST_PLAYED) {
                collectionEntries.map { it.songId }
            } else {
                emptyList()
            }
        }
    val playCounts by remember(database, countIds) {
        if (countIds.isEmpty()) flowOf(emptyMap()) else database.collectionPlayCounts(countIds)
    }.collectAsState(emptyMap())
    var playlistSort by remember(currentType) {
        mutableStateOf(
            Settings.shared
                .playlistSongSorting(
                    "special:$currentType",
                    when (currentType) {
                        "liked" -> Settings.shared.likedSongSort
                        "podcasts", "SE" -> PlaylistSongSort.ORIGINAL
                        else -> Settings.shared.playlistSongSort
                    },
                    if (currentType == "liked") Settings.shared.likedSongSortDirection else Settings.shared.playlistSongSortDirection,
                ).sort,
        )
    }
    var playlistSortDirection by remember(currentType) {
        mutableStateOf(
            Settings.shared
                .playlistSongSorting(
                    "special:$currentType",
                    when (currentType) {
                        "liked" -> Settings.shared.likedSongSort
                        "podcasts", "SE" -> PlaylistSongSort.ORIGINAL
                        else -> Settings.shared.playlistSongSort
                    },
                    if (currentType == "liked") Settings.shared.likedSongSortDirection else Settings.shared.playlistSongSortDirection,
                ).direction,
        )
    }
    // WAV0: Liked songs and Downloads keep the order picked with the Sort button; none means newest first.
    var wav0Sorting by remember(currentType) { mutableStateOf(Settings.shared.wav0PlaylistSorting("special:$currentType")) }
    LaunchedEffect(currentType, wav0Sorting) {
        val sort = wav0Sorting?.sort ?: PlaylistSongSort.DATE_ADDED
        val direction = wav0Sorting?.direction ?: SortDirection.DESCENDING
        when (currentType) {
            "liked" -> {
                playlistSort = sort
                playlistSortDirection = direction
            }

            "downloaded" -> {
                collectionSort = sort.wav0CollectionSort()
                collectionDirection = direction
            }
        }
    }
    var topPeriod by remember { mutableStateOf(TopPlaylistPeriod.ALL_TIME) }
    var topDirection by remember { mutableStateOf(SortDirection.DESCENDING) }
    val likedReorderMode = playlistSort.isReordering(Settings.shared.playlistEditLock, currentType == "liked")
    val reorderMode = likedReorderMode
    val addToPlaylist = LocalPlaylistAdder.current
    val selection = rememberSelectionState(currentType)
    val downloadFilter = rememberDownloadPlaylistFilter(database)
    val downloadFilterState by downloadFilter.state.collectAsState()
    LaunchedEffect(currentType) { downloadFilter.select(null) }
    LaunchedEffect(downloadFilterState) { selection.exit() }
    var pendingRemovalIds by remember(currentType) { mutableStateOf<Set<String>?>(null) }
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }
    val downloadedSongIds by remember(
        database,
    ) {
        database
            .dao()
            .cachedAudioIdsByKind(KIND_DOWNLOAD)
            .map { it.toSet() }
            .distinctUntilChanged()
    }.collectAsState(initial = emptySet())

    LaunchedEffect(currentType) {
        if (currentType == "liked") {
            SongLikeState.likedSongsFlow.collect { likes ->
                songs = BlockedContent.filterSongs(likes)
            }
        }
    }

    val isLikedCollection = currentType == "liked"
    val isPodcastCollection = currentType == "podcasts" || currentType == "SE"
    val isTopCollection = currentType == "top100"
    val metadataRevision by SongMetadataState.revision.collectAsState()

    var playbackRequestGeneration by remember(currentType) { mutableIntStateOf(0) }

    val activeSort = playlistSort.takeIf { isLikedCollection || isPodcastCollection }
    val playbackSort by rememberUpdatedState(activeSort)
    val playbackValues by rememberUpdatedState(SongMetadataState.playbackValues(activeSort))

    fun playbackReady() = playbackValues != null && (playbackSort == null || playbackSort == playlistSort)

    val likedSongRecency by SongLikeState.likedSongRecency.collectAsState()
    val isRefreshingLikes by SongLikeState.isRefreshing.collectAsState()

    fun presentationInput() =
        AutoPlaylistPresentationInput(
            type = currentType,
            songs = songs,
            metadataRevision = metadataRevision,
            collectionEntries = collectionEntries,
            query = collectionQuery,
            collectionSort = collectionSort,
            collectionDirection = collectionDirection,
            playCounts = playCounts,
            playlistSort = playlistSort,
            playlistDirection = playlistSortDirection,
            topDirection = topDirection,
            likedSongRecency = if (isLikedCollection) likedSongRecency else emptyList(),
            downloadFilter = downloadFilterState,
        ).withSongSorting(
            locked = Settings.shared.playlistEditLock,
            playbackValues = playbackValues.orEmpty(),
        )

    var preparedSongs by remember(currentType) { mutableStateOf<List<SongItem>>(emptyList()) }
    var preparedSongsInput by remember(currentType) { mutableStateOf<AutoPlaylistPresentationInput?>(null) }
    var preparedResult by remember(currentType) {
        mutableStateOf<Pair<AutoPlaylistPresentationInput, List<SongItem>>?>(null)
    }
    var preparedDownloadFilter by remember(currentType) { mutableStateOf(downloadFilterState) }
    LaunchedEffect(currentType) {
        snapshotFlow { if (playbackReady()) presentationInput() else null }.collectLatest { input ->
            if (input == null) return@collectLatest
            val prepared = prepareAutoPlaylistSongs(input)
            if (playbackReady() && presentationInput() == input) {
                preparedSongs = prepared
                preparedSongsInput = input
                preparedResult = input to prepared
                preparedDownloadFilter = input.downloadFilter
            }
        }
    }
    val displayedSongs =
        if (currentType == "downloaded" &&
            (downloadFilterState.loading || downloadFilterState.failed || preparedDownloadFilter != downloadFilterState)
        ) {
            emptyList()
        } else if (isLikedCollection && likedReorderMode && collectionQuery.isBlank()) {
            songs
        } else {
            preparedSongs
        }

    fun withPlaybackSongs(
        input: AutoPlaylistPresentationInput,
        action: (List<SongItem>) -> Unit,
    ) {
        val requestGeneration = ++playbackRequestGeneration
        val ready = playbackReady()
        if (ready && preparedSongsInput == input) {
            action(preparedSongs)
            return
        }
        val generation = playerConnection?.reserveExplicitPlaybackGeneration() ?: return
        scope.launch {
            val values = if (ready) input.playbackValues else SongMetadataState.playbackValuesSnapshot(input.playlistSort)
            val queue = prepareAutoPlaylistSongs(input.copy(playbackValues = values))
            if (playbackRequestGeneration == requestGeneration && playerConnection.explicitPlaybackGeneration == generation) {
                action(queue)
            }
        }
    }

    fun playDisplayed(shuffle: Boolean) {
        val title = autoPlaylistTitle(currentType)

        fun play(queue: List<SongItem>) {
            if (queue.isEmpty()) return
            if (shuffle) {
                playerConnection?.shuffleQueue(queue, title, finite = true)
            } else {
                playerConnection?.playQueue(queue, 0, title, finite = true)
            }
        }
        if (activeSort != null) {
            withPlaybackSongs(presentationInput(), ::play)
        } else {
            playbackRequestGeneration++
            play(displayedSongs)
        }
    }

    val selectedSongs =
        remember(displayedSongs, selection.selectedIds) {
            if (selection.selectedIds.isEmpty()) emptyList() else displayedSongs.filter { selection.isSelected(it.id) }
        }
    val displayedSongIds = remember(displayedSongs) { displayedSongs.mapTo(mutableSetOf()) { it.id } }

    LaunchedEffect(songs) {
        selection.retain(songs.map { it.id })
    }

    LaunchedEffect(currentType, topPeriod.takeIf { currentType == "top100" }) {
        isLoading = true
        selection.exit()
        collectionQuery = ""
        collectionEntries = emptyList()
        when (currentType) {
            "liked" -> {
                songs = BlockedContent.filterSongs(SongLikeState.likedSongs.value)
                isLoading = false

                if (GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()) {
                    SongLikeState.refreshLikesFromRemote(force = false)
                }
            }

            "downloaded" -> {
                database.dao().cachedAudioByKind(KIND_DOWNLOAD).collectLatest { downloadedSongs ->
                    val storedSongs =
                        withContext(Dispatchers.IO) {
                            database.dao().getSongsByIds(downloadedSongs.map { it.songId }).associateBy { it.id }
                        }
                    collectionEntries = downloadedSongs
                    songs =
                        withContext(Dispatchers.Default) {
                            BlockedContent.filterSongs(
                                downloadedSongs.map { entry ->
                                    entry.toSongItem(storedSongs[entry.songId])
                                },
                            )
                        }
                    isLoading = false
                }
                return@LaunchedEffect
            }

            "top100" -> {
                songs =
                    database
                        .dao()
                        .mostPlayedSongs(topPeriod.fromTimestamp(Clock.System.now().toEpochMilliseconds()), limit = 100)
                        .first()
                        .map { it.toSongItem() }
            }

            "podcasts" -> {
                val remoteEpisodes =
                    runCatching {
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.getNewPodcastEpisodes()
                        }
                    }.getOrDefault(emptyList())
                songs =
                    if (remoteEpisodes.isNotEmpty()) {
                        remoteEpisodes
                    } else {
                        database
                            .dao()
                            .savedPodcastEpisodesByCreateDateAsc()
                            .first()
                            .map { it.toSongItem() }
                    }
            }

            "SE" -> {
                val remoteEpisodes =
                    runCatching {
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.getSavedEpisodes(limit = null)
                        }
                    }.getOrDefault(emptyList())
                songs =
                    if (remoteEpisodes.isNotEmpty()) {
                        remoteEpisodes.map { it.toSongItem() }
                    } else {
                        database
                            .dao()
                            .savedPodcastEpisodesByCreateDateAsc()
                            .first()
                            .map { it.toSongItem() }
                    }
            }
        }
        songs = BlockedContent.filterSongs(songs)
        isLoading = false
    }

    val selectionBar: @Composable () -> Unit = {
        SongSelectionControls(
            selectedCount = selectedSongs.size,
            selectedSongs = selectedSongs,
            onPlay = {
                playbackRequestGeneration++
                playerConnection?.playQueue(selectedSongs, 0, autoPlaylistTitle(currentType), finite = true)
            },
            onShuffle = {
                playbackRequestGeneration++
                playerConnection?.shuffleQueue(selectedSongs, autoPlaylistTitle(currentType), finite = true)
            },
            allSelected = selection.allSelected(displayedSongIds),
            onDone = selection::exit,
            onSelectAll = { selection.toggleAll(displayedSongIds) },
            onPlayNext = { playerConnection?.addToQueue(selectedSongs, playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(selectedSongs) },
            onDownload = {
                requireDownloadNotifications {
                    scope.launch {
                        songDownloadManager.downloadAll(
                            selectedSongs,
                        )
                    }
                }
            },
            onAddToPlaylist = { addToPlaylist(selectedSongs) },
            onRemove =
                when {
                    isLikedCollection -> {
                        { SongLikeState.removeLikes(selectedSongs.map { it.id }) }
                    }

                    currentType == "downloaded" -> {
                        { pendingRemovalIds = selectedSongs.mapTo(mutableSetOf()) { it.id } }
                    }

                    else -> {
                        null
                    }
                },
            removeLabel =
                if (currentType == "downloaded") {
                    stringResource(Res.string.remove_selected_count, selectedSongs.size)
                } else {
                    null
                },
        )
    }

    var userRefreshing by remember { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (selection.active) {
                selectionBar()
            } else {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                        }
                    },
                    actions = {
                        // WAV0: Liked songs and Downloads cannot be edited.
                        if (currentType != "liked" && currentType != "downloaded") {
                            IconButton(
                                onClick = { editingCover = currentType },
                                modifier = Modifier,
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(MetrolistIcons.Outlined.Edit, contentDescription = stringResource(Res.string.edit_playlist_cover))
                            }
                        }
                        val action =
                            when (currentType) {
                                "liked" -> ({ showCollectionMenu = true })

                                "downloaded" -> ({ showClearConfirmation = true })

                                else -> null
                            }
                        if (currentType != "liked") {
                            IconButton(
                                onClick = { showCollectionMenu = true },
                                modifier = Modifier,
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_actions))
                            }
                        }
                        if (action != null) {
                            IconButton(
                                modifier = Modifier.navigationPopupSource(),
                                onClick = action,
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(
                                    imageVector =
                                        when (currentType) {
                                            "downloaded" -> MetrolistIcons.Outlined.Delete
                                            else -> MetrolistIcons.Default.MoreVert
                                        },
                                    contentDescription =
                                        when (currentType) {
                                            "downloaded" -> stringResource(Res.string.stored_clear_collection)
                                            else -> stringResource(Res.string.more_actions)
                                        },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
            }
        },
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = userRefreshing,
            onRefresh = {
                if (isLikedCollection && !userRefreshing) {
                    userRefreshing = true
                    scope.launch {
                        try {
                            SongLikeState.refreshLikesFromRemote(force = true)
                        } finally {
                            userRefreshing = false
                        }
                    }
                }
            },
            state = pullToRefreshState,
            indicator = {
                RefreshIndicator(
                    state = pullToRefreshState,
                    isRefreshing = userRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(bottom = paddingValues.calculateBottomPadding())) {
                // WAV0: download switch for built-in collections (not for Downloads itself).
                val headerDownload =
                    if (currentType != "downloaded") {
                        val headerTitle = autoPlaylistTitle(currentType)
                        rememberMediaDownloadAction(
                            BuiltinPlaylist.fromId("auto:$currentType")?.playlist(headerTitle)
                                ?: PlaylistItem(id = "auto:$currentType", title = headerTitle, thumbnail = null),
                            onDismiss = {},
                            loadSongs = { songs },
                        )
                    } else {
                        null
                    }
                headerDownload?.confirmationDialog?.invoke {}
                PlaylistContent(
                    download = headerDownload?.let { CollectionDownload(it.isDownloaded, it.invoke) },
                    onSwipeAddToQueue = { playerConnection?.addToQueue(it) },
                    selectionActive = selection.active,
                    onMoreOptions = { showCollectionMenu = true },
                    playlist =
                        PlaylistItem(
                            id = currentType,
                            title = autoPlaylistTitle(currentType),
                            thumbnail = collectionCovers[currentType],
                            customThumbnail = collectionCovers[currentType],
                        ),
                    emptyContent =
                        if (currentType == "downloaded" && downloadFilterState.playlist != null) {
                            {
                                if (!downloadFilterState.loading && !downloadFilterState.failed) {
                                    Text(stringResource(Res.string.search_no_results), modifier = Modifier.padding(16.dp))
                                }
                            }
                        } else {
                            null
                        },
                    songs = displayedSongs,
                    artworkSongs = songs,
                    downloadedSongIds = downloadedSongIds,
                    text = playlistContentText(useTrackCount = currentType in setOf("podcasts", "SE")),
                    onPlayAll = { playDisplayed(shuffle = false) },
                    onShuffle = { playDisplayed(shuffle = true) },
                    onTrackClick = { _, index ->
                        if (selection.active) {
                            selection.toggle(displayedSongs[index].id)
                        } else {
                            val song = displayedSongs[index]
                            val input = presentationInput().copy(query = "")
                            val title = autoPlaylistTitle(currentType)
                            withPlaybackSongs(input) { queue ->
                                val target = queue.indexOfPlaylistOccurrence(song)
                                if (target >= 0) playerConnection?.playQueue(queue, target, title, finite = true)
                            }
                        }
                    },
                    onTrackMenuClick = { song, _ -> selectedMenuSong = song },
                    onTrackLongClick = { song ->
                        if (!reorderMode) selection.selectRange(song.id, displayedSongs.map { it.id })
                    },
                    trackTrailingContent = { song, _ ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selection.active) {
                                Checkbox(checked = selection.isSelected(song.id), onCheckedChange = { selection.toggle(song.id) })
                            } else {
                                IconButton(
                                    modifier = Modifier.navigationPopupSource(),
                                    onClick = { selectedMenuSong = song },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more))
                                }
                            }
                        }
                    },
                    contentPadding =
                        PaddingValues(
                            top = paddingValues.calculateTopPadding(),
                            bottom = paddingValues.calculateBottomPadding() + miniPlayerInset,
                        ),
                    currentSongId = currentSong?.id,
                    currentQueueItemId = currentSong?.originalQueueItemId,
                    currentSongOccurrenceKey = if (isLikedCollection) null else currentSong?.playlistOccurrenceIdentity(),
                    isPlaying = isPlaying,
                    onArtistClick = onArtistClick,
                    reorderMode = reorderMode,
                    onReorder = { fromIndex, toIndex ->
                        when (currentType) {
                            "liked" -> {
                                val from = displayedSongs.getOrNull(fromIndex)
                                val to = displayedSongs.getOrNull(toIndex)
                                if (from != null && to != null) {
                                    SongLikeState.moveLike(from.id, to.id, selectedSongs.mapTo(mutableSetOf()) { it.id })
                                    songs = BlockedContent.filterSongs(SongLikeState.likedSongs.value)
                                }
                            }
                        }
                    },
                    onReorderFinished = {},
                    searchQuery = collectionQuery,
                    onSearchQueryChange = { collectionQuery = it },
                    trackContainer = { song, reordering, content ->
                        content()
                    },
                    cover = libraryCover(currentType).takeIf { collectionCovers[currentType] == null },
                    aboveOrderControls =
                        if (currentType == "downloaded") {
                            {
                                DownloadQueuePanel(
                                    manager = songDownloadManager,
                                    onSeeAll = onOpenDownloadQueue,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        } else {
                            null
                        },
                    orderControls = {
                        when {
                            // WAV0: the same quiet Sort button as playlists; no editing here.
                            currentType == "liked" || currentType == "downloaded" -> {
                                Wav0PlaylistSortControl(
                                    sorting = wav0Sorting,
                                    onSortingChange = {
                                        wav0Sorting = it
                                        Settings.shared.setWav0PlaylistSorting("special:$currentType", it)
                                    },
                                )
                            }

                            isTopCollection -> {
                                TopPlaylistOrderControls(
                                    text = topPlaylistOrderControlsText(),
                                    period = topPeriod,
                                    sortDirection = topDirection,
                                    onPeriodChange = { topPeriod = it },
                                    onSortDirectionChange = { topDirection = it },
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }

                            isLikedCollection || isPodcastCollection -> {
                                PlaylistOrderControls(
                                    text = playlistOrderControlsText(),
                                    sort = playlistSort,
                                    sortDirection = playlistSortDirection,
                                    reorderMode = isLikedCollection && likedReorderMode,
                                    canReorder = isLikedCollection,
                                    onSortChange = {
                                        playlistSort = it
                                        playlistSortDirection = it.directionOnSelection(playlistSortDirection)
                                        Settings.shared.setPlaylistSongSorting(
                                            "special:$currentType",
                                            SavedPlaylistSongSorting(it, playlistSortDirection),
                                        )
                                    },
                                    onSortDirectionChange = {
                                        playlistSortDirection = it
                                        Settings.shared.setPlaylistSongSorting(
                                            "special:$currentType",
                                            SavedPlaylistSongSorting(playlistSort, it),
                                        )
                                    },
                                    onReorderModeChange = {
                                        Settings.shared.playlistEditLock = !it
                                    },
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        }
                    },
                )

                if (isLoading || (isLikedCollection && songs.isEmpty() && isRefreshingLikes && !userRefreshing)) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = paddingValues.calculateTopPadding()),
                    ) {
                        ContainedLoadingIndicator()
                    }
                }
            }
        }
    }

    PopupContent(selectedMenuSong) { song ->
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLikedAsState(song.id),
            onDismiss = { selectedMenuSong = null },
            onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
            onGoToArtist = onArtistClick,
            onGoToAlbum = song.album?.id?.let { albumId -> onAlbumClick?.let { open -> { open(albumId) } } },
        )
    }

    if (showCollectionMenu) {
        val title = autoPlaylistTitle(currentType)

        fun launchCollectionAction(
            isPlayback: Boolean = false,
            action: (List<SongItem>) -> Unit,
        ) {
            if (isPlayback && activeSort != null) {
                withPlaybackSongs(presentationInput().copy(query = ""), action)
                return
            }
            if (isPlayback) playbackRequestGeneration++
            action(songs)
        }

        PlaylistMenu(
            insideCollection = true,
            playlist =
                BuiltinPlaylist.fromId("auto:$currentType")?.playlist(title)
                    ?: PlaylistItem(id = "auto:$currentType", title = title, thumbnail = null),
            fallbackIcon = MetrolistIcons.Filled.Favorite,
            onDismiss = { showCollectionMenu = false },
            onPlay = {
                launchCollectionAction(isPlayback = true) {
                    playerConnection?.playQueue(it, queueTitle = title, finite = true)
                }
            },
            onShuffle = {
                launchCollectionAction(isPlayback = true) {
                    playerConnection?.shuffleQueue(it, queueTitle = title, finite = true)
                }
            },
            onPlayNext = { launchCollectionAction { playerConnection?.addToQueue(it, playNext = true) } },
            onAddToQueue = { launchCollectionAction { playerConnection?.addToQueue(it) } },
            onHideFromLibrary = {
                HiddenLibraryItems.hide(HiddenLibraryItem(HiddenLibraryItemType.AUTO, currentType, title))
            },
            onExport = { showExportDialog = true },
            loadSongs = { songs },
        )
    }
    PopupVisibility(visible = showExportDialog) {
        CollectionExportDialog(
            title = autoPlaylistTitle(currentType),
            onDismiss = { showExportDialog = false },
            loadSongs = { songs },
        )
    }

    PopupVisibility(visible = showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = {
                Text(
                    stringResource(
                        if (currentType ==
                            "downloaded"
                        ) {
                            Res.string.stored_remove_all_downloads_title
                        } else {
                            Res.string.stored_clear_cache_title
                        },
                    ),
                )
            },
            text = { Text(stringResource(Res.string.stored_remove_all_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmation = false
                        scope.launch {
                            val removed =
                                if (currentType == "downloaded") {
                                    songDownloadManager.clearDownloads()
                                } else {
                                    audioCacheManager.clearCache()
                                }
                            if (!removed) Toast.makeText(context, getString(Res.string.error_unknown), Toast.LENGTH_LONG).show()
                            selection.exit()
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.remove_all)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirmation = false },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }

    PopupContent(pendingRemovalIds) { removalIds ->
        AlertDialog(
            onDismissRequest = { pendingRemovalIds = null },
            title = {
                val count = removalIds.size
                Text(pluralStringResource(Res.plurals.stored_remove_selected_title, count, count))
            },
            text = { Text(stringResource(Res.string.stored_remove_selected_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ids = removalIds
                        pendingRemovalIds = null
                        scope.launch {
                            val failed =
                                ids.filterNot { id ->
                                    if (currentType == "downloaded") {
                                        songs.firstOrNull { it.id == id }?.let { songDownloadManager.removeDownload(it) } == true
                                    } else {
                                        audioCacheManager.removeCache(id, playerConnection?.playbackInstanceId() ?: 0L)
                                    }
                                }
                            if (failed.isNotEmpty()) Toast.makeText(context, getString(Res.string.error_unknown), Toast.LENGTH_LONG).show()
                            if (failed.isEmpty()) selection.exit() else selection.replaceWith(failed.toSet())
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.remove), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemovalIds = null },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
}

private fun Context.displayName(uri: Uri): String? =
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

private fun Context.contentLength(uri: Uri): Long? =
    contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0).takeIf { it >= 0L } else null
    }

/** WAV0: Downloads sort by download date, so "Added" means newest download. */
private fun PlaylistSongSort.wav0CollectionSort(): CollectionSort =
    when (this) {
        PlaylistSongSort.TITLE -> CollectionSort.TITLE
        PlaylistSongSort.ARTIST -> CollectionSort.ARTIST
        PlaylistSongSort.MOST_PLAYED -> CollectionSort.MOST_PLAYED
        PlaylistSongSort.DURATION -> CollectionSort.DURATION
        else -> CollectionSort.NEWEST
    }
