package com.metrolist.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.wav0_crate_position
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BuiltinPlaylist
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.theme.rememberArtworkSeedColor
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** Covers that peek out behind the front one. */
private const val CRATE_DEPTH = 5
private const val CRATE_MAX_FLING_COVERS = 8

/** Share of a cover's travel that flips it on a slow release. */
private const val CRATE_FLIP_THRESHOLD = 0.3f
private val CratePeek = 17.dp
private val CrateMaxCoverSize = 320.dp
private val CrateLandscapeCoverSize = 200.dp
private val CrateDiceSize = 44.dp
private val CrateShape = RoundedCornerShape(12.dp)
private val SpineHeight = 92.dp
private val SpineRaise = 14.dp
private val SpineShape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)

internal val SpeedDialCratePeekHeight = CratePeek * CRATE_DEPTH

internal fun speedDialCrateCoverSize(
    width: Dp,
    isLandscape: Boolean,
): Dp = if (isLandscape) CrateLandscapeCoverSize else (width * 0.76f).coerceAtMost(CrateMaxCoverSize)

private val PagerState.position: Float get() = currentPage + currentPageOffsetFraction

/**
 * Settles the crate on a cover. The pager's own fling reads the drag direction from its internal gesture, which never
 * runs here because the covers sit above it, so a slow drag would always fall back to where it started.
 */
@Composable
private fun rememberCrateFling(
    pagerState: PagerState,
    pageSize: Dp,
    interactionSource: InteractionSource,
): FlingBehavior {
    // settledPage already follows the current page between the drag and the fling, so the start is kept here.
    val dragStart = remember(pagerState) { mutableIntStateOf(pagerState.currentPage) }
    LaunchedEffect(pagerState, interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) dragStart.intValue = pagerState.currentPage
        }
    }
    val decay = rememberSplineBasedDecay<Float>()
    val density = LocalDensity.current
    return remember(pagerState, pageSize, decay, density) {
        val pagePx = with(density) { pageSize.toPx() }
        val slowVelocity = with(density) { 300.dp.toPx() }
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val start = dragStart.intValue
                val position = pagerState.position
                val target =
                    if (abs(initialVelocity) < slowVelocity) {
                        val moved = position - start
                        start + (sign(moved) * floor(abs(moved) + 1f - CRATE_FLIP_THRESHOLD)).toInt()
                    } else {
                        val landing = (position + decay.calculateTargetValue(0f, initialVelocity) / pagePx).roundToInt()
                        if (initialVelocity > 0f) {
                            landing.coerceIn(ceil(position).toInt(), ceil(position).toInt() + CRATE_MAX_FLING_COVERS)
                        } else {
                            landing.coerceIn(floor(position).toInt() - CRATE_MAX_FLING_COVERS, floor(position).toInt())
                        }
                    }.coerceIn(0, (pagerState.pageCount - 1).coerceAtLeast(0))
                var scrolled = 0f
                animate(
                    initialValue = 0f,
                    targetValue = (target - position) * pagePx,
                    initialVelocity = initialVelocity,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.5f),
                ) { value, _ ->
                    scrolled += scrollBy(value - scrolled)
                }
                return 0f
            }
        }
    }
}

/**
 * Speed Dial as a record crate: the covers stand one behind the other and flip past sideways, and the shelf below
 * shows every item by its spine. An empty pager holds the position, so covers settle and fling like any other pager.
 */
