package com.metrolist.shared.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.haptics.MetrolistHapticsProvider

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF141414),
        onPrimary = Color(0xFFF6F6F3),
        secondary = Color(0xFF5C5C58),
        onSecondary = Color(0xFFF6F6F3),
        background = Color(0xFFF6F6F3),
        onBackground = Color(0xFF141414),
        surface = Color(0xFFF6F6F3),
        onSurface = Color(0xFF141414),
        surfaceVariant = Color(0xFFECECE8),
        onSurfaceVariant = Color(0xFF5C5C58),
        outline = Color(0xFFDEDED9),
        error = Color(0xFFB00020),
        onError = Color.White,
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFF6F6F3),
        onPrimary = Color(0xFF0E0E0E),
        secondary = Color(0xFFA3A3A0),
        onSecondary = Color(0xFF0E0E0E),
        background = Color(0xFF0E0E0E),
        onBackground = Color(0xFFF6F6F3),
        surface = Color(0xFF0E0E0E),
        onSurface = Color(0xFFF6F6F3),
        surfaceVariant = Color(0xFF1A1A1A),
        onSurfaceVariant = Color(0xFFA3A3A0),
        outline = Color(0xFF2A2A2A),
        error = Color(0xFFCF6679),
        onError = Color.Black,
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetrolistTheme(
    useDarkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = if (useDarkTheme) DarkColors else LightColors

    val motionScheme = remember { MotionScheme.expressive() }
    MaterialExpressiveTheme(
        colorScheme = animateColorScheme(colors, motionScheme),
        motionScheme = motionScheme,
        typography = Typography(),
        content = { MetrolistHapticsProvider(content) },
    )
}
