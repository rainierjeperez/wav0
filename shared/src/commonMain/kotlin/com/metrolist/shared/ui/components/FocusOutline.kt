package com.metrolist.shared.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.theme.contrastRatio

@Composable
fun Modifier.focusOutline(
    shape: Shape = RoundedCornerShape(12.dp),
    color: Color = MaterialTheme.colorScheme.primary,
    borderWidth: Dp = 3.dp,
    focused: Boolean? = null,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val contrastColor =
        when (color) {
            colors.primary -> {
                colors.onPrimary
            }

            colors.onPrimary -> {
                colors.primary
            }

            else -> {
                if (contrastRatio(color, colors.primary) > contrastRatio(color, colors.onPrimary)) {
                    colors.primary
                } else {
                    colors.onPrimary
                }
            }
        }
    val inputModeManager = LocalInputModeManager.current
    return then(FocusOutlineElement(shape, color, contrastColor, borderWidth, focused, inputModeManager))
}

private data class FocusOutlineElement(
    val shape: Shape,
    val color: Color,
    val contrastColor: Color,
    val borderWidth: Dp,
    val focused: Boolean?,
    val inputModeManager: InputModeManager,
) : ModifierNodeElement<FocusOutlineNode>() {
    override fun create(): FocusOutlineNode = FocusOutlineNode(shape, color, contrastColor, borderWidth, focused, inputModeManager)

    override fun update(node: FocusOutlineNode) {
        val changed =
            node.shape != shape ||
                node.color != color ||
                node.contrastColor != contrastColor ||
                node.borderWidth != borderWidth ||
                node.focused != focused ||
                node.inputModeManager != inputModeManager
        node.shape = shape
        node.color = color
        node.contrastColor = contrastColor
        node.borderWidth = borderWidth
        node.focused = focused
        node.inputModeManager = inputModeManager
        if (changed) node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "focusOutline"
    }
}

private class FocusOutlineNode(
    var shape: Shape,
    var color: Color,
    var contrastColor: Color,
    var borderWidth: Dp,
    var focused: Boolean?,
    var inputModeManager: InputModeManager,
) : Modifier.Node(),
    FocusEventModifierNode,
    DrawModifierNode {
    private var targetFocused = false

    override fun onFocusEvent(focusState: FocusState) {
        val isFocused = focusState.isFocused
        if (targetFocused != isFocused) {
            targetFocused = isFocused
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if ((focused ?: targetFocused) && inputModeManager.inputMode == InputMode.Keyboard) {
            drawFocusOutline(shape, color, contrastColor, borderWidth)
        }
    }
}

private fun DrawScope.drawFocusOutline(
    shape: Shape,
    color: Color,
    contrastColor: Color,
    borderWidth: Dp = 3.dp,
) {
    // Keep both strokes inside the target so scroll containers cannot clip the ring.
    val width = borderWidth.coerceAtLeast(3.dp).toPx()
    val outerWidth = width + 2.dp.toPx()
    if (size.minDimension <= outerWidth) return
    inset(outerWidth / 2) {
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(outline, contrastColor, style = Stroke(outerWidth))
        drawOutline(outline, color, style = Stroke(width))
    }
}
