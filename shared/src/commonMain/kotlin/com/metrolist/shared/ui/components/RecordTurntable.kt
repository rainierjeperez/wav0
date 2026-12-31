package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.wav0_turntable_left_off
import com.metrolist.shared.generated.resources.wav0_turntable_progress
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LocalContentObscured
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import com.metrolist.shared.ui.playback.LocalPlaybackController
import com.metrolist.shared.ui.theme.rememberReducedMotion
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

/**
 * Ties Home's turntable to the mini player, which steps aside while the turntable in view already shows the same song.
 * Hosts without it keep their mini player always visible.
 */
@Stable
class TurntableLink {
    var isShown by mutableStateOf(false)
    var openPlayer: () -> Unit = {}
}

val LocalTurntableLink = staticCompositionLocalOf<TurntableLink?> { null }

/** The disc is drawn 356 units wide; every other measure of the turntable follows from it. */
private const val DISC_UNITS = 356f
private const val ARM_X_UNITS = 242f
private const val ARM_Y_UNITS = -130f
private const val ARM_REST_DEGREES = 4f
private const val ARM_START_DEGREES = 27f
private const val ARM_END_DEGREES = 50f
private const val TURN_MILLIS = 1_800f
private const val PHONE_DISC_SHARE = 0.913f

/** Share of the disc that runs off the left edge of a phone. */
private const val DISC_CROP = 0.26f
private val MaxDiscSize = 420.dp
private val DiscTop = 4.dp
private val ArmMetal = Color(0xFFB4B4B4)
private val ArmBase = Color(0xFF2B2B2B)
private val ArmBaseInner = Color(0xFF4A4A4A)

private data class Deck(
    val discSize: Dp,
    val discLeft: Dp,
)

private fun deck(width: Dp): Deck {
    val discSize = (width * PHONE_DISC_SHARE).coerceAtMost(MaxDiscSize)
    // Wide windows have room for the whole disc, and cropping it there would leave a straight cut in mid-screen.
    return Deck(discSize, if (discSize < MaxDiscSize) -discSize * DISC_CROP else 0.dp)
}

/**
 * The song in the player on a turntable whose arm stands where playback does. With nothing in the player it offers
 * [lastPlayed] with the arm at rest.
 */
@Composable
internal fun RecordTurntable(
    lastPlayed: SongItem?,
    currentSongId: State<String?>,
    isPlaying: State<Boolean>,
    isInView: State<Boolean>,
    isItemEnabled: (SongItem) -> Boolean,
    onPlay: (SongItem) -> Unit,
    onShowMenu: ((SongItem) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val controller = LocalPlaybackController.current
    val link = LocalTurntableLink.current
    val playerSong by remember(controller) { controller.state.map { it.currentSong }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(controller.state.value.currentSong)
    val duration = remember(controller) { controller.state.map { it.durationMs }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(controller.state.value.durationMs)
    val position =
        remember(controller) { controller.positionFlow ?: controller.state.map { it.positionMs }.distinctUntilChanged() }
            .collectAsStateWithLifecycle(controller.currentPositionMs())
    // The player's song can arrive a moment after its ID, and the last played one must not flash in between.
    val shown = playerSong ?: lastPlayed.takeIf { currentSongId.value == null }
    val isLoaded = playerSong != null

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val deck = deck(maxWidth)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().height(deck.discSize + DiscTop).clipToBounds()) {
                if (shown == null) return@Box
                val song = SongMetadataState.displayed(shown)
                val enabled = isLoaded || isItemEnabled(shown)
                VinylDisc(
                    labelShare = 0.36f,
                    holeShare = 0.07f,
                    labelRotation = rememberDiscRotation(isLoaded && isPlaying.value && isInView.value),
                    modifier =
                        Modifier
                            .absoluteOffset(x = deck.discLeft, y = DiscTop)
                            .align(AbsoluteAlignment.TopLeft)
                            .size(deck.discSize)
                            .recordItem(
                                item = shown,
                                shape = CircleShape,
                                enabled = enabled,
                                onClick = {
                                    when {
                                        !isLoaded -> onPlay(shown)
                                        link != null -> link.openPlayer()
                                        else -> controller.togglePlayPause()
                                    }
                                },
                                onShowMenu = onShowMenu?.let { menu -> { menu(shown) } },
                            ).semantics { contentDescription = song.title },
                ) { RecordArtwork(shown, Modifier.fillMaxSize()) }
                TurntableArm(deck) {
                    val length = duration.value
                    if (!isLoaded || length <= 0L || (position.value <= 0L && !isPlaying.value)) {
                        ARM_REST_DEGREES
                    } else {
                        val share = (position.value.toFloat() / length).coerceIn(0f, 1f)
                        ARM_START_DEGREES + (ARM_END_DEGREES - ARM_START_DEGREES) * share
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = RecordScreenPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = shown?.let { SongMetadataState.displayed(it).title }.orEmpty(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TurntableStatus(shown, isLoaded, isPlaying.value, position, duration)
                }
                TurntablePlayButton(
                    isPlaying = isLoaded && isPlaying.value,
                    enabled = shown != null && (isLoaded || isItemEnabled(shown)),
                    onClick = { if (isLoaded) controller.togglePlayPause() else shown?.let(onPlay) },
                )
            }
        }
    }
}

@Composable
private fun TurntableStatus(
    song: SongItem?,
    isLoaded: Boolean,
    isPlaying: Boolean,
    position: State<Long>,
    duration: State<Long>,
) {
    val artists = song?.let { SongMetadataState.displayed(it).artists.joinToString { artist -> artist.name } }.orEmpty()
    // Whole seconds, so the line is not laid out again on every position update.
    val seconds by remember(position) { derivedStateOf { position.value / 1_000L } }
    val time = formatDuration(seconds * 1_000L)
    val length = duration.value
    Text(
        text =
            when {
                !isLoaded || length <= 0L || artists.isEmpty() || (!isPlaying && seconds == 0L) -> artists
                isPlaying -> stringResource(Res.string.wav0_turntable_progress, artists, time, formatDuration(length))
                else -> stringResource(Res.string.wav0_turntable_left_off, artists, time)
            },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TurntablePlayButton(
    isPlaying: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surface,
            ),
        modifier = Modifier.size(64.dp),
    ) {
        Icon(
            if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
            contentDescription = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
            modifier = Modifier.size(36.dp),
        )
    }
}

/** Turns while [running] and stays where it stopped. The angle is only read while drawing. */
@Composable
private fun rememberDiscRotation(running: Boolean): State<Float> {
    val rotation = remember { mutableFloatStateOf(0f) }
    val active = running && LocalRootContentActive.current && !LocalContentObscured.current && !rememberReducedMotion()
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var previous = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                rotation.floatValue = (rotation.floatValue + (now - previous) * 360f / TURN_MILLIS) % 360f
                previous = now
            }
        }
    }
    return rotation
}

