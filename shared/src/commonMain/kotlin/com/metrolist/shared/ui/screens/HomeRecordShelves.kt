package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.wav0_library_pinned
import com.metrolist.shared.generated.resources.wav0_shelf_for_you
import com.metrolist.shared.generated.resources.wav0_shelf_forgotten
import com.metrolist.shared.generated.resources.wav0_shelf_recent
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.RECORD_SHELF_MAX_ITEMS
import com.metrolist.shared.ui.components.RecordShelf
import com.metrolist.shared.ui.components.RecordShelfSpacing
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.SpeedDialGridItem
import com.metrolist.shared.ui.components.recordShelfCoverSize
import com.metrolist.shared.ui.components.withoutAiHiddenSongs
import com.metrolist.shared.ui.navigation.ContentMaxWidth
import com.metrolist.shared.viewmodels.HomeViewModel
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val SPEED_DIAL_KEY = "speed_dial"

private val RecordShelfTitles: Map<String, StringResource> =
    linkedMapOf(
        SPEED_DIAL_KEY to Res.string.wav0_library_pinned,
        "keep_listening" to Res.string.wav0_shelf_recent,
        "forgotten_favorites" to Res.string.wav0_shelf_forgotten,
        "quick_picks" to Res.string.wav0_shelf_for_you,
    )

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

/** The shelves Home keeps when it is shown as record shelves, in shelf order. */
internal fun List<HomeShelf>.recordShelves(): List<HomeShelf> = RecordShelfTitles.keys.mapNotNull { key -> firstOrNull { it.key == key } }

/** What record-shelf Home leaves out, shown on the Search start page instead: everything but podcasts, genres and the listener's own music. */
fun List<HomeShelf>.discoveryShelves(alreadyShown: List<HomeSection>): List<HomeShelf> {
    val shownTitles = alreadyShown.mapTo(mutableSetOf()) { it.title.trim().lowercase() }
    return filter { shelf ->
        shelf.key !in RecordShelfTitles && shelf.style != HomeShelfStyle.MOOD_AND_GENRES &&
            shelf.headerAction != HomeShelfHeaderAction.LIBRARY && !shelf.isPersonal &&
            RecordShelfFeeds.none { shelf.browseId?.startsWith(it) == true } &&
            shelf.title.trim().lowercase() !in shownTitles
    }.mapNotNull { shelf ->
        val items = shelf.items.filterNot { it.isPodcast || it is BrowseItem }.distinctBy(::canonicalHomeItemId)
        shelf.copy(items = items).takeIf { items.isNotEmpty() }
    }
}

/** The YouTube Music feed that continues on the Search start page while Home shows record shelves. */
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

internal fun LazyListScope.renderRecordShelves(
    shelves: List<HomeShelf>,
    contentWidth: Dp,
    onItemClick: (YTItem) -> Unit,
    onSpeedDialItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemLongClick: ((YTItem) -> Unit)?,
    onShowSurpriseMenu: (() -> Unit)?,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    isItemEnabled: (YTItem) -> Boolean,
) {
    val coverSize = recordShelfCoverSize(contentWidth)
    shelves.forEachIndexed { index, shelf ->
        item(key = "record_shelf_${shelf.key}", contentType = "record_shelf") {
            val title = stringResource(RecordShelfTitles.getValue(shelf.key))
            Box(
                Modifier.fillMaxWidth().animateItem().padding(top = if (index == 0) 8.dp else 0.dp, bottom = RecordShelfSpacing),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth()) {
                    if (shelf.key == SPEED_DIAL_KEY) {
                        SpeedDialGrid(
                            items = shelf.items,
                            pinnedIds = shelf.speedDialPinnedIds.orEmpty(),
                            surprisePinned = shelf.speedDialSurprisePinned ?: false,
                            onItemClick = onSpeedDialItemClick,
                            onShowSpeedDialMenu = onSpeedDialItemLongClick,
                            onShowSurpriseMenu = onShowSurpriseMenu,
                            gridState = rememberLazyGridState(),
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            isItemEnabled = isItemEnabled,
                            recordShelfTitle = title,
                            recordCoverSize = coverSize,
                        )
                    } else {
                        SongRecordShelf(
                            title,
                            shelf.items,
                            coverSize,
                            index,
                            onItemClick,
                            onItemLongClick,
                            currentSongId,
                            isPlaying,
                            isItemEnabled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongRecordShelf(
    title: String,
    items: List<YTItem>,
    coverSize: Dp,
    initialIndex: Int,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    isItemEnabled: (YTItem) -> Boolean,
) {
    RecordShelf(
        title = title,
        items = items.withoutAiHiddenSongs().take(RECORD_SHELF_MAX_ITEMS),
        coverSize = coverSize,
        initialIndex = initialIndex,
        currentSongId = currentSongId,
        isPlaying = isPlaying,
        isItemEnabled = isItemEnabled,
        onShowMenu = onItemLongClick,
    ) { item, isOpen, onOpen, coverModifier ->
        val enabled = isItemEnabled(item)
        SpeedDialGridItem(
            item = item,
            isPinned = false,
            modifier = coverModifier,
            onClick = { if (isOpen) onItemClick(item) else onOpen() },
            onShowMenu = onItemLongClick?.takeIf { enabled }?.let { menu -> { menu(item) } },
            enabled = enabled,
            coverOnly = true,
        )
    }
}
