/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.util.UnstableApi
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.shared.constants.ModernMiniPlayerHorizontalPadding
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.mute
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.unmute
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.BottomSheetState
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.components.rememberTrackMarquee
import com.metrolist.shared.ui.design.expressive.components.ExpressiveMiniPlayer
import com.metrolist.shared.ui.design.expressive.components.ExpressiveMiniPlayerHeight
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.MetrolistHaptics
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import timber.log.Timber
import kotlin.math.absoluteValue


@UnstableApi
@Composable
fun MiniPlayer(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    onExpand: () -> Unit = {},
    onDpadExpand: () -> Unit = onExpand,
    bottomSheetState: BottomSheetState? = null,
    cardFocusRequester: FocusRequester? = null,
) {
    val playerConnection = LocalPlayerConnection.current ?: return

    val currentSong by playerConnection.currentSong.collectAsState(initial = null)
    val isPlaying by playerConnection.isPlaying.collectAsState(initial = false)
    val volume by playerConnection.volume.collectAsState(initial = 1f)
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isListenTogetherGuest = isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST
    val isMuted = volume <= 0.01f
    val isPlaybackLoading by playerConnection.isPlaybackLoading.collectAsState(initial = false)
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val miniPlayerActive = bottomSheetState?.isCollapsed != false && lifecycleState == Lifecycle.State.RESUMED
    val canSkipNext by playerConnection.canSkipNext.collectAsState(initial = false)
    val canSkipPrevious by playerConnection.canSkipPrevious.collectAsState(initial = false)
    val crossfadeState = if (miniPlayerActive) playerConnection.crossfadeState.collectAsState() else remember { mutableStateOf(null) }
    val isVideoModeActive by playerConnection.isVideoModeActive.collectAsState()
    val isVideoViewerVisible by playerConnection.isVideoViewerVisible.collectAsState()

    if (currentSong == null) return
    val metadataRevision by SongMetadataState.revision.collectAsState()
    val song = remember(currentSong, metadataRevision) { SongMetadataState.apply(currentSong!!) }
    val nextArtworkUrl by remember(crossfadeState, song.id) {
        derivedStateOf {
            val transition = crossfadeState.value ?: return@derivedStateOf null
            if (transition.progress >= 1f) {
                null
            } else if (transition.nextSong.id == song.id) {
                transition.outgoingSong?.previewThumbnailUrl
            } else {
                transition.nextSong.previewThumbnailUrl
            }
        }
    }
    val artworkCrossfadeProgress =
        remember(crossfadeState, song.id) {
            {
                val transition = crossfadeState.value
                if (transition?.nextSong?.id == song.id) 1f - transition.progress else transition?.progress ?: 0f
            }
        }

    val coroutineScope = rememberCoroutineScope()
    val hapticManager = rememberMetrolistHaptics()

    val layoutDirection = LocalLayoutDirection.current
    val dragOffset = remember { mutableStateOf(Offset.Zero) }
    var offsetResetJob by remember { mutableStateOf<Job?>(null) }
    val animationSpec = remember { spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow) }

    fun resetDragOffset() {
        offsetResetJob?.cancel()
        val startOffset = dragOffset.value
        offsetResetJob =
            coroutineScope.launch {
                Animatable(0f).animateTo(1f, animationSpec) {
                    dragOffset.value = startOffset * (1f - value)
                }
                dragOffset.value = Offset.Zero
            }
    }

    // At 73 percent sensitivity the multiplier is 1; it ranges from 1.73 at 0 to 0.73 at 100.
    val sensitivityFactor = (173f - Settings.shared.swipeSensitivity) / 100f
    val swipeThreshold = with(LocalDensity.current) { 100.dp.toPx() } * sensitivityFactor

    val marqueeModifier = rememberTrackMarquee(song.id, miniPlayerActive, 10_000L)
    val arcAlpha =
        animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0.5f,
            label = "arcAlpha",
        )

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(
                    ExpressiveMiniPlayerHeight,
                ).then(
                    Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .padding(horizontal = ModernMiniPlayerHorizontalPadding),
                ).miniPlayerGestures(
                    layoutDirection = layoutDirection,
                    hapticManager = hapticManager,
                    dragOffset = dragOffset,
                    onDragStart = {
                        offsetResetJob?.cancel()
                        dragOffset.value = Offset.Zero
                    },
                    onResetDragOffset = ::resetDragOffset,
                    swipeThreshold = swipeThreshold,
                    canSkipNext = canSkipNext && !isListenTogetherGuest,
                    canSkipPrevious = canSkipPrevious && !isListenTogetherGuest,
                    onSkipNext = { playerConnection.skipToNext() },
                    onSkipPrevious = { playerConnection.skipToPrevious() },
                ),
    ) {
        ExpressiveMiniPlayer(
            song = song,
            isPlaying = isPlaying,
            isLoading = isPlaybackLoading && miniPlayerActive,
            active = miniPlayerActive,
            onTogglePlay = {
                hapticManager.perform(HapticEvent.PRESS)
                if (isListenTogetherGuest) {
                    playerConnection.setVolume(if (volume > 0.01f) 0f else 1f)
                } else {
                    playerConnection.togglePlayPause()
                }
            },
            onSkipNext = {
                hapticManager.perform(HapticEvent.PRESS)
                playerConnection.skipToNext()
            },
            onSkipPrevious = { playerConnection.skipToPrevious() },
            onExpand = {
                hapticManager.perform(HapticEvent.PRESS)
                onExpand()
            },
            canSkipNext = canSkipNext && !isListenTogetherGuest,
            canSkipPrevious = canSkipPrevious && !isListenTogetherGuest,
            playbackEnabled = true,
            swipeThresholdPx = swipeThreshold,
            isVisible = true,
            modifier =
                Modifier
                    .then(if (cardFocusRequester != null) Modifier.focusRequester(cardFocusRequester) else Modifier)
                    .graphicsLayer { translationX = dragOffset.value.x },
            onDpadExpand = {
                hapticManager.perform(HapticEvent.PRESS)
                onDpadExpand()
            },
            playbackActionLabel =
                if (isListenTogetherGuest) {
                    stringResource(
                        if (isMuted) Res.string.unmute else Res.string.mute,
                    )
                } else {
                    null
                },
            playbackActionIcon =
                if (isListenTogetherGuest) {
                    if (isMuted) MetrolistIcons.AutoMirrored.Filled.VolumeOff else MetrolistIcons.AutoMirrored.Filled.VolumeUp
                } else {
                    null
                },
            swipeEnabled = false,
        )
    }
}