@Composable
private fun TurntableArm(
    deck: Deck,
    degrees: () -> Float,
) {
    val head = MaterialTheme.colorScheme.onSurface
    val currentDegrees = remember(degrees) { derivedStateOf(degrees) }
    val angle = animateFloatAsState(currentDegrees.value, spring(stiffness = Spring.StiffnessLow), label = "turntableArm")
    Canvas(Modifier.fillMaxSize()) {
        val unit = deck.discSize.toPx() / DISC_UNITS
        val radius = deck.discSize.toPx() / 2f
        val pivot =
            Offset(
                deck.discLeft.toPx() + radius + ARM_X_UNITS * unit,
                DiscTop.toPx() + radius + ARM_Y_UNITS * unit,
            )
        drawCircle(ArmBase, 31f * unit, pivot)
        drawCircle(ArmBaseInner, 20f * unit, pivot)
        rotate(angle.value, pivot) { drawArm(pivot, unit, head) }
        drawCircle(ArmMetal, 8f * unit, pivot)
    }
}

private fun DrawScope.drawArm(
    pivot: Offset,
    unit: Float,
    head: Color,
) {
    fun at(
        x: Float,
        y: Float,
    ) = Offset(pivot.x + x * unit, pivot.y + y * unit)

    fun path(points: List<Offset>) =
        Path().apply {
            points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
        }
    drawPath(path(listOf(at(0f, -34f), at(0f, 158f), at(-10f, 210f))), ArmMetal, style = Stroke(6f * unit, join = StrokeJoin.Round))
    drawRect(ArmBaseInner, at(-10f, -46f), Size(20f * unit, 26f * unit))
    drawPath(path(listOf(at(-19f, 202f), at(-2f, 206f), at(-8f, 238f), at(-25f, 234f))).apply { close() }, head)
}

/** A record with [label] in the middle. The light on it stays still while the label turns, as on a real one. */
@Composable
internal fun VinylDisc(
    labelShare: Float,
    holeShare: Float,
    modifier: Modifier = Modifier,
    sheenDegrees: Float = 0f,
    labelRotation: State<Float>? = null,
    hole: @Composable BoxScope.() -> Unit = {},
    label: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.vinyl(sheenDegrees), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize(labelShare)
                .graphicsLayer { rotationZ = labelRotation?.value ?: 0f }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            content = label,
        )
        Box(
            Modifier.fillMaxSize(labelShare * holeShare).background(Color.Black, CircleShape),
            contentAlignment = Alignment.Center,
            content = hole,
        )
    }
}

private fun Modifier.vinyl(sheenDegrees: Float): Modifier =
    drawWithCache {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val grooves =
            Brush.radialGradient(
                0f to Color(0xFF0C0C0C),
                0.45f to Color(0xFF0C0C0C),
                0.6f to Color(0xFF222222),
                1f to Color(0xFF1D1D1D),
                center = center,
                radius = 2.6.dp.toPx(),
                tileMode = TileMode.Repeated,
            )
        val sheen =
            Brush.sweepGradient(
                0f to Color.Transparent,
                0.29f to Color.Transparent,
                0.375f to Color.White.copy(alpha = 0.16f),
                0.46f to Color.Transparent,
                0.79f to Color.Transparent,
                0.875f to Color.White.copy(alpha = 0.22f),
                0.96f to Color.Transparent,
                1f to Color.Transparent,
                center = center,
            )
        val line = 1.5.dp.toPx()
        onDrawBehind {
            drawCircle(grooves, radius, center)
            drawCircle(Color.Black, radius * 0.6f, center, style = Stroke(line))
            drawCircle(Color.Black, radius * 0.8f, center, style = Stroke(line))
            rotate(sheenDegrees, center) { drawCircle(sheen, radius, center) }
            drawCircle(Color(0xFF383838), radius - line / 2f, center, style = Stroke(line))
        }
    }

/** How tall the turntable's disc is on a page this wide, for the placeholder that stands in for it. */
internal fun turntableDiscSize(width: Dp): Dp = deck(width).discSize

internal fun turntableDiscLeft(width: Dp): Dp = deck(width).discLeft
