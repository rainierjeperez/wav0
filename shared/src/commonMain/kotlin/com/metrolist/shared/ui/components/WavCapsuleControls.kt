@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.icons.MetrolistIcons

/**
 * WAV0 playback controls: previous, play/pause and next inside one floating capsule.
 * The center button is a solid circle so play/pause stays the clearest target.
 */
@Composable
fun WavCapsuleControls(
    isPlaying: Boolean,
    isLoading: Boolean,
    playText: String,
    pauseText: String,
    previousText: String,
    nextText: String,
    onSkipPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
    playPauseFocusRequester: FocusRequester? = null,
    maxWidth: Dp = 300.dp,
    height: Dp = 76.dp,
) {
    // Every button keeps its proportion to the capsule.
    val scale = height / 76.dp
    val darkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val capsuleColor = if (darkSurface) Color(0xFF1A1A1A) else Color(0xFFEDEDED)
    val sideColor = if (darkSurface) Color.White else Color.Black
    val centerColor = if (darkSurface) Color.White else Color.Black
    val centerContent = if (darkSurface) Color.Black else Color.White

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier =
                Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(height / 2))
                    .background(capsuleColor)
                    .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CapsuleButton(
                icon = MetrolistIcons.Rounded.SkipPrevious,
                description = previousText,
                tint = sideColor,
                size = 56.dp * scale,
                iconSize = 34.dp * scale,
                onClick = onSkipPrevious,
            )
            val playInteraction = remember { MutableInteractionSource() }
            val pressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = if (pressed) 0.9f else 1f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
                label = "capsulePlayScale",
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(60.dp * scale)
                        .scale(playScale)
                        .clip(CircleShape)
                        .background(centerColor)
                        .then(playPauseFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onTogglePlay,
                        ),
            ) {
                if (isLoading) {
                    LoadingIndicator(modifier = Modifier.size(30.dp), color = centerContent)
                } else {
                    Icon(
                        imageVector = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) pauseText else playText,
                        tint = centerContent,
                        modifier = Modifier.size(34.dp * scale),
                    )
                }
            }
            CapsuleButton(
                icon = MetrolistIcons.Rounded.SkipNext,
                description = nextText,
                tint = sideColor,
                size = 56.dp * scale,
                iconSize = 34.dp * scale,
                onClick = onSkipNext,
            )
        }
    }
}

@Composable
private fun CapsuleButton(
    icon: ImageVector,
    description: String,
    tint: Color,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "capsuleSideScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(iconSize))
    }
}
