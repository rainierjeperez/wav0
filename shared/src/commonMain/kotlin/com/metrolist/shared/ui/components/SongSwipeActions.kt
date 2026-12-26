package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * WAV0: swipe a song row right to add it to the queue, or left to give or take away its star.
 * The row always springs back; nothing is removed.
 */
@Composable
fun SongSwipeActions(
    song: SongItem,
    key: Any,
    onAddToQueue: ((SongItem) -> Unit)?,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val canQueue = enabled && onAddToQueue != null && !song.isUnavailable
    val canLike = enabled && !song.isLocal
    if (!canQueue && !canLike) {
        Box(modifier) { content() }
        return
    }
    val haptics = rememberMetrolistHaptics()
    val scope = rememberCoroutineScope()
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    val state =
        remember(key) {
            SwipeToDismissBoxState(
                initialValue = SwipeToDismissBoxValue.Settled,
                positionalThreshold = positionalThreshold,
            )
        }
    val thresholdReached = state.targetValue != SwipeToDismissBoxValue.Settled
    LaunchedEffect(thresholdReached) {
        if (thresholdReached) haptics.perform(HapticEvent.DRAG_SNAP)
    }
    val currentSong by rememberUpdatedState(song)
    val currentOnAddToQueue by rememberUpdatedState(onAddToQueue)
    // SwipeToDismissBox calls onDismiss again for every new lambda it receives before the row springs back,
    // so a recomposition would add the song several times.
    val onDismiss =
        remember(state, scope) {
            { value: SwipeToDismissBoxValue ->
                when (value) {
                    SwipeToDismissBoxValue.StartToEnd -> currentOnAddToQueue?.invoke(currentSong)
                    SwipeToDismissBoxValue.EndToStart -> SongLikeState.toggleLike(currentSong)
                    SwipeToDismissBoxValue.Settled -> Unit
                }
                scope.launch { state.reset() }
                Unit
            }
        }
    val isLiked = SongLikeState.isLiked(song.id)
    SwipeToDismissBox(
        state = state,
        modifier = modifier.clip(RoundedCornerShape(12.dp)),
        backgroundContent = {
            when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    Box(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.onSurface).padding(horizontal = 24.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = stringResource(Res.string.add_to_queue),
                            tint = MaterialTheme.colorScheme.surface,
                        )
                    }
                }

                SwipeToDismissBoxValue.EndToStart -> {
                    Box(
                        Modifier.fillMaxSize().background(WavStarGold).padding(horizontal = 24.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Icon(
                            if (isLiked) MetrolistIcons.Outlined.Star else MetrolistIcons.Filled.Star,
                            contentDescription = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
                            tint = Color.Black,
                        )
                    }
                }

                SwipeToDismissBoxValue.Settled -> {
                    Unit
                }
            }
        },
        enableDismissFromStartToEnd = canQueue,
        enableDismissFromEndToStart = canLike,
        onDismiss = onDismiss,
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.surface)) { content() }
    }
}
