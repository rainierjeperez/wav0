package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.menu.onSecondaryClick
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.theme.rememberArtworkSeedColor
import com.metrolist.shared.viewmodels.RepeatedSong
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Items a Home section holds at most; the rest is only a tap away in the Library or Search. */
internal const val RECORD_SECTION_MAX_ITEMS = 30
internal val RecordScreenPadding = 20.dp

private const val DISABLED_ALPHA = 0.38f

/** Taps, long presses and the look every record on Home shares, whatever object it is drawn as. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.recordItem(
    item: YTItem,
    shape: Shape,
    enabled: Boolean,
    onClick: () -> Unit,
    onShowMenu: (() -> Unit)?,
): Modifier {
    val showMenu = onShowMenu.takeIf { enabled }
    return navigationPopupSource(shape)
        .graphicsLayer { alpha = if (enabled) 1f else DISABLED_ALPHA }
        .clip(shape)
        .focusedItemBorder(shape)
        .combinedClickable(
            enabled = enabled,
            role = Role.Button,
            onLongClick = showMenu,
            onClick = {
                CollectionPreviews.record(item)
                onClick()
            },
        ).onSecondaryClick(showMenu)
}

@Composable
internal fun RecordArtwork(
    item: YTItem,
    modifier: Modifier = Modifier,
) {
    val shown = displayedCrateItem(item)
    when {
        shown is PlaylistItem -> PlaylistCoverImage(shown, modifier)
        shown.thumbnail.isAutoPlaylistIcon() -> AutoPlaylistThumbnail(shown.thumbnail, modifier)
        else ->
            AsyncImage(
                url = shown.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
    }
}

@Composable
internal fun RecordSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier.padding(horizontal = RecordScreenPadding)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RecordCaption(item: YTItem) {
    val shown = displayedCrateItem(item)
    Text(
        text = shown.title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = shown.crateSubtitle().orEmpty(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

// Singles

internal const val RECORD_SINGLES = 4
private const val SINGLE_EVEN_SHARE = 0.75f
private val SinglesMaxWidth = 480.dp
private val SingleMinCaptionWidth = 72.dp

/** The most repeated songs as 45s, larger the more they were played. */
@Composable
internal fun RecordSingles(
    songs: List<RepeatedSong>,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (songs.size < RECORD_SINGLES) return
    val most = songs.first().plays.coerceAtLeast(1).toFloat()

    @Composable
    fun Single(
        index: Int,
        size: Dp,
    ) {
        val song = songs[index].song
        val enabled = isItemEnabled(song)
        val playback by rememberItemPlayback(song.id, currentSongId, isPlaying)
        val title = displayedCrateItem(song).title
        Column(Modifier.width(maxOf(size, SingleMinCaptionWidth))) {
            VinylDisc(
                labelShare = 0.54f,
                holeShare = 0.38f,
                // Each one lies a different way under the light.
                sheenDegrees = index * 55f,
                hole = {
                    if (playback.isCurrent) NowPlayingBars(playback.isPlaying, Color.White, Modifier.size(size * 0.14f))
                },
                modifier =
                    Modifier
                        .size(size)
                        .recordItem(
                            item = song,
                            shape = CircleShape,
                            enabled = enabled,
                            onClick = { onItemClick(song) },
                            onShowMenu = onShowMenu?.let { menu -> { menu(song) } },
                        ).semantics { contentDescription = title },
            ) { RecordArtwork(song, Modifier.fillMaxSize()) }
            Spacer(Modifier.height(8.dp))
            RecordCaption(song)
        }
    }

    BoxWithConstraints(modifier.widthIn(max = SinglesMaxWidth).fillMaxWidth().padding(horizontal = RecordScreenPadding)) {
        val gap = 16.dp
        if (songs[1].plays / most > SINGLE_EVEN_SHARE) {
            // Two songs played about as much would look unfair next to one giant disc.
            val column = (maxWidth - gap) / 2
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                (0 until RECORD_SINGLES step 2).forEach { first ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
                        (first..first + 1).forEach { index ->
                            Box(Modifier.width(column)) { Single(index, column * (0.6f + 0.4f * songs[index].plays / most)) }
                        }
                    }
                }
            }
        } else {
            val large = maxWidth * 0.56f
            val side = maxWidth - large - gap
            val second = side * (0.7f + 0.3f * (songs[1].plays / most) / SINGLE_EVEN_SHARE)
            val small = (side - 8.dp) / 2
            val third = small * (0.75f + 0.25f * songs[2].plays / songs[1].plays)
            val fourth = third * (0.75f + 0.25f * songs[3].plays / songs[2].plays)
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                Single(0, large)
                Column(Modifier.width(side), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Single(1, second)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.weight(1f)) { Single(2, third) }
                        Box(Modifier.weight(1f)) { Single(3, fourth) }
                    }
                }
            }
        }
    }
}