@Composable
internal fun SpeedDialCrate(
    items: List<YTItem>,
    rollTargetKey: String?,
    isLandscape: Boolean,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    isItemEnabled: (YTItem) -> Boolean,
    onShowMenu: ((YTItem) -> Unit)?,
    dice: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
    cover: @Composable (item: YTItem, isFront: Boolean, onBringToFront: () -> Unit, modifier: Modifier) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(rollTargetKey) {
        val target = items.indexOfFirst { canonicalHomeItemId(it) == rollTargetKey }
        if (target >= 0) pagerState.animateScrollToPage(target)
    }

    val bringToFront: (Int) -> Unit = { index -> scope.launch { pagerState.animateScrollToPage(index) } }

    @Composable
    fun Details() {
        CrateTitle(items, pagerState, dice)
        Spacer(Modifier.height(12.dp))
        CrateShelf(items, pagerState, isItemEnabled, bringToFront, onShowMenu)
    }

    BoxWithConstraints(modifier) {
        val coverSize = speedDialCrateCoverSize(maxWidth, isLandscape)
        if (isLandscape) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Bottom) {
                CrateCovers(items, pagerState, coverSize, currentSongId, isPlaying, bringToFront, Modifier.width(coverSize), cover = cover)
                Column(Modifier.weight(1f)) { Details() }
            }
        } else {
            Column {
                CrateCovers(items, pagerState, coverSize, currentSongId, isPlaying, bringToFront, Modifier.fillMaxWidth(), cover = cover)
                Spacer(Modifier.height(12.dp))
                Details()
            }
        }
    }
}

private val MilkCrateColor = Color(0xFF1F55C4)
private val MilkCrateRimColor = Color(0xFF3A72E6)
private val MilkCrateShape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 14.dp, bottomEnd = 14.dp)

/** How far below the covers the crate reaches, so they stand inside it. */
private val MilkCrateFloor = 28.dp

/** The covers standing in a plastic milk crate, whose front names the section and the record at the front. */
@Composable
internal fun RecordMilkCrate(
    title: String,
    items: List<YTItem>,
    rollTargetKey: String?,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    dice: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
    cover: @Composable (item: YTItem, isFront: Boolean, onBringToFront: () -> Unit, modifier: Modifier) -> Unit,
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()
    LaunchedEffect(rollTargetKey) {
        val target = items.indexOfFirst { canonicalHomeItemId(it) == rollTargetKey }
        if (target >= 0) pagerState.animateScrollToPage(target)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val coverSize = (maxWidth * 0.68f).coerceAtMost(CrateMaxCoverSize)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            CrateCovers(
                items = items,
                pagerState = pagerState,
                coverSize = coverSize,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                onBringToFront = { index -> scope.launch { pagerState.animateScrollToPage(index) } },
                modifier = Modifier.fillMaxWidth().padding(bottom = MilkCrateFloor),
                playingAlignment = Alignment.TopStart,
                cover = cover,
            )
            items.getOrNull(pagerState.currentPage)?.let { front ->
                MilkCrateFront(
                    title = title,
                    item = displayedCrateItem(front),
                    position = stringResource(Res.string.wav0_crate_position, pagerState.currentPage + 1, items.size),
                    dice = dice,
                    modifier = Modifier.align(Alignment.BottomCenter).width(coverSize * 1.36f),
                )
            }
        }
    }
}

/** Takes no touches of its own, so swiping over the crate still flips the covers behind it. */
@Composable
private fun MilkCrateFront(
    title: String,
    item: YTItem,
    position: String,
    dice: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(MilkCrateShape)
            .background(MilkCrateColor)
            .drawBehind { drawRect(MilkCrateRimColor, size = Size(size.width, 9.dp.toPx())) }
            .padding(start = 18.dp, end = 14.dp, top = 19.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(position, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            dice?.invoke(Modifier.size(CrateDiceSize))
        }
        Spacer(
            Modifier.padding(top = 10.dp).fillMaxWidth().height(22.dp).drawBehind {
                val gap = 11.dp.toPx()
                val holes = ((size.width + gap) / (30.dp.toPx() + gap)).toInt().coerceAtLeast(1)
                val hole = (size.width + gap) / holes - gap
                repeat(holes) { index -> drawRect(Color.Black, Offset(index * (hole + gap), 0f), Size(hole, size.height)) }
            },
        )
    }
}

