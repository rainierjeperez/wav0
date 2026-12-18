package com.metrolist.shared.ui.utils

import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListDefaults
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.unit.dp

private fun Modifier.verticalMouseDragScroll(
    state: ScrollableState,
    enabled: Boolean,
    flingBehavior: FlingBehavior,
    reverseDirection: Boolean = false,
): Modifier =
    this

fun Modifier.verticalScrollWithDrag(
    state: ScrollState,
    enabled: Boolean = true,
    flingBehavior: FlingBehavior? = null,
    reverseScrolling: Boolean = false,
): Modifier =
    composed {
        val resolvedFlingBehavior = flingBehavior ?: ScrollableDefaults.flingBehavior()
        verticalMouseDragScroll(state, enabled, resolvedFlingBehavior, reverseScrolling)
            .verticalScroll(state, enabled, resolvedFlingBehavior, reverseScrolling)
    }

@Composable
fun DragScrollableColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    userScrollEnabled: Boolean = true,
    cacheWindow: LazyLayoutCacheWindow = LazyListDefaults.cacheWindow(state),
    content: LazyListScope.() -> Unit,
) {
    val flingBehavior = ScrollableDefaults.flingBehavior()
    LazyColumn(
        modifier = modifier.dismissKeyboardOnScroll().verticalMouseDragScroll(state, userScrollEnabled, flingBehavior),
        state = state,
        flingBehavior = flingBehavior,
        contentPadding = contentPadding,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        userScrollEnabled = userScrollEnabled,
        cacheWindow = cacheWindow,
        content = content,
    )
}

@Composable
fun DragScrollableGrid(
    columns: GridCells,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    userScrollEnabled: Boolean = true,
    content: LazyGridScope.() -> Unit,
) {
    val flingBehavior = ScrollableDefaults.flingBehavior()
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier.dismissKeyboardOnScroll().verticalMouseDragScroll(state, userScrollEnabled, flingBehavior),
        state = state,
        flingBehavior = flingBehavior,
        contentPadding = contentPadding,
        verticalArrangement = verticalArrangement,
        horizontalArrangement = horizontalArrangement,
        userScrollEnabled = userScrollEnabled,
        content = content,
    )
}

/**
 * WAV0: a small drag on the list hides the keyboard and drops the text field's focus, so its
 * cursor line goes away too. Does nothing while the keyboard is closed.
 */
@Composable
fun Modifier.dismissKeyboardOnScroll(): Modifier {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val currentImeVisible by rememberUpdatedState(imeVisible)
    val threshold = with(density) { 8.dp.toPx() }
    val connection =
        remember(keyboard, focusManager, threshold) {
            object : NestedScrollConnection {
                private var dragged = 0f

                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput || !currentImeVisible) {
                        dragged = 0f
                        return Offset.Zero
                    }
                    dragged += kotlin.math.abs(available.y)
                    if (dragged >= threshold) {
                        dragged = 0f
                        keyboard?.hide()
                        focusManager.clearFocus()
                    }
                    return Offset.Zero
                }
            }
        }
    return nestedScroll(connection)
}
