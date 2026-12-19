/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.player

import androidx.compose.animation.core.snap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.expand
import com.metrolist.shared.generated.resources.local
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.lyrics_auto_scroll_btn
import com.metrolist.shared.generated.resources.lyrics_not_found
import com.metrolist.shared.generated.resources.lyrics_provided_by
import com.metrolist.shared.generated.resources.more_lyrics_options
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.small_album_art
import com.metrolist.shared.generated.resources.song
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.video
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.lyricsCuratorUrl
import com.metrolist.shared.model.lyricsProviderUrl
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.playback.PlaybackSeekSource
import com.metrolist.shared.repository.isLocalLyricsProvider
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.ExplicitBadge
import com.metrolist.shared.ui.components.PlayerConnectedButtonGroup
import com.metrolist.shared.ui.components.PlayerLikeShareButtons
import com.metrolist.shared.ui.components.PlayerPrimaryControls
import com.metrolist.shared.ui.components.hasPreviousTrack
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.ActiveLyricsLineContent
import com.metrolist.shared.ui.components.lyrics.LocalCompactPlayerLyrics
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.components.lyrics.LyricsView
import com.metrolist.shared.ui.components.lyrics.contextLyricsText
import com.metrolist.shared.ui.components.lyrics.rememberCaptionLyricsPositionState
import com.metrolist.shared.ui.components.lyrics.resolveLyricsTextColor
import com.metrolist.shared.ui.components.nextArtworkUrl
import com.metrolist.shared.ui.components.playerAccentContainerColor
import com.metrolist.shared.ui.components.playerControlBlend
import com.metrolist.shared.ui.components.playerControlContentColor
import com.metrolist.shared.ui.components.playerInactiveControlContainerColor
import com.metrolist.shared.ui.components.playerOnAccentContentColor
import com.metrolist.shared.ui.components.previousArtworkUrl
import com.metrolist.shared.ui.components.rememberTrackMarquee
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.components.WavCapsuleControls
import com.metrolist.shared.ui.components.nextQueueItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.theme.ComponentShapes
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.viewmodels.PlayerViewModel
import org.jetbrains.compose.resources.stringResource

/** Mandatory gesture insets persist with hidden system bars and would shift centered content upward. */
@Composable
private fun Modifier.landscapePlayerInsets(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing)

@Composable
private fun LandscapePlayerCollapseButton(
    buttonSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(shape = CircleShape),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor =
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                contentColor =
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            ),
        modifier =
            modifier
                .size(buttonSize)
                .then(Modifier.playerControlBlend()),
    ) {
        Icon(
            imageVector = MetrolistIcons.Default.Close,
            contentDescription = stringResource(Res.string.close),
            modifier = Modifier.size(24.dp),
        )
    }
}

private val LandscapeRightPaneStartGap = 24.dp
private val LandscapeRightPaneEndGap = 32.dp
private val LandscapeOverlayTransportWidth = 160.dp

