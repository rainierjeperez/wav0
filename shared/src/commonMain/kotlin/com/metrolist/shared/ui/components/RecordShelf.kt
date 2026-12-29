package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId

/** Records a shelf holds at most; the rest is only a scroll away in the Library or Search. */
internal const val RECORD_SHELF_MAX_ITEMS = 30
internal val RecordShelfBoardHeight = 36.dp
internal val RecordShelfSpacing = 4.dp
private const val SHELF_FOLLOW_NANOS = 700_000_000L
internal val ShelfRecordShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)

/** Low enough for four shelves to fit above the mini player on a phone. */
internal fun recordShelfCoverSize(width: Dp): Dp = (width * 0.265f).coerceIn(92.dp, 150.dp)

/** A Home shelf of records seen by their spines, with one of them facing out. Tapping a spine turns that record around. */
@Composable
internal fun RecordShelf(
    title: String,
    items: List<YTItem>,
    coverSize: Dp,
    initialIndex: Int,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    isItemEnabled: (YTItem) -> Boolean,
    onShowMenu: ((YTItem) -> Unit)?,
    modifier: Modifier = Modifier,
    rollTargetKey: String? = null,
    dice: (@Composable (Modifier) -> Unit)? = null,
    cover: @Composable (item: YTItem, isOpen: Boolean, onOpen: () -> Unit, modifier: Modifier) -> Unit,
) {
    if (items.isEmpty()) return
    var chosenKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openIndex =
        items.indexOfFirst { canonicalHomeItemId(it) == chosenKey }.takeIf { it >= 0 } ?: initialIndex.coerceAtMost(items.lastIndex)
    val listState = rememberLazyListState()

    LaunchedEffect(rollTargetKey) { if (rollTargetKey != null) chosenKey = rollTargetKey }
    LaunchedEffect(chosenKey) {
        if (chosenKey == null) return@LaunchedEffect
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == openIndex }) listState.animateScrollToItem(openIndex)
        // The record widens while the last one closes, so it is kept in view until both settle.
        val start = withFrameNanos { it }
        while (withFrameNanos { it } - start < SHELF_FOLLOW_NANOS) {
            val layout = listState.layoutInfo
            val record = layout.visibleItemsInfo.firstOrNull { it.index == openIndex } ?: continue
            val hiddenAfter = record.offset + record.size - (layout.viewportEndOffset - layout.afterContentPadding)
            val delta = if (record.offset < 0) record.offset else hiddenAfter.coerceAtLeast(0)
            if (delta != 0) listState.scrollBy(delta.toFloat())
        }
    }

    Column(modifier.fillMaxWidth()) {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(coverSize).focusGroup(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            itemsIndexed(items, key = { _, item -> canonicalHomeItemId(item) }) { index, item ->
                val isOpen = index == openIndex
                val open = { chosenKey = canonicalHomeItemId(item) }
                val turned by animateFloatAsState(if (isOpen) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec())
                Box(
                    Modifier
                        .size(
                            width = lerp(recordSpineWidth(item), coverSize, turned),
                            height = lerp(coverSize * (0.92f - item.id.length % 3 * 0.04f), coverSize, turned),
                        ).clip(ShelfRecordShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (turned < 1f) {
                        RecordSpine(
                            item = item,
                            isFront = isOpen,
                            enabled = isItemEnabled(item),
                            onClick = open,
                            onShowMenu = onShowMenu?.let { menu -> { menu(item) } },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (turned > 0f) {
                        cover(item, isOpen, open, Modifier.requiredSize(coverSize).graphicsLayer { alpha = turned })
                        val playback by rememberItemPlayback(item.id, currentSongId, isPlaying)
                        if (isOpen && playback.isCurrent) {
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .background(MaterialTheme.colorScheme.surface, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { NowPlayingBars(playback.isPlaying, MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                }
            }
        }
        val record = displayedCrateItem(items[openIndex])
        RecordShelfBoard(
            title = title,
            detail = listOfNotNull(record.title, record.crateSubtitle()?.takeIf(String::isNotBlank)).joinToString(" · "),
            dice = dice,
        )
    }
}

/** The front of a shelf: its name, and on the right what is facing out. */
@Composable
internal fun RecordShelfBoard(
    title: String,
    detail: String,
    dice: (@Composable (Modifier) -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(RecordShelfBoardHeight)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(start = 16.dp, end = if (dice != null) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
        dice?.invoke(Modifier.size(34.dp))
    }
}