// Cassettes

private val CassetteWidth = 250.dp
private val CassetteHeight = 158.dp
private val CassetteShape = RoundedCornerShape(10.dp)
private val CassetteShelfColor = Color(0xFFF2C230)
private val CassetteInk = Color(0xFF141414)
private val CassettePaper = Color(0xFFF4F4F0)
private val CassetteColors = listOf(Color(0xFFD5361F), Color(0xFF1F55C4), Color(0xFF2F8F6B), Color(0xFF6D1F45))

/** Mixes as cassettes, on a yellow band that breaks the black of Home. */
@Composable
internal fun CassetteShelf(
    title: String,
    mixes: List<YTItem>,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    Column(
        modifier.fillMaxWidth().background(CassetteShelfColor).padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RecordSectionTitle(title, color = CassetteInk)
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
            contentPadding = PaddingValues(horizontal = RecordScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth().focusGroup(),
        ) {
            itemsIndexed(mixes, key = { _, mix -> canonicalHomeItemId(mix) }) { index, mix ->
                Cassette(
                    title = displayedCrateItem(mix).title,
                    color = CassetteColors[index % CassetteColors.size],
                    modifier =
                        Modifier.recordItem(
                            item = mix,
                            shape = CassetteShape,
                            enabled = isItemEnabled(mix),
                            onClick = { onItemClick(mix) },
                            onShowMenu = onShowMenu?.let { menu -> { menu(mix) } },
                        ),
                )
            }
        }
    }
}

@Composable
private fun Cassette(
    title: String,
    color: Color,
    modifier: Modifier,
) {
    Box(modifier.size(CassetteWidth, CassetteHeight)) {
        Canvas(Modifier.fillMaxSize()) { drawCassette(color) }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontStyle = FontStyle.Italic,
            color = CassetteInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 15.dp),
        )
    }
}

private fun DrawScope.drawCassette(color: Color) {
    fun corner(radius: Dp) = CornerRadius(radius.toPx())

    drawRect(color)
    val paperTop = Offset(13.dp.toPx(), 11.dp.toPx())
    val paperWidth = size.width - 26.dp.toPx()
    drawRoundRect(CassettePaper, paperTop, Size(paperWidth, 111.dp.toPx()), corner(5.dp))
    drawRect(
        CassetteInk.copy(alpha = 0.25f),
        Offset(24.dp.toPx(), 43.dp.toPx()),
        Size(size.width - 48.dp.toPx(), 1.5.dp.toPx()),
    )
    drawRect(color, Offset(paperTop.x, 92.dp.toPx()), Size(paperWidth, 12.dp.toPx()))
    drawRect(color, Offset(paperTop.x, 110.dp.toPx()), Size(paperWidth, 6.dp.toPx()))

    val window = Offset(36.dp.toPx(), 54.dp.toPx())
    val windowSize = Size(size.width - 72.dp.toPx(), 46.dp.toPx())
    drawRoundRect(CassetteInk, window, windowSize, corner(23.dp))
    val reel = 17.dp.toPx()
    val reelY = window.y + windowSize.height / 2f
    listOf(window.x + 23.dp.toPx(), window.x + windowSize.width - 23.dp.toPx()).forEach { x ->
        val center = Offset(x, reelY)
        drawCircle(CassettePaper, reel, center)
        repeat(6) { spoke ->
            val angle = spoke * PI / 3
            val end = Offset(x + reel * cos(angle).toFloat(), reelY + reel * sin(angle).toFloat())
            drawLine(CassetteInk, center, end, strokeWidth = 3.dp.toPx())
        }
        drawCircle(CassetteInk, reel * 0.36f, center)
    }

    val foot =
        Path().apply {
            moveTo(54.dp.toPx(), size.height - 24.dp.toPx())
            lineTo(size.width - 54.dp.toPx(), size.height - 24.dp.toPx())
            lineTo(size.width - 46.dp.toPx(), size.height)
            lineTo(46.dp.toPx(), size.height)
            close()
        }
    drawPath(foot, Color.Black.copy(alpha = 0.2f))
}

// Gatefold

internal const val GATEFOLD_TRACKS = 4
private val GatefoldMaxHeight = 340.dp
private val GatefoldInk = Color(0xFF3A1B2A)

