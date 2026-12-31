package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.downloaded
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.wav0_crate_title
import com.metrolist.shared.generated.resources.wav0_forgotten_title
import com.metrolist.shared.generated.resources.wav0_mixtapes_title
import com.metrolist.shared.generated.resources.wav0_repeats_all
import com.metrolist.shared.generated.resources.wav0_repeats_month
import com.metrolist.shared.generated.resources.wav0_repeats_title
import com.metrolist.shared.generated.resources.wav0_similar_title
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CassetteShelf
import com.metrolist.shared.ui.components.GATEFOLD_TRACKS
import com.metrolist.shared.ui.components.LocalTurntableLink
import com.metrolist.shared.ui.components.RECORD_SECTION_MAX_ITEMS
import com.metrolist.shared.ui.components.RECORD_SINGLES
import com.metrolist.shared.ui.components.RecordGatefold
import com.metrolist.shared.ui.components.RecordSectionTitle
import com.metrolist.shared.ui.components.RecordSingles
import com.metrolist.shared.ui.components.RecordSpineShelf
import com.metrolist.shared.ui.components.RecordTurntable
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.withoutAiHiddenSongs
import com.metrolist.shared.ui.navigation.ContentMaxWidth
import com.metrolist.shared.viewmodels.HomeLibraryShelves
import com.metrolist.shared.viewmodels.HomeViewModel
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import com.metrolist.shared.viewmodels.RepeatedSong
import com.metrolist.shared.viewmodels.homeMixes
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val SPEED_DIAL_KEY = "speed_dial"
private const val TURNTABLE_KEY = "record_turntable"
private const val MIN_SPINES = 3

/** Share of the turntable that can scroll away before the mini player takes over. */
private const val TURNTABLE_HIDDEN_SHARE = 0.6f
private val RecordSectionSpacing = 40.dp

/** Shelves of the feed that hold the listener's own music, which Search leaves out even when Home does not show them. */
private val PersonalShelfKeys = setOf(SPEED_DIAL_KEY, "keep_listening", "quick_picks", "forgotten_favorites")

private val RecordShelfFeeds =
    listOf(
        "FEmusic_listen_again",
        "FEmusic_forgotten_favorites",
        "FEmusic_quickpicks",
        "FEmusic_library",
        "FEmusic_liked",
        "FEmusic_history",
    )

@Composable
fun homeScreenTitle(): String =
    stringResource(if (Settings.shared.homeStyle == HomeStyle.SHELVES) Res.string.app_name else Res.string.home)

/** Everything record Home shows. Each part is drawn as a different object, and the empty ones are left out. */
internal class RecordHome(
    /** What the turntable offers while the player is empty. */
    val lastPlayed: SongItem?,
    val pinned: HomeShelf?,
    val repeats: List<RepeatedSong>,
    val repeatsAreRecent: Boolean,
    val mixes: List<YTItem>,
    val similar: HomeShelf?,
    val spines: List<YTItem>,
    val spinesTitle: StringResource,
) {
    val isEmpty: Boolean
        get() =
            lastPlayed == null && pinned == null && repeats.isEmpty() && mixes.isEmpty() && similar == null && spines.isEmpty()
}

internal fun List<HomeShelf>.recordHome(
    state: HomeUiState,
    library: HomeLibraryShelves,
): RecordHome {
    val forgotten = firstOrNull { it.key == "forgotten_favorites" }?.items.orEmpty()
    // Without enough forgotten songs the spines are the listener's saved albums, or else their downloads.
    val (spines, spinesTitle) =
        listOf(
            forgotten to Res.string.wav0_forgotten_title,
            library.albums to Res.string.albums,
            library.downloads to Res.string.downloaded,
        ).firstOrNull { (items) -> items.size >= MIN_SPINES } ?: (emptyList<YTItem>() to Res.string.wav0_forgotten_title)
    return RecordHome(
        lastPlayed = firstOrNull { it.key == "keep_listening" }?.items?.firstNotNullOfOrNull { it as? SongItem },
        pinned = firstOrNull { it.key == SPEED_DIAL_KEY },
        repeats = library.repeats.takeIf { it.size >= RECORD_SINGLES }.orEmpty(),
        repeatsAreRecent = library.repeatsAreRecent,
        mixes = state.homeMixes().take(RECORD_SECTION_MAX_ITEMS),
        similar = similarShelf(),
        spines = spines.distinctBy(::canonicalHomeItemId).take(RECORD_SECTION_MAX_ITEMS),
        spinesTitle = spinesTitle,
    )
}

private fun List<HomeShelf>.similarShelf(): HomeShelf? =
    firstOrNull { it.style == HomeShelfStyle.SIMILAR_TO && it.items.size >= GATEFOLD_TRACKS }

/** What record Home leaves out, shown on the Search start page instead: everything but podcasts, genres and the listener's own music. */
fun List<HomeShelf>.discoveryShelves(alreadyShown: List<HomeSection>): List<HomeShelf> {
    val shownTitles = alreadyShown.mapTo(mutableSetOf()) { it.title.trim().lowercase() }
    val onHome = similarShelf()?.key
    return filter { shelf ->
        shelf.key !in PersonalShelfKeys && shelf.key != onHome && shelf.style != HomeShelfStyle.MOOD_AND_GENRES &&
            shelf.headerAction != HomeShelfHeaderAction.LIBRARY && !shelf.isPersonal &&
            RecordShelfFeeds.none { shelf.browseId?.startsWith(it) == true } &&
            shelf.title.trim().lowercase() !in shownTitles
    }.mapNotNull { shelf ->
        val items = shelf.items.filterNot { it.isPodcast || it is BrowseItem }.distinctBy(::canonicalHomeItemId)
        shelf.copy(items = items).takeIf { items.isNotEmpty() }
    }
}

