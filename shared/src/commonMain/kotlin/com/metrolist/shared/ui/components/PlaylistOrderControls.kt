@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.allowsReordering
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveSelectionMenu
import com.metrolist.shared.ui.menu.trackPressPosition
import com.metrolist.shared.ui.tv.tvFocusHighlight

data class PlaylistOrderControlsText(
    val sortLabels: Map<PlaylistSongSort, String>,
    val sortOptions: String,
    val ascending: String,
    val descending: String,
    val reorder: String,
    val lock: String = reorder,
)

@Composable
fun PlaylistOrderControls(
    text: PlaylistOrderControlsText,
    sort: PlaylistSongSort,
    sortDirection: SortDirection,
    reorderMode: Boolean,
    canReorder: Boolean,
    onSortChange: (PlaylistSongSort) -> Unit,
    onSortDirectionChange: (SortDirection) -> Unit,
    onReorderModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // WAV0: compact icon controls that share one row with the collection's download and play actions.
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortMenuOffset by remember { mutableStateOf(IntOffset.Zero) }
    val focusManager = LocalFocusManager.current
    val idleTint = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.trackPressPosition { sortMenuOffset = it.round() }) {
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    sortMenuExpanded = true
                },
                enabled = !reorderMode,
                modifier =
                    Modifier
                        .tvFocusHighlight(CircleShape)
                        .menuAnchorSemantics(sortMenuExpanded),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    MetrolistIcons.Outlined.Sort,
                    contentDescription = text.sortOptions + ": " + text.sortLabels.getValue(sort),
                    tint = if (sort == PlaylistSongSort.ORIGINAL) idleTint else MaterialTheme.colorScheme.onSurface,
                )
            }
            ExpressiveSelectionMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
                anchorOffset = sortMenuOffset,
                options = text.sortLabels.keys.toList(),
                selectedOption = sort,
                optionLabel = { text.sortLabels.getValue(it) },
                onOptionSelected = { option -> onSortChange(option) },
            )
        }
        if (sort != PlaylistSongSort.ORIGINAL && !reorderMode) {
            IconButton(
                onClick = {
                    onSortDirectionChange(
                        if (sortDirection == SortDirection.ASCENDING) SortDirection.DESCENDING else SortDirection.ASCENDING,
                    )
                },
                modifier = Modifier.tvFocusHighlight(CircleShape),
                shapes = IconButtonDefaults.shapes(),
            ) {
                val rotation by animateFloatAsState(
                    targetValue = if (sortDirection == SortDirection.ASCENDING) 180f else 0f,
                    label = "Playlist sort direction icon rotation",
                )
                Icon(
                    imageVector = MetrolistIcons.Outlined.KeyboardArrowDown,
                    contentDescription = if (sortDirection == SortDirection.ASCENDING) text.descending else text.ascending,
                    modifier = Modifier.graphicsLayer { rotationZ = rotation },
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        if (canReorder) {
            IconButton(
                onClick = { onReorderModeChange(!reorderMode) },
                enabled = reorderMode || sort.allowsReordering(),
                modifier = Modifier.tvFocusHighlight(CircleShape).semantics { selected = reorderMode },
                shapes = IconButtonDefaults.shapes(),
                colors =
                    if (reorderMode) {
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.onSurface,
                            contentColor = MaterialTheme.colorScheme.surface,
                        )
                    } else {
                        IconButtonDefaults.iconButtonColors(contentColor = idleTint)
                    },
            ) {
                Icon(
                    if (reorderMode) MetrolistIcons.Filled.Check else MetrolistIcons.Outlined.SwapVert,
                    contentDescription = if (reorderMode) text.lock else text.reorder,
                )
            }
        }
    }
}
