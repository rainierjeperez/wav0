package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Records a shelf holds at most; the rest is only a scroll away in the Library or Search. */
internal const val RECORD_SHELF_MAX_ITEMS = 30
internal val RecordShelfBoardHeight = 44.dp
internal val RecordShelfSpacing = 16.dp
internal val RecordShelfGap = 3.dp

/** How much smaller the records beside the middle one are, and how tall the spines stand next to those. */
internal const val RECORD_SIDE_SCALE = 0.7f
private const val RECORD_SPINE_SCALE = 0.95f
private const val RECORD_MAX_FLING = 6
private val RecordSpineWidth = 34.dp
private val RecordCoverShape = RoundedCornerShape(12.dp)

/** The middle record. Three records facing out and the edge of a spine on each side fill the width of a phone. */
internal fun recordShelfCoverSize(width: Dp): Dp = (width * 0.385f).coerceIn(112.dp, 200.dp)

/** Where the shelf stands: the index of the record in the middle, with the fraction the finger has moved past it. */
private class RecordShelfPosition(
    initial: Float,
    private val count: Int,
    private val loops: Boolean,
) {
    val offset = Animatable(initial)

    // Without enough records to go round, the first and the last ones still leave three in view.
    private val first get() = min(1f, (count - 1) / 2f)
    private val last get() = max(count - 2f, (count - 1) / 2f)

    val value: Float get() = coerce(offset.value)

    fun coerce(value: Float): Float = if (loops) value else value.coerceIn(first, last)

    fun indexOf(slot: Int): Int? = if (loops) slot.mod(count) else slot.takeIf { it in 0 until count }

    val middle: Int get() = value.roundToInt().let { if (loops) it.mod(count) else it.coerceIn(0, count - 1) }

    suspend fun dragBy(records: Float) = offset.snapTo(coerce(offset.value + records))

    /** Turns to [index] the short way round. */
    suspend fun turnTo(index: Int) {
        val current = offset.value.roundToInt()
        val target =
            if (loops) {
                val ahead = (index - current).mod(count)
                current + if (ahead > count / 2) ahead - count else ahead
            } else {
                index
            }
        settleAt(target.toFloat(), 0f)
    }

    suspend fun fling(
        velocity: Float,
        travel: Float,
        slowVelocity: Float,
    ) {
        val from = offset.value
        val landing = (from + travel).roundToInt()
        val target =
            when {
                abs(velocity) < slowVelocity -> from.roundToInt()
                velocity > 0f -> landing.coerceIn(ceil(from).toInt(), ceil(from).toInt() + RECORD_MAX_FLING)
                else -> landing.coerceIn(floor(from).toInt() - RECORD_MAX_FLING, floor(from).toInt())
            }
        settleAt(target.toFloat(), velocity)
    }

    private suspend fun settleAt(
        target: Float,
        velocity: Float,
    ) {
        offset.animateTo(coerce(target), spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f), velocity)
    }
}

/**
 * A Home shelf of records. Three of them face out, the middle one larger, and the rest show their spines. Dragging
 * sideways turns each record from spine to cover and back in step with the finger.
 */