/** Hides neighboring landscape artwork; keep padding below the 32.dp pane gap. */
private val LandscapeArtworkSwipeEdgePadding = 24.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LandscapePlayerContent(
    viewModel: PlayerViewModel,
    artworkOverlay: @Composable (Modifier) -> Unit,
    onToggleFullscreen: (() -> Unit)?,
    adaptControlsToWidth: Boolean,
    canExpandLyrics: Boolean,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    currentSong: PlayerViewModel.SongUiModel?,
    replacementArtworkReady: Boolean,
    crossfadeNextArtworkUrl: String?,
    artworkCrossfadeProgress: () -> Float,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    textBackgroundColor: Color,
    sideButtonContainerColor: Color,
    sideButtonContentColor: Color,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToAlbum: (String) -> Unit,
    onShowLyricsMenu: () -> Unit,
    onOpenQueue: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    onIsLyricsVisibleChange: (Boolean) -> Unit,
    onShareSong: () -> Unit,
    onAltShareSong: ((onCopied: () -> Unit) -> Unit)? = null,
    onToggleLike: () -> Unit,
    isListenTogetherGuest: Boolean,
    artworkSwipeEnabled: Boolean,
    artworkSwipeSensitivity: Float,
    onArtworkSeek: (Long) -> Unit,
    seekFeedback: SeekFeedback?,
    seekFeedbackVisible: Boolean,
    playPauseFocusRequester: FocusRequester? = null,
    showVideoSurface: Boolean = false,
    prepareVideoSurface: Boolean = false,
    castState: CastState = CastState(),
    showVideoButton: Boolean = false,
    isVideoModeActive: Boolean = false,
    isVideoModeResolving: Boolean = false,
    usesFullscreenThumbnail: Boolean = false,
    usesCanvasThumbnail: Boolean = false,
    onClose: (() -> Unit)? = null,
    onOpenCast: () -> Unit = {},
    // WAV0: the side panel is open, or being dragged, beside this content.
    panelOpen: Boolean = false,
    openPanelGesture: Modifier = Modifier,
) {
    val repeatMode = uiState.repeatMode
    val isShuffleOn = uiState.isShuffleOn
    val controlsColor =
        textBackgroundColor
    val hapticManager = rememberMetrolistHaptics()
    val platform = LocalPlayerPlatform.current
    val lyricsExpanded = canExpandLyrics && uiState.isLyricsVisible && uiState.isLyricsExpanded
    val playerConnection = LocalPlayerSession.current
    val artworkSeekStepMs = Settings.shared.seekDurationSeconds * 1000L
    val isPlaybackLoading by viewModel.isPlaybackLoading.collectWhilePlayerActive()
    val volume by playerConnection?.volume?.collectWhilePlayerActive() ?: remember { mutableFloatStateOf(1f) }

    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize()
                .landscapePlayerInsets()
                .then(openPanelGesture),
    ) {
        val compactHeight = maxHeight < 520.dp
        val readingLyrics = LocalCompactPlayerLyrics.current
        // WAV0: a narrow window has no room for both halves beside the panel, so the controls take all of it.
        val controlsOnly =
            panelOpen && maxWidth < 560.dp && !uiState.isLyricsVisible && !showVideoSurface && !prepareVideoSurface
        // WAV0: in a half-width column the buttons go under the transport, so the title keeps the whole line.
        val buttonsBelow = panelOpen && !controlsOnly && !readingLyrics
        val controlWidth =
            when {
                readingLyrics -> (maxWidth * 0.4f).coerceAtLeast(268.dp).coerceAtMost(maxWidth / 2)
                controlsOnly -> maxWidth
                panelOpen -> maxWidth / 2
                else -> maxWidth * 0.45f
            }
        // Include the pane gaps and Vintage row padding when sizing the controls.
        val compactControlPane = adaptControlsToWidth && controlWidth < if (readingLyrics) 400.dp else 456.dp
        val paneStartGap = if (compactControlPane) 12.dp else LandscapeRightPaneStartGap
        val paneEndGap = if (compactControlPane) 16.dp else LandscapeRightPaneEndGap
        val compactControls = compactHeight || compactControlPane
        val primaryControlSize =
            if (readingLyrics) {
                48.dp
            } else if (compactControls) {
                64.dp
            } else {
                104.dp
            }
        val horizontalPadding = if (compactHeight) 16.dp else LandscapePlayerHorizontalPadding
        val verticalPadding = if (compactHeight) 8.dp else LandscapePlayerVerticalPadding
        val topButtonSize = if (compactHeight) 36.dp else 40.dp
        // Phones keep cast and the audio/video switch in the player menu; only TV has room for the switch on top.
        // Only the TV audio/video switcher sits above the controls.
        val controlsTopPadding =
            0.dp
        val rightPaneWidth = controlWidth - paneStartGap - paneEndGap
        val roomyControls = !compactHeight && !panelOpen && !readingLyrics && rightPaneWidth >= 400.dp
        val showsSmallArtwork =
            currentSong?.displayThumbnail != null &&
                (uiState.isLyricsVisible || (controlsOnly && !usesFullscreenThumbnail && !usesCanvasThumbnail))

        val overflowButton: @Composable () -> Unit = {
            FilledIconButton(
                onClick = {
                    hapticManager.perform(HapticEvent.PRESS)
                    onShowPlayerMenu()
                },
                shapes = IconButtonDefaults.shapes(shape = CircleShape),
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = playerInactiveControlContainerColor(),
                        contentColor = playerControlContentColor(),
                    ),
                modifier =
                    Modifier
                        .size(if (compactHeight) 36.dp else 40.dp)
                        .navigationPopupSource()
                        .playerControlBlend(),
            ) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = stringResource(Res.string.more_options),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        val buttonGroup: @Composable (Modifier) -> Unit = { modifier ->
            PlayerConnectedButtonGroup(
                onQueueClick = onOpenQueue,
                onLyricsClick = {
                    hapticManager.perform(HapticEvent.PRESS)
                    onIsLyricsVisibleChange(!uiState.isLyricsVisible)
                },
                isLyricsActive = uiState.isLyricsVisible,
                isLyricsAvailable = !(uiState.lyricsUnavailable && uiState.lyrics.isEmpty()),
                isQueueActive = false,
                modifier = modifier,
                compact = compactHeight,
                volume = volume,
                onVolumeChange = { newVolume -> playerConnection?.setVolume(newVolume) },
                onShuffleClick =
                    if (!isListenTogetherGuest) {
                        {
                            hapticManager.toggle(!isShuffleOn)
                            viewModel.toggleShuffle()
                        }
                    } else {
                        null
                    },
                isShuffled = isShuffleOn,
                onRepeatClick =
                    {
                        hapticManager.perform(HapticEvent.PRESS)
                        viewModel.toggleRepeat()
                    }.takeUnless { isListenTogetherGuest },
                repeatMode =
                    when (repeatMode) {
                        1 -> RepeatMode.ONE
                        2 -> RepeatMode.ALL
                        else -> RepeatMode.OFF
                    },
                touchTarget = if (compactHeight) 36.dp else 40.dp,
            )
        }
        // Title, artist and small transport placed over the canvas or the cover beside fullscreen lyrics.
        val overlayNowPlaying: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (currentSong?.isExplicit == true) {
                        ExplicitBadge(Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = currentSong?.title ?: stringResource(Res.string.unknown),
                        style = if (compactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier.clickable(enabled = currentSong?.albumId != null) {
                                currentSong?.albumId?.let(onNavigateToAlbum)
                            },
                    )
                }
                PlayerArtistLine(
                    artists = currentSong?.artists,
                    onNavigateToArtist = onNavigateToArtist,
                    iterations = if (LocalPlayerContentActive.current) 1 else 0,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).padding(vertical = 2.dp),
                )
                if (!isListenTogetherGuest) {
                    Spacer(Modifier.height(8.dp))
                    PlayerPrimaryControls(
                        isPlaying = isPlaying,
                        isLoading = isPlaybackLoading && LocalPlayerContentActive.current,
                        playText = stringResource(Res.string.play),
                        pauseText = stringResource(Res.string.pause),
                        onSkipPrevious = {
                            hapticManager.perform(HapticEvent.PRESS)
                            viewModel.previous()
                        },
                        onTogglePlay = viewModel::togglePlayPause,
                        onSkipNext = {
                            hapticManager.perform(HapticEvent.PRESS)
                            viewModel.next()
                        },
                        showLabels = false,
                        sideButtonContainerColor = Color.Transparent,
                        sideButtonContentColor = Color.White,
                        useRoundedRect = Settings.shared.useRoundedRectPlayButton,
                        buttonHeight = 40.dp,
                        modifier = Modifier.width(LandscapeOverlayTransportWidth),
                    )
                }
            }
        }
        val nextItem = uiState.nextQueueItem()
        // WAV0: beside the open panel the controls rest at the bottom instead of floating in the middle.
        val controlsBias by animateFloatAsState(if (panelOpen && !readingLyrics) 1f else 0f, label = "controlsPosition")
        val bottomBarAlpha by animateFloatAsState(if (panelOpen) 0f else 1f, label = "nextSongBar")
        val bottomControls: @Composable () -> Unit = {
            // WAV0: shows the next song and opens the panel. It keeps its space while the panel is open.
            Box(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = bottomBarAlpha }
                    .clickable(
                        enabled = !panelOpen,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            hapticManager.perform(HapticEvent.PRESS)
                            onOpenQueue()
                        },
                    ),
            ) {
                if (nextItem != null) {
                    WavNextSongBar(
                        title = nextItem.title,
                        artists = nextItem.artists,
                        thumbnailUrl = nextItem.thumbnail,
                        compact = compactHeight || readingLyrics,
                    )
                } else {
                    WavSwipeHint()
                }
            }
        }
        val actionButtons: @Composable () -> Unit = {
            // WAV0: same buttons as portrait: lyrics and star, no share.
            PlayerActionRow(
                isLyricsVisible = uiState.isLyricsVisible,
                isLyricsExpanded = uiState.isLyricsExpanded,
                onToggleLyricsExpanded = {
                    hapticManager.perform(HapticEvent.PRESS)
                    viewModel.setLyricsExpanded(!uiState.isLyricsExpanded)
                },
                onShowLyricsMenu = onShowLyricsMenu,
                isLiked = isLiked,
                onLikeClick = {
                    hapticManager.toggle(!isLiked)
                    onToggleLike()
                },
                onShareClick = {
                    hapticManager.toggle(!uiState.isLyricsVisible)
                    onIsLyricsVisibleChange(!uiState.isLyricsVisible)
                },
                shareIcon = MetrolistIcons.Outlined.Lyrics,
                shareLabel = stringResource(Res.string.lyrics),
                shareDimmed = !uiState.isLyricsLoading && uiState.lyrics.isEmpty(),
            )
        }

        onClose?.let { close ->
            LandscapePlayerCollapseButton(
                buttonSize = topButtonSize,
                onClick = {
                    hapticManager.perform(HapticEvent.PRESS)
                    close()
                },
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = horizontalPadding, top = verticalPadding)
                        .zIndex(1f),
            )
        }

        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(vertical = verticalPadding)
                    .focusGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!controlsOnly) BoxWithConstraints(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = if (readingLyrics) 8.dp else horizontalPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Overlay layouts keep the fullscreen toggle beside the title or on the cover.
                    if (canExpandLyrics && uiState.isLyricsVisible) {
                        FilledIconButton(
                            onClick = {
                                hapticManager.perform(HapticEvent.PRESS)
                                viewModel.setLyricsExpanded(!lyricsExpanded)
                            },
                            modifier = Modifier.align(Alignment.End).playerControlBlend(),
                            colors =
                                IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = textBackgroundColor,
                                ),
                        ) {
                            Icon(
                                if (lyricsExpanded) MetrolistIcons.Default.FullscreenExit else MetrolistIcons.Default.Fullscreen,
                                contentDescription = stringResource(if (lyricsExpanded) Res.string.collapse else Res.string.expand),
                            )
                        }
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val artworkSize = minOf(maxHeight, maxWidth)
                        // Limit swipes to the artwork lane in landscape.
                        val artworkSwipeEdgePadding =
                            if (usesFullscreenThumbnail || usesCanvasThumbnail) {
                                0.dp
                            } else {
                                minOf(
                                    LandscapeArtworkSwipeEdgePadding,
                                    ((maxWidth - artworkSize) / 2).coerceAtLeast(0.dp),
                                )
                            }
                        AnimatedContent(
                            targetState = uiState.isLyricsVisible,
                            // WAV0: the lyrics leave at once, so they never show over the cover.
                            transitionSpec = { fadeIn() togetherWith if (targetState) fadeOut() else fadeOut(snap()) },
                            label = "landscapeLyricsToggle",
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) { showLyrics ->
                            if (showLyrics) {
                                LyricsViewWithPosition(
                                    viewModel = viewModel,
                                    lyrics = uiState.lyrics,
                                    songwriters = uiState.lyricsSongwriters,
                                    agents = uiState.lyricsAgents,
                                    provider = uiState.lyricsProvider,
                                    timingOffsetMs = uiState.lyricsOffsetMs,
                                    onSeek = viewModel::seekToPosition,
                                    isLoading = uiState.isLyricsLoading,
                                    textColor = textBackgroundColor,
                                    isCasting = castState.isConnected,
                                    isBuffering = castState.isBuffering,
                                )
                            } else if (showVideoSurface || currentSong?.displayThumbnail != null) {
                                ArtworkSwipeBox(
                                    enabled = artworkSwipeEnabled,
                                    sensitivity = artworkSwipeSensitivity,
                                    canNavigatePrevious = uiState.hasPreviousTrack(),
                                    canNavigateNext = uiState.canSkipNext,
                                    previousArtworkUrl = uiState.previousArtworkUrl(),
                                    nextArtworkUrl = uiState.nextArtworkUrl(),
                                    trackKey =
                                        uiState.queueItems.getOrNull(uiState.currentQueueIndex)?.id?.let { id ->
                                            "$id#${uiState.queueEntryKeys.getOrNull(uiState.currentQueueIndex)}"
                                        },
                                    trackArtworkUrl = uiState.queueItems.getOrNull(uiState.currentQueueIndex)?.thumbnail,
                                    replacementArtworkReady = replacementArtworkReady,
                                    currentPositionFlow = viewModel.currentPosition,
                                    playbackTrackKey = viewModel::currentTrackKey,
                                    onPrevious = viewModel::previous,
                                    onNext = viewModel::next,
                                    swipeEdgePadding = artworkSwipeEdgePadding,
                                    modifier =
                                        (
                                            if (usesFullscreenThumbnail || usesCanvasThumbnail) {
                                                Modifier.fillMaxSize()
                                            } else {
                                                Modifier.requiredSize(
                                                    width = artworkSize + artworkSwipeEdgePadding * 2,
                                                    height = artworkSize,
                                                )
                                            }
                                        ).clipToBounds().artworkSeekGestures(
                                            seekEnabled = !isListenTogetherGuest,
                                            stepMs = artworkSeekStepMs,
                                            onTap = null,
                                            tapLabel = null,
                                            progressive = Settings.shared.seekExtraSeconds,
                                            onSeek = onArtworkSeek,
                                        ),
                                    overlay = {
                                        SeekFeedbackOverlay(
                                            feedback = seekFeedback,
                                            visible = seekFeedbackVisible,
                                        )
                                    },
                                    adjacentArtwork = { url ->
                                        AsyncImage(
                                            url = url,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier =
                                                if (usesFullscreenThumbnail || usesCanvasThumbnail) {
                                                    Modifier.fillMaxSize()
                                                } else {
                                                    Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(PlayerArtworkCornerRadius))
                                                },
                                        )
                                    },
                                ) {
                                    if (!showVideoSurface && !usesFullscreenThumbnail && !usesCanvasThumbnail) {
                                        CrossfadeArtwork(
                                            animate = LocalPlayerContentActive.current,
                                            currentUrl = requireNotNull(currentSong?.displayThumbnail),
                                            nextUrl = crossfadeNextArtworkUrl,
                                            progress = artworkCrossfadeProgress,
                                            contentDescription = stringResource(Res.string.album_art),
                                            modifier =
                                                Modifier
                                                    .requiredSize(artworkSize)
                                                    .clip(RoundedCornerShape(PlayerArtworkCornerRadius)),
                                            contentScale = ContentScale.Crop,
                                        )
                                        artworkOverlay(
                                            Modifier.requiredSize(artworkSize).clip(RoundedCornerShape(PlayerArtworkCornerRadius)),
                                        )
                                    }
                                    if (showVideoSurface || prepareVideoSurface) {
                                        platform.MusicVideoSurface(
                                            modifier = Modifier.requiredSize(artworkSize),
                                            cornerRadius = PlayerArtworkCornerRadius,
                                            fillContainer = true,
                                            showControls = showVideoSurface,
                                            showPlaceholder = showVideoSurface,
                                            onFullscreenClick = onToggleFullscreen,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(visible = uiState.isLyricsVisible && showLyricsOffsetEditor) {
                        LyricsOffsetEditor(
                            offsetMs = uiState.lyricsOffsetMs,
                            onOffsetChange = onLyricsOffsetChange,
                            onDone = onDoneLyricsOffset,
                            contentColor = textBackgroundColor,
                        )
                    }
                }
            }

            if (lyricsExpanded) return@Row

            Column(
                modifier =
                    Modifier
                        .width(controlWidth)
                        .fillMaxHeight()
                        .padding(
                            start = paneStartGap,
                            end = paneEndGap,
                            top = controlsTopPadding,
                        ).focusGroup(),
            ) {
                val showCast = !isListenTogetherGuest && platform.supportsCasting && Settings.shared.isPlayerCastButtonVisible
                if (showVideoButton || showCast) {
                    LandscapeTopActions(
                        showVideoSwitch = showVideoButton,
                        isVideoModeActive = isVideoModeActive,
                        isVideoModeResolving = isVideoModeResolving,
                        onVideoModeChange = { video ->
                            hapticManager.perform(HapticEvent.PRESS)
                            playerConnection?.setVideoMode(video)
                        },
                        showCast = showCast,
                        isCasting = castState.isConnected,
                        onOpenCast = {
                            hapticManager.perform(HapticEvent.PRESS)
                            onOpenCast()
                        },
                        buttonSize = topButtonSize,
                        modifier = Modifier.fillMaxWidth().padding(bottom = if (compactHeight) 4.dp else 12.dp),
                    )
                }
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val contentHeight = maxHeight
                    val controlsScroll = rememberScrollState()
                    // WAV0: with nothing to scroll, vertical drags are left to the panel and the player.
                    val controlsScrollable by remember(controlsScroll) { derivedStateOf { controlsScroll.maxValue > 0 } }
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .verticalScrollWithDrag(controlsScroll, enabled = controlsScrollable)
                                .heightIn(min = contentHeight),
                        verticalArrangement = Arrangement.aligned(BiasAlignment.Vertical(controlsBias)),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (buttonsBelow && showsSmallArtwork && !compactHeight) {
                                CrossfadeArtwork(
                                    animate = LocalPlayerContentActive.current,
                                    currentUrl = currentSong?.displayThumbnail,
                                    nextUrl = crossfadeNextArtworkUrl,
                                    progress = artworkCrossfadeProgress,
                                    contentDescription = stringResource(Res.string.small_album_art),
                                    modifier = Modifier.size(72.dp).clip(ComponentShapes.SmallThumbnailShape),
                                    contentScale = ContentScale.Crop,
                                )
                                Spacer(Modifier.height(16.dp))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AnimatedVisibility(
                                    visible = showsSmallArtwork && !buttonsBelow,
                                    enter = expandHorizontally(clip = false) + fadeIn(),
                                    exit = shrinkHorizontally(clip = false) + fadeOut(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CrossfadeArtwork(
                                            animate = LocalPlayerContentActive.current,
                                            currentUrl = currentSong?.displayThumbnail,
                                            nextUrl = crossfadeNextArtworkUrl,
                                            progress = artworkCrossfadeProgress,
                                            contentDescription = stringResource(Res.string.small_album_art),
                                            modifier =
                                                Modifier
                                                    .size(48.dp)
                                                    .clip(ComponentShapes.SmallThumbnailShape),
                                            contentScale = ContentScale.Crop,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (currentSong?.isExplicit == true) {
                                            ExplicitBadge(Modifier.size(if (compactHeight) 16.dp else 18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Text(
                                            text = currentSong?.title ?: stringResource(Res.string.unknown),
                                            style =
                                                if (compactHeight) {
                                                    MaterialTheme.typography.titleLarge
                                                } else if (roomyControls && !uiState.isLyricsVisible) {
                                                    MaterialTheme.typography.headlineSmall.copy(fontSize = 32.sp, lineHeight = 40.sp)
                                                } else {
                                                    MaterialTheme.typography.headlineSmall
                                                },
                                            color = controlsColor,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier =
                                                Modifier
                                                    .weight(1f)
                                                    .clipToBounds()
                                                    .clickable(enabled = currentSong?.albumId != null) {
                                                        currentSong?.albumId?.let(onNavigateToAlbum)
                                                    }.then(
                                                        currentSong?.let { song ->
                                                            rememberTrackMarquee(
                                                                trackId = song.id,
                                                                enabled = LocalPlayerContentActive.current,
                                                                initialDelayMillis = 3000L,
                                                            )
                                                        } ?: Modifier,
                                                    ),
                                        )
                                    }
                                    PlayerArtistLine(
                                        artists = currentSong?.artists,
                                        onNavigateToArtist = onNavigateToArtist,
                                        iterations = if (LocalPlayerContentActive.current) 1 else 0,
                                        style =
                                            if (compactHeight) {
                                                MaterialTheme.typography.bodyMedium
                                            } else {
                                                MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 18.sp,
                                                )
                                            },
                                        color = controlsColor.copy(alpha = 0.9f),
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .padding(vertical = 4.dp),
                                    )
                                }

                                if (!buttonsBelow) {
                                    Spacer(modifier = Modifier.width(12.dp))
                                    actionButtons()
                                }
                            }
                        }

                        val progressAndControls: @Composable ColumnScope.() -> Unit = {
                            Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else if (roomyControls) 28.dp else 16.dp))

                            PlayerProgressSlider(
                                viewModel = viewModel,
                                duration = duration,
                                isPlaying = isPlaying,
                                textBackgroundColor = controlsColor,
                                canSeek = !isListenTogetherGuest,
                                isCasting = castState.isConnected,
                                songId = currentSong?.id,
                                timerTextStyle = MaterialTheme.typography.labelLarge,
                                isLive = uiState.isLive,
                            )

                            Spacer(Modifier.height(if (compactHeight) 12.dp else if (roomyControls) 32.dp else 24.dp))

                            Box(Modifier.fillMaxWidth()) {
                                if (!isListenTogetherGuest) {
                                    when {

                                        else -> {
                                            WavCapsuleControls(
                                                isPlaying = isPlaying,
                                                isLoading = isPlaybackLoading && LocalPlayerContentActive.current,
                                                playText = stringResource(Res.string.play),
                                                pauseText = stringResource(Res.string.pause),
                                                previousText = stringResource(Res.string.previous),
                                                nextText = stringResource(Res.string.next),
                                                onSkipPrevious = {
                                                    hapticManager.perform(HapticEvent.PRESS)
                                                    viewModel.previous()
                                                },
                                                onTogglePlay = { viewModel.togglePlayPause() },
                                                onSkipNext = {
                                                    hapticManager.perform(HapticEvent.PRESS)
                                                    viewModel.next()
                                                },
                                                playPauseFocusRequester = playPauseFocusRequester,
                                                modifier = Modifier.fillMaxWidth(),
                                                maxWidth = if (readingLyrics) 300.dp else 560.dp,
                                                height =
                                                    when {
                                                        compactHeight && buttonsBelow -> 56.dp
                                                        compactHeight -> 64.dp
                                                        roomyControls -> 92.dp
                                                        else -> 76.dp
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        progressAndControls()
                        if (buttonsBelow) {
                            Spacer(Modifier.height(if (compactHeight) 8.dp else 20.dp))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { actionButtons() }
                        }
                        if (readingLyrics) {
                            Spacer(Modifier.height(12.dp))
                            bottomControls()
                        }
                    }
                }

                if (!readingLyrics) bottomControls()
            }
        }

    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerActionRow(
    isLyricsVisible: Boolean,
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    onShowLyricsMenu: () -> Unit,
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
    onAltShareClick: ((onCopied: () -> Unit) -> Unit)? = null,
    shareIcon: ImageVector = MetrolistIcons.Outlined.Share,
    shareLabel: String? = null,
    shareDimmed: Boolean = false,
) {
    if (isLyricsVisible) {
        // WAV0: on phones the first button closes the lyrics (it is the same lyrics button,
        // shown highlighted); the full-screen lyrics come from dragging the lyrics instead.
        val lyricsDescription = stringResource(Res.string.lyrics)
        val colors =
            // Match the share button these replace while lyrics are visible.
            FilledTonalToggleButtonDefaults.colors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContainerColor = Color.White,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                checkedContentColor = Color.Black,
            )
        val expandDescription = stringResource(Res.string.expand)
        val collapseDescription = stringResource(Res.string.collapse)
        val moreLyricsOptionsDescription = stringResource(Res.string.more_lyrics_options)
        val expandInteractionSource = remember { MutableInteractionSource() }
        val menuInteractionSource = remember { MutableInteractionSource() }

        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.height(40.dp).playerControlBlend(),
        ) {
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = true,
                        onCheckedChange = { onShareClick()},
                        shapes = staticConnectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = colors,
                        interactionSource = expandInteractionSource,
                        modifier =
                            Modifier
                                .animateWidth(expandInteractionSource, 12.dp)
                                .size(width = 48.dp, height = 40.dp)
                                .semantics {
                                    contentDescription =
                                        when {
                                            true -> lyricsDescription
                                            isLyricsExpanded -> collapseDescription
                                            else -> expandDescription
                                        }
                                },
                    ) {
                        Icon(
                            when {
                                true -> shareIcon
                                isLyricsExpanded -> MetrolistIcons.Default.FullscreenExit
                                else -> MetrolistIcons.Default.Fullscreen
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isLyricsExpanded) MetrolistIcons.Default.FullscreenExit else MetrolistIcons.Default.Fullscreen,
                                contentDescription = null,
                            )
                        },
                        text = { Text(stringResource(if (isLyricsExpanded) Res.string.collapse else Res.string.expand)) },
                        onClick = {
                            onToggleLyricsExpanded()
                            menuState.dismiss()
                        },
                    )
                },
            )
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = false,
                        onCheckedChange = { onShowLyricsMenu() },
                        shapes = staticConnectedTrailingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = colors,
                        interactionSource = menuInteractionSource,
                        modifier =
                            Modifier
                                .animateWidth(menuInteractionSource, 12.dp)
                                .size(width = 48.dp, height = 40.dp)
                                .semantics { contentDescription = moreLyricsOptionsDescription }
                                .navigationPopupSource(),
                    ) {
                        Icon(
                            MetrolistIcons.Default.MoreHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        modifier = Modifier.navigationPopupSource(),
                        leadingIcon = { Icon(MetrolistIcons.Default.MoreHoriz, contentDescription = null) },
                        text = { Text(moreLyricsOptionsDescription) },
                        onClick = {
                            onShowLyricsMenu()
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    } else {
        PlayerLikeShareButtons(
            isLiked = isLiked,
            onLikeClick = onLikeClick,
            onShareClick = onShareClick,
            onAltShareClick = onAltShareClick,
            groupHeight = 40.dp,
            buttonWidth = 48.dp,
            iconSize = 20.dp,
            modifier = modifier,
            shareIcon = shareIcon,
            shareLabel = shareLabel,
            shareDimmed = shareDimmed,
        )
    }
}

@Composable
internal fun LyricsViewWithPosition(
    viewModel: PlayerViewModel,
    lyrics: List<LyricsEntry>,
    songwriters: List<String> = emptyList(),
    agents: Map<String, AgentInfo> = emptyMap(),
    provider: String?,
    timingOffsetMs: Int,
    onSeek: (Long, PlaybackSeekSource) -> Unit,
    isLoading: Boolean,
    textColor: Color,
    isCasting: Boolean,
    isBuffering: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectWhilePlayerActive(LocalPlayerPositionActive.current)
    val shareLyrics = LocalPlayerPlatform.current.lyricsShareAction(viewModel)
    val displayedProvider = if (isLocalLyricsProvider(provider)) stringResource(Res.string.local) else provider
    val providedByText = displayedProvider?.let { stringResource(Res.string.lyrics_provided_by, it) }

    LyricsView(
        noLyricsText = stringResource(Res.string.lyrics_not_found),
        textSizeMultiplier = if (LocalCompactPlayerLyrics.current) 0.9f else 1f,
        translationProgress = uiState.lyricsTranslationProgress,
        autoScrollText = stringResource(Res.string.lyrics_auto_scroll_btn),
        onShareSelection = shareLyrics,
        lyricsProvidedBy = { providerName -> providedByText?.takeIf { providerName == displayedProvider } ?: providerName },
        lyrics = lyrics,
        songwriters = songwriters,
        agents = agents,
        provider = displayedProvider,
        providerUrl = lyricsProviderUrl(provider, uiState.lyricsMeta?.sourceId, uiState.lyricsMeta?.lyricSource),
        lyricsMeta = uiState.lyricsMeta,
        lyricsCuratorUrl = lyricsCuratorUrl(provider, uiState.lyricsMeta?.lyricsCuratorId, uiState.lyricsMeta?.lyricSource),
        currentPositionFlow = viewModel.currentPosition,
        positionReader = viewModel::currentPositionMs,
        playbackSpeed = viewModel.playbackSpeed.collectAsState().value,
        timingOffsetMs = timingOffsetMs,
        lyricsRetimed = uiState.mvLyricsRetimed,
        isPlaying = uiState.isPlaying,
        isVisible = LocalPlayerPositionActive.current,
        // WAV0: going back to the current line also brings back the controls and the system bars.
        onReturnToCurrentLine = { viewModel.setLyricsExpanded(false) },
        onSeek = onSeek,
        isLoading = isLoading,
        textColor = textColor,
        songId = uiState.currentSong?.id,
        isCasting = isCasting,
        isBuffering = isBuffering,
        modifier = modifier,
    )
}

@Composable
internal fun ActiveLyricsLine(
    viewModel: PlayerViewModel,
    lyrics: List<LyricsEntry>,
    songId: String?,
    timingOffsetMs: Int,
    isPlaying: Boolean,
    showLyrics: Boolean,
    textColor: Color,
    isCasting: Boolean,
    isBuffering: Boolean = false,
    hasBackground: Boolean = false,
    // Fills the height it is given, adding context lines as they fit.
    fillHeight: Boolean = false,
    onVisibleChange: (Boolean) -> Unit = {},
    onActiveHeightChanged: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!showLyrics || !LyricsUtils.hasPlaybackTiming(lyrics)) return
    val lyricsPositionState =
        rememberCaptionLyricsPositionState(
            lyrics = lyrics,
            currentPositionFlow = viewModel.currentPosition,
            positionReader = viewModel::currentPositionMs,
            playbackSpeed = viewModel.playbackSpeed.collectAsState().value,
            isPlaying = isPlaying,
            enabled = LocalPlayerPositionActive.current,
            songId = songId,
            timingOffsetMs = timingOffsetMs,
            isCasting = isCasting,
            isBuffering = isBuffering,
            finalLineDurationMs = LyricsUtils.FINAL_DYNAMIC_LINE_DURATION_MS,
        )

    val currentLineIndex by remember(lyrics, lyricsPositionState) {
        derivedStateOf(structuralEqualityPolicy()) { LyricsUtils.findCurrentLineIndex(lyrics, lyricsPositionState.value) }
    }
    val currentLine = lyrics.getOrNull(currentLineIndex)
    val nextLine = lyrics.getOrNull(currentLineIndex + 1)
    // The context lines skip background vocals and blank instrumental markers.
    val previousSungLine =
        remember(lyrics, currentLineIndex) {
            lyrics.take(currentLineIndex.coerceAtLeast(0)).lastOrNull { !it.isBackground && it.text.isNotBlank() }
        }
    val nextSungLine =
        remember(lyrics, currentLineIndex) {
            lyrics.asSequence().drop(currentLineIndex + 1).firstOrNull { !it.isBackground && it.text.isNotBlank() }
        }

    val lineEndTime =
        currentLine?.let {
            LyricsUtils
                .getLineEndTime(it, nextLine, LyricsUtils.FINAL_DYNAMIC_LINE_DURATION_MS)
        } ?: 0L

    val hasVisibleLine = currentLine != null && (!fillHeight || currentLine.text.isNotBlank())
    val isVisible by remember(lyrics, currentLineIndex, currentLine, nextLine, lineEndTime, lyricsPositionState, hasVisibleLine) {
        derivedStateOf(structuralEqualityPolicy()) {
            val lyricsPosition = lyricsPositionState.value
            val inSignificantGap =
                currentLine != null &&
                    nextLine != null &&
                    lyricsPosition > lineEndTime &&
                    (nextLine.time - lineEndTime) > 5000L
            val afterLastLine = currentLine != null && nextLine == null && lyricsPosition > lineEndTime + 2000L
            val isBeforeFirstLine =
                currentLineIndex == -1 &&
                    (lyrics.firstOrNull()?.time ?: 0L) > 5000L &&
                    lyricsPosition < (lyrics.firstOrNull()?.time ?: 0L)
            hasVisibleLine && !inSignificantGap && !afterLastLine && !isBeforeFirstLine
        }
    }
    val currentOnVisibleChange by rememberUpdatedState(onVisibleChange)
    LaunchedEffect(isVisible) { currentOnVisibleChange(isVisible) }

    AnimatedVisibility(
        visible = isVisible,
        // A filled block keeps its size; its text fades in once the caller has moved the artwork back.
        enter = if (fillHeight) fadeIn(tween(300, delayMillis = 300)) else expandVertically() + fadeIn(),
        exit = if (fillHeight) fadeOut(tween(200)) else shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        BoxWithConstraints(
            modifier =
                Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val style =
                MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = LyricsUtils.textAlignment(Settings.shared.activeLyricsTextPosition),
                    // Keeps the boxless line readable over bright artwork.
                    shadow = if (hasBackground) Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 2f), blurRadius = 12f) else null,
                )
            val lineHeight = with(LocalDensity.current) { style.lineHeight.toDp() }
            val reservedLineHeight = lineHeight * 2
            val lyricsContent = @Composable {
                AnimatedContent(
                    targetState = currentLine to lineEndTime,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400)))
                            .using(null)
                    },
                    contentAlignment = Alignment.Center,
                    label = "activeLyricLineSwitch",
                    modifier =
                        Modifier
                            .sizeIn(minHeight = reservedLineHeight)
                            .then(if (fillHeight) Modifier.onSizeChanged { onActiveHeightChanged(it.height) } else Modifier)
                            .wrapContentHeight(Alignment.CenterVertically),
                ) { (line, displayedLineEndTime) ->
                    if (line != null) {
                        val isActive by remember(line, displayedLineEndTime, lyricsPositionState) {
                            derivedStateOf(structuralEqualityPolicy()) { lyricsPositionState.value in line.time..displayedLineEndTime }
                        }
                        ActiveLyricsLineContent(
                            entry = line,
                            isActive = isActive,
                            positionProvider = { lyricsPositionState.value },
                            lineEndTimeMs = displayedLineEndTime,
                            isPlaying = isPlaying,
                            // WAV0: the line over the cover takes the cover's colour too, like the full lyrics.
                            textColor = resolveLyricsTextColor(textColor),
                            useFixedTone = false,
                            lyricStyle = style,
                            textMeasurer = rememberTextMeasurer(),
                            maxLines = 2,
                            alignment = LyricsUtils.textAlignment(Settings.shared.activeLyricsTextPosition),
                            fillWidth = !hasBackground,
                            mainLineOnly = hasBackground,
                        )
                    }
                }
            }
            val contextLineContent = @Composable { contextLine: LyricsEntry?, alpha: Float ->
                AnimatedContent(
                    targetState = contextLine,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(400)) togetherWith fadeOut(animationSpec = tween(400)))
                            .using(null)
                    },
                    contentAlignment = Alignment.Center,
                    label = "contextLyricLineSwitch",
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = lineHeight),
                ) { line ->
                    if (line != null) {
                        Text(
                            text = contextLyricsText(line),
                            style = style.copy(fontWeight = FontWeight.Medium),
                            color = resolveLyricsTextColor(textColor).copy(alpha = alpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            when {
                fillHeight -> {
                    Layout(
                        contents =
                            listOf(
                                lyricsContent,
                                { if (nextSungLine != null) contextLineContent(nextSungLine, 0.5f) },
                                { if (previousSungLine != null) contextLineContent(previousSungLine, 0.35f) },
                            ),
                    ) { (active, next, previous), constraints ->
                        // The artwork reservation needs the full verse, including secondary text.
                        val naturalConstraints = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
                        val activeLine = active.single().measure(naturalConstraints)
                        val spacing = ActiveLyricsLineSpacing.roundToPx()
                        var remainingHeight = constraints.maxHeight - activeLine.height
                        val nextLine = next.singleOrNull()?.measure(naturalConstraints)?.takeIf { it.height + spacing <= remainingHeight }
                        remainingHeight -= nextLine?.let { it.height + spacing } ?: 0
                        val previousLine =
                            previous.singleOrNull()?.measure(naturalConstraints)?.takeIf {
                                (next.isEmpty() || nextLine != null) && it.height + spacing <= remainingHeight
                            }
                        val lines = listOfNotNull(previousLine, activeLine, nextLine)
                        val contentHeight = lines.sumOf { it.height } + spacing * (lines.size - 1)
                        val width = constraints.maxWidth
                        val height = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
                        layout(width, height) {
                            var y = 0
                            lines.forEach { line ->
                                line.placeRelative((width - line.width) / 2, y)
                                y += line.height + spacing
                            }
                        }
                    }
                }

                hasBackground -> {
                    Box(modifier = Modifier.padding(horizontal = 24.dp)) { lyricsContent() }
                }

                else -> {
                    lyricsContent()
                }
            }
        }
    }
}

private val ActiveLyricsLineSpacing = 4.dp

/** Height of [ActiveLyricsLine] with only its two-line active slot. */
@Composable
internal fun activeLyricsMinHeight(): Dp {
    val lineHeight = MaterialTheme.typography.titleMedium.lineHeight
    return 16.dp + with(LocalDensity.current) { lineHeight.toDp() } * 2
}

/** Measures the content with [space] less height than offered, leaving it for later siblings. */
internal fun Modifier.leaveVerticalSpace(space: Dp): Modifier =
    layout { measurable, constraints ->
        val maxHeight =
            if (constraints.hasBoundedHeight) {
                (constraints.maxHeight - space.roundToPx()).coerceAtLeast(constraints.minHeight)
            } else {
                constraints.maxHeight
            }
        val placeable = measurable.measure(constraints.copy(maxHeight = maxHeight))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/** WAV0: the song/video switch and the cast button above the landscape controls, as in portrait. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LandscapeTopActions(
    showVideoSwitch: Boolean,
    isVideoModeActive: Boolean,
    isVideoModeResolving: Boolean,
    onVideoModeChange: (Boolean) -> Unit,
    showCast: Boolean,
    isCasting: Boolean,
    onOpenCast: () -> Unit,
    buttonSize: Dp,
    modifier: Modifier = Modifier,
) {
    val containerColor = playerInactiveControlContainerColor().copy(alpha = 0.8f)
    val contentColor = playerControlContentColor()
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showVideoSwitch) {
            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                listOf(false, true).forEach { video ->
                    val selected = video == isVideoModeActive
                    ToggleButton(
                        checked = selected,
                        enabled = !isVideoModeResolving,
                        onCheckedChange = { onVideoModeChange(video) },
                        shapes = if (video) staticConnectedTrailingButtonShapes() else staticConnectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors =
                            ToggleButtonDefaults.colors(
                                containerColor = containerColor,
                                contentColor = contentColor,
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = containerColor,
                                disabledContentColor = contentColor,
                            ),
                        modifier = Modifier.size(width = buttonSize + 6.dp, height = buttonSize).playerControlBlend(),
                    ) {
                        // While switching, the mode being loaded shows the progress.
                        if (isVideoModeResolving && !selected && LocalPlayerContentActive.current) {
                            LoadingIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.primary)
                        } else {
                            Icon(
                                imageVector =
                                    when {
                                        video && selected -> MetrolistIcons.Filled.SmartDisplay
                                        video -> MetrolistIcons.Outlined.SmartDisplay
                                        selected -> MetrolistIcons.Filled.Headphones
                                        else -> MetrolistIcons.Outlined.Headphones
                                    },
                                contentDescription = stringResource(if (video) Res.string.video else Res.string.song),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
        if (showCast) {
            FilledIconButton(
                onClick = onOpenCast,
                shapes = IconButtonDefaults.shapes(shape = CircleShape),
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isCasting) playerAccentContainerColor().copy(alpha = containerColor.alpha) else containerColor,
                        contentColor = if (isCasting) playerOnAccentContentColor() else contentColor,
                    ),
                modifier = Modifier.size(buttonSize).playerControlBlend(),
            ) {
                Icon(
                    imageVector = if (isCasting) MetrolistIcons.Filled.Cast else MetrolistIcons.Outlined.Cast,
                    contentDescription = stringResource(Res.string.cast),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
