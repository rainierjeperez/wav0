package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.pin_to_speed_dial
import com.metrolist.shared.generated.resources.remove_from_speed_dial
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.wav0_search_top_countries
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.speedDialItemId
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.rememberSpeedDialToggle
import com.metrolist.shared.viewmodels.ChartPlaylists.foldAccents
import org.jetbrains.compose.resources.stringResource

/**
 * WAV0: every country's top in one grid, so you can find a country without scrolling a row.
 * What is pinned to Quick access comes first; a long press pins or unpins.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChartCountriesScreen(
    countries: List<PlaylistItem>,
    loading: Boolean,
    pinnedIds: List<String>,
    database: MusicDatabase,
    onNavigateBack: () -> Unit,
    onItemClick: (YTItem) -> Unit,
    bottomPadding: Dp = 0.dp,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    var menuItemId by remember { mutableStateOf<String?>(null) }
    val text = searchContentText()
    val pinnedOrder = remember(pinnedIds) { pinnedIds.withIndex().associate { (index, id) -> speedDialItemId(id) to index } }
    val shown =
        remember(countries, pinnedOrder, filter) {
            val query = filter.trim().foldAccents()
            countries
                .filter { query.isEmpty() || it.title.foldAccents().contains(query) }
                .sortedBy { pinnedOrder[speedDialItemId(it.id)] ?: Int.MAX_VALUE }
        }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.wav0_search_top_countries)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                    }
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(140.dp),
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp + bottomPadding),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    shape = CircleShape,
                    placeholder = { Text(stringResource(Res.string.search)) },
                    leadingIcon = { Icon(MetrolistIcons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
            if (loading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp))
                }
            }
            items(shown, key = { it.id }) { item ->
                Box(contentAlignment = Alignment.TopCenter) {
                    RecentSearchItemCard(
                        item = item,
                        text = text,
                        onClick = { onItemClick(item) },
                        onLongClickLabel = text.moreOptions,
                        onLongClick = { menuItemId = item.id },
                    )
                    if (menuItemId == item.id) {
                        val toggle = rememberSpeedDialToggle(item, database)
                        DropdownMenu(expanded = true, onDismissRequest = { menuItemId = null }) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (toggle.isPinned) Res.string.remove_from_speed_dial else Res.string.pin_to_speed_dial,
                                        ),
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (toggle.isPinned) MetrolistIcons.Outlined.KeepOff else MetrolistIcons.Filled.PushPin,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    toggle.toggle()
                                    menuItemId = null
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
