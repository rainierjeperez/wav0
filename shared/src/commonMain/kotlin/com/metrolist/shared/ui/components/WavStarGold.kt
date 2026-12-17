package com.metrolist.shared.ui.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** WAV0: the only color of its own, used only for Liked. */
val WavStarGoldBright = Color(0xFFFFC83D)

/** On light surfaces the bright gold barely shows, so it turns darker there. */
val WavStarGoldDark = Color(0xFFB88600)

/** The Liked gold that reads on the surface behind it: bright over dark, darker over light. */
val WavStarGold: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalContentColor.current.luminance() > 0.5f) WavStarGoldBright else WavStarGoldDark
