package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** WAV0: the cover size a collection header uses inside the side pane; null outside it. */
val LocalWav0PaneCoverSize = compositionLocalOf<Dp?> { null }

/** WAV0: the action row a header in the side pane draws right under its details, above any description. */
val LocalWav0PaneActions = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** WAV0: how many lines of a description the side pane shows before "Show more". */
internal const val Wav0PaneDescriptionLines = 2

/** WAV0: the navigation bar takes this much more height while it is expanded under the mini player. */
private val ExpandedNavigationExtra = 72.dp

/** WAV0: title, artist, details, the action row and the spacing between them. */
private val PaneDetailsHeight = 210.dp

/** WAV0: below this cover size the header puts the cover beside the title instead of above it. */
internal val Wav0CompactPaneCover = 150.dp

/** WAV0: wider than tall, on a tablet or a phone turned sideways, splits a collection into two columns. */
fun wav0UsesTwoPanes(
    width: Dp,
    height: Dp,
): Boolean = width > height && width >= 560.dp

/**
 * WAV0: an album, playlist or mix in landscape. The cover, details and actions stay put in a column on the left while
 * only the songs on the right scroll. Narrow or upright screens keep the single list, with [list] filling the space.
 */
@Composable
fun Wav0CollectionPanes(
    wide: Boolean,
    maxWidth: Dp,
    maxHeight: Dp,
    contentPadding: PaddingValues,
    actions: (@Composable () -> Unit)? = null,
    pane: @Composable () -> Unit,
    list: @Composable BoxScope.() -> Unit,
) {
    if (!wide) {
        Box(Modifier.fillMaxSize(), content = list)
        return
    }
    val top = contentPadding.calculateTopPadding()
    val bottom = contentPadding.calculateBottomPadding()
    val paneWidth = (maxWidth * 0.42f).coerceIn(320.dp, 440.dp)
    // Size the cover so the details and actions fit above the mini player even while the navigation bar is expanded.
    val cover =
        minOf(
            paneWidth - CollectionHeaderHorizontalPadding * 2,
            maxHeight - top - bottom - ExpandedNavigationExtra - PaneDetailsHeight,
        )
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .width(paneWidth)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(top = top, bottom = bottom + 8.dp),
        ) {
            CompositionLocalProvider(
                LocalWav0PaneCoverSize provides cover.coerceAtLeast(96.dp),
                LocalWav0PaneActions provides actions,
            ) { pane() }
        }
        Box(Modifier.weight(1f).fillMaxHeight(), content = list)
    }
}
