@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.navigation

import com.metrolist.shared.ui.theme.LocalArtworkTinted
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.metrolist.shared.ui.components.focusOutline

val LocalFloatingNavBar = compositionLocalOf { false }

/** Height of the floating pill, which is also the size of the circle it shrinks into. */
val FloatingNavigationBarHeight = 64.dp
val FloatingNavigationHorizontalPadding = 16.dp
val FloatingNavigationVerticalPadding = 8.dp
private val FloatingItemHeight = 52.dp
private val CollapseScrollDistance = 48.dp

/**
 * Shrinks the floating pill to a circle holding the current tab while content scrolls down,
 * and opens it again when content scrolls back up.
 */
@Stable
class FloatingNavigationCollapseState internal constructor(
    private val thresholdPx: Float,
) {
    var collapsed by mutableStateOf(false)
        private set

    private var travel = 0f

    fun expand() {
        collapsed = false
        travel = 0f
    }

    val nestedScrollConnection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val dy = consumed.y
                if (dy != 0f) {
                    // Count only distance in one direction, so small reversals do not toggle the bar.
                    if (travel != 0f && (dy < 0f) != (travel < 0f)) travel = 0f
                    travel += dy
                    if (travel <= -thresholdPx) {
                        collapsed = true
                    } else if (travel >= thresholdPx) {
                        collapsed = false
                    }
                }
                return Offset.Zero
            }
        }
}

@Composable
fun rememberFloatingNavigationCollapseState(): FloatingNavigationCollapseState {
    val density = LocalDensity.current
    return remember(density) {
        FloatingNavigationCollapseState(with(density) { CollapseScrollDistance.toPx() })
    }
}

@Composable
internal fun <T> FloatingNavigation(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    navigationVisible: Boolean,
    itemModifier: @Composable (T) -> Modifier,
    onBarHeightChanged: (Dp) -> Unit,
    modifier: Modifier = Modifier,
    collapsed: Boolean = false,
    onExpand: () -> Unit = {},
) {
    val density = LocalDensity.current
    AnimatedVisibility(
        visible = navigationVisible,
        modifier = modifier,
        enter =
            expandVertically(
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                expandFrom = Alignment.Bottom,
            ),
        exit =
            shrinkVertically(
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                shrinkTowards = Alignment.Bottom,
            ),
    ) {
        FloatingNavigationBar(
            items = items,
            selectedKey = selectedKey,
            onSelect = onSelect,
            itemModifier = itemModifier,
            collapsed = collapsed,
            onExpand = onExpand,
            modifier =
                Modifier.onSizeChanged { size ->
                    onBarHeightChanged(with(density) { size.height.toDp() })
                },
        )
    }
}

@Composable
private fun <T> FloatingNavigationBar(
    items: List<AdaptiveNavigationItem<T>>,
    selectedKey: T?,
    onSelect: (T) -> Unit,
    itemModifier: @Composable (T) -> Modifier,
    collapsed: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
        label = "floatingNavigationCollapse",
    )
    val hasSelection = items.any { it.key == selectedKey }
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(ShortNavigationBarDefaults.windowInsets)
                .padding(
                    horizontal = FloatingNavigationHorizontalPadding,
                    vertical = FloatingNavigationVerticalPadding,
                ),
        contentAlignment = Alignment.CenterStart,
    ) {
        val barWidth = lerp(maxWidth, FloatingNavigationBarHeight, progress).coerceAtMost(maxWidth)
        Surface(
            modifier = Modifier.width(barWidth).height(FloatingNavigationBarHeight),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = lerp(6.dp, 5.dp, progress)),
                horizontalArrangement = Arrangement.spacedBy(lerp(4.dp, 0.dp, progress)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val selected = item.key == selectedKey
                    // The circle keeps the current tab; the others fold away while the pill shrinks.
                    val keeps = selected || (!hasSelection && item == items.first())
                    if (keeps || progress < 0.999f) {
                        FloatingNavigationItem(
                            item = item,
                            selected = selected,
                            showLabel = !collapsed,
                            onClick = { if (collapsed) onExpand() else onSelect(item.key) },
                            modifier =
                                Modifier
                                    .weight(if (keeps) 1f else (1f - progress).coerceAtLeast(0.001f))
                                    .alpha(if (keeps) 1f else 1f - progress)
                                    .then(itemModifier(item.key)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> FloatingNavigationItem(
    item: AdaptiveNavigationItem<T>,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // WAV0: with cover colours, the selected tab (Home and the rest) wears the cover's colour.
    val tinted = LocalArtworkTinted.current
    val selectedIndicator = if (tinted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val selectedContent = if (tinted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val indicator by animateColorAsState(
        if (selected) selectedIndicator else selectedIndicator.copy(alpha = 0f),
        label = "floatingItemIndicator",
    )
    val contentColor by animateColorAsState(
        if (selected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "floatingItemContent",
    )
    Column(
        modifier =
            modifier
                .height(FloatingItemHeight)
                .clip(CircleShape)
                .background(indicator)
                .focusOutline(CircleShape)
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.Tab,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(),
                ).padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.icon,
            contentDescription = if (showLabel) null else item.label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        AnimatedVisibility(
            visible = showLabel,
            enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = 500f)),
            exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 500f)),
        ) {
            Text(
                text = item.label,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
