package com.metrolist.shared.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity

@Composable
internal fun IosDensityProvider(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPlatformDensity provides LocalDensity.current,
        content = content,
    )
}
