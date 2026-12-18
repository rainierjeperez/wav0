package com.metrolist.shared.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.wav0_sort
import com.metrolist.shared.generated.resources.wav0_sort_added
import com.metrolist.shared.generated.resources.wav0_sort_artist
import com.metrolist.shared.generated.resources.wav0_sort_clear
import com.metrolist.shared.generated.resources.wav0_sort_duration
import com.metrolist.shared.generated.resources.wav0_sort_most_played
import com.metrolist.shared.generated.resources.wav0_sort_title
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.settings.SavedPlaylistSongSorting
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** WAV0: the orders a playlist or mix offers, in menu order. */
val Wav0PlaylistSorts: List<PlaylistSongSort> =
    listOf(
        PlaylistSongSort.DATE_ADDED,
        PlaylistSongSort.TITLE,
        PlaylistSongSort.ARTIST,
        PlaylistSongSort.MOST_PLAYED,
        PlaylistSongSort.DURATION,
    )

/** WAV0: the direction an order starts in when it is picked; the down arrow stands for it. */
val PlaylistSongSort.wav0DefaultDirection: SortDirection
    get() =
        when (this) {
            PlaylistSongSort.DATE_ADDED, PlaylistSongSort.MOST_PLAYED -> SortDirection.DESCENDING
            else -> SortDirection.ASCENDING
        }

private val PlaylistSongSort.wav0Label: StringResource
    get() =
        when (this) {
            PlaylistSongSort.TITLE -> Res.string.wav0_sort_title
            PlaylistSongSort.ARTIST -> Res.string.wav0_sort_artist
            PlaylistSongSort.MOST_PLAYED -> Res.string.wav0_sort_most_played
            PlaylistSongSort.DURATION -> Res.string.wav0_sort_duration
            else -> Res.string.wav0_sort_added
        }

private fun SortDirection.flipped(): SortDirection =
    if (this == SortDirection.ASCENDING) SortDirection.DESCENDING else SortDirection.ASCENDING

/**
 * WAV0: a quiet "Sort" text button with a small menu. Picking the active order again flips it,
 * and the × beside the button goes back to the list's own order.
 */
@Composable
fun Wav0PlaylistSortControl(
    sorting: SavedPlaylistSongSorting?,
    onSortingChange: (SavedPlaylistSongSorting?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Wav0SortControl(
        options = Wav0PlaylistSorts,
        selected = sorting?.sort,
        direction = sorting?.direction,
        defaultDirection = { it.wav0DefaultDirection },
        label = { stringResource(it.wav0Label) },
        onSelect = { option, direction -> onSortingChange(SavedPlaylistSongSorting(option, direction)) },
        onClear = { onSortingChange(null) },
        modifier = modifier,
    )
}

/**
 * WAV0: the sort control every list shares. [selected] null shows the plain "Sort" label;
 * [onClear] null hides the ×. The arrow reads ↓ for an order's own direction and ↑ once flipped.
 */
@Composable
fun <T> Wav0SortControl(
    options: List<T>,
    selected: T?,
    direction: SortDirection?,
    defaultDirection: (T) -> SortDirection?,
    label: @Composable (T) -> String,
    onSelect: (T, SortDirection) -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val activeColor = MaterialTheme.colorScheme.onSurface
    val idleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val arrow: (T) -> String = { option ->
        val own = defaultDirection(option)
        when {
            own == null || direction == null -> ""
            direction == own -> "↓"
            else -> "↑"
        }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box {
            TextButton(
                onClick = { expanded = true },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(
                    MetrolistIcons.Outlined.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (selected != null) activeColor else idleColor,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text =
                        selected?.let { "${label(it)} ${arrow(it)}".trimEnd() }
                            ?: stringResource(Res.string.wav0_sort),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected != null) activeColor else idleColor,
                    maxLines = 1,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    val isSelected = option == selected
                    DropdownMenuItem(
                        text = {
                            Text(
                                label(option),
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                color = if (isSelected) activeColor else idleColor,
                            )
                        },
                        trailingIcon =
                            if (isSelected && arrow(option).isNotEmpty()) {
                                { Text(arrow(option), color = activeColor) }
                            } else {
                                null
                            },
                        onClick = {
                            expanded = false
                            val own = defaultDirection(option) ?: SortDirection.ASCENDING
                            when {
                                !isSelected -> onSelect(option, own)
                                defaultDirection(option) != null -> onSelect(option, (direction ?: own).flipped())
                            }
                        },
                    )
                }
            }
        }
        if (onClear != null) {
            IconButton(onClick = onClear, modifier = Modifier.size(32.dp)) {
                Icon(
                    MetrolistIcons.Default.Close,
                    contentDescription = stringResource(Res.string.wav0_sort_clear),
                    modifier = Modifier.size(16.dp),
                    tint = idleColor,
                )
            }
        }
    }
}
