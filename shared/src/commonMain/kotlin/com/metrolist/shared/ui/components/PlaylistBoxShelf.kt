package com.metrolist.shared.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.ui.theme.rememberArtworkSeedColor
import org.jetbrains.compose.resources.pluralStringResource

/** A Home shelf of playlists, shown as labelled boxes of records rather than single spines. */
@Composable
internal fun PlaylistBoxShelf(
    title: String,
    playlists: List<PlaylistItem>,
    height: Dp,
    isItemEnabled: (PlaylistItem) -> Boolean,
    onOpen: (PlaylistItem) -> Unit,
    onShowMenu: ((PlaylistItem) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().height(height).focusGroup(),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(playlists, key = { canonicalHomeItemId(it) }) { playlist ->
                PlaylistBox(playlist, height, isItemEnabled(playlist), { onOpen(playlist) }, onShowMenu?.let { menu -> { menu(playlist) } })
            }
        }
        RecordShelfBoard(title, playlists.size.toString())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlaylistBox(
    playlist: PlaylistItem,
    height: Dp,
    enabled: Boolean,
    onOpen: () -> Unit,
    onShowMenu: (() -> Unit)?,
) {
    val color = rememberArtworkSeedColor(playlist.spineArtworkUrl()) ?: MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = if (color.luminance() > 0.3f) Color.Black else Color.White
    Column(
        Modifier
            .size(width = height * 1.05f, height = height)
            .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
            .clip(ShelfRecordShape)
            .background(color)
            .combinedClickable(role = Role.Button, onLongClick = onShowMenu, onClick = onOpen),
    ) {
        PlaylistCoverImage(playlist, Modifier.fillMaxWidth().weight(1f))
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val count = playlist.songCount?.toIntOrNull()
            val detail = if (count != null) pluralStringResource(Res.plurals.n_song, count, count) else playlist.songCount
            if (!detail.isNullOrBlank()) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