@Composable
internal fun RecordShelf(
    title: String,
    items: List<YTItem>,
    coverSize: Dp,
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
    var savedOffset by rememberSaveable { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val spineWidth = RecordSpineWidth * density.fontScale.coerceIn(1f, 1.5f)
        val sideSize = coverSize * RECORD_SIDE_SCALE
        val spineHeight = sideSize * RECORD_SPINE_SCALE
        // Records on each side of the middle one that can be in view, counting one that is still coming in.
        val besideWidth = maxWidth / 2 - coverSize / 2 - sideSize - RecordShelfGap
        val reach = 2 + ceil(besideWidth.coerceAtLeast(0.dp) / (spineWidth + RecordShelfGap)).toInt()
        val loops = items.size >= 2 * reach + 2
        val position = remember(items.size, loops) { RecordShelfPosition(savedOffset, items.size, loops) }
        LaunchedEffect(position) { snapshotFlow { position.offset.value }.collect { savedOffset = it } }
        LaunchedEffect(rollTargetKey) {
            val target = items.indexOfFirst { canonicalHomeItemId(it) == rollTargetKey }
            if (target >= 0) position.turnTo(target)
        }

        val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
        // The distance the middle record travels to become the one beside it, so it stays under the finger.
        val step = with(density) { ((coverSize + sideSize) / 2 + RecordShelfGap).toPx() }
        val slowVelocity = with(density) { 300.dp.toPx() } / step
        val decay = rememberSplineBasedDecay<Float>()
        val firstSlot by remember(position, reach) { derivedStateOf { floor(position.value).toInt() - reach + 1 } }
        val slots = (firstSlot..firstSlot + 2 * reach - 1).filter { position.indexOf(it) != null }

        Column {
            Layout(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(coverSize)
                        .clipToBounds()
                        .focusGroup()
                        .semantics {
                            horizontalScrollAxisRange =
                                ScrollAxisRange({ position.middle.toFloat() }, { (items.size - 1).toFloat() })
                            scrollBy { x, _ ->
                                scope.launch { position.turnTo((position.middle + if (x > 0f) 1 else -1).mod(items.size)) }
                                true
                            }
                        }.draggable(
                            state = rememberDraggableState { delta -> scope.launch { position.dragBy(-delta * direction / step) } },
                            orientation = Orientation.Horizontal,
                            startDragImmediately = position.offset.isRunning,
                            onDragStopped = { velocity ->
                                val records = -velocity * direction / step
                                val travel = decay.calculateTargetValue(0f, velocity) * -direction / step
                                scope.launch { position.fling(records, travel, slowVelocity) }
                            },
                        ),
                content = {
                    slots.forEach { slot ->
                        val index = checkNotNull(position.indexOf(slot))
                        val item = items[index]
                        key(canonicalHomeItemId(item)) {
                            val isOpen by remember(position, slot) { derivedStateOf { abs(slot - position.value) < 1.5f } }
                            val open: () -> Unit = { scope.launch { position.turnTo(index) } }
                            // Stands in for artwork that is still loading.
                            Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, RecordCoverShape)) {
                                cover(item, isOpen, open, Modifier.fillMaxSize())
                                val playback by rememberItemPlayback(item.id, currentSongId, isPlaying)
                                if (playback.isCurrent) {
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .size(32.dp)
                                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { NowPlayingBars(playback.isPlaying, MaterialTheme.colorScheme.onSurface) }
                                }
                            }
                            RecordSpine(
                                item = item,
                                isFront = false,
                                enabled = isItemEnabled(item),
                                onClick = open,
                                onShowMenu = onShowMenu?.let { menu -> { menu(item) } },
                            )
                        }
                    }
                },
            ) { measurables, constraints ->
                val full = coverSize.toPx()
                val side = sideSize.toPx()
                val spineW = spineWidth.toPx()
                val spineH = spineHeight.toPx()
                val gap = RecordShelfGap.toPx()
                val coverConstraints = Constraints.fixed(full.roundToInt(), full.roundToInt())
                val spineConstraints = Constraints.fixed(spineW.roundToInt(), spineH.roundToInt())
                val placeables =
                    measurables.mapIndexed { i, child -> child.measure(if (i % 2 == 0) coverConstraints else spineConstraints) }

                fun sizeAt(
                    distance: Float,
                    spine: Float,
                ): Float =
                    when {
                        distance <= 1f -> lerp(full, side, distance)
                        distance <= 2f -> lerp(side, spine, distance - 1f)
                        else -> spine
                    }
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val offset = position.value
                    val base = floor(offset).toInt()
                    val widths = slots.map { sizeAt(abs(it - offset), spineW) }
                    val baseLeft = (constraints.maxWidth - full) / 2f - (offset - base) * (side + gap)
                    // Slots are consecutive, so each record starts where the one before it ends.
                    val beforeBase = slots.indices.filter { slots[it] < base }.fold(0f) { sum, i -> sum + widths[i] + gap }
                    var nextLeft = baseLeft - beforeBase
                    slots.forEachIndexed { i, slot ->
                        val left = nextLeft
                        nextLeft += widths[i] + gap
                        val width = widths[i]
                        if (left > constraints.maxWidth || left + width < 0f) return@forEachIndexed
                        val x = if (direction > 0f) left else constraints.maxWidth - left - width
                        val distance = abs(slot - offset)
                        val height = sizeAt(distance, spineH)
                        val spineShare = ((distance - 1.5f) / 0.45f).coerceIn(0f, 1f)

                        fun place(
                            child: Int,
                            share: Float,
                        ) {
                            if (share <= 0f) return
                            val placeable = placeables[child]
                            placeable.placeWithLayer(x.toInt(), constraints.maxHeight - placeable.height) {
                                transformOrigin = TransformOrigin(0f, 1f)
                                translationX = x - x.toInt()
                                scaleX = width / placeable.width
                                scaleY = height / placeable.height
                                alpha = share
                            }
                        }
                        place(2 * i + 1, spineShare)
                        place(2 * i, 1f - spineShare)
                    }
                }
            }
            val middle by remember(position) { derivedStateOf { position.middle } }
            val record = displayedCrateItem(items[middle])
            RecordShelfBoard(
                title = title,
                detail = listOfNotNull(record.title, record.crateSubtitle()?.takeIf(String::isNotBlank)).joinToString(" · "),
                dice = dice,
            )
        }
    }
}

/** The front of a shelf: its name, and on the right the record in the middle. */
@Composable
private fun RecordShelfBoard(
    title: String,
    detail: String,
    dice: (@Composable (Modifier) -> Unit)?,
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
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(end = 16.dp).semantics { heading() },
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.2f, fill = false),
            )
        }
        dice?.invoke(Modifier.size(40.dp))
    }
}
