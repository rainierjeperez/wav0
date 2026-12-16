@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.generated.resources.edit_playlist
import com.metrolist.shared.generated.resources.edit
import com.metrolist.shared.generated.resources.Res
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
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
    onEditDetails: (() -> Unit)? = null,
) {
    // WAV0: one pencil holds editing (title and cover), sorting and reordering.
    var menuExpanded by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortMenuOffset by remember { mutableStateOf(IntOffset.Zero) }
    val focusManager = LocalFocusManager.current
    Box(modifier.trackPressPosition { sortMenuOffset = it.round() }) {
        IconButton(
            onClick = {
                focusManager.clearFocus()
                if (reorderMode) onReorderModeChange(false) else menuExpanded = true
            },
            modifier =
                Modifier
                    .tvFocusHighlight(CircleShape)
                    .menuAnchorSemantics(menuExpanded)
                    .semantics { selected = reorderMode },
            shapes = IconButtonDefaults.shapes(),
            colors =
                if (reorderMode) {
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface,
                    )
                } else {
                    IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                },
        ) {
            Icon(
                if (reorderMode) MetrolistIcons.Filled.Check else MetrolistIcons.Default.Edit,
                contentDescription = if (reorderMode) text.lock else stringResource(Res.string.edit),
            )
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            if (onEditDetails != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.edit_playlist)) },
                    leadingIcon = { Icon(MetrolistIcons.Default.Edit, null) },
                    onClick = {
                        menuExpanded = false
                        onEditDetails()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(text.sortOptions) },
                leadingIcon = { Icon(MetrolistIcons.Outlined.Sort, null) },
                trailingIcon = {
                    Text(
                        text.sortLabels.getValue(sort),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onClick = {
                    menuExpanded = false
                    sortMenuExpanded = true
                },
            )
            if (sort != PlaylistSongSort.ORIGINAL) {
                DropdownMenuItem(
                    text = { Text(if (sortDirection == SortDirection.ASCENDING) text.descending else text.ascending) },
                    leadingIcon = {
                        Icon(
                            MetrolistIcons.Outlined.KeyboardArrowDown,
                            null,
                            Modifier.graphicsLayer { rotationZ = if (sortDirection == SortDirection.ASCENDING) 0f else 180f },
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onSortDirectionChange(
                            if (sortDirection == SortDirection.ASCENDING) SortDirection.DESCENDING else SortDirection.ASCENDING,
                        )
                    },
                )
            }
            if (canReorder) {
                DropdownMenuItem(
                    text = { Text(text.reorder) },
                    leadingIcon = { Icon(MetrolistIcons.Outlined.SwapVert, null) },
                    enabled = sort.allowsReordering(),
                    onClick = {
                        menuExpanded = false
                        onReorderModeChange(true)
                    },
                )
            }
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
}