@Composable
private fun CrateCovers(
    items: List<YTItem>,
    pagerState: PagerState,
    coverSize: Dp,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    onBringToFront: (Int) -> Unit,
    modifier: Modifier,
    playingAlignment: Alignment = Alignment.BottomEnd,
    cover: @Composable (item: YTItem, isFront: Boolean, onBringToFront: () -> Unit, modifier: Modifier) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val exitDirection = if (layoutDirection == LayoutDirection.Ltr) 1f else -1f
    val firstVisible by remember(pagerState) { derivedStateOf { floor(pagerState.position).toInt().coerceAtLeast(0) } }
    // The finger travels less than a full cover to flip one.
    val pageSize = coverSize * 0.5f
    val interactionSource = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier
            .height(coverSize + SpeedDialCratePeekHeight)
            .focusGroup()
            .scrollable(
                state = pagerState,
                orientation = Orientation.Horizontal,
                reverseDirection = ScrollableDefaults.reverseDirection(layoutDirection, Orientation.Horizontal, false),
                flingBehavior = rememberCrateFling(pagerState, pageSize, interactionSource),
                interactionSource = interactionSource,
            ),
    ) {
        HorizontalPager(
            state = pagerState,
            pageSize = PageSize.Fixed(pageSize),
            // Lets the last covers reach the front too.
            contentPadding = PaddingValues(end = (maxWidth - pageSize).coerceAtLeast(0.dp)),
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize(),
        ) { Spacer(Modifier.fillMaxSize()) }

        for (index in firstVisible..min(firstVisible + CRATE_DEPTH + 1, items.lastIndex)) {
            val item = items[index]
            key(canonicalHomeItemId(item)) {
                val isFront = pagerState.currentPage == index
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        // Above the empty pager, which would otherwise take the taps.
                        .zIndex((items.size - index).toFloat())
                        .size(coverSize)
                        .graphicsLayer {
                            val depth = index - pagerState.position
                            if (depth >= 0f) {
                                val behind = min(depth, CRATE_DEPTH.toFloat())
                                val scale = 1f - 0.06f * behind
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                scaleX = scale
                                scaleY = scale
                                translationY = CratePeek.toPx() * (CRATE_DEPTH - behind)
                                alpha = (CRATE_DEPTH + 1 - depth).coerceIn(0f, 1f)
                            } else {
                                transformOrigin = TransformOrigin.Center
                                translationX = depth * size.width * 1.45f * exitDirection
                                translationY = CratePeek.toPx() * CRATE_DEPTH - depth * 14.dp.toPx()
                                rotationZ = depth * 13f * exitDirection
                                alpha = (1.6f + depth).coerceIn(0f, 1f)
                            }
                            shadowElevation = 6.dp.toPx()
                            shape = CrateShape
                            clip = true
                        }.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .drawWithContent {
                            drawContent()
                            val shade = (0.085f * (index - pagerState.position)).coerceIn(0f, 0.42f)
                            if (shade > 0f) drawRect(Color.Black, alpha = shade)
                        },
                ) {
                    cover(item, isFront, { onBringToFront(index) }, Modifier.fillMaxSize())
                    val playback by rememberItemPlayback(item.id, currentSongId, isPlaying)
                    if (isFront && playback.isCurrent) {
                        Box(
                            Modifier
                                .align(playingAlignment)
                                .padding(10.dp)
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.surface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { NowPlayingBars(playback.isPlaying, MaterialTheme.colorScheme.onSurface) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrateTitle(
    items: List<YTItem>,
    pagerState: PagerState,
    dice: (@Composable (Modifier) -> Unit)?,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier
                .weight(1f)
                .graphicsLayer { alpha = (1.2f - abs(pagerState.currentPageOffsetFraction) * 2.4f).coerceIn(0f, 1f) },
        ) {
            items.getOrNull(pagerState.currentPage)?.let { front ->
                val item = displayedCrateItem(front)
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item is SongItem) {
                        SongStatusBadges(item)
                    } else if (item is AlbumItem && item.isExplicit) {
                        ExplicitBadge()
                    }
                    // Kept even when empty, so the shelf below does not move between covers.
                    Text(
                        text = item.crateSubtitle().orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        dice?.invoke(Modifier.size(CrateDiceSize))
    }
}

@Composable
private fun CrateShelf(
    items: List<YTItem>,
    pagerState: PagerState,
    isItemEnabled: (YTItem) -> Boolean,
    onBringToFront: (Int) -> Unit,
    onShowMenu: ((YTItem) -> Unit)?,
) {
    val listState = rememberLazyListState()
    val front = pagerState.currentPage
    val baseWidthPx = with(LocalDensity.current) { 36.dp.roundToPx() }
    LaunchedEffect(front) {
        val viewport = listState.layoutInfo.viewportSize.width
        if (front < items.size) listState.animateScrollToItem(front, -((viewport - baseWidthPx) / 2).coerceAtLeast(0))
    }
    Column {
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(SpineHeight + SpineRaise),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            itemsIndexed(items, key = { _, item -> canonicalHomeItemId(item) }) { index, item ->
                CrateSpine(
                    item = item,
                    isFront = index == front,
                    enabled = isItemEnabled(item),
                    onClick = { onBringToFront(index) },
                    onShowMenu = onShowMenu?.let { menu -> { menu(item) } },
                )
            }
        }
        Spacer(Modifier.fillMaxWidth().height(3.dp).background(MaterialTheme.colorScheme.onSurface))
    }
}

@Composable
private fun CrateSpine(
    item: YTItem,
    isFront: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onShowMenu: (() -> Unit)?,
) {
    val height by animateDpAsState(if (isFront) SpineHeight + SpineRaise else SpineHeight - (item.id.length % 3 * 4).dp)
    RecordSpine(item, isFront, enabled, onClick, onShowMenu, Modifier.size(recordSpineWidth(item), height))
}

@Composable
internal fun recordSpineWidth(item: YTItem): Dp =
    (32 + abs(item.id.hashCode() % 3) * 4).dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecordSpine(
    item: YTItem,
    isFront: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onShowMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val title = displayedCrateItem(item).title
    val isLiked = BuiltinPlaylist.fromId(item.id) == BuiltinPlaylist.LIKED
    val seedColor = rememberArtworkSeedColor(if (isLiked) null else item.spineArtworkUrl())
    val color by animateColorAsState(
        if (isLiked) WavStarGoldBright else seedColor ?: MaterialTheme.colorScheme.surfaceContainerHighest,
    )
    Box(
        modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .clip(SpineShape)
            .background(color)
            .then(if (isFront) Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface, SpineShape) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = title
                selected = isFront
            }.combinedClickable(role = Role.Button, onLongClick = onShowMenu.takeIf { enabled }, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (color.luminance() > 0.3f) Color.Black else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxHeight().readDownwards().padding(horizontal = 6.dp),
        )
    }
}

/** Turns a line of text a quarter turn, so it reads from top to bottom like a record spine. */
private fun Modifier.readDownwards(): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(Constraints(maxWidth = constraints.maxHeight))
        layout(placeable.height, placeable.width) {
            placeable.placeWithLayer(
                x = (placeable.height - placeable.width) / 2,
                y = (placeable.width - placeable.height) / 2,
            ) { rotationZ = 90f }
        }
    }

@Composable
internal fun displayedCrateItem(item: YTItem): YTItem =
    when (item) {
        is SongItem -> SongMetadataState.displayed(item)
        is PlaylistItem -> localizedBuiltinPlaylist(item)
        else -> item
    }

internal fun YTItem.crateSubtitle(): String? =
    when (this) {
        is SongItem -> artists.joinToString { it.name }
        is AlbumItem -> artists.joinToString { it.name }
        is PlaylistItem -> author
        is PodcastItem -> author
        is EpisodeItem -> author?.name
        else -> null
    }

internal fun YTItem.spineArtworkUrl(): String? {
    val url = if (this is PlaylistItem) libraryArtwork(id, thumbnail, customThumbnail) else displayThumbnailUrl
    return url?.takeUnless { it.isBlank() || it.isAutoPlaylistIcon() }
}