private fun Modifier.miniPlayerGestures(
    layoutDirection: LayoutDirection,
    hapticManager: MetrolistHaptics,
    dragOffset: MutableState<Offset>,
    onDragStart: () -> Unit,
    onResetDragOffset: () -> Unit,
    swipeThreshold: Float,
    canSkipNext: Boolean,
    canSkipPrevious: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) = pointerInput(layoutDirection, swipeThreshold, canSkipNext, canSkipPrevious) {
    var accumulatedX = 0f

    detectHorizontalDragGestures(
        onDragStart = {
            accumulatedX = 0f
            onDragStart()
        },
        onDragCancel = {
            onResetDragOffset()
        },
        onHorizontalDrag = { change, dragAmount ->
            val adjustedDragAmount =
                if (layoutDirection == LayoutDirection.Rtl) -dragAmount else dragAmount
            val tryingToSwipeRight = adjustedDragAmount > 0
            val tryingToSwipeLeft = adjustedDragAmount < 0
            val allowLeft = tryingToSwipeLeft && canSkipNext
            val allowRight = tryingToSwipeRight && canSkipPrevious

            val canReturnToCenter =
                (tryingToSwipeRight && !canSkipPrevious && dragOffset.value.x < 0) ||
                    (tryingToSwipeLeft && !canSkipNext && dragOffset.value.x > 0)

            if (allowLeft || allowRight || canReturnToCenter) {
                accumulatedX += adjustedDragAmount
                dragOffset.value = Offset(accumulatedX, 0f)
                change.consume()
            }
        },
        onDragEnd = {
            onHorizontalDragEnd(
                currentOffset = dragOffset.value.x,
                swipeThreshold = swipeThreshold,
                hapticManager = hapticManager,
                canSkipNext = canSkipNext,
                canSkipPrevious = canSkipPrevious,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
            )
            onResetDragOffset()
        },
    )
}

private fun onHorizontalDragEnd(
    currentOffset: Float,
    swipeThreshold: Float,
    hapticManager: MetrolistHaptics,
    canSkipNext: Boolean,
    canSkipPrevious: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) {
    if (currentOffset.absoluteValue > swipeThreshold) {
        if (currentOffset > 0 && canSkipPrevious) {
            Timber.tag("Haptics").d("Trigger MiniPlayer swipe previous")
            hapticManager.perform(HapticEvent.CONFIRM)
            onSkipPrevious()
        } else if (currentOffset < 0 && canSkipNext) {
            Timber.tag("Haptics").d("Trigger MiniPlayer swipe next")
            hapticManager.perform(HapticEvent.CONFIRM)
            onSkipNext()
        }
    }
}

