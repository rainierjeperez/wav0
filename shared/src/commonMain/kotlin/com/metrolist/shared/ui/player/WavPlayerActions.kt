package com.metrolist.shared.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.swipe_for_more
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/** One tile of the WAV0 action panel; a null onClick hides it. */
internal data class WavPlayerAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val active: Boolean = false,
    val enabled: Boolean = true,
)

/** Grid of player actions shown at the top of the swipe-up panel, four per row. */
@Composable
internal fun WavPlayerActionGrid(
    actions: List<WavPlayerAction>,
    modifier: Modifier = Modifier,
    columns: Int = 4,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        actions.chunked(columns).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { action ->
                    WavPlayerActionTile(action, Modifier.weight(1f))
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The same actions in a single row for the landscape panel; it scrolls sideways when they do not all fit. */
@Composable
internal fun WavPlayerActionStrip(
    actions: List<WavPlayerAction>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(bottom = if (compact) 4.dp else 12.dp)) {
        val fits = maxWidth - 24.dp >= ActionStripTileWidth * actions.size
        val tileSize = if (compact) 44.dp else 52.dp
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                    .padding(horizontal = 12.dp),
        ) {
            actions.forEach { action ->
                WavPlayerActionTile(
                    action = action,
                    modifier = if (fits) Modifier.weight(1f) else Modifier.width(ActionStripTileWidth + 8.dp),
                    tileSize = tileSize,
                )
            }
        }
    }
}

private val ActionStripTileWidth = 60.dp

/** The landscape bar that shows the next song; tapping it or dragging up opens the panel. */
@Composable
internal fun WavNextSongBar(
    title: String,
    artists: String,
    thumbnailUrl: String?,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val content = MaterialTheme.colorScheme.onSurface
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 14.dp else 20.dp))
                .background(if (dark) Color(0xFF1A1A1A) else Color(0xFFEDEDED))
                .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 4.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(if (compact) 32.dp else 48.dp).clip(RoundedCornerShape(8.dp)),
        )
        Spacer(Modifier.width(12.dp))
        if (compact) {
            Text(
                text = stringResource(Res.string.up_next),
                style = MaterialTheme.typography.labelMedium,
                color = content.copy(alpha = 0.7f),
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        } else {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.up_next),
                    style = MaterialTheme.typography.labelMedium,
                    color = content.copy(alpha = 0.7f),
                    maxLines = 1,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (artists.isNotBlank()) {
                    Text(
                        text = artists,
                        style = MaterialTheme.typography.bodySmall,
                        color = content.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = MetrolistIcons.Outlined.KeyboardArrowUp,
            contentDescription = stringResource(Res.string.swipe_for_more),
            tint = content.copy(alpha = 0.7f),
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun WavPlayerActionTile(
    action: WavPlayerAction,
    modifier: Modifier = Modifier,
    tileSize: Dp = 54.dp,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val idleContainer = if (dark) Color(0xFF1F1F1F) else Color(0xFFE8E8E8)
    val idleContent = MaterialTheme.colorScheme.onSurface
    val activeContainer = if (dark) Color.White else Color.Black
    val activeContent = if (dark) Color.Black else Color.White
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = action.enabled, role = Role.Button, onClick = action.onClick)
                .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(tileSize)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (action.active) activeContainer else idleContainer),
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                tint = (if (action.active) activeContent else idleContent).copy(alpha = if (action.enabled) 1f else 0.4f),
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = action.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** The collapsed hint under the player: tap it or drag it up to open the panel. */
@Composable
internal fun WavSwipeHint(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = MetrolistIcons.Outlined.KeyboardArrowUp,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = stringResource(Res.string.swipe_for_more),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
