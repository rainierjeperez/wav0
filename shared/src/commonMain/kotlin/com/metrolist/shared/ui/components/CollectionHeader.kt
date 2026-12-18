package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.go_back
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import org.jetbrains.compose.resources.stringResource

val CollectionHeaderHorizontalPadding = 16.dp

fun collectionCoverShape(): RoundedCornerShape = RoundedCornerShape(28.dp)

fun collectionInfoCardShape(): RoundedCornerShape = RoundedCornerShape(20.dp)

@Composable
internal fun CollectionHeader(
    modifier: Modifier = Modifier,
    mediumArtworkSize: Dp = 176.dp,
    artwork: @Composable (Modifier, Dp) -> Unit,
    actions: @Composable (() -> Unit)? = null,
    footer: @Composable (ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val headerModifier =
        when {
            else -> Modifier.fillMaxWidth().padding(horizontal = CollectionHeaderHorizontalPadding).padding(vertical = 8.dp)
        }
    val paneCover = LocalWav0PaneCoverSize.current
    if (paneCover != null) {
        // WAV0: in the landscape side pane the cover sits at the start, beside the title when height is short.
        Column(modifier.then(headerModifier)) {
            if (paneCover < Wav0CompactPaneCover) {
                // Too narrow beside the cover for the action row, so it goes under the cover and title.
                val paneActions = LocalWav0PaneActions.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    artwork(Modifier.size(paneCover), 8.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        CompositionLocalProvider(LocalWav0PaneActions provides null) { CollectionInfoCard(content = content) }
                    }
                }
                paneActions?.let {
                    Spacer(Modifier.height(8.dp))
                    it()
                }
            } else {
                artwork(Modifier.size(paneCover), 10.dp)
                Spacer(Modifier.height(16.dp))
                CollectionInfoCard(content = content)
            }
            actions?.let {
                Spacer(Modifier.height(8.dp))
                it()
            }
            footer?.invoke(this)
        }
        return
    }
    Column(modifier.then(headerModifier)) {
        // WAV0: a centered cover that leaves the first songs in view, with the title right on the background.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            artwork(Modifier.fillMaxWidth(0.72f).widthIn(max = 320.dp).aspectRatio(1f), 10.dp)
        }
        Spacer(Modifier.height(20.dp))
        CollectionInfoCard(content = content)
        actions?.let {
            Spacer(Modifier.height(8.dp))
            it()
        }
        footer?.invoke(this)
    }
}

@Composable
fun CollectionInfoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // WAV0: no card behind the title and details.
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 4.dp), content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailBackButton(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onBackClick,
        modifier = modifier.padding(start = 8.dp, top = 8.dp),
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(
            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(Res.string.go_back),
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollectionHeaderNavigation(
    onBackClick: (() -> Unit)?,
    onMoreOptions: (() -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    selectionControls: (@Composable () -> Unit)? = null,
    extraActions: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        if (selectionControls != null) {
            Column(Modifier.fillMaxSize()) {
                selectionControls()
                Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            }
        } else {
            Box(Modifier.padding(top = if (onBackClick != null) 64.dp else 0.dp)) { content() }
            if (onBackClick != null) {
                if (title != null) {
                    Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.CenterStart) { title() }
                }
                DetailBackButton(onBackClick)
                if (onMoreOptions != null || extraActions != null) {
                    // WAV0: extra icons (such as the edit pencil) sit just before the "more" button.
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        extraActions?.invoke()
                        if (onMoreOptions != null) {
                            IconButton(
                                onClick = onMoreOptions,
                                modifier =
                                    Modifier
                                        .navigationPopupSource(),
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_options))
                            }
                        }
                    }
                }
            }
        }
    }
}