/** The YouTube Music feed that continues on the Search start page while Home shows records. */
class SearchDiscovery(
    val state: HomeUiState,
    val shelves: List<HomeShelf>,
    val onOpenShelf: (HomeShelf) -> Unit,
    val onLoadMore: () -> Unit,
)

@Composable
fun rememberSearchDiscovery(
    viewModel: HomeViewModel,
    onOpenShelf: (HomeShelf) -> Unit,
): SearchDiscovery? {
    if (Settings.shared.homeStyle != HomeStyle.SHELVES) return null
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    return SearchDiscovery(state, viewModel.shelfCache.build(state, homeContentText(), 0.dp), onOpenShelf, viewModel::loadMoreSections)
}

/** Whether enough of the turntable is in view to stand in for the mini player. */
@Composable
internal fun rememberTurntableInView(listState: LazyListState): State<Boolean> =
    remember(listState) {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key == TURNTABLE_KEY }
                ?.let { it.offset > -it.size * TURNTABLE_HIDDEN_SHARE } == true
        }
    }

/** Tells the host when the turntable already shows the song in the player, so its mini player can step aside. */
@Composable
internal fun TurntableLinkEffect(
    isInView: State<Boolean>,
    currentSongId: State<String?>,
) {
    val link = LocalTurntableLink.current ?: return
    LaunchedEffect(link, isInView, currentSongId) {
        snapshotFlow { isInView.value && currentSongId.value != null }.collect { link.isShown = it }
    }
    DisposableEffect(link) { onDispose { link.isShown = false } }
}

internal fun LazyListScope.renderRecordHome(
    home: RecordHome,
    hasCurrentSong: Boolean,
    isTurntableInView: State<Boolean>,
    onItemClick: (YTItem) -> Unit,
    onSpeedDialItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemLongClick: ((YTItem) -> Unit)?,
    onShowSurpriseMenu: (() -> Unit)?,
    onArtistClick: ((String) -> Unit)?,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    isItemEnabled: (YTItem) -> Boolean,
) {
    if (hasCurrentSong || home.lastPlayed != null) {
        recordSection(TURNTABLE_KEY) {
            RecordTurntable(
                lastPlayed = home.lastPlayed,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                isInView = isTurntableInView,
                isItemEnabled = isItemEnabled,
                onPlay = onItemClick,
                onShowMenu = onItemLongClick,
            )
        }
    }
    home.pinned?.let { pinned ->
        recordSection("record_crate") {
            SpeedDialGrid(
                items = pinned.items,
                pinnedIds = pinned.speedDialPinnedIds.orEmpty(),
                surprisePinned = pinned.speedDialSurprisePinned ?: false,
                onItemClick = onSpeedDialItemClick,
                onShowSpeedDialMenu = onSpeedDialItemLongClick,
                onShowSurpriseMenu = onShowSurpriseMenu,
                gridState = rememberLazyGridState(),
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                isItemEnabled = isItemEnabled,
                milkCrateTitle = stringResource(Res.string.wav0_crate_title),
            )
        }
    }
    if (home.repeats.isNotEmpty()) {
        recordSection("record_singles") {
            Column {
                RecordSectionTitle(
                    title = stringResource(Res.string.wav0_repeats_title),
                    detail = stringResource(if (home.repeatsAreRecent) Res.string.wav0_repeats_month else Res.string.wav0_repeats_all),
                    modifier = Modifier.padding(bottom = 18.dp),
                )
                RecordSingles(home.repeats, currentSongId, isPlaying, isItemEnabled, onItemClick, onItemLongClick)
            }
        }
    }
    if (home.mixes.isNotEmpty()) {
        recordSection("record_cassettes") {
            CassetteShelf(stringResource(Res.string.wav0_mixtapes_title), home.mixes, isItemEnabled, onItemClick, onItemLongClick)
        }
    }
    home.similar?.let { similar ->
        recordSection("record_gatefold") {
            // Songs first: they play at once, while the rest opens another page.
            val items = similar.items.withoutAiHiddenSongs().sortedByDescending { it is SongItem }.take(GATEFOLD_TRACKS)
            if (items.isEmpty()) return@recordSection
            val artist = similar.headerTitle
            Column {
                RecordSectionTitle(
                    title = artist?.let { stringResource(Res.string.wav0_similar_title, it) } ?: similar.title,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
                RecordGatefold(
                    artwork = similar.thumbnail ?: items.first().displayThumbnailUrl,
                    artistName = artist ?: similar.title,
                    items = items,
                    isItemEnabled = isItemEnabled,
                    onArtistClick = similar.headerArtistId?.let { id -> onArtistClick?.let { open -> { open(id) } } },
                    onItemClick = onItemClick,
                    onShowMenu = onItemLongClick,
                )
            }
        }
    }
    if (home.spines.isNotEmpty()) {
        recordSection("record_spines") {
            Column {
                RecordSectionTitle(stringResource(home.spinesTitle), Modifier.padding(bottom = 14.dp))
                RecordSpineShelf(home.spines.withoutAiHiddenSongs(), isItemEnabled, onItemClick, onItemLongClick)
            }
        }
    }
}

private fun LazyListScope.recordSection(
    key: String,
    content: @Composable BoxScope.() -> Unit,
) {
    item(key = key, contentType = key) {
        Box(Modifier.fillMaxWidth().animateItem().padding(bottom = RecordSectionSpacing), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth(), content = content)
        }
    }
}