/** Music close to an artist as an open double sleeve: the artist on the left, the music on the right. */
@Composable
internal fun RecordGatefold(
    artwork: String?,
    artistName: String,
    items: List<YTItem>,
    isItemEnabled: (YTItem) -> Boolean,
    onArtistClick: (() -> Unit)?,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val seed = rememberArtworkSeedColor(artwork) ?: GatefoldInk
    // Dark enough for white text on any cover.
    val inside = lerp(seed, Color.Black, 0.62f)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val height = (maxWidth * 0.65f).coerceAtMost(GatefoldMaxHeight) * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
        Row(
            Modifier.fillMaxWidth().height(height).drawWithContent {
                drawContent()
                val fold = 16.dp.toPx()
                val middle = size.width / 2f
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.49f to Color.Black.copy(alpha = 0.55f),
                        0.5f to Color.White.copy(alpha = 0.16f),
                        1f to Color.Transparent,
                        startX = middle - fold,
                        endX = middle + fold,
                    ),
                    Offset(middle - fold, 0f),
                    Size(fold * 2f, size.height),
                )
            },
        ) {
            AsyncImage(
                url = artwork,
                contentDescription = artistName,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(enabled = onArtistClick != null, role = Role.Button) { onArtistClick?.invoke() },
            )
            Column(Modifier.weight(1f).fillMaxHeight().background(inside).padding(vertical = 8.dp)) {
                items.forEach { item ->
                    val shown = displayedCrateItem(item)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .recordItem(
                                item = item,
                                shape = RectangleShape,
                                enabled = isItemEnabled(item),
                                onClick = { onItemClick(item) },
                                onShowMenu = onShowMenu?.let { menu -> { menu(item) } },
                            ).padding(start = 24.dp, end = 12.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = shown.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        shown.crateSubtitle()?.takeIf(String::isNotBlank)?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// Spines

private val SpineCoverSize = 176.dp
private val SpineBaseHeight = 186.dp
private val SpineRowHeight = 200.dp
private val WoodColor = Color(0xFF7A4A24)
private val SleeveShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)

/** Records packed by their spines. Tapping one pulls it out to its cover, and tapping the cover plays or opens it. */
@Composable
internal fun RecordSpineShelf(
    records: List<YTItem>,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (records.isEmpty()) return
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val coverWidth = with(LocalDensity.current) { SpineCoverSize.roundToPx() }
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val open = records.firstOrNull { canonicalHomeItemId(it) == openKey } ?: records[minOf(2, records.lastIndex)]

    Column(modifier.fillMaxWidth()) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = RecordScreenPadding),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth().height(SpineRowHeight).focusGroup(),
        ) {
            items(records, key = ::canonicalHomeItemId) { record ->
                SleeveSpine(
                    record = record,
                    isOpen = record == open,
                    enabled = isItemEnabled(record),
                    onPull = {
                        openKey = canonicalHomeItemId(record)
                        scope.launch {
                            val viewport = listState.layoutInfo.viewportSize.width
                            listState.animateScrollToItem(records.indexOf(record), -((viewport - coverWidth) / 2).coerceAtLeast(0))
                        }
                    },
                    onClick = { onItemClick(record) },
                    onShowMenu = onShowMenu?.let { menu -> { menu(record) } },
                )
            }
        }
        Spacer(Modifier.fillMaxWidth().height(10.dp).background(WoodColor))
        Column(Modifier.padding(horizontal = RecordScreenPadding).padding(top = 12.dp)) { RecordCaption(open) }
    }
}

@Composable
private fun SleeveSpine(
    record: YTItem,
    isOpen: Boolean,
    enabled: Boolean,
    onPull: () -> Unit,
    onClick: () -> Unit,
    onShowMenu: (() -> Unit)?,
) {
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()
    val spineHeight = SpineBaseHeight - (record.id.length % 3 * 4).dp
    val width by animateDpAsState(if (isOpen) SpineCoverSize else recordSpineWidth(record), spec)
    val height by animateDpAsState(if (isOpen) SpineCoverSize else spineHeight, spec)
    val coverAlpha by animateFloatAsState(if (isOpen) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec())
    // The spring can overshoot, but a width below zero would crash the layout.
    Box(Modifier.width(width.coerceAtLeast(0.dp)).height(height.coerceIn(0.dp, SpineRowHeight)).clip(SleeveShape)) {
        if (coverAlpha < 1f) {
            RecordSpine(record, isFront = false, enabled, onClick = onPull, onShowMenu, Modifier.fillMaxSize())
        }
        if (coverAlpha > 0f) {
            val title = displayedCrateItem(record).title
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = coverAlpha }
                    .then(
                        if (isOpen) {
                            Modifier.recordItem(record, SleeveShape, enabled, onClick, onShowMenu)
                        } else {
                            Modifier
                        },
                    ).semantics { contentDescription = title },
            ) { RecordArtwork(record, Modifier.requiredSize(SpineCoverSize)) }
        }
    }
}
